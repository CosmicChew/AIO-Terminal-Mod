package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.TerminalItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenTerminalPayload() implements CustomPacketPayload {
    public static final Type<OpenTerminalPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "open_terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTerminalPayload> STREAM_CODEC =
            StreamCodec.unit(new OpenTerminalPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenTerminalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();

            // 1. Check main hand
            ItemStack main = player.getMainHandItem();
            if (main.getItem() instanceof TerminalItem terminal) {
                terminal.openTerminal(player, main);
                return;
            }

            // 2. Check off hand
            ItemStack off = player.getOffhandItem();
            if (off.getItem() instanceof TerminalItem terminal) {
                terminal.openTerminal(player, off);
                return;
            }

            // 3. Check player inventory (including hotbar)
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack item = player.getInventory().getItem(i);
                if (item.getItem() instanceof TerminalItem terminal) {
                    terminal.openTerminal(player, item);
                    return;
                }
            }

            // 4. Check Curios inventory if curios is loaded
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                var curioStackOpt = com.cosmicchew.terminalmod.compat.CuriosCompat.findEquippedTerminal(player);
                if (curioStackOpt.isPresent()) {
                    ItemStack curioStack = curioStackOpt.get();
                    if (curioStack.getItem() instanceof TerminalItem terminal) {
                        terminal.openTerminal(player, curioStack);
                        return;
                    }
                }
            }
        });
    }
}
