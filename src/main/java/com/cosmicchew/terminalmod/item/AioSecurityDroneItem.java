package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.ChargeStationPlateBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.function.Consumer;

public class AioSecurityDroneItem extends Item {
    public AioSecurityDroneItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static SecurityDroneData getDroneData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.SECURITY_DRONE_DATA.get(), SecurityDroneData.EMPTY);
    }

    public static void setDroneData(ItemStack stack, SecurityDroneData data) {
        stack.set(ModDataComponents.SECURITY_DRONE_DATA.get(), data);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        BlockState clickedState = level.getBlockState(clickedPos);

        if (player != null && player.isShiftKeyDown() && clickedState.getBlock() instanceof TerminalBlock) {
            if (!level.isClientSide()) {
                String dim = level.dimension().identifier().toString();
                setDroneData(stack, getDroneData(stack).withTerminal(clickedPos, dim));
                level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
                player.sendOverlayMessage(Component.literal(String.format("Security Drone linked to AIO Terminal at (%d, %d, %d)",
                        clickedPos.getX(), clickedPos.getY(), clickedPos.getZ())).withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }

        if (player != null && player.isShiftKeyDown() && clickedState.getBlock() instanceof ChargeStationPlateBlock) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(clickedPos) instanceof ChargeStationPlateBlockEntity) {
                    if (!NetworkSecurityHelper.canOpenDriveBay(level, clickedPos, player)) {
                        player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.")
                                .withStyle(ChatFormatting.RED));
                        return InteractionResult.FAIL;
                    }
                    GlobalPos padPos = GlobalPos.of(level.dimension(), clickedPos.immutable());
                    setDroneData(stack, getDroneData(stack).withChargePad(padPos));
                    level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.45F);
                    Component msg = Component.literal("Bound Security Drone to Charge Station Plate at "
                            + clickedPos.getX() + ", " + clickedPos.getY() + ", " + clickedPos.getZ())
                            .withStyle(ChatFormatting.GREEN);
                    player.sendOverlayMessage(msg);
                    player.sendSystemMessage(msg);
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (level instanceof ServerLevel serverLevel) {
            if (player != null && !player.getAbilities().instabuild) {
                int cap = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.getSecurityDroneCap();
                int cur = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.countSecurityDrones(serverLevel, player.getUUID());
                if (cur >= cap) {
                    player.sendOverlayMessage(Component.translatable("message.aioterminalmod.security_drone.limit_reached", cur, cap)
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
            }
            BlockPos spawnPos = clickedPos.relative(context.getClickedFace());
            AioSecurityDroneEntity drone = new AioSecurityDroneEntity(ModEntities.AIO_SECURITY_DRONE.get(), serverLevel);
            drone.setPos(spawnPos.getX() + 0.5, spawnPos.getY() + 0.2, spawnPos.getZ() + 0.5);
            drone.setHomeAnchor(spawnPos);
            if (player != null) {
                drone.setYRot(player.getYRot());
                drone.setOwnerUUID(player.getUUID());
            }
            drone.loadFromData(getDroneData(stack));
            if (stack.has(DataComponents.CUSTOM_NAME)) {
                drone.setCustomName(stack.getHoverName());
            }
            serverLevel.addFreshEntity(drone);
            com.cosmicchew.terminalmod.entity.DeployedUnitTracker.registerSecurityDrone(serverLevel, drone);
            serverLevel.playSound(null, spawnPos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.8F, 1.5F);
            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Modes: Sentry + Repair | Sentry Only | Repair Only")
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("Assembled in: Robotic Constructor Workstation")
                .withStyle(ChatFormatting.DARK_AQUA));
        SecurityDroneData data = getDroneData(stack);
        if (data.powerCell().isPresent() && RobotPowerCellItem.isPowerCell(data.powerCell().get())) {
            ItemStack cell = data.powerCell().get();
            tooltipAdder.accept(Component.literal("Power Cell: " + cell.getHoverName().getString()).withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Battery: %,d / %,d FE",
                    RobotPowerCellItem.getStoredEnergy(cell), RobotPowerCellItem.getMaxEnergy(cell))).withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.literal("No Power Cell installed").withStyle(ChatFormatting.RED));
        }
        if (data.terminalPos().isPresent()) {
            BlockPos tp = data.terminalPos().get();
            tooltipAdder.accept(Component.literal(String.format("Linked Terminal: (%d, %d, %d)",
                    tp.getX(), tp.getY(), tp.getZ())).withStyle(ChatFormatting.GREEN));
        } else {
            tooltipAdder.accept(Component.literal("Shift-Right-Click an AIO Terminal Block to link").withStyle(ChatFormatting.YELLOW));
        }
        data.chargePadPos().ifPresent(gp -> {
            BlockPos cp = gp.pos();
            tooltipAdder.accept(Component.literal(String.format("Bound Charge Pad: (%d, %d, %d)",
                    cp.getX(), cp.getY(), cp.getZ())).withStyle(ChatFormatting.GREEN));
        });
    }
}
