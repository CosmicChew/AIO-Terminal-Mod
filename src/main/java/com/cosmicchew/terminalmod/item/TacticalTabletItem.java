package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.menu.TacticalTabletMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * AIO Tactical Command Tablet ({@code aioterminalmod:tactical_tablet}):
 * Handheld FE-powered tactical surveillance and fleet command console featuring a
 * 2x2 live camera quad-view, fleet status roster, individual &amp; mass unit recall,
 * server-authoritative fleet orders, squad formation presets, and Solar+ AIO Mek Suit
 * passive auto-charging.
 */
public class TacticalTabletItem extends Item {
    public static final int MAX_ENERGY = 1_000_000;
    public static final int MAX_CHARGE_RATE = 50_000;
    /** FE drained per server tick while the tablet screen is open (batched every 10 ticks). */
    public static final int STREAM_DRAIN_PER_TICK = 50;

    public TacticalTabletItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return EnergyChargeHelper.shouldReequip(oldStack, newStack, slotChanged);
    }

    public TacticalTabletEnergyHandler getEnergyHandler(ItemAccess access) {
        return new TacticalTabletEnergyHandler(access);
    }

    public static int getStoredEnergy(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) return 0;
        return Math.clamp(stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, MAX_ENERGY);
    }

    public static void setStoredEnergy(ItemStack stack, int energy) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) return;
        int clamped = Math.clamp(energy, 0, MAX_ENERGY);
        int current = getStoredEnergy(stack);
        if (clamped == current && stack.has(ModDataComponents.STORED_ENERGY.get())) {
            return;
        }
        stack.set(ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static int receiveEnergy(ItemStack stack, int maxReceive) {
        if (maxReceive <= 0 || stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) {
            return 0;
        }
        int current = getStoredEnergy(stack);
        int space = Math.max(0, MAX_ENERGY - current);
        int accepted = Math.min(maxReceive, Math.min(space, MAX_CHARGE_RATE));
        if (accepted <= 0) return 0;
        setStoredEnergy(stack, current + accepted);
        return accepted;
    }

    public static int consumeEnergy(ItemStack stack, int amount) {
        if (amount <= 0 || stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) {
            return 0;
        }
        int current = getStoredEnergy(stack);
        int drained = Math.min(amount, current);
        if (drained <= 0) return 0;
        setStoredEnergy(stack, current - drained);
        return drained;
    }

    public static ItemStack createChargedStack(Item item) {
        ItemStack stack = new ItemStack(item);
        setStoredEnergy(stack, MAX_ENERGY);
        return stack;
    }

    public static String getOwnerName(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) return "";
        return stack.getOrDefault(ModDataComponents.TACTICAL_TABLET_OWNER.get(), "");
    }

    public static void setOwnerName(ItemStack stack, String ownerName) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof TacticalTabletItem)) return;
        String safe = ownerName != null ? ownerName : "";
        String current = getOwnerName(stack);
        if (safe.equals(current)) return;
        stack.set(ModDataComponents.TACTICAL_TABLET_OWNER.get(), safe);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        openTablet(player, hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null) {
            openTablet(context.getPlayer(), context.getHand());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        openTablet(player, hand);
        return InteractionResult.SUCCESS;
    }

    private static void openTablet(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            ItemStack held = sp.getItemInHand(hand);
            if (held.getItem() instanceof TacticalTabletItem) {
                setOwnerName(held, sp.getName().getString());
            }
            int handOrdinal = hand == InteractionHand.OFF_HAND ? 1 : 0;
            sp.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new TacticalTabletMenu(id, inv, handOrdinal),
                    Component.translatable("gui.aioterminalmod.tactical_tablet.title")
            ), buf -> {
                CompoundTag tag = new CompoundTag();
                tag.putInt("Hand", handOrdinal);
                buf.writeNbt(tag);
            });
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        return Math.round((float) Math.min(stored, MAX_ENERGY) * 13.0F / (float) MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        float pct = (float) stored / (float) MAX_ENERGY;
        if (pct > 0.5F) return 0x22D3EE;
        if (pct > 0.15F) return 0xFBBF24;
        return 0xEF4444;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int stored = getStoredEnergy(stack);
        double pct = (stored * 100.0) / MAX_ENERGY;

        tooltipAdder.accept(Component.translatable(
                "tooltip.aioterminalmod.tactical_tablet.energy",
                String.format(Locale.US, "%,d", stored),
                String.format(Locale.US, "%,d", MAX_ENERGY),
                String.format(Locale.US, "%.1f", pct)
        ).withStyle(stored > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));

        String owner = getOwnerName(stack);
        Component signalComp = stored > 0
                ? Component.translatable("tooltip.aioterminalmod.tactical_tablet.signal_ready").withStyle(ChatFormatting.GREEN)
                : Component.translatable("tooltip.aioterminalmod.tactical_tablet.signal_nopower").withStyle(ChatFormatting.RED);
        if (!owner.isEmpty()) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_tablet.owner_signal", owner, signalComp)
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unbound_signal", signalComp)
                    .withStyle(ChatFormatting.GRAY));
        }

        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_tablet.desc")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_tablet.solar_charge")
                .withStyle(ChatFormatting.YELLOW));
    }
}
