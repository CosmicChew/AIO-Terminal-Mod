package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.security.AccessRole;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-authoritative C2S recipe transfer payload for REI's '+' button in the AIO Terminal 3x3 crafting grid.
 * Pulls matching ingredients from both the connected AIO Terminal storage network and player inventory.
 */
public record TerminalReiTransferPayload(
        int containerId,
        List<List<ItemStack>> slotCandidates
) implements CustomPacketPayload {
    public static final int MAX_SLOTS = 9;
    public static final int MAX_CANDIDATES = 16;

    public static final Type<TerminalReiTransferPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "rei_terminal_transfer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalReiTransferPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TerminalReiTransferPayload decode(RegistryFriendlyByteBuf buf) {
            int containerId = buf.readVarInt();
            int slotCount = Math.min(Math.max(0, buf.readVarInt()), MAX_SLOTS);
            List<List<ItemStack>> slots = new ArrayList<>(slotCount);
            for (int i = 0; i < slotCount; i++) {
                int candCount = Math.min(Math.max(0, buf.readVarInt()), MAX_CANDIDATES);
                List<ItemStack> cands = new ArrayList<>(candCount);
                for (int c = 0; c < candCount; c++) {
                    cands.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                }
                slots.add(List.copyOf(cands));
            }
            return new TerminalReiTransferPayload(containerId, List.copyOf(slots));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TerminalReiTransferPayload v) {
            buf.writeVarInt(v.containerId());
            int slotCount = Math.min(v.slotCandidates().size(), MAX_SLOTS);
            buf.writeVarInt(slotCount);
            for (int i = 0; i < slotCount; i++) {
                List<ItemStack> cands = v.slotCandidates().get(i);
                int candCount = Math.min(cands.size(), MAX_CANDIDATES);
                buf.writeVarInt(candCount);
                for (int c = 0; c < candCount; c++) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, cands.get(c));
                }
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalReiTransferPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
            if (!(sp.containerMenu instanceof TerminalMenu menu) || menu.containerId != payload.containerId()) return;

            var be = menu.getBlockEntity();
            if (be != null) {
                AccessRole role = be.getAccessRole(sp);
                if (role == AccessRole.NONE || role == AccessRole.DEPOSIT_ONLY) {
                    return;
                }
            }

            menu.clearCraftingGrid();

            int limit = Math.min(payload.slotCandidates().size(), TerminalMenu.CRAFTING_GRID_SLOT_COUNT);
            for (int i = 0; i < limit; i++) {
                List<ItemStack> candidates = payload.slotCandidates().get(i);
                if (candidates == null || candidates.isEmpty()) continue;

                Slot gridSlot = menu.getSlot(TerminalMenu.CRAFTING_GRID_SLOT_START + i);
                if (!gridSlot.getItem().isEmpty()) continue;

                for (ItemStack cand : candidates) {
                    if (cand.isEmpty()) continue;

                    // 1. Try extracting 1 item from AIO Terminal storage network
                    long pulled = menu.extractItemFromStorage(cand, 1);
                    if (pulled > 0) {
                        gridSlot.set(cand.copyWithCount(1));
                        break;
                    }

                    // 2. Fallback: pull 1 matching item from player inventory
                    ItemStack fromInv = takeOneFromPlayerInv(menu, cand);
                    if (!fromInv.isEmpty()) {
                        gridSlot.set(fromInv);
                        break;
                    }
                }
            }

            menu.broadcastChanges();
        });
    }

    private static ItemStack takeOneFromPlayerInv(TerminalMenu menu, ItemStack prototype) {
        int start = TerminalMenu.PLAYER_INVENTORY_SLOT_START;
        int end = start + TerminalMenu.PLAYER_INVENTORY_SLOT_COUNT;
        for (int s = start; s < end && s < menu.slots.size(); s++) {
            Slot invSlot = menu.getSlot(s);
            ItemStack st = invSlot.getItem();
            if (!st.isEmpty() && ItemStack.isSameItemSameComponents(st, prototype)) {
                ItemStack single = st.copyWithCount(1);
                st.shrink(1);
                if (st.isEmpty()) invSlot.set(ItemStack.EMPTY);
                else invSlot.setChanged();
                return single;
            }
        }
        return ItemStack.EMPTY;
    }
}
