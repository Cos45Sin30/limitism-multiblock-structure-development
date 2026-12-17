package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.ArrayList;
import java.util.List;

import cn.blockforge.generated.limitism.content.BoundArtifacts;
import cn.blockforge.generated.limitism.machine.MachinePerformance;
import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.runtime.MachineRecipe;
import cn.blockforge.generated.limitism.machine.runtime.MachineRecipeInput;
import cn.blockforge.generated.limitism.machine.runtime.MachineItemInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Assigns one existing MachineRecipe across independent, locally persisted hatches. */
public final class MultiblockRecipeProcessor {
    private MultiblockRecipeProcessor() {}

    public enum Status {
        READY,
        UNSUPPORTED_RECIPE,
        UNDERPOWERED,
        MISSING_INPUT,
        OUTPUT_BLOCKED,
        INSUFFICIENT_ENERGY
    }

    public record Preparation(Status status, MultiblockResourcePlan plan) {
        public boolean ready() { return status == Status.READY && plan != null; }
    }

    private record ItemSource(MultiblockHatchStorage hatch, int slot, int count) {}
    private static final class ItemCandidate {
        private final ItemStack kind;
        private final List<ItemSource> sources = new ArrayList<>();
        private int count;
        private ItemCandidate(ItemStack stack) { kind = stack.copyWithCount(1); }
    }
    private record FluidSource(MultiblockHatchStorage hatch, int amount) {}
    private static final class FluidCandidate {
        private final FluidStack kind;
        private final List<FluidSource> sources = new ArrayList<>();
        private int amount;
        private FluidCandidate(FluidStack stack) { kind = stack.copyWithAmount(1); }
    }

    public static Preparation prepare(MachineRecipe recipe, List<MultiblockHatchStorage> hatches,
                                      Level level, MachineStage stage, int finishingEnergy) {
        if (recipe.kind() == cn.blockforge.generated.limitism.machine.MachineKind.FRAME_DESIGNATION
            || !recipe.bookRequirements().isEmpty()) return new Preparation(Status.UNSUPPORTED_RECIPE, null);
        if (recipe.requiredPower() > MachinePerformance.processingPower(recipe.kind(), stage)) {
            return new Preparation(Status.UNDERPOWERED, null);
        }
        if (!recipe.catalyst().isEmpty() && !hasCatalyst(recipe, hatches)) {
            return new Preparation(Status.MISSING_INPUT, null);
        }

        var items = collectItems(hatches);
        var fluids = collectFluids(hatches);
        var itemRemaining = items.stream().mapToInt(candidate -> candidate.count).toArray();
        ItemStack catalyst = catalyst(recipe, items);
        if (!catalyst.isEmpty() && !BoundArtifacts.isArtifact(catalyst)) {
            for (int index = 0; index < items.size(); index++) if (ItemStack.isSameItemSameComponents(items.get(index).kind, catalyst)) {
                itemRemaining[index]--;
                break;
            }
        }
        int[][] itemAssignments = new int[recipe.itemInputs().size()][items.size()];
        if (!assignItems(recipe, items, itemRemaining, itemAssignments, 0)) {
            return new Preparation(Status.MISSING_INPUT, null);
        }
        var fluidRemaining = fluids.stream().mapToInt(candidate -> candidate.amount).toArray();
        int[][] fluidAssignments = new int[recipe.fluidInputs().size()][fluids.size()];
        if (!assignFluids(recipe, fluids, fluidRemaining, fluidAssignments, 0)) {
            return new Preparation(Status.MISSING_INPUT, null);
        }

        var matchItems = new ArrayList<ItemStack>();
        for (int requirement = 0; requirement < recipe.itemInputs().size(); requirement++) {
            int candidate = assignedIndex(itemAssignments[requirement]);
            ItemStack stack = items.get(candidate).kind.copyWithCount(
                BoundArtifacts.requiredCount(items.get(candidate).kind, recipe.itemInputs().get(requirement).count()));
            matchItems.add(stack);
        }
        var matchFluids = new ArrayList<FluidStack>();
        for (int requirement = 0; requirement < recipe.fluidInputs().size(); requirement++) {
            int candidate = assignedIndex(fluidAssignments[requirement]);
            matchFluids.add(fluids.get(candidate).kind.copyWithAmount(recipe.fluidInputs().get(requirement).amount()));
        }
        var recipeInput = new MachineRecipeInput(matchItems, matchFluids, catalyst);
        if (!recipe.matches(recipeInput, level)) return new Preparation(Status.MISSING_INPUT, null);

        var itemDebits = buildItemDebits(recipe, hatches, items, itemAssignments, catalyst);
        var fluidDebits = buildFluidDebits(recipe, fluids, fluidAssignments);
        var itemOutputs = previewItemOutputs(recipe, hatches);
        if (itemOutputs == null) return new Preparation(Status.OUTPUT_BLOCKED, null);
        var fluidOutputs = previewFluidOutputs(recipe, hatches);
        if (fluidOutputs == null) return new Preparation(Status.OUTPUT_BLOCKED, null);

        long availableEnergy = hatches.stream().mapToLong(MultiblockHatchStorage::storedEnergy).sum();
        if (availableEnergy < finishingEnergy) return new Preparation(Status.INSUFFICIENT_ENERGY, null);
        var plan = new MultiblockResourcePlan(hatches, itemDebits, fluidDebits, itemOutputs, fluidOutputs, finishingEnergy);
        return new Preparation(Status.READY, plan);
    }

