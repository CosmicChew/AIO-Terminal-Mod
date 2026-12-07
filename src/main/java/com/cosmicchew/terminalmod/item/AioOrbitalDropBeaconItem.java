package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.entity.CargoPodEntity;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/**
 * Phase 2 Orbital Unlock: calls down an orbital supply & charged battery drop pod from orbit.
 */
public class AioOrbitalDropBeaconItem extends Item {
    public AioOrbitalDropBeaconItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            BlockPos target = player.blockPosition().relative(player.getDirection(), 3);
            BlockPos orbitOrigin = target.above(90);

            ItemStack pod = new ItemStack(ModItems.TITANIUM_CARGO_POD.get());
            ItemStack chargedCell = RobotPowerCellItem.createChargedCell(ModItems.HIGH_DENSITY_LI_ION_CELL.get());
            TitaniumCargoPodItem.setPodData(pod, new CargoPodData(
                    List.of(chargedCell, new ItemStack(ModItems.HIGH_DENSITY_FE_CELL.get(), 4)),
                    net.neoforged.neoforge.fluids.FluidStack.EMPTY
            ));

            CargoPodEntity entity = new CargoPodEntity(ModEntities.CARGO_POD.get(), serverLevel);
            entity.configureBallistics(orbitOrigin, target, pod);
            serverLevel.addFreshEntity(entity);
            serverLevel.playSound(null, target, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.sendOverlayMessage(Component.literal("Orbital Supply Drop incoming!").withStyle(ChatFormatting.AQUA));
            player.getCooldowns().addCooldown(stack, 200);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Phase 2 Orbital Unlock: Calls down a supply & battery Drop Pod").withStyle(ChatFormatting.AQUA));
    }
}
