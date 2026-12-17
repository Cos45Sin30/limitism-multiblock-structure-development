package cn.blockforge.generated.limitism.machine.multiblock;

import cn.blockforge.generated.limitism.machine.MachineKind;
import cn.blockforge.generated.limitism.machine.MachineStage;
import net.minecraft.world.level.block.state.BlockState;

/** Immutable machine identity supplied by a concrete controller block. */
public interface MultiblockControllerDefinition {
    MachineStage multiblockStage(BlockState state);
    MachineKind multiblockKind(BlockState state);
    MultiblockBlueprint multiblockBlueprint(BlockState state);
}
