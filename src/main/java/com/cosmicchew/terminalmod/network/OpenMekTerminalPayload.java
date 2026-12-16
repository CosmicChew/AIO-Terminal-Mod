package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.menu.MekSuitTerminalMenu;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S payload fired when pressing the AIO Mek Suit Terminal hotkey (default: M).
 * Validates that the player wears the AIO Mek Helmet with at least 100 FE, then opens the Handheld Terminal GUI directly.
 */
public record OpenMekTerminalPayload() implements CustomPacketPayload {
    public static final Type<OpenMekTerminalPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "open_mek_terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMekTerminalPayload> STREAM_CODEC =
            StreamCodec.unit(new OpenMekTerminalPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenMekTerminalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            if (!(helmet.getItem() instanceof AioMekArmorItem)) {
                player.sendOverlayMessage(Component.literal("AIO Mek Helmet required to open built-in Terminal.")
                        .withStyle(ChatFormatting.RED));
                return;
            }

            boolean creative = player.getAbilities().instabuild;
            if (!creative && AioMekArmorItem.getStoredEnergy(helmet) < AioMekArmorItem.TERMINAL_OPEN_COST) {
                player.sendOverlayMessage(Component.literal("AIO Mek Helmet requires at least 100 FE to open Terminal.")
                        .withStyle(ChatFormatting.RED));
                return;
            }

            if (!creative) {
                AioMekArmorItem.consumeEnergy(helmet, AioMekArmorItem.TERMINAL_OPEN_COST);
            }

            if (player instanceof IPlayerExtension neoforgePlayer) {
                CompoundTag syncTag = TerminalMenu.createFullSyncTag(player.level(), helmet, player);
                neoforgePlayer.openMenu(
                        new SimpleMenuProvider(
                                (containerId, playerInventory, p) -> new MekSuitTerminalMenu(containerId, playerInventory, helmet),
                                Component.translatable("gui.aioterminalmod.mek_terminal")
                        ),
                        buffer -> buffer.writeNbt(syncTag)
                );
            }
        });
    }
}
