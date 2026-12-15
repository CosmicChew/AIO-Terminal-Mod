package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.security.AccessRole;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Server-authoritative C2S recipe transfer payload for REI's '+' button in the AIO Terminal 3x3 crafting grid.
 * Resolves the target recipe on the server when available, clears the grid safely, and pulls matching
 * ingredients from connected AIO Terminal drives first, falling back to player inventory.
 */
public record TerminalReiTransferPayload(
        int containerId,
        Optional<Identifier> recipeId,
        List<List<ItemStack>> fallbackSlotCandidates,
        boolean maxTransfer
) implements CustomPacketPayload {
    public static final int MAX_SLOTS = 9;
    public static final int MAX_CANDIDATES = 16;

    public static final Type<TerminalReiTransferPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "rei_terminal_transfer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalReiTransferPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TerminalReiTransferPayload decode(RegistryFriendlyByteBuf buf) {
            int containerId = buf.readVarInt();
            Optional<Identifier> recipeId = ByteBufCodecs.optional(Identifier.STREAM_CODEC).decode(buf);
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
            boolean maxTransfer = buf.readBoolean();
            return new TerminalReiTransferPayload(containerId, recipeId, List.copyOf(slots), maxTransfer);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TerminalReiTransferPayload v) {
            buf.writeVarInt(v.containerId());
            ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(buf, v.recipeId() != null ? v.recipeId() : Optional.empty());
            int slotCount = Math.min(v.fallbackSlotCandidates().size(), MAX_SLOTS);
            buf.writeVarInt(slotCount);
            for (int i = 0; i < slotCount; i++) {
                List<ItemStack> cands = v.fallbackSlotCandidates().get(i);
                int candCount = Math.min(cands.size(), MAX_CANDIDATES);
                buf.writeVarInt(candCount);
                for (int c = 0; c < candCount; c++) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, cands.get(c));
                }
            }
            buf.writeBoolean(v.maxTransfer());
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
            if (!menu.stillValid(sp)) return;

            AccessRole role = menu.getEffectiveAccessRole();
            if (role == AccessRole.NONE || role == AccessRole.DEPOSIT_ONLY) {
                return;
            }
            var be = menu.getBlockEntity();
            if (be != null) {
                AccessRole beRole = be.getAccessRole(sp);
                if (beRole == AccessRole.NONE || beRole == AccessRole.DEPOSIT_ONLY) {
                    return;
                }
            }

            List<Predicate<ItemStack>> slotMatchers = resolveServerSlotMatchers(sp, payload);
            if (slotMatchers.isEmpty()) return;

            menu.clearCraftingGrid();

            int craftIterations = payload.maxTransfer() ? 64 : 1;
            for (int iter = 0; iter < craftIterations; iter++) {
                if (!tryPullOneSet(menu, slotMatchers)) {
                    break;
                }
            }

            menu.broadcastChanges();
        });
    }

    private static List<Predicate<ItemStack>> resolveServerSlotMatchers(ServerPlayer sp, TerminalReiTransferPayload payload) {
        if (payload.recipeId().isPresent() && sp.level() instanceof ServerLevel sl) {
            var key = ResourceKey.create(Registries.RECIPE, payload.recipeId().get());
            Optional<RecipeHolder<?>> holderOpt = sl.recipeAccess().byKey(key);
            if (holderOpt.isPresent() && holderOpt.get().value() instanceof CraftingRecipe crafting) {
                List<Predicate<ItemStack>> matchers = new ArrayList<>(TerminalMenu.CRAFTING_GRID_SLOT_COUNT);
                for (int i = 0; i < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; i++) {
                    matchers.add(null);
                }
                if (crafting instanceof ShapedRecipe shaped) {
                    int w = shaped.getWidth();
                    int h = shaped.getHeight();
                    var ings = shaped.getIngredients();
                    for (int row = 0; row < h && row < 3; row++) {
                        for (int col = 0; col < w && col < 3; col++) {
                            int rIdx = row * w + col;
                            if (rIdx < ings.size() && ings.get(rIdx).isPresent()) {
                                Ingredient ing = ings.get(rIdx).get();
                                matchers.set(row * 3 + col, ing::test);
                            }
                        }
                    }
                    return matchers;
                } else {
                    var ings = crafting.placementInfo().ingredients();
                    for (int i = 0; i < ings.size() && i < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; i++) {
                        Ingredient ing = ings.get(i);
                        matchers.set(i, ing::test);
                    }
                    return matchers;
                }
            }
        }

        // Fallback to client-provided candidate prototypes (clamped to count 1)
        List<Predicate<ItemStack>> matchers = new ArrayList<>(TerminalMenu.CRAFTING_GRID_SLOT_COUNT);
        int limit = Math.min(payload.fallbackSlotCandidates().size(), TerminalMenu.CRAFTING_GRID_SLOT_COUNT);
        for (int i = 0; i < limit; i++) {
            List<ItemStack> cands = payload.fallbackSlotCandidates().get(i);
            if (cands == null || cands.isEmpty()) {
                matchers.add(null);
            } else {
                List<ItemStack> safeCands = cands.stream().filter(s -> !s.isEmpty()).map(s -> s.copyWithCount(1)).toList();
                matchers.add(safeCands.isEmpty() ? null : stack -> {
                    for (ItemStack c : safeCands) {
                        if (ItemStack.isSameItemSameComponents(stack, c)) return true;
                    }
                    return false;
                });
            }
        }
        return matchers;
    }

    private static boolean tryPullOneSet(TerminalMenu menu, List<Predicate<ItemStack>> matchers) {
        // Check if every non-null slot can still accept +1 item
        for (int i = 0; i < matchers.size() && i < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; i++) {
            if (matchers.get(i) == null) continue;
            Slot gridSlot = menu.getSlot(TerminalMenu.CRAFTING_GRID_SLOT_START + i);
            ItemStack cur = gridSlot.getItem();
            if (!cur.isEmpty() && cur.getCount() >= cur.getMaxStackSize()) {
                return false;
            }
        }

        List<Integer> filledSlots = new ArrayList<>();
        for (int i = 0; i < matchers.size() && i < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; i++) {
            Predicate<ItemStack> matcher = matchers.get(i);
            if (matcher == null) continue;

            Slot gridSlot = menu.getSlot(TerminalMenu.CRAFTING_GRID_SLOT_START + i);
            ItemStack cur = gridSlot.getItem();
            ItemStack pulled = ItemStack.EMPTY;

            if (!cur.isEmpty()) {
                if (!matcher.test(cur)) return false;
                if (menu.extractItemFromStorage(cur, 1) > 0) {
                    pulled = cur.copyWithCount(1);
                } else {
                    pulled = takeMatchingFromPlayerInv(menu, s -> ItemStack.isSameItemSameComponents(s, cur));
                }
            } else {
                // 1. Try connected AIO Terminal storage drives first
                for (TerminalMenu.StoredEntry entry : List.copyOf(menu.getActiveEntries())) {
                    if (!entry.isFluid && entry.count > 0 && matcher.test(entry.itemPrototype)) {
                        if (menu.extractItemFromStorage(entry.itemPrototype, 1) > 0) {
                            pulled = entry.itemPrototype.copyWithCount(1);
                            break;
                        }
                    }
                }
                // 2. Fallback to player inventory
                if (pulled.isEmpty()) {
                    pulled = takeMatchingFromPlayerInv(menu, matcher);
                }
            }

            if (pulled.isEmpty()) {
                // Roll back partial pulls from this iteration
                for (int slotIdx : filledSlots) {
                    Slot s = menu.getSlot(TerminalMenu.CRAFTING_GRID_SLOT_START + slotIdx);
                    ItemStack st = s.getItem();
                    if (!st.isEmpty()) {
                        ItemStack ret = st.copyWithCount(1);
                        st.shrink(1);
                        if (st.isEmpty()) s.set(ItemStack.EMPTY);
                        else s.setChanged();
                        menu.depositItemToStorage(ret);
                    }
                }
                return false;
            }

            if (cur.isEmpty()) {
                gridSlot.set(pulled);
            } else {
                cur.grow(1);
                gridSlot.setChanged();
            }
            filledSlots.add(i);
        }
        return !filledSlots.isEmpty();
    }

    private static ItemStack takeMatchingFromPlayerInv(TerminalMenu menu, Predicate<ItemStack> matcher) {
        int start = TerminalMenu.PLAYER_INVENTORY_SLOT_START;
        int end = start + TerminalMenu.PLAYER_INVENTORY_SLOT_COUNT;
        for (int s = start; s < end && s < menu.slots.size(); s++) {
            Slot invSlot = menu.getSlot(s);
            ItemStack st = invSlot.getItem();
            if (!st.isEmpty() && matcher.test(st)) {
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
