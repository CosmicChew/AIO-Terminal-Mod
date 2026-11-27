package com.cosmicchew.terminalmod.compat;

import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CuriosCompat {
    public static Optional<ItemStack> findEquippedTerminal(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> !stack.isEmpty() && stack.getItem() instanceof TerminalItem))
                .map(SlotResult::stack);
    }

    public static List<ItemStack> getEquippedTerminals(Player player) {
        List<ItemStack> list = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(inv -> {
            for (SlotResult res : inv.findCurios(stack -> !stack.isEmpty() && stack.getItem() instanceof TerminalItem)) {
                list.add(res.stack());
            }
        });
        return list;
    }

    public static List<ItemStack> getTerminalSlotCurios(Player player) {
        List<ItemStack> list = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(inv -> {
            for (SlotResult res : inv.findCurios("terminal")) {
                if (!res.stack().isEmpty()) {
                    list.add(res.stack());
                }
            }
        });
        return list;
    }

    public static Optional<ItemStack> findLinkedWirelessCard(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> !stack.isEmpty() && stack.getItem() instanceof WirelessCardItem && WirelessCardItem.isLinked(stack)))
                .map(SlotResult::stack);
    }

    public static List<ItemStack> getAllCurios(Player player) {
        List<ItemStack> list = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(inv -> {
            for (SlotResult res : inv.findCurios(stack -> !stack.isEmpty())) {
                list.add(res.stack());
            }
        });
        return list;
    }
}
