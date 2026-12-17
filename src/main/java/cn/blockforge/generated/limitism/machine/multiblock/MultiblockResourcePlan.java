package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import cn.blockforge.generated.limitism.machine.runtime.MachineItemInventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** One-use transaction for input debits, the finishing FE tick and all output writes. */
public final class MultiblockResourcePlan {
    public record ItemDebit(MultiblockHatchStorage hatch, int slot, ItemStack kind, int amount) {
        public ItemDebit { kind = kind.copyWithCount(1); }
    }
    public record FluidDebit(MultiblockHatchStorage hatch, FluidStack kind, int amount) {
        public FluidDebit { kind = kind.copyWithAmount(1); }
    }
    public record ItemOutput(MultiblockHatchStorage hatch, MachineItemInventory preview) {}
    public record FluidOutput(MultiblockHatchStorage hatch, FluidStack result) {
        public FluidOutput { result = result.copy(); }
    }

    private final List<MultiblockHatchStorage> members;
    private final Map<MultiblockHatchStorage, Integer> revisions;
    private final List<ItemDebit> itemDebits;
    private final List<FluidDebit> fluidDebits;
    private final List<ItemOutput> itemOutputs;
    private final List<FluidOutput> fluidOutputs;
    private final int finishingEnergy;
    private boolean committed;

    MultiblockResourcePlan(List<MultiblockHatchStorage> members, List<ItemDebit> itemDebits,
                           List<FluidDebit> fluidDebits, List<ItemOutput> itemOutputs,
                           List<FluidOutput> fluidOutputs, int finishingEnergy) {
        this.members = List.copyOf(members);
        this.revisions = new IdentityHashMap<>();
        for (var member : members) revisions.put(member, member.revision());
        this.itemDebits = List.copyOf(itemDebits);
        this.fluidDebits = List.copyOf(fluidDebits);
        this.itemOutputs = List.copyOf(itemOutputs);
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.finishingEnergy = finishingEnergy;
    }

    /** Returns false if the plan is repeated, stale, or any source changed before commit. */
    public boolean commit() {
        if (committed) return false;
        for (var member : members) if (member.revision() != revisions.get(member)) return false;
        for (var debit : itemDebits) {
            var inventory = debit.hatch().itemInventory();
            var stored = inventory == null ? ItemStack.EMPTY : inventory.getStackInSlot(debit.slot());
            if (!ItemStack.isSameItemSameComponents(stored, debit.kind()) || stored.getCount() < debit.amount()) return false;
        }
        for (var debit : fluidDebits) {
            var tank = debit.hatch().fluidTank();
            if (tank == null || !FluidStack.isSameFluidSameComponents(tank.getFluid(), debit.kind())
                || tank.getFluidAmount() < debit.amount()) return false;
        }
        long availableEnergy = members.stream().mapToLong(MultiblockHatchStorage::storedEnergy).sum();
        if (availableEnergy < finishingEnergy) return false;

        committed = true;
        int energyRemaining = finishingEnergy;
        for (var member : members) if (member.role() == MultiblockHatchRole.ENERGY_INPUT && energyRemaining > 0) {
            int used = Math.min(energyRemaining, member.storedEnergy());
            if (used > 0 && !member.consumeEnergy(used)) throw new IllegalStateException("Energy hatch changed during server-thread commit");
            energyRemaining -= used;
        }
        if (energyRemaining != 0) throw new IllegalStateException("Validated energy disappeared during commit");
        for (var debit : itemDebits) {
            var extracted = debit.hatch().itemInventory().extractItem(debit.slot(), debit.amount(), false);
            if (extracted.getCount() != debit.amount()) throw new IllegalStateException("Validated item input disappeared during commit");
        }
        for (var debit : fluidDebits) {
            var drained = debit.hatch().fluidTank().drain(debit.amount(), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            if (drained.getAmount() != debit.amount()) throw new IllegalStateException("Validated fluid input disappeared during commit");
        }
        for (var output : itemOutputs) output.hatch().commitOutput(output.preview());
        for (var output : fluidOutputs) output.hatch().fluidTank().setFluid(output.result());
        return true;
    }
}
