package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.AioWorkbenchMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Predicate;

/**
 * Server-validated payload for upgrading Mind-Chips (MK-I -> MK-II -> MK-III)
 * and saving custom AI rule filters at the AIO Workbench.
 */
public record MindChipWorkbenchPayload(int action, MindChipData ruleData) implements CustomPacketPayload {
    public static final int ACTION_UPGRADE_TIER = 0;
    public static final int ACTION_UPDATE_RULES = 1;

    public static final int MK2_FE_COST = 25_000;
    public static final int MK3_FE_COST = 100_000;

    private static final TagKey<Item> TAG_TITANIUM_PLATE =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "plates/titanium"));
    private static final TagKey<Item> TAG_ELECTRUM_PLATE =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "plates/electrum"));
    private static final Identifier ID_SILICON_WAFER =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "silicon_wafer");
    private static final Identifier ID_POLYETHYLENE_SHEET =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "polyethylene_sheet");

    public static final Type<MindChipWorkbenchPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mind_chip_workbench"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MindChipWorkbenchPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MindChipWorkbenchPayload::action,
            MindChipData.STREAM_CODEC, MindChipWorkbenchPayload::ruleData,
            MindChipWorkbenchPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MindChipWorkbenchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel)) return;
            if (!(sp.containerMenu instanceof AioWorkbenchMenu menu)) return;

            ItemStack docked = menu.getDockedSuit();
            if (docked.isEmpty() || !(docked.getItem() instanceof MindChipItem)) return;

            MindChipData current = MindChipItem.getChipData(docked);

            if (payload.action() == ACTION_UPDATE_RULES) {
                // Strictly preserve server-authoritative chipTier
                MindChipData sanitized = payload.ruleData().withTier(current.chipTier());
                MindChipItem.setChipData(docked, sanitized);
                menu.broadcastChanges();
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.2F);
                return;
            }

            if (payload.action() == ACTION_UPGRADE_TIER) {
                int nextTier = current.chipTier() + 1;
                if (nextTier > MindChipData.MAX_TIER) return;
                if (nextTier == 3 && !ServerConfig.isMekFollowerAllowMk3Chips()) {
                    sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mind_chip.mk3_disabled")
                            .withStyle(ChatFormatting.RED));
                    return;
                }

                if (!sp.getAbilities().instabuild) {
                    if (!canAffordUpgrade(sp, nextTier)) {
                        sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mind_chip.missing_materials")
                                .withStyle(ChatFormatting.RED));
                        return;
                    }
                    consumeUpgradeCost(sp, nextTier);
                }

                MindChipItem.setChipData(docked, current.withTier(nextTier));
                menu.broadcastChanges();
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7F, 1.3F);
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mind_chip.upgraded",
                        nextTier == 2 ? "MK-II" : "MK-III").withStyle(ChatFormatting.AQUA));
            }
        });
    }

    public static boolean canAffordUpgrade(ServerPlayer player, int targetTier) {
        Inventory inv = player.getInventory();
        int feCost = targetTier == 2 ? MK2_FE_COST : MK3_FE_COST;
        if (ServerConfig.isRequirePower() && getAvailablePlayerFe(player) < feCost) {
            return false;
        }
        if (targetTier == 2) {
            Item wafer = BuiltInRegistries.ITEM.getValue(ID_SILICON_WAFER);
            Item poly = BuiltInRegistries.ITEM.getValue(ID_POLYETHYLENE_SHEET);
            return countMatching(inv, s -> s.is(TAG_TITANIUM_PLATE)) >= 2
                    && countMatching(inv, s -> s.is(wafer)) >= 2
                    && countMatching(inv, s -> s.is(poly)) >= 1
                    && countMatching(inv, s -> s.is(ModItems.HIGH_DENSITY_FE_CELL.get())) >= 1;
        }
        return countMatching(inv, s -> s.is(ModItems.POSITRONIC_LOGIC_CORE.get())) >= 2
                && countMatching(inv, s -> s.is(TAG_ELECTRUM_PLATE)) >= 2
                && countMatching(inv, s -> s.is(ModItems.HIGH_DENSITY_FE_CELL.get())) >= 2;
    }

    private static void consumeUpgradeCost(ServerPlayer player, int targetTier) {
        Inventory inv = player.getInventory();
        int feCost = targetTier == 2 ? MK2_FE_COST : MK3_FE_COST;
        if (ServerConfig.isRequirePower()) {
            consumePlayerFe(player, feCost);
        }
        if (targetTier == 2) {
            Item wafer = BuiltInRegistries.ITEM.getValue(ID_SILICON_WAFER);
            Item poly = BuiltInRegistries.ITEM.getValue(ID_POLYETHYLENE_SHEET);
            consumeMatching(inv, s -> s.is(TAG_TITANIUM_PLATE), 2);
            consumeMatching(inv, s -> s.is(wafer), 2);
            consumeMatching(inv, s -> s.is(poly), 1);
            consumeMatching(inv, s -> s.is(ModItems.HIGH_DENSITY_FE_CELL.get()), 1);
        } else {
            consumeMatching(inv, s -> s.is(ModItems.POSITRONIC_LOGIC_CORE.get()), 2);
            consumeMatching(inv, s -> s.is(TAG_ELECTRUM_PLATE), 2);
            consumeMatching(inv, s -> s.is(ModItems.HIGH_DENSITY_FE_CELL.get()), 2);
        }
    }

    private static long getAvailablePlayerFe(ServerPlayer player) {
        long total = AioMekArmorItem.getTotalSuitEnergy(player);
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof TerminalItem) total += TerminalItem.getEnergy(s);
            else if (RobotPowerCellItem.isPowerCell(s)) total += RobotPowerCellItem.getStoredEnergy(s);
        }
        return total;
    }

    private static void consumePlayerFe(ServerPlayer player, int amount) {
        int rem = amount;
        int fromSuit = AioMekArmorItem.consumeSuitEnergy(player, rem);
        rem -= fromSuit;
        if (rem <= 0) return;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && rem > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof TerminalItem) {
                int stored = TerminalItem.getEnergy(s);
                int pulled = Math.min(stored, rem);
                if (pulled > 0) {
                    TerminalItem.setEnergy(s, stored - pulled);
                    rem -= pulled;
                }
            } else if (RobotPowerCellItem.isPowerCell(s)) {
                int stored = RobotPowerCellItem.getStoredEnergy(s);
                int pulled = Math.min(stored, rem);
                if (pulled > 0) {
                    RobotPowerCellItem.setStoredEnergy(s, stored - pulled);
                    rem -= pulled;
                }
            }
        }
    }

    private static int countMatching(Inventory inv, Predicate<ItemStack> pred) {
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && pred.test(s)) total += s.getCount();
        }
        return total;
    }

    private static void consumeMatching(Inventory inv, Predicate<ItemStack> pred, int needed) {
        int rem = needed;
        for (int i = 0; i < inv.getContainerSize() && rem > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && pred.test(s)) {
                int take = Math.min(rem, s.getCount());
                s.shrink(take);
                rem -= take;
                if (s.isEmpty()) inv.setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
