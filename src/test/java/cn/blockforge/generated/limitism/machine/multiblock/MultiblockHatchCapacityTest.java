package cn.blockforge.generated.limitism.machine.multiblock;

import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.runtime.MachineCapacity;

public final class MultiblockHatchCapacityTest {
    public static void main(String[] args) {
        check(MachineCapacity.multiblockItemSlots(MachineStage.DP) == 256, "DP item hatch must provide 256 component-identical stack slots");
        check(MachineCapacity.multiblockItemSlots(MachineStage.ZMP) == 384, "ZMP item hatch must provide 384 component-identical stack slots");
        check(MachineCapacity.multiblockFluidMillibuckets(MachineStage.DP) == 64_000, "DP fluid hatch must store 64,000 mB");
        check(MachineCapacity.multiblockFluidMillibuckets(MachineStage.ZMP) == 128_000, "ZMP fluid hatch must store 128,000 mB");
        expectUndefined(MachineStage.NP);
        expectUndefined(MachineStage.BP);
        System.out.println("Multiblock hatch capacity: DP 256/64,000 mB; ZMP 384/128,000 mB; NP/BP undefined OK");
    }

    private static void expectUndefined(MachineStage stage) {
        try {
            MachineCapacity.multiblockItemSlots(stage);
        } catch (IllegalArgumentException expected) {
            try {
                MachineCapacity.multiblockFluidMillibuckets(stage);
            } catch (IllegalArgumentException alsoExpected) {
                return;
            }
        }
        throw new AssertionError("Undefined hatch stage was accepted: " + stage);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
