package cn.blockforge.generated.limitism.machine.multiblock;

import cn.blockforge.generated.limitism.machine.MachineStage;
import net.minecraft.world.level.block.state.BlockState;

/** Immutable stage, role and FE storage limits supplied by a concrete hatch block. */
public interface MultiblockHatchDefinition {
    MachineStage multiblockStage(BlockState state);
    MultiblockHatchRole multiblockRole(BlockState state);
    int energyCapacity(BlockState state);
    int energyMaxReceive(BlockState state);
}