    private static List<ItemCandidate> collectItems(List<MultiblockHatchStorage> hatches) {
        var candidates = new ArrayList<ItemCandidate>();
        for (var hatch : hatches) if (hatch.role() == MultiblockHatchRole.ITEM_INPUT) {
            var inventory = hatch.itemInventory();
            for (int slot : inventory.slots(false, true)) {
                var stack = inventory.getStackInSlot(slot);
                var candidate = candidates.stream().filter(existing -> ItemStack.isSameItemSameComponents(existing.kind, stack))
                    .findFirst().orElseGet(() -> { var created = new ItemCandidate(stack); candidates.add(created); return created; });
                candidate.count += stack.getCount();
                candidate.sources.add(new ItemSource(hatch, slot, stack.getCount()));
            }
        }
        return candidates;
    }

    private static List<FluidCandidate> collectFluids(List<MultiblockHatchStorage> hatches) {
        var candidates = new ArrayList<FluidCandidate>();
        for (var hatch : hatches) if (hatch.role() == MultiblockHatchRole.FLUID_INPUT) {
            var tank = hatch.fluidTank();
            var stack = tank.getFluid();
            if (stack.isEmpty()) continue;
            var candidate = candidates.stream().filter(existing -> FluidStack.isSameFluidSameComponents(existing.kind, stack))
                .findFirst().orElseGet(() -> { var created = new FluidCandidate(stack); candidates.add(created); return created; });
            candidate.amount += stack.getAmount();
            candidate.sources.add(new FluidSource(hatch, stack.getAmount()));
        }
        return candidates;
    }

    private static boolean assignItems(MachineRecipe recipe, List<ItemCandidate> candidates, int[] remaining,
                                       int[][] assignments, int requirement) {
        if (requirement == recipe.itemInputs().size()) return true;
        var input = recipe.itemInputs().get(requirement);
        for (int candidate = 0; candidate < candidates.size(); candidate++) {
            var kind = candidates.get(candidate).kind;
            int needed = BoundArtifacts.requiredCount(kind, input.count());
            if (remaining[candidate] < needed || !input.ingredient().test(kind)) continue;
            remaining[candidate] -= needed;
            assignments[requirement][candidate] = needed;
            if (assignItems(recipe, candidates, remaining, assignments, requirement + 1)) return true;
            assignments[requirement][candidate] = 0;
            remaining[candidate] += needed;
        }
        return false;
    }

    private static boolean assignFluids(MachineRecipe recipe, List<FluidCandidate> candidates, int[] remaining,
                                        int[][] assignments, int requirement) {
        if (requirement == recipe.fluidInputs().size()) return true;
        var input = recipe.fluidInputs().get(requirement);
        for (int candidate = 0; candidate < candidates.size(); candidate++) {
            var stack = candidates.get(candidate).kind.copyWithAmount(remaining[candidate]);
            if (remaining[candidate] < input.amount() || !input.test(stack)) continue;
            remaining[candidate] -= input.amount();
            assignments[requirement][candidate] = input.amount();
            if (assignFluids(recipe, candidates, remaining, assignments, requirement + 1)) return true;
            assignments[requirement][candidate] = 0;
            remaining[candidate] += input.amount();
        }
        return false;
    }

    private static boolean hasCatalyst(MachineRecipe recipe, List<MultiblockHatchStorage> hatches) {
        return hatches.stream().filter(hatch -> hatch.role() == MultiblockHatchRole.ITEM_INPUT)
            .flatMap(hatch -> hatch.itemInventory().slots(false, true).stream()
                .map(hatch.itemInventory()::getStackInSlot))
            .anyMatch(stack -> recipe.catalyst().orElseThrow().test(stack));
    }

    private static ItemStack catalyst(MachineRecipe recipe, List<ItemCandidate> candidates) {
        if (recipe.catalyst().isEmpty()) return ItemStack.EMPTY;
        return candidates.stream().map(candidate -> candidate.kind)
            .filter(recipe.catalyst().orElseThrow()::test).findFirst().orElse(ItemStack.EMPTY).copyWithCount(1);
    }

