package cn.blockforge.generated.limitism.gametest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import cn.blockforge.generated.limitism.GeneratedMod;
import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.multiblock.MultiblockBlueprint;
import cn.blockforge.generated.limitism.machine.multiblock.MultiblockControllerBlockEntity;
import cn.blockforge.generated.limitism.machine.multiblock.MultiblockHatchRole;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Development-only, manually rebuildable example of the shared multiblock framework. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID)
public final class MultiblockDemo {
    private MultiblockDemo() {}

    public static MultiblockBlueprint blueprint() {
        var cells = new ArrayList<MultiblockBlueprint.Cell>();
        var roles = EnumSet.allOf(MultiblockHatchRole.class);
        for (int y = -1; y <= 1; y++) {
            for (int z = 0; z <= 2; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (x == 0 && y == 0 && z == 0) {
                        cells.add(MultiblockBlueprint.Cell.fixed(x, y, z, "limitism:test_multiblock_demo_controller_dp"));
                    } else if (x == 0 && y == 0 && z == 1) {
                        cells.add(MultiblockBlueprint.Cell.fixed(x, y, z, "limitism:test_multiblock_core"));
                    } else {
                        cells.add(MultiblockBlueprint.Cell.casingOrHatch(x, y, z, roles));
                    }
                }
            }
        }
        return new MultiblockBlueprint("demo_3x3x3_dp", "limitism:test_multiblock_casing", 20, cells);
    }

    /** Shared by the command and GameTest, with the controller facing north. */
    public static List<Placement> placements(BlockPos controllerPos) {
        var placements = new ArrayList<Placement>();
        for (var cell : blueprint().cells()) {
            var offset = cell.offset();
            Block block = MultiblockTestContent.CASING;
            if (offset.x() == 0 && offset.y() == 0 && offset.z() == 0) block = MultiblockTestContent.DEMO_CONTROLLER;
            if (offset.x() == 0 && offset.y() == 0 && offset.z() == 1) block = MultiblockTestContent.CORE;
            placements.add(new Placement(controllerPos.offset(offset.x(), offset.y(), offset.z()), block.defaultBlockState()));
        }
        replace(placements, controllerPos.offset(1, 0, 0), MultiblockHatchRole.ITEM_INPUT);
        replace(placements, controllerPos.offset(-1, 0, 0), MultiblockHatchRole.ITEM_OUTPUT);
        replace(placements, controllerPos.offset(1, 0, 1), MultiblockHatchRole.FLUID_INPUT);
        replace(placements, controllerPos.offset(-1, 0, 1), MultiblockHatchRole.FLUID_OUTPUT);
        replace(placements, controllerPos.offset(0, 0, 2), MultiblockHatchRole.ENERGY_INPUT);
        return List.copyOf(placements);
    }

    private static void replace(List<Placement> placements, BlockPos pos, MultiblockHatchRole role) {
        placements.removeIf(placement -> placement.pos().equals(pos));
        placements.add(new Placement(pos, MultiblockTestContent.hatch(MachineStage.DP, role).defaultBlockState()));
    }

    /** Refuses occupied, out-of-bounds and unloaded positions before placing any block. */
    public static boolean build(ServerLevel level, BlockPos controllerPos) {
        var placements = placements(controllerPos);
        for (var placement : placements) {
            if (!level.isInWorldBounds(placement.pos()) || !level.getWorldBorder().isWithinBounds(placement.pos())
                || !level.hasChunkAt(placement.pos())) return false;
        }
        for (var placement : placements) if (!level.getBlockState(placement.pos()).isAir()) return false;
        for (var placement : placements) level.setBlock(placement.pos(), placement.state(), Block.UPDATE_ALL);
        var controller = (MultiblockControllerBlockEntity) level.getBlockEntity(controllerPos);
        controller.validateStructure();
        MultiblockTestContent.FixtureControllerBlock.updateIndicator(level, controllerPos, controller);
        return controller.structure().formed();
    }

    public static Component status(MultiblockControllerBlockEntity controller) {
        var result = controller.structure();
        if (result.formed()) {
            return Component.translatable("limitism.multiblock_demo.formed", result.hatches().size(), result.casingCount())
                .withStyle(ChatFormatting.GREEN);
        }
        return Component.translatable("limitism.multiblock_demo.invalid",
            Component.translatable("limitism.multiblock_demo.failure." + result.failure().name().toLowerCase(java.util.Locale.ROOT)))
            .withStyle(ChatFormatting.RED);
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("limitism_multiblock_demo")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("build")
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                    var source = context.getSource();
                    var pos = BlockPosArgument.getBlockPos(context, "pos");
                    if (!build(source.getLevel(), pos)) {
                        source.sendFailure(Component.translatable("limitism.multiblock_demo.build_failed"));
                        return 0;
                    }
                    source.sendSuccess(() -> Component.translatable("limitism.multiblock_demo.built", pos.toShortString()), false);
                    return 1;
                })))
            .then(Commands.literal("check")
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                    var source = context.getSource();
                    var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                    if (!(source.getLevel().getBlockEntity(pos) instanceof MultiblockControllerBlockEntity controller)) {
                        source.sendFailure(Component.translatable("limitism.multiblock_demo.not_controller"));
                        return 0;
                    }
                    controller.validateStructure();
                    MultiblockTestContent.FixtureControllerBlock.updateIndicator(source.getLevel(), pos, controller);
                    source.sendSuccess(() -> status(controller), false);
                    return controller.structure().formed() ? 1 : 0;
                })))
            .then(Commands.literal("give").executes(context -> {
                var player = context.getSource().getPlayerOrException();
                var kit = new ArrayList<ItemStack>();
                kit.add(new ItemStack(MultiblockTestContent.DEMO_CONTROLLER));
                kit.add(new ItemStack(MultiblockTestContent.CORE));
                kit.add(new ItemStack(MultiblockTestContent.CASING, 25));
                for (var role : MultiblockHatchRole.values()) kit.add(new ItemStack(MultiblockTestContent.hatch(MachineStage.DP, role)));
                for (var stack : kit) {
                    player.getInventory().add(stack);
                    if (!stack.isEmpty()) player.drop(stack, false);
                }
                context.getSource().sendSuccess(() -> Component.translatable("limitism.multiblock_demo.kit"), false);
                return 1;
            })));
    }

    public record Placement(BlockPos pos, BlockState state) {}
}
