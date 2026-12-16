package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.menu.AioCommandTabletMenu;
import net.minecraft.ChatFormatting;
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

import java.util.function.Consumer;

/**
 * AIO Drone & Mek Command Tablet:
 * Opens the unified command GUI for active Mek Followers, Security Drones, and Constructor Robots
 * (never spawns entities on right-click).
 */
public class AioCommandTabletItem extends Item {
    public AioCommandTabletItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        openTablet(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null) {
            openTablet(context.getPlayer());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        openTablet(player);
        return InteractionResult.SUCCESS;
    }

    private static void openTablet(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new AioCommandTabletMenu(id, inv),
                    Component.translatable("gui.aioterminalmod.command_tablet.title")
            ), buf -> buf.writeNbt(new net.minecraft.nbt.CompoundTag()));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.command_tablet.line1")
                .withStyle(ChatFormatting.AQUA));
    }
}
