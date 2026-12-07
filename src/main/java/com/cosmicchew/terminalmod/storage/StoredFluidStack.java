package com.cosmicchew.terminalmod.storage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class StoredFluidStack {
    private final int slotIndex;
    private final Fluid fluid;
    private long amount; // in millibuckets (1000 mB = 1 Bucket)
    private String metadataHash;
    private final net.minecraft.core.component.DataComponentPatch components;

    public static final net.minecraft.tags.TagKey<Fluid> STORAGE_BLACKLIST = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.FLUID,
            Identifier.fromNamespaceAndPath("aioterminalmod", "storage_blacklist"));

    /** True if the stack is non-empty, registered, and not in the aioterminalmod:storage_blacklist tag. */
    public static boolean isStorable(net.neoforged.neoforge.fluids.FluidStack stack) {
        return stack != null && !stack.isEmpty()
                && BuiltInRegistries.FLUID.getKey(stack.getFluid()) != null
                && !stack.is(STORAGE_BLACKLIST);
    }

    public StoredFluidStack(int slotIndex, Fluid fluid, long amount) {
        this(slotIndex, fluid, amount, net.minecraft.core.component.DataComponentPatch.EMPTY);
    }

    public StoredFluidStack(int slotIndex, net.neoforged.neoforge.fluids.FluidStack stack, long amount) {
        this(slotIndex, stack.getFluid(), amount, stack.getComponentsPatch());
    }

    public net.minecraft.core.component.DataComponentPatch getComponents() {
        return components;
    }

    public boolean matches(net.neoforged.neoforge.fluids.FluidStack other) {
        return other != null && !other.isEmpty() && fluid.isSame(other.getFluid()) && components.equals(other.getComponentsPatch());
    }

    public boolean matches(net.neoforged.neoforge.transfer.fluid.FluidResource other) {
        return other != null && !other.isEmpty() && fluid.isSame(other.getFluid()) && components.equals(other.getComponentsPatch());
    }

    public boolean matches(StoredFluidStack other) {
        return other != null && fluid.isSame(other.fluid) && components.equals(other.components);
    }

    public net.neoforged.neoforge.fluids.FluidStack toFluidStack(int amt) {
        net.neoforged.neoforge.fluids.FluidStack fs = new net.neoforged.neoforge.fluids.FluidStack(fluid, amt);
        if (!components.isEmpty()) fs.applyComponents(components);
        return fs;
    }

    public StoredFluidStack(int slotIndex, Fluid fluid, long amount, net.minecraft.core.component.DataComponentPatch components) {
        this.components = components == null ? net.minecraft.core.component.DataComponentPatch.EMPTY : components;
        this.slotIndex = slotIndex;
        this.fluid = (fluid == null) ? Fluids.EMPTY : fluid;
        this.amount = Math.max(0, amount);
        this.metadataHash = computeMetadataHash();
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public Fluid getFluid() {
        return fluid;
    }

    public long getAmount() {
        return amount;
    }

    public void setAmount(long amount) {
        this.amount = Math.max(0, amount);
        this.metadataHash = computeMetadataHash();
    }

    public void grow(long amount) {
        setAmount(this.amount + amount);
    }

    public void shrink(long amount) {
        setAmount(Math.max(0, this.amount - amount));
    }

    public boolean isEmpty() {
        return fluid == Fluids.EMPTY || amount <= 0;
    }

    public String getMetadataHash() {
        return metadataHash;
    }

    public String computeMetadataHash() {
        if (isEmpty()) {
            return "";
        }
        return slotIndex + ":" + BuiltInRegistries.FLUID.getKey(fluid) + ":" + amount;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Slot", slotIndex);
        tag.putString("Fluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
        tag.putLong("Amount", amount);
        tag.putString("Hash", metadataHash);
        if (!components.isEmpty()) {
            net.minecraft.core.component.DataComponentPatch.CODEC
                    .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, components)
                    .result().ifPresent(t -> tag.put("Components", t));
        }
        return tag;
    }

    public static StoredFluidStack load(CompoundTag tag) {
        int slot = tag.getIntOr("Slot", -1);
        String fluidId = tag.getStringOr("Fluid", "");
        long amount = tag.getLongOr("Amount", 0L);

        if (slot < 0 || fluidId.isEmpty() || amount <= 0) {
            return null;
        }

        Fluid fluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                .map(net.minecraft.core.Holder::value)
                .orElse(Fluids.EMPTY);

        if (fluid == Fluids.EMPTY) {
            if ("minecraft:milk".equals(fluidId) || "neoforge:milk".equals(fluidId)) {
                fluid = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
            }
        }

        if (fluid == Fluids.EMPTY) {
            return null;
        }

        net.minecraft.core.component.DataComponentPatch patch = net.minecraft.core.component.DataComponentPatch.EMPTY;
        var compTag = tag.get("Components");
        if (compTag != null) {
            patch = net.minecraft.core.component.DataComponentPatch.CODEC
                    .parse(net.minecraft.nbt.NbtOps.INSTANCE, compTag).result().orElse(patch);
        }
        return new StoredFluidStack(slot, fluid, amount, patch);
    }
}

