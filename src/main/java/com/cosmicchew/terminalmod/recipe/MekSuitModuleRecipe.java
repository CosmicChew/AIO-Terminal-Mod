package com.cosmicchew.terminalmod.recipe;

import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModRecipeSerializers;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless crafting recipe for installing Solar or Nuclear charging modules onto the
 * AIO Mek Chestplate while preserving 100% of stored FE, enchantments, and custom data.
 */
public class MekSuitModuleRecipe extends CustomRecipe {
    public static final MekSuitModuleRecipe INSTANCE = new MekSuitModuleRecipe();
    public static final MapCodec<MekSuitModuleRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, MekSuitModuleRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack chestplate = ItemStack.EMPTY;
        SuitChargeModule targetModule = null;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;

            if (stack.is(ModItems.AIO_MEK_CHESTPLATE.get())) {
                if (!chestplate.isEmpty()) return false;
                chestplate = stack;
            } else if (stack.is(ModItems.MEK_SOLAR_MODULE.get())) {
                if (targetModule != null) return false;
                targetModule = SuitChargeModule.SOLAR;
            } else if (stack.is(ModItems.MEK_NUCLEAR_MODULE.get())) {
                if (targetModule != null) return false;
                targetModule = SuitChargeModule.NUCLEAR;
            } else {
                return false;
            }
        }

        if (chestplate.isEmpty() || targetModule == null) return false;
        return AioMekArmorItem.getChargeModule(chestplate) != targetModule;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack chestplate = ItemStack.EMPTY;
        SuitChargeModule targetModule = null;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(ModItems.AIO_MEK_CHESTPLATE.get())) {
                chestplate = stack;
            } else if (stack.is(ModItems.MEK_SOLAR_MODULE.get())) {
                targetModule = SuitChargeModule.SOLAR;
            } else if (stack.is(ModItems.MEK_NUCLEAR_MODULE.get())) {
                targetModule = SuitChargeModule.NUCLEAR;
            }
        }

        if (chestplate.isEmpty() || targetModule == null) return ItemStack.EMPTY;
        ItemStack upgraded = chestplate.copyWithCount(1);
        AioMekArmorItem.setChargeModule(upgraded, targetModule);
        return upgraded;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipeSerializers.MEK_SUIT_MODULE_SERIALIZER.get();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MekSuitModuleRecipe;
    }

    @Override
    public int hashCode() {
        return MekSuitModuleRecipe.class.hashCode();
    }
}