    private static List<MultiblockResourcePlan.ItemDebit> buildItemDebits(
        MachineRecipe recipe, List<MultiblockHatchStorage> hatches, List<ItemCandidate> candidates,
        int[][] assignments, ItemStack catalyst) {
        int[] consumed = new int[candidates.size()];
        for (int requirement = 0; requirement < assignments.length; requirement++)
            for (int candidate = 0; candidate < consumed.length; candidate++) consumed[candidate] += assignments[requirement][candidate];
        var result = new ArrayList<MultiblockResourcePlan.ItemDebit>();
        for (int candidateIndex = 0; candidateIndex < candidates.size(); candidateIndex++) {
            var candidate = candidates.get(candidateIndex);
            int remaining = BoundArtifacts.isArtifact(candidate.kind) ? 0 : consumed[candidateIndex];
            boolean catalystReserved = false;
            if (!catalyst.isEmpty() && ItemStack.isSameItemSameComponents(candidate.kind, catalyst)) catalystReserved = true;
            for (var source : candidate.sources) {
                int available = source.count() - (catalystReserved ? 1 : 0);
                catalystReserved = false;
                int amount = Math.min(remaining, available);
                if (amount > 0) {
                    result.add(new MultiblockResourcePlan.ItemDebit(source.hatch(), source.slot(), candidate.kind, amount));
                    remaining -= amount;
                }
                if (remaining == 0) break;
            }
            if (remaining != 0) throw new IllegalStateException("Matched item count could not be allocated to source hatches");
        }
        return result;
    }

    private static List<MultiblockResourcePlan.FluidDebit> buildFluidDebits(
        MachineRecipe recipe, List<FluidCandidate> candidates, int[][] assignments) {
        int[] consumed = new int[candidates.size()];
        for (int requirement = 0; requirement < assignments.length; requirement++)
            for (int candidate = 0; candidate < consumed.length; candidate++) consumed[candidate] += assignments[requirement][candidate];
        var result = new ArrayList<MultiblockResourcePlan.FluidDebit>();
        for (int candidateIndex = 0; candidateIndex < candidates.size(); candidateIndex++) {
            int remaining = consumed[candidateIndex];
            var candidate = candidates.get(candidateIndex);
            for (var source : candidate.sources) {
                int amount = Math.min(remaining, source.amount());
                if (amount > 0) {
                    result.add(new MultiblockResourcePlan.FluidDebit(source.hatch(), candidate.kind, amount));
                    remaining -= amount;
                }
                if (remaining == 0) break;
            }
            if (remaining != 0) throw new IllegalStateException("Matched fluid amount could not be allocated to source hatches");
        }
        return result;
    }

    private static int assignedIndex(int[] row) {
        for (int candidate = 0; candidate < row.length; candidate++) if (row[candidate] > 0) return candidate;
        throw new IllegalStateException("Missing resource assignment");
    }

    private static List<MultiblockResourcePlan.ItemOutput> previewItemOutputs(MachineRecipe recipe,
                                                                               List<MultiblockHatchStorage> hatches) {
        var previews = new ArrayList<MultiblockResourcePlan.ItemOutput>();
        for (var hatch : hatches) if (hatch.role() == MultiblockHatchRole.ITEM_OUTPUT) {
            previews.add(new MultiblockResourcePlan.ItemOutput(hatch, hatch.outputPreview()));
        }
        for (var result : recipe.outputs()) {
            var remainder = result.copy();
            for (var preview : previews) remainder = preview.preview().insertOutput(remainder, false);
            if (!remainder.isEmpty()) return null;
        }
        return previews;
    }

    private static List<MultiblockResourcePlan.FluidOutput> previewFluidOutputs(MachineRecipe recipe,
                                                                                 List<MultiblockHatchStorage> hatches) {
        var previews = new ArrayList<FluidStack>();
        var outputHatches = new ArrayList<MultiblockHatchStorage>();
        for (var hatch : hatches) if (hatch.role() == MultiblockHatchRole.FLUID_OUTPUT) {
            outputHatches.add(hatch);
            var tank = new FluidTank(hatch.fluidTank().getCapacity());
            tank.setFluid(hatch.fluidTank().getFluid().copy());
            previews.add(tank.getFluid());
        }
        for (var result : recipe.fluidOutputs()) {
            int remaining = result.getAmount();
            for (int i = 0; i < outputHatches.size() && remaining > 0; i++) {
                var current = previews.get(i);
                if (!current.isEmpty() && !FluidStack.isSameFluidSameComponents(current, result)) continue;
                int space = outputHatches.get(i).fluidTank().getCapacity() - current.getAmount();
                int accepted = Math.min(remaining, space);
                if (accepted <= 0) continue;
                previews.set(i, result.copyWithAmount(current.getAmount() + accepted));
                remaining -= accepted;
            }
            if (remaining > 0) return null;
        }
        var writes = new ArrayList<MultiblockResourcePlan.FluidOutput>();
        for (int i = 0; i < outputHatches.size(); i++) if (!FluidStack.matches(previews.get(i), outputHatches.get(i).fluidTank().getFluid())) {
            writes.add(new MultiblockResourcePlan.FluidOutput(outputHatches.get(i), previews.get(i)));
        }
        return writes;
    }
}
