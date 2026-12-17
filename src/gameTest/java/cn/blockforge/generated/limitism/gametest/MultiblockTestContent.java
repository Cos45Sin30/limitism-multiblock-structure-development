package cn.blockforge.generated.limitism.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.MapCodec;
import cn.blockforge.generated.limitism.GeneratedMod;
import cn.blockforge.generated.limitism.machine.MachineKind;
import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.multiblock.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Test-only blocks and entities. They are registered in src/gameTest and excluded from the production JAR. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class MultiblockTestContent {
    public static FixtureControllerBlock DP_CONTROLLER;
    public static FixtureControllerBlock ZMP_CONTROLLER;
    public static FixtureControllerBlock DEMO_CONTROLLER;
    public static Block CORE;
    public static Block CASING;
    public static List<FixtureHatchBlock> HATCHES = List.of();

    public static BlockEntityType<MultiblockControllerBlockEntity> CONTROLLER_TYPE;
    public static BlockEntityType<MultiblockHatchBlockEntity> HATCH_TYPE;

    private MultiblockTestContent() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            // Construct fixture blocks only while their registry is actively accepting entries.
            DP_CONTROLLER = new FixtureControllerBlock("test_multiblock_controller_dp", MachineStage.DP);
            ZMP_CONTROLLER = new FixtureControllerBlock("test_multiblock_controller_zmp", MachineStage.ZMP);
            DEMO_CONTROLLER = new FixtureControllerBlock(MachineStage.DP, MultiblockDemo.blueprint());
            CORE = new Block(BlockBehaviour.Properties.of().strength(2.0F));
            CASING = new Block(BlockBehaviour.Properties.of().strength(2.0F));
            HATCHES = hatchBlocks();
            event.register(Registries.BLOCK, helper -> {
                helper.register(id("test_multiblock_controller_dp"), DP_CONTROLLER);
                helper.register(id("test_multiblock_controller_zmp"), ZMP_CONTROLLER);
                helper.register(id("test_multiblock_demo_controller_dp"), DEMO_CONTROLLER);
                helper.register(id("test_multiblock_core"), CORE);
                helper.register(id("test_multiblock_casing"), CASING);
                for (var hatch : HATCHES) helper.register(id(hatch.id()), hatch);
            });
        } else if (event.getRegistryKey().equals(Registries.ITEM)) {
            event.register(Registries.ITEM, helper -> {
                for (var block : blocks()) {
                    helper.register(BuiltInRegistries.BLOCK.getKey(block), new BlockItem(block, new Item.Properties()));
                }
            });
        } else if (event.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) {
            event.register(Registries.BLOCK_ENTITY_TYPE, helper -> {
                var controllerBlocks = new Block[]{DP_CONTROLLER, ZMP_CONTROLLER, DEMO_CONTROLLER};
                CONTROLLER_TYPE = BlockEntityType.Builder.of(
                    (pos, state) -> new MultiblockControllerBlockEntity(CONTROLLER_TYPE, pos, state), controllerBlocks).build(null);
                helper.register(id("test_multiblock_controller"), CONTROLLER_TYPE);
                var hatchBlocks = HATCHES.toArray(Block[]::new);
                HATCH_TYPE = BlockEntityType.Builder.of(
                    (pos, state) -> new MultiblockHatchBlockEntity(HATCH_TYPE, pos, state), hatchBlocks).build(null);
                helper.register(id("test_multiblock_hatch"), HATCH_TYPE);
            });
        }
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (HATCH_TYPE != null) MultiblockHatchBlockEntity.registerCapabilities(event, HATCH_TYPE);
    }

    private static List<Block> blocks() {
        var blocks = new ArrayList<Block>(List.of(DP_CONTROLLER, ZMP_CONTROLLER, DEMO_CONTROLLER, CORE, CASING));
        blocks.addAll(HATCHES);
        return blocks;
    }

    public static MultiblockBlueprint blueprint(String controllerId) {
        return new MultiblockBlueprint("test_fixture", "limitism:test_multiblock_casing", 2, List.of(
            MultiblockBlueprint.Cell.fixed(0, 0, 0, "limitism:" + controllerId),
            MultiblockBlueprint.Cell.fixed(0, 1, 0, "limitism:test_multiblock_core"),
            MultiblockBlueprint.Cell.casingOrHatch(1, 0, 0, Set.of(MultiblockHatchRole.ITEM_INPUT)),
            MultiblockBlueprint.Cell.casingOrHatch(-1, 0, 0, Set.of(MultiblockHatchRole.ITEM_OUTPUT)),
            MultiblockBlueprint.Cell.casingOrHatch(0, 0, 1, Set.of(MultiblockHatchRole.FLUID_INPUT)),
            MultiblockBlueprint.Cell.casingOrHatch(0, 0, -1, Set.of(MultiblockHatchRole.FLUID_OUTPUT)),
            MultiblockBlueprint.Cell.casingOrHatch(0, 0, -2, Set.of(MultiblockHatchRole.ENERGY_INPUT)),
            MultiblockBlueprint.Cell.casing(1, 0, 1),
            MultiblockBlueprint.Cell.casing(-1, 0, 1)));
    }

    public static void placeStructure(net.minecraft.gametest.framework.GameTestHelper helper,
                                      BlockPos controllerPosition, MachineStage stage) {
        var controller = stage == MachineStage.DP ? DP_CONTROLLER : ZMP_CONTROLLER;
        helper.setBlock(controllerPosition, controller.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(controllerPosition.above(), CORE);
        helper.setBlock(controllerPosition.east(), hatch(stage, MultiblockHatchRole.ITEM_INPUT));
        helper.setBlock(controllerPosition.west(), hatch(stage, MultiblockHatchRole.ITEM_OUTPUT));
        helper.setBlock(controllerPosition.south(), hatch(stage, MultiblockHatchRole.FLUID_INPUT));
        helper.setBlock(controllerPosition.north(), hatch(stage, MultiblockHatchRole.FLUID_OUTPUT));
        helper.setBlock(controllerPosition.north(2), hatch(stage, MultiblockHatchRole.ENERGY_INPUT));
        helper.setBlock(controllerPosition.east().south(), CASING);
        helper.setBlock(controllerPosition.west().south(), CASING);
    }

    public static FixtureHatchBlock hatch(MachineStage stage, MultiblockHatchRole role) {
        return HATCHES.stream().filter(block -> block.stage() == stage && block.role() == role).findFirst().orElseThrow();
    }

    private static List<FixtureHatchBlock> hatchBlocks() {
        var blocks = new ArrayList<FixtureHatchBlock>();
        for (var stage : List.of(MachineStage.DP, MachineStage.ZMP)) for (var role : MultiblockHatchRole.values()) {
            int energyCapacity = stage == MachineStage.DP ? 64_000 : 128_000;
            int maxReceive = stage == MachineStage.DP ? 2_048 : 8_192;
            blocks.add(new FixtureHatchBlock("test_multiblock_" + stage.name().toLowerCase() + "_" + role.name().toLowerCase(),
                stage, role, role == MultiblockHatchRole.ENERGY_INPUT ? energyCapacity : 0,
                role == MultiblockHatchRole.ENERGY_INPUT ? maxReceive : 0));
        }
        return List.copyOf(blocks);
    }

    private static ResourceLocation id(String path) { return GeneratedMod.id(path); }

    public static final class FixtureControllerBlock extends HorizontalDirectionalBlock
        implements EntityBlock, MultiblockControllerDefinition {
        public static final BooleanProperty FORMED = BooleanProperty.create("formed");
        private final MultiblockBlueprint blueprint;
        private final MachineStage stage;

        private FixtureControllerBlock(String id, MachineStage stage) {
            this(stage, blueprint(id));
        }

        private FixtureControllerBlock(MachineStage stage, MultiblockBlueprint blueprint) {
            super(BlockBehaviour.Properties.of().strength(3.0F)
                .lightLevel(state -> state.getValue(FORMED) ? 8 : 0));
            this.blueprint = blueprint;
            this.stage = stage;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return MapCodec.unit(this); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, FORMED); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new MultiblockControllerBlockEntity(CONTROLLER_TYPE, pos, state);
        }
        @Override public MachineStage multiblockStage(BlockState state) { return stage; }
        @Override public MachineKind multiblockKind(BlockState state) { return MachineKind.ALLOY_FURNACE; }
        @Override public MultiblockBlueprint multiblockBlueprint(BlockState state) { return blueprint; }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                              Player player, BlockHitResult hit) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MultiblockControllerBlockEntity controller) {
                controller.validateStructure();
                updateIndicator(level, pos, controller);
                player.displayClientMessage(MultiblockDemo.status(controller), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(net.minecraft.world.level.Level level,
            BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() || type != CONTROLLER_TYPE ? null :
                (tickLevel, pos, tickState, entity) -> {
                    var controller = (MultiblockControllerBlockEntity) entity;
                    MultiblockControllerBlockEntity.serverTick(tickLevel, pos, tickState, controller);
                    updateIndicator(tickLevel, pos, controller);
                };
        }

        static void updateIndicator(Level level, BlockPos pos, MultiblockControllerBlockEntity controller) {
            var state = level.getBlockState(pos);
            boolean formed = controller.structure().formed();
            if (state.hasProperty(FORMED) && state.getValue(FORMED) != formed) {
                level.setBlock(pos, state.setValue(FORMED, formed), Block.UPDATE_CLIENTS);
            }
        }
    }

    public static final class FixtureHatchBlock extends Block implements EntityBlock, MultiblockHatchDefinition {
        private final String id;
        private final MachineStage stage;
        private final MultiblockHatchRole role;
        private final int energyCapacity;
        private final int energyMaxReceive;

        private FixtureHatchBlock(String id, MachineStage stage, MultiblockHatchRole role,
                                  int energyCapacity, int energyMaxReceive) {
            super(BlockBehaviour.Properties.of().strength(3.0F));
            this.id = id;
            this.stage = stage;
            this.role = role;
            this.energyCapacity = energyCapacity;
            this.energyMaxReceive = energyMaxReceive;
        }

        @Override protected MapCodec<? extends Block> codec() { return MapCodec.unit(this); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new MultiblockHatchBlockEntity(HATCH_TYPE, pos, state);
        }
        @Override public MachineStage multiblockStage(BlockState state) { return stage; }
        @Override public MultiblockHatchRole multiblockRole(BlockState state) { return role; }
        @Override public int energyCapacity(BlockState state) { return energyCapacity; }
        @Override public int energyMaxReceive(BlockState state) { return energyMaxReceive; }
        public String id() { return id; }
        public MachineStage stage() { return stage; }
        public MultiblockHatchRole role() { return role; }
    }
}
