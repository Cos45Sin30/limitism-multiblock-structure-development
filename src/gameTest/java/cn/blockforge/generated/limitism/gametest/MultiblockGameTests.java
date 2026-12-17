package cn.blockforge.generated.limitism.gametest;

import java.util.List;
import java.util.Optional;

import cn.blockforge.generated.limitism.GeneratedMod;
import cn.blockforge.generated.limitism.machine.MachineKind;
import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.MachinePerformance;
import cn.blockforge.generated.limitism.machine.multiblock.*;
import cn.blockforge.generated.limitism.machine.mixer.DustMixingRecipe.CountedIngredient;
import cn.blockforge.generated.limitism.machine.runtime.MachineRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.capabilities.Capabilities;

@GameTestHolder(GeneratedMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MultiblockGameTests {
    private static final BlockPos NORTH_CONTROLLER = new BlockPos(2, 2, 3);

    /**
     * Small mixed-hatch demonstration used before a real machine blueprint is
     * selected. It proves that the controller recognizes the fixed core and
     * all five declared hatch roles as one formed multiblock.
     */
    @GameTest(template = "empty", batch = "multiblock_demo")
    public static void demoBlueprintRecognizesMixedHatches(GameTestHelper helper) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos controllerPosition = new BlockPos(2, 2, 1);
        var worldPos = helper.absolutePos(controllerPosition);
        var source = helper.getLevel().getServer().createCommandSourceStack().withLevel(helper.getLevel());
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        String coordinates = worldPos.getX() + " " + worldPos.getY() + " " + worldPos.getZ();
        int commandResult = dispatcher.execute("limitism_multiblock_demo build " + coordinates, source);
        helper.assertTrue(commandResult == 1, "The demo build command failed in an empty test arena");
        var controller = controller(helper, controllerPosition);

        helper.assertTrue(controller.validateStructure(),
            "Demo DP blueprint was not recognized as formed");
        helper.assertTrue(controller.structure().status() == MultiblockStructureValidator.Status.FORMED,
            "Demo controller did not report FORMED");
        helper.assertTrue(controller.hatches().size() == 5,
            "Demo blueprint did not retain all five hatch positions");
        helper.assertTrue(controller.structure().casingCount() == 20,
            "Demo blueprint did not recognize twenty casing blocks");
        helper.assertTrue(controller.hatchStorages().stream()
                .map(MultiblockHatchStorage::role)
                .toList()
                .containsAll(List.of(
                    MultiblockHatchRole.ITEM_INPUT,
                    MultiblockHatchRole.ITEM_OUTPUT,
                    MultiblockHatchRole.FLUID_INPUT,
                    MultiblockHatchRole.FLUID_OUTPUT,
                    MultiblockHatchRole.ENERGY_INPUT)),
            "Demo blueprint lost one of the declared hatch roles");
        helper.assertTrue(helper.getBlockState(controllerPosition)
                .getValue(MultiblockTestContent.FixtureControllerBlock.FORMED),
            "The demo command did not publish a visible formed state");
        helper.assertTrue(dispatcher.execute("limitism_multiblock_demo check " + coordinates, source) == 1,
            "The normal demo check command did not recognize the structure");

        helper.assertTrue(!MultiblockDemo.build(helper.getLevel(), worldPos),
            "The demo builder overwrote an occupied structure");
        helper.assertTrue(controller.hatches().size() == 5 && controller.validateStructure(),
            "A rejected demo build damaged an existing multiblock");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "multiblock_demo")
    public static void demoBlueprintAllowsMovingHatchesAndRefreshesAfterDamage(GameTestHelper helper) {
        BlockPos origin = new BlockPos(2, 2, 1);
        helper.assertTrue(MultiblockDemo.build(helper.getLevel(), helper.absolutePos(origin)),
            "Demo blueprint did not form before its rebuild test");
        var controller = controller(helper, origin);
        helper.setBlock(origin.east(), MultiblockTestContent.CASING);
        helper.setBlock(origin.above().south(), MultiblockTestContent.hatch(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT));
        helper.assertTrue(controller.validateStructure() && controller.hatches().size() == 5,
            "Moving an input hatch between allowed shell positions broke the blueprint");

        helper.setBlock(origin.south(), net.minecraft.world.level.block.Blocks.AIR);
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(!controller.structure().formed() && controller.hatchStorages().isEmpty(),
                "The controller kept a formed snapshot after its core was removed");
            helper.assertTrue(!helper.getBlockState(origin).getValue(MultiblockTestContent.FixtureControllerBlock.FORMED),
                "The demo indicator did not reflect the damaged structure");
            helper.setBlock(origin.south(), MultiblockTestContent.CORE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(controller.structure().formed() && controller.hatches().size() == 5
                        && helper.getBlockState(origin).getValue(MultiblockTestContent.FixtureControllerBlock.FORMED),
                    "The demo structure did not automatically recover after its core was restored");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "multiblock_demo")
    public static void demoBlueprintRejectsWrongStageAndExcessHatches(GameTestHelper helper) {
        BlockPos origin = new BlockPos(2, 2, 1);
        helper.assertTrue(MultiblockDemo.build(helper.getLevel(), helper.absolutePos(origin)),
            "Demo blueprint did not form before invalid-hatch checks");
        var controller = controller(helper, origin);
        helper.setBlock(origin.east(), MultiblockTestContent.hatch(MachineStage.ZMP, MultiblockHatchRole.ITEM_INPUT));
        helper.assertTrue(!controller.validateStructure()
                && controller.structure().failure() == MultiblockStructureValidator.Failure.WRONG_HATCH_STAGE,
            "The DP demo accepted a ZMP hatch");
        helper.setBlock(origin.east(), MultiblockTestContent.hatch(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT));
        helper.setBlock(origin.above().south(), MultiblockTestContent.hatch(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT));
        helper.assertTrue(!controller.validateStructure()
                && controller.structure().failure() == MultiblockStructureValidator.Failure.TOO_FEW_CASINGS,
            "The demo allowed a sixth hatch to bypass its twenty-casing minimum");
        helper.setBlock(origin.above().south(), MultiblockTestContent.CASING);
        helper.assertTrue(controller.validateStructure(), "The demo did not recover after correcting its casing count");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void formsRotatesAndRecoversWithoutLoadingChunks(GameTestHelper helper) {
        for (var facing : MultiblockStructureValidator.Facing.values()) {
            BlockPos controllerPosition = new BlockPos(2, 2, 3);
            placeStructure(helper, controllerPosition, MachineStage.DP, facing);
            var controller = controller(helper, controllerPosition);
            helper.assertTrue(controller.validateStructure(), "Valid DP blueprint failed in facing " + facing);
            helper.assertTrue(controller.hatches().size() == 5, "Formed controller did not snapshot five real hatches");

            var rotatedCasing = new GridPos(-1, 0, 1).rotate(facing);
            BlockPos casing = controllerPosition.offset(rotatedCasing.x(), rotatedCasing.y(), rotatedCasing.z());
            helper.setBlock(casing, net.minecraft.world.level.block.Blocks.AIR);
            helper.assertTrue(!controller.validateStructure(), "Removing a required casing did not invalidate the structure");
            helper.setBlock(casing, MultiblockTestContent.CASING);
            helper.assertTrue(controller.validateStructure(), "Restoring casing did not reform the structure");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void capabilitiesRespectRolesAndPersistEachHatchLocally(GameTestHelper helper) {
        placeStructure(helper, NORTH_CONTROLLER, MachineStage.DP, MultiblockStructureValidator.Facing.NORTH);
        var controller = controller(helper, NORTH_CONTROLLER);
        helper.assertTrue(controller.validateStructure(), "DP structure did not form before capability test");

        BlockPos itemInputPos = NORTH_CONTROLLER.east();
        var itemInput = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
            helper.absolutePos(itemInputPos), null);
        helper.assertTrue(itemInput != null, "Item input capability was not registered for the test hatch");
        var namedA = new ItemStack(Items.IRON_INGOT);
        namedA.set(DataComponents.CUSTOM_NAME, Component.literal("alloy A"));
        int insertedA = 0;
        for (int slot = 0; slot < 600 && insertedA < 256; slot++) {
            if (itemInput.insertItem(slot, namedA.copy(), false).isEmpty()) insertedA++;
        }
        helper.assertTrue(insertedA == 256, "DP hatch rejected a component-identical item before its 256-slot limit");
        int openInputSlot = -1;
        for (int slot = 0; slot < itemInput.getSlots(); slot++) if (itemInput.getStackInSlot(slot).isEmpty()
            && itemInput.isItemValid(slot, namedA)) { openInputSlot = slot; break; }
        helper.assertTrue(openInputSlot >= 0
                && !itemInput.insertItem(openInputSlot, namedA.copy(), false).isEmpty(),
            "DP hatch accepted a 257th component-identical item stack");
        var namedB = namedA.copy();
        namedB.set(DataComponents.CUSTOM_NAME, Component.literal("alloy B"));
        helper.assertTrue(itemInput.insertItem(openInputSlot, namedB, false).isEmpty(),
            "Different item components incorrectly shared one kind's quota");
        int overstackSlot = -1;
        for (int slot = 0; slot < itemInput.getSlots(); slot++) if (itemInput.getStackInSlot(slot).isEmpty()
            && itemInput.isItemValid(slot, new ItemStack(Items.COBBLESTONE))) { overstackSlot = slot; break; }
        helper.assertTrue(overstackSlot >= 0, "Input hatch did not retain an empty slot for a distinct item");
        int cobblestoneLimit = new ItemStack(Items.COBBLESTONE).getMaxStackSize();
        var overstack = new ItemStack(Items.COBBLESTONE, cobblestoneLimit + 5);
        var overstackResult = itemInput.insertItem(overstackSlot, overstack, false);
        helper.assertTrue(itemInput.getStackInSlot(overstackSlot).getCount() == cobblestoneLimit
                && overstackResult.getCount() == 5,
            "A hatch allowed a stack to exceed the item's normal stack size");

        var inputFluid = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
            helper.absolutePos(NORTH_CONTROLLER.south()), null);
        helper.assertTrue(inputFluid.fill(new FluidStack(Fluids.WATER, 64_000), IFluidHandler.FluidAction.EXECUTE) == 64_000,
            "DP input fluid hatch did not accept 64,000 mB");
        helper.assertTrue(inputFluid.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE) == 0
                && inputFluid.drain(1, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
            "DP input fluid role accepted excess or allowed external draining");
        var outputFluid = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
            helper.absolutePos(NORTH_CONTROLLER.north()), null);
        helper.assertTrue(outputFluid.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE) == 0,
            "Fluid output hatch accepted external input");
        var outputItems = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
            helper.absolutePos(NORTH_CONTROLLER.west()), null);
        helper.assertTrue(!outputItems.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
            "Item output hatch accepted external input");

        var energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
            helper.absolutePos(NORTH_CONTROLLER.north(2)), null);
        helper.assertTrue(energy.receiveEnergy(500, false) == 500 && !energy.canExtract()
                && energy.extractEnergy(1, false) == 0,
            "FE input hatch exposed an extraction path");
        var storage = ((MultiblockHatchBlockEntity) helper.getLevel().getBlockEntity(
            helper.absolutePos(itemInputPos))).storage();
        var saved = storage.save(helper.getLevel().registryAccess());
        var restored = new MultiblockHatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT,
            slot -> {}, (slot, stack) -> true, 0, 0);
        restored.load(helper.getLevel().registryAccess(), saved);
        helper.assertTrue(restored.itemInventory().slots(false, true).size() == 258,
            "Independent item-hatch storage did not restore every bounded stack");

        var energyStorage = ((MultiblockHatchBlockEntity) helper.getLevel().getBlockEntity(
            helper.absolutePos(NORTH_CONTROLLER.north(2)))).storage();
        var energySaved = energyStorage.save(helper.getLevel().registryAccess());
        var energyRestored = new MultiblockHatchStorage(MachineStage.DP, MultiblockHatchRole.ENERGY_INPUT,
            slot -> {}, null, 64_000, 2_048);
        energyRestored.load(helper.getLevel().registryAccess(), energySaved);
        helper.assertTrue(energyRestored.storedEnergy() == 500, "Independent energy-hatch storage did not restore FE");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zmpHatchesUseIndependentHigherLimits(GameTestHelper helper) {
        BlockPos controllerPosition = new BlockPos(2, 2, 3);
        placeStructure(helper, controllerPosition, MachineStage.ZMP, MultiblockStructureValidator.Facing.NORTH);
        var controller = controller(helper, controllerPosition);
        helper.assertTrue(controller.validateStructure(), "ZMP structure did not form");
        var fluids = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
            helper.absolutePos(controllerPosition.south()), null);
        helper.assertTrue(fluids.fill(new FluidStack(Fluids.WATER, 128_000), IFluidHandler.FluidAction.EXECUTE) == 128_000
                && fluids.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE) == 0,
            "ZMP fluid hatch did not enforce its own 128,000 mB limit");
        var items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
            helper.absolutePos(controllerPosition.east()), null);
        var item = new ItemStack(Items.IRON_INGOT);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("zmp stack"));
        int inserted = 0;
        for (int slot = 0; slot < 900 && inserted < 384; slot++) {
            if (items.insertItem(slot, item.copy(), false).isEmpty()) inserted++;
        }
        helper.assertTrue(inserted == 384, "ZMP item hatch rejected a stack before its 384-slot quota");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void recipesAggregateHatchesAndCommitOnce(GameTestHelper helper) {
        var firstInput = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT);
        var secondInput = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT);
        var spareInput = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT);
        var firstFluid = hatchStorage(MachineStage.DP, MultiblockHatchRole.FLUID_INPUT);
        var secondFluid = hatchStorage(MachineStage.DP, MultiblockHatchRole.FLUID_INPUT);
        var output = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_OUTPUT);
        var power = hatchStorage(MachineStage.DP, MultiblockHatchRole.ENERGY_INPUT);

        firstInput.itemCapability().insertItem(0, new ItemStack(Items.IRON_INGOT), false);
        secondInput.itemCapability().insertItem(0, new ItemStack(Items.IRON_INGOT), false);
        spareInput.itemCapability().insertItem(0, new ItemStack(Items.DIRT), false);
        firstFluid.fluidCapability().fill(new FluidStack(Fluids.WATER, 250), IFluidHandler.FluidAction.EXECUTE);
        secondFluid.fluidCapability().fill(new FluidStack(Fluids.WATER, 250), IFluidHandler.FluidAction.EXECUTE);
        power.energyCapability().receiveEnergy(1_000, false);

        var recipe = new MachineRecipe(MachineKind.ASSEMBLER, MachineStage.DP, 1,
            List.of(new CountedIngredient(Ingredient.of(Items.IRON_INGOT), 2)),
            List.of(new MachineRecipe.FluidIngredient(Optional.of(ResourceLocation.parse("minecraft:water")), Optional.empty(), 500)),
            Optional.empty(), List.of(new ItemStack(Items.GOLD_INGOT)), List.of());
        var hatches = List.of(firstInput, secondInput, spareInput, firstFluid, secondFluid, output, power);
        var ready = MultiblockRecipeProcessor.prepare(recipe, hatches, helper.getLevel(), MachineStage.DP, 128);
        helper.assertTrue(ready.ready(), "Recipe failed to aggregate two item hatches and split fluid hatches: " + ready.status());
        helper.assertTrue(ready.plan().commit(), "Prepared cross-hatch transaction did not commit");
        helper.assertTrue(!ready.plan().commit(), "The same resource plan committed twice");
        helper.assertTrue(firstInput.itemInventory().getStackInSlot(0).isEmpty()
                && secondInput.itemInventory().getStackInSlot(0).isEmpty()
                && spareInput.itemInventory().getStackInSlot(0).is(Items.DIRT),
            "Cross-hatch commit lost an unrelated stack or failed to debit the recipe inputs");
        helper.assertTrue(firstFluid.fluidTank().isEmpty() && secondFluid.fluidTank().isEmpty()
                && power.storedEnergy() == 872 && output.itemInventory().getStackInSlot(0).is(Items.GOLD_INGOT),
            "Cross-hatch transaction did not commit all item, fluid and FE changes exactly once");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blockedOutputDoesNotSpendInputsOrEnergy(GameTestHelper helper) {
        var input = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT);
        var output = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_OUTPUT);
        var fluidOutput = hatchStorage(MachineStage.DP, MultiblockHatchRole.FLUID_OUTPUT);
        var power = hatchStorage(MachineStage.DP, MultiblockHatchRole.ENERGY_INPUT);
        input.itemCapability().insertItem(0, new ItemStack(Items.IRON_INGOT), false);
        power.energyCapability().receiveEnergy(1_000, false);
        fluidOutput.fluidTank().setFluid(new FluidStack(Fluids.WATER, 64_000));
        var recipe = new MachineRecipe(MachineKind.SEPARATOR, MachineStage.DP, 1,
            List.of(new CountedIngredient(Ingredient.of(Items.IRON_INGOT), 1)), List.of(), Optional.empty(),
            List.of(new ItemStack(Items.GOLD_INGOT)), List.of(new FluidStack(Fluids.WATER, 1_000)));
        var hatches = List.of(input, output, fluidOutput, power);
        var blocked = MultiblockRecipeProcessor.prepare(recipe, hatches, helper.getLevel(), MachineStage.DP, 128);
        helper.assertTrue(blocked.status() == MultiblockRecipeProcessor.Status.OUTPUT_BLOCKED
                && input.itemInventory().getStackInSlot(0).getCount() == 1 && power.storedEnergy() == 1_000
                && output.itemInventory().getStackInSlot(0).isEmpty(),
            "A full fluid byproduct hatch partially committed a recipe");
        fluidOutput.fluidTank().setFluid(FluidStack.EMPTY);
        var unblocked = MultiblockRecipeProcessor.prepare(recipe, hatches, helper.getLevel(), MachineStage.DP, 128);
        helper.assertTrue(unblocked.ready() && unblocked.plan().commit(), "Recipe did not recover after output space returned");
        helper.assertTrue(input.itemInventory().getStackInSlot(0).isEmpty()
                && output.itemInventory().getStackInSlot(0).is(Items.GOLD_INGOT)
                && fluidOutput.fluidTank().getFluidAmount() == 1_000 && power.storedEnergy() == 872,
            "Recovered recipe did not commit all output types atomically");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void requiredPowerRemainsARecipeGate(GameTestHelper helper) {
        var input = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_INPUT);
        var output = hatchStorage(MachineStage.DP, MultiblockHatchRole.ITEM_OUTPUT);
        var power = hatchStorage(MachineStage.DP, MultiblockHatchRole.ENERGY_INPUT);
        input.itemCapability().insertItem(0, new ItemStack(Items.IRON_INGOT), false);
        power.energyCapability().receiveEnergy(2_000, false);
        var highPowerRecipe = new MachineRecipe(MachineKind.ASSEMBLER,
            MachinePerformance.processingPower(MachineKind.ASSEMBLER, MachineStage.ZMP), 1,
            List.of(new CountedIngredient(Ingredient.of(Items.IRON_INGOT), 1)), List.of(), Optional.empty(),
            List.of(new ItemStack(Items.GOLD_INGOT)), List.of());
        var result = MultiblockRecipeProcessor.prepare(highPowerRecipe, List.of(input, output, power),
            helper.getLevel(), MachineStage.DP, 128);
        helper.assertTrue(result.status() == MultiblockRecipeProcessor.Status.UNDERPOWERED
                && input.itemInventory().getStackInSlot(0).getCount() == 1 && power.storedEnergy() == 2_000,
            "A DP controller bypassed the ZMP required_power threshold");
        helper.succeed();
    }

    private static MultiblockHatchStorage hatchStorage(MachineStage stage, MultiblockHatchRole role) {
        int capacity = role == MultiblockHatchRole.ENERGY_INPUT ? 64_000 : 0;
        int receive = role == MultiblockHatchRole.ENERGY_INPUT ? 2_048 : 0;
        return new MultiblockHatchStorage(stage, role, slot -> {}, (slot, stack) -> true, capacity, receive);
    }

    private static MultiblockControllerBlockEntity controller(GameTestHelper helper, BlockPos relative) {
        return (MultiblockControllerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static void placeStructure(GameTestHelper helper, BlockPos relative, MachineStage stage,
                                       MultiblockStructureValidator.Facing facing) {
        var controller = stage == MachineStage.DP ? MultiblockTestContent.DP_CONTROLLER : MultiblockTestContent.ZMP_CONTROLLER;
        Direction direction = switch (facing) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
        helper.setBlock(relative, controller.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, direction));
        place(helper, relative, new GridPos(0, 1, 0), facing, MultiblockTestContent.CORE);
        place(helper, relative, new GridPos(1, 0, 0), facing, MultiblockTestContent.hatch(stage, MultiblockHatchRole.ITEM_INPUT));
        place(helper, relative, new GridPos(-1, 0, 0), facing, MultiblockTestContent.hatch(stage, MultiblockHatchRole.ITEM_OUTPUT));
        place(helper, relative, new GridPos(0, 0, 1), facing, MultiblockTestContent.hatch(stage, MultiblockHatchRole.FLUID_INPUT));
        place(helper, relative, new GridPos(0, 0, -1), facing, MultiblockTestContent.hatch(stage, MultiblockHatchRole.FLUID_OUTPUT));
        place(helper, relative, new GridPos(0, 0, -2), facing, MultiblockTestContent.hatch(stage, MultiblockHatchRole.ENERGY_INPUT));
        place(helper, relative, new GridPos(1, 0, 1), facing, MultiblockTestContent.CASING);
        place(helper, relative, new GridPos(-1, 0, 1), facing, MultiblockTestContent.CASING);
    }

    private static void place(GameTestHelper helper, BlockPos origin, GridPos offset,
                              MultiblockStructureValidator.Facing facing, net.minecraft.world.level.block.Block block) {
        var rotated = offset.rotate(facing);
        helper.setBlock(origin.offset(rotated.x(), rotated.y(), rotated.z()), block);
    }
}
