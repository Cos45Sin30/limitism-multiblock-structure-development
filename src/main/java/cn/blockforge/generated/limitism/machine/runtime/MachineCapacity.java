package cn.blockforge.generated.limitism.machine.runtime;

import cn.blockforge.generated.limitism.machine.MachineStage;

/** Per item-and-components, per direction. Fluid units are mB, never buckets. */
public final class MachineCapacity {
    public static int itemSlots(MachineStage stage) {
        return switch (stage) { case DP -> 256; case ZMP -> 384; default -> 0; };
    }
    public static int fluidMillibuckets(MachineStage stage) {
        return switch (stage) { case DP -> 64_000; case ZMP -> 128_000; default -> 8_000; };
    }

    /** Per independently stored multiblock item hatch. NP/BP remain undefined. */
    public static int multiblockItemSlots(MachineStage stage) {
        if (stage != MachineStage.DP && stage != MachineStage.ZMP) {
            throw new IllegalArgumentException("Multiblock hatch capacity is not defined for " + stage);
        }
        return itemSlots(stage);
    }

    /** Per independently stored multiblock fluid hatch, in mB. */
    public static int multiblockFluidMillibuckets(MachineStage stage) {
        return switch (stage) {
            case DP -> 64_000;
            case ZMP -> 128_000;
            default -> throw new IllegalArgumentException("Multiblock hatch capacity is not defined for " + stage);
        };
    }
    private MachineCapacity() {}
}
