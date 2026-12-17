package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.ArrayList;
import java.util.List;

import cn.blockforge.generated.limitism.machine.MachineKind;
import cn.blockforge.generated.limitism.machine.MachineStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Server-authoritative owner of a currently validated fixed-pattern snapshot. */
public class MultiblockControllerBlockEntity extends BlockEntity {
    private MultiblockStructureValidator.Result structure = new MultiblockStructureValidator.Result(
        MultiblockStructureValidator.Status.INVALID, MultiblockStructureValidator.Failure.WRONG_BLOCK, List.of(), 0);
    private List<MultiblockHatchBlockEntity> hatches = List.of();
    private long lastValidation = Long.MIN_VALUE;

    public MultiblockControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        if (!(state.getBlock() instanceof MultiblockControllerDefinition)) {
            throw new IllegalArgumentException("Multiblock controller block must provide an immutable definition");
        }
    }

    public MachineStage stage() { return definition().multiblockStage(getBlockState()); }
    public MachineKind kind() { return definition().multiblockKind(getBlockState()); }
    public MultiblockStructureValidator.Result structure() { return structure; }
    public List<MultiblockHatchBlockEntity> hatches() { return hatches; }

    /**
     * Returns the currently formed hatch storages for a downstream machine
     * controller such as the chemical reactor. The list is a snapshot and
     * each storage remains owned by its hatch block entity.
     */
    public List<MultiblockHatchStorage> hatchStorages() {
        if (!structure.formed()) return List.of();
        return hatches.stream().map(MultiblockHatchBlockEntity::storage).toList();
    }

    public boolean validateStructure() {
        if (level == null || level.isClientSide()) return false;
        var direction = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        var facing = switch (direction) {
            case NORTH -> MultiblockStructureValidator.Facing.NORTH;
            case EAST -> MultiblockStructureValidator.Facing.EAST;
            case SOUTH -> MultiblockStructureValidator.Facing.SOUTH;
            case WEST -> MultiblockStructureValidator.Facing.WEST;
            default -> throw new IllegalStateException("Horizontal multiblock controller had a vertical facing");
        };
        var result = MultiblockStructureValidator.validate(definition().multiblockBlueprint(getBlockState()),
            new LevelAccess(level), new GridPos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()), facing);
        if (result.formed()) {
            var formedHatches = new ArrayList<MultiblockHatchBlockEntity>();
            for (var port : result.hatches()) {
                var entity = level.getBlockEntity(new BlockPos(port.position().x(), port.position().y(), port.position().z()));
                if (!(entity instanceof MultiblockHatchBlockEntity hatch) || hatch.stage() != stage() || hatch.role() != port.role()) {
                    result = new MultiblockStructureValidator.Result(MultiblockStructureValidator.Status.INVALID,
                        MultiblockStructureValidator.Failure.WRONG_HATCH_STAGE, List.of(), result.casingCount());
                    formedHatches.clear();
                    break;
                }
                formedHatches.add(hatch);
            }
            hatches = result.formed() ? List.copyOf(formedHatches) : List.of();
        } else {
            hatches = List.of();
        }
        structure = result;
        lastValidation = level.getGameTime();
        return structure.formed();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  MultiblockControllerBlockEntity controller) {
        if (level.isClientSide()) return;
        long gameTime = level.getGameTime();
        if (controller.lastValidation == Long.MIN_VALUE || gameTime - controller.lastValidation >= 10) {
            controller.validateStructure();
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // Membership is re-derived from currently loaded world state, never trusted from saved coordinates.
        tag.putLong("StructureValidatedAt", lastValidation);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lastValidation = Long.MIN_VALUE;
        structure = new MultiblockStructureValidator.Result(MultiblockStructureValidator.Status.INVALID,
            MultiblockStructureValidator.Failure.WRONG_BLOCK, List.of(), 0);
        hatches = List.of();
    }

    private MultiblockControllerDefinition definition() {
        return (MultiblockControllerDefinition) getBlockState().getBlock();
    }

    private static final class LevelAccess implements MultiblockStructureValidator.Access {
        private final Level level;
        private LevelAccess(Level level) { this.level = level; }

        @Override public boolean isLoaded(GridPos position) {
            return level.hasChunkAt(new BlockPos(position.x(), position.y(), position.z()));
        }

        @Override public MultiblockStructureValidator.CellState cellAt(GridPos position) {
            var blockPos = new BlockPos(position.x(), position.y(), position.z());
            var state = level.getBlockState(blockPos);
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            var blockEntity = level.getBlockEntity(blockPos);
            if (blockEntity instanceof MultiblockHatchBlockEntity hatch) {
                return MultiblockStructureValidator.CellState.hatch(id, hatch.role());
            }
            return MultiblockStructureValidator.CellState.block(id);
        }
    }
}
