package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.function.BiPredicate;
import java.util.function.IntConsumer;

import cn.blockforge.generated.limitism.energy.LimitismEnergyStorage;
import cn.blockforge.generated.limitism.machine.MachineStage;
import cn.blockforge.generated.limitism.machine.runtime.MachineCapacity;
import cn.blockforge.generated.limitism.machine.runtime.MachineItemInventory;
import cn.blockforge.generated.limitism.machine.runtime.MachineLayout;
import cn.blockforge.generated.limitism.machine.runtime.MachineFluidTank;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Authoritative local storage owned by one multiblock hatch. */
public final class MultiblockHatchStorage {
    private static final int DATA_VERSION = 1;

    private final MachineStage stage;
    private final MultiblockHatchRole role;
    private final IntConsumer changed;
    private final MachineItemInventory items;
    private final MachineFluidTank fluid;
    private final LimitismEnergyStorage energy;
    private final IItemHandler itemCapability;
    private final IFluidHandler fluidCapability;
    private final IEnergyStorage energyCapability;
    private int revision;

    public MultiblockHatchStorage(MachineStage stage, MultiblockHatchRole role, IntConsumer changed,
                                  BiPredicate<Integer, ItemStack> itemFilter,
                                  int energyCapacity, int energyMaxReceive) {
        this.stage = java.util.Objects.requireNonNull(stage);
        this.role = java.util.Objects.requireNonNull(role);
        this.changed = changed == null ? slot -> {} : changed;
        int itemQuota = MachineCapacity.multiblockItemSlots(stage);
        int fluidCapacity = MachineCapacity.multiblockFluidMillibuckets(stage);
        boolean itemHatch = role == MultiblockHatchRole.ITEM_INPUT || role == MultiblockHatchRole.ITEM_OUTPUT;
        boolean fluidHatch = role == MultiblockHatchRole.FLUID_INPUT || role == MultiblockHatchRole.FLUID_OUTPUT;
        if (role == MultiblockHatchRole.ENERGY_INPUT) {
            if (energyCapacity < 1 || energyMaxReceive < 1 || energyCapacity < energyMaxReceive) {
                throw new IllegalArgumentException("Energy hatch requires explicit positive capacity and receive rate");
            }
        } else if (energyCapacity != 0 || energyMaxReceive != 0) {
            throw new IllegalArgumentException("Only energy hatches accept energy capacity settings");
        }

        this.items = itemHatch
            ? new MachineItemInventory(new MachineLayout(role == MultiblockHatchRole.ITEM_INPUT ? 1 : 0,
                role == MultiblockHatchRole.ITEM_OUTPUT ? 1 : 0, false, false, 0, 0), itemQuota,
                itemFilter == null ? (slot, stack) -> true : itemFilter, this::changedAt)
            : null;
        this.fluid = fluidHatch ? new MachineFluidTank(fluidCapacity, () -> 0) {
            @Override public boolean isFluidValid(FluidStack stack) {
                return !stack.isEmpty()
                    && !cn.blockforge.generated.limitism.material.ElementContent.isLegacyPlasmaFluid(stack.getFluid());
            }
            @Override public void setFluid(FluidStack stack) {
                if (!stack.isEmpty() && (!isFluidValid(stack) || stack.getAmount() > getCapacity())) {
                    throw new IllegalArgumentException("Fluid hatch role or capacity rejected saved fluid");
                }
                super.setFluid(stack);
            }
            @Override protected void onContentsChanged() { changed(); }
        } : null;
        this.energy = role == MultiblockHatchRole.ENERGY_INPUT
            ? new LimitismEnergyStorage(energyCapacity, energyMaxReceive, energyCapacity, this::changed)
            : null;
        this.itemCapability = createItemCapability();
        this.fluidCapability = createFluidCapability();
        this.energyCapability = createEnergyCapability();
    }

