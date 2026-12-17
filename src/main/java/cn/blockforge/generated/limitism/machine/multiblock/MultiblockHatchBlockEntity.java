package cn.blockforge.generated.limitism.machine.multiblock;

import cn.blockforge.generated.limitism.machine.MachineStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Block entity whose local storage remains authoritative independently of any controller. */
public class MultiblockHatchBlockEntity extends BlockEntity {
    private final MachineStage stage;
    private final MultiblockHatchRole role;
    private final MultiblockHatchStorage storage;

    public MultiblockHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        if (!(state.getBlock() instanceof MultiblockHatchDefinition definition)) {
            throw new IllegalArgumentException("Multiblock hatch block must provide an immutable definition");
        }
        stage = definition.multiblockStage(state);
        role = definition.multiblockRole(state);
        storage = new MultiblockHatchStorage(stage, role, slot -> setChanged(),
            (slot, stack) -> true, definition.energyCapacity(state), definition.energyMaxReceive(state));
    }

    public MachineStage stage() { return stage; }
    public MultiblockHatchRole role() { return role; }
    public MultiblockHatchStorage storage() { return storage; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("HatchStorage", storage.save(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("HatchStorage", CompoundTag.TAG_COMPOUND)) storage.load(registries, tag.getCompound("HatchStorage"));
    }

    public static <T extends MultiblockHatchBlockEntity> void registerCapabilities(
        RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type,
            (hatch, side) -> hatch.storage().itemCapability());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type,
            (hatch, side) -> hatch.storage().fluidCapability());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type,
            (hatch, side) -> hatch.storage().energyCapability());
    }
}
