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

    public StoredFluidStack(int slotIndex, Fluid fluid, long amount) {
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

        return new StoredFluidStack(slot, fluid, amount);
    }
}