    public MachineStage stage() { return stage; }
    public MultiblockHatchRole role() { return role; }
    public MachineItemInventory itemInventory() { return items; }
    public FluidTank fluidTank() { return fluid; }
    public IEnergyStorage energyCapability() { return energyCapability; }
    public int storedEnergy() { return energy == null ? 0 : energy.getEnergyStored(); }
    public int energyCapacity() { return energy == null ? 0 : energy.getMaxEnergyStored(); }
    public int revision() { return revision; }
    public boolean consumeEnergy(int amount) {
        return energy != null && amount >= 0 && energy.extractEnergy(amount, false) == amount;
    }
    public IItemHandler itemCapability() { return itemCapability; }
    public IFluidHandler fluidCapability() { return fluidCapability; }

    public CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("DataVersion", DATA_VERSION);
        tag.putString("Stage", stage.name());
        tag.putString("Role", role.name());
        if (items != null) tag.put("Items", items.serializeNBT(registries));
        if (fluid != null) tag.put("Fluid", fluid.writeToNBT(registries, new CompoundTag()));
        if (energy != null) tag.putInt("Energy", energy.getEnergyStored());
        return tag;
    }

    public void load(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag.getInt("DataVersion") != DATA_VERSION || !stage.name().equals(tag.getString("Stage"))
            || !role.name().equals(tag.getString("Role"))) {
            throw new IllegalArgumentException("Saved multiblock hatch identity does not match its block");
        }
        if (items != null) items.deserializeNBT(registries, tag.getCompound("Items"));
        if (fluid != null) {
            fluid.readFromNBT(registries, tag.getCompound("Fluid"));
            if (fluid.getFluidAmount() > fluid.getCapacity() || !fluid.getFluid().isEmpty() && !fluid.isFluidValid(fluid.getFluid())) {
                throw new IllegalArgumentException("Saved fluid is invalid for this hatch");
            }
        }
        if (energy != null) energy.deserializeNBT(registries,
            IntTag.valueOf(Math.clamp(tag.getInt("Energy"), 0, energy.getMaxEnergyStored())));
        revision++;
    }

    public MachineItemInventory outputPreview() {
        if (role != MultiblockHatchRole.ITEM_OUTPUT) throw new IllegalStateException("Not an item output hatch");
        return items.outputCopy();
    }

    public void commitOutput(MachineItemInventory preview) {
        if (role != MultiblockHatchRole.ITEM_OUTPUT) throw new IllegalStateException("Not an item output hatch");
        items.commitOutputs(preview);
    }

    private IItemHandler createItemCapability() {
        if (items == null) return null;
        return new IItemHandler() {
            @Override public int getSlots() { return items.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return role == MultiblockHatchRole.ITEM_INPUT ? items.insertItem(slot, stack, simulate) : stack;
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return role == MultiblockHatchRole.ITEM_OUTPUT && slot >= 0 && slot < items.getSlots()
                    && items.outputSlot(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return role == MultiblockHatchRole.ITEM_INPUT && items.isItemValid(slot, stack);
            }
        };
    }

    private IFluidHandler createFluidCapability() {
        if (fluid == null) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? fluid.getFluid().copy() : FluidStack.EMPTY; }
            @Override public int getTankCapacity(int tank) { return tank == 0 ? fluid.getCapacity() : 0; }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                return tank == 0 && role == MultiblockHatchRole.FLUID_INPUT && fluid.isFluidValid(stack);
            }
            @Override public int fill(FluidStack resource, FluidAction action) {
                return role == MultiblockHatchRole.FLUID_INPUT ? fluid.fill(resource, action) : 0;
            }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) {
                return role == MultiblockHatchRole.FLUID_OUTPUT ? fluid.drain(resource, action) : FluidStack.EMPTY;
            }
            @Override public FluidStack drain(int maxDrain, FluidAction action) {
                return role == MultiblockHatchRole.FLUID_OUTPUT ? fluid.drain(maxDrain, action) : FluidStack.EMPTY;
            }
        };
    }

    private IEnergyStorage createEnergyCapability() {
        if (energy == null) return null;
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) { return energy.receiveEnergy(amount, simulate); }
            @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return energy.getEnergyStored(); }
            @Override public int getMaxEnergyStored() { return energy.getMaxEnergyStored(); }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
    }

    private void changed() {
        changedAt(0);
    }

    private void changedAt(int slot) {
        revision++;
        changed.accept(slot);
    }
}
