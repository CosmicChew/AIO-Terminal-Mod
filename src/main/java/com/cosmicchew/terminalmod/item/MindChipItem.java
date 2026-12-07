package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Swappable Mind-Chip item defining the AI behavior package, tier (MK-I to MK-III),
 * and custom AI rule filters of a {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 */
public class MindChipItem extends Item {
    private final MindChipType chipType;

    public MindChipItem(MindChipType chipType, Properties properties) {
        super(properties.stacksTo(1));
        this.chipType = chipType;
    }

    public MindChipType getChipType() {
        return chipType;
    }

    public static MindChipData getChipData(ItemStack stack) {
        if (stack.isEmpty()) return MindChipData.DEFAULT;
        return stack.getOrDefault(ModDataComponents.MIND_CHIP_DATA.get(), MindChipData.DEFAULT);
    }

    public static void setChipData(ItemStack stack, MindChipData data) {
        if (!stack.isEmpty()) {
            stack.set(ModDataComponents.MIND_CHIP_DATA.get(), data);
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        MindChipData data = getChipData(stack);
        return Component.translatable(this.getDescriptionId())
                .append(Component.literal(" (" + data.getTierRoman() + ")")
                        .withStyle(tierColor(data.chipTier())));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        MindChipData data = getChipData(stack);

        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip." + chipType.getId())
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip.tier_badge",
                        data.getTierRoman(), data.returnToChargePercent(), data.idleSleepMode() ? "ON" : "OFF")
                .withStyle(tierColor(data.chipTier())));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip.knowledge",
                        data.knowledge(), MindChipData.MAX_KNOWLEDGE)
                .withStyle(data.knowledge() >= MindChipData.MAX_KNOWLEDGE ? ChatFormatting.GREEN : ChatFormatting.YELLOW));

        if (flag.hasShiftDown()) {
            switch (chipType) {
                case COMBAT, SENTRY -> {
                    String prio = switch (data.targetPriority()) {
                        case MindChipData.PRIORITY_CLOSEST -> "Closest Threat";
                        case MindChipData.PRIORITY_LOWEST_HP -> "Lowest HP";
                        default -> "Attacking Owner First";
                    };
                    tooltipAdder.accept(Component.literal("  Targets: Hostiles=" + onOff(data.targetHostileMobs())
                            + ", CreeperSafe=" + onOff(data.creeperSafeDistance())
                            + ", Endermen=" + onOff(data.targetEndermen())
                            + ", PvP=" + onOff(data.pvpGuard())).withStyle(ChatFormatting.GRAY));
                    tooltipAdder.accept(Component.literal("  Priority: " + prio).withStyle(ChatFormatting.GRAY));
                }
                case MINER -> tooltipAdder.accept(Component.literal("  Ore Tag (#c:ores)=" + onOff(data.oreTagFilter())
                        + ", Skip Stone=" + onOff(data.skipVanillaStone())
                        + ", Custom Filters=" + data.blockFilterIds().size()).withStyle(ChatFormatting.GRAY));
                case LOGISTICS -> tooltipAdder.accept(Component.literal("  Min Stock: Food=" + data.minFoodThreshold()
                        + ", Ammo=" + data.minAmmoThreshold()
                        + ", Torch=" + data.minTorchThreshold()
                        + ", Custom=" + data.customRestockIds().size()).withStyle(ChatFormatting.GRAY));
                case MEDIC -> tooltipAdder.accept(Component.literal("  Triage HP<" + data.medicHpPercent()
                        + "%, Scope=" + (data.medicSelfOnly() ? "Owner Only" : "Owner + Team")).withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip.shift_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip.install_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static ChatFormatting tierColor(int tier) {
        return switch (tier) {
            case 2 -> ChatFormatting.AQUA;
            case 3 -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GOLD;
        };
    }

    private static String onOff(boolean b) {
        return b ? "ON" : "OFF";
    }
}
