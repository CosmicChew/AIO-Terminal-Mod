package com.cosmicchew.terminalmod.block;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

import java.util.function.Supplier;

/**
 * Reusable 8-stage (age 0..7) industrial crop block (Industrial Hemp & Mulberry).
 */
public class IndustrialCropBlock extends CropBlock {
    private final Supplier<? extends ItemLike> seedSupplier;

    public IndustrialCropBlock(Properties properties, Supplier<? extends ItemLike> seedSupplier) {
        super(properties);
        this.seedSupplier = seedSupplier;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seedSupplier.get();
    }
}
