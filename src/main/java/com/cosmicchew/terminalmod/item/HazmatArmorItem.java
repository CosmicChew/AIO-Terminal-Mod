package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 4-piece Lead-Lined Hazmat Suit providing 100% radiation shielding when worn as a full set.
 */
public class HazmatArmorItem extends Item {
    public static final ResourceKey<EquipmentAsset> EQUIPMENT_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_hazmat"));

    public static final ArmorMaterial HAZMAT_MATERIAL = createMaterial();

    private static ArmorMaterial createMaterial() {
        Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
        defense.put(ArmorType.BOOTS, 2);
        defense.put(ArmorType.LEGGINGS, 4);
        defense.put(ArmorType.CHESTPLATE, 5);
        defense.put(ArmorType.HELMET, 2);
        defense.put(ArmorType.BODY, 2);
        return new ArmorMaterial(
                22,
                defense,
                10,
                SoundEvents.ARMOR_EQUIP_LEATHER,
                0.0F,
                0.0F,
                ModTags.Items.commonItemTag("plates/lead"),
                EQUIPMENT_ASSET
        );
    }

    public HazmatArmorItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return EnergyChargeHelper.shouldReequip(oldStack, newStack, slotChanged);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Full Set Bonus: 100% Radiation Shielding")
                .withStyle(ChatFormatting.YELLOW));
    }
}
