package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.ChargeStationPlateBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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

/**
 * Deployable AIO Constructor Robot item.
 * - Shift-right-click an AIO Terminal Block to bind its home storage terminal.
 * - Right-click any surface to deploy {@link AioConstructorRobotEntity} with saved FE, tasks, and cargo.
 */
public class AioConstructorRobotItem extends Item {
    public AioConstructorRobotItem(Properties properties) {
        super(properties);
    }

    public static ConstructorRobotData getRobotData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.CONSTRUCTOR_ROBOT_DATA.get(), ConstructorRobotData.EMPTY);
    }

    public static void setRobotData(ItemStack stack, ConstructorRobotData data) {
        stack.set(ModDataComponents.CONSTRUCTOR_ROBOT_DATA.get(), data);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        BlockState clickedState = level.getBlockState(clickedPos);

        // Shift-right-click on an AIO Terminal Block binds the home terminal
        if (player != null && player.isShiftKeyDown() && clickedState.getBlock() instanceof TerminalBlock) {
            if (!level.isClientSide()) {
                String dim = level.dimension().identifier().toString();
                ConstructorRobotData updated = getRobotData(stack).withTerminal(clickedPos, dim);
                setRobotData(stack, updated);
                level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
                player.sendOverlayMessage(Component.translatable("aioterminalmod.message.robot.linked_terminal",
                        clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()).withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }

        // Shift-right-click on a Charge Station Plate / Charge Pad binds the home Charge Pad
        if (player != null && player.isShiftKeyDown() && clickedState.getBlock() instanceof ChargeStationPlateBlock) {
            if (!level.isClientSide()) {
                String dim = level.dimension().identifier().toString();
                ConstructorRobotData updated = getRobotData(stack).withChargePad(clickedPos, dim);
                setRobotData(stack, updated);
                level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.45F);
                Component msg = Component.translatable("aioterminalmod.message.robot.linked_charge_pad",
                        clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()).withStyle(ChatFormatting.GREEN);
                player.sendOverlayMessage(msg);
                player.sendSystemMessage(msg);
            }
            return InteractionResult.SUCCESS;
        }

        // Deploy entity on clicked face
        if (level instanceof ServerLevel serverLevel) {
            if (player != null && !player.getAbilities().instabuild) {
                int cap = com.cosmicchew.terminalmod.config.ServerConfig.getMaxDeployedDronesPerPlayer();
                int cur = countOwnedDrones(serverLevel, player.getUUID());
                if (cur >= cap) {
                    player.sendOverlayMessage(Component.literal("Drone limit reached (" + cur + "/" + cap + ") — Server Config")
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
            }
            BlockPos spawnPos = clickedPos.relative(context.getClickedFace());
            AioConstructorRobotEntity robot = new AioConstructorRobotEntity(ModEntities.AIO_CONSTRUCTOR_ROBOT.get(), serverLevel);
            robot.setPos(spawnPos.getX() + 0.5, spawnPos.getY() + 0.15, spawnPos.getZ() + 0.5);
            if (player != null) {
                robot.setYRot(player.getYRot());
                robot.setOwnerUUID(player.getUUID());
            }
            robot.loadFromData(getRobotData(stack));
            serverLevel.addFreshEntity(robot);
            serverLevel.playSound(null, spawnPos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.8F, 1.4F);

            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    public static int countOwnedDrones(ServerLevel level, java.util.UUID owner) {
        int count = 0;
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
            if (e instanceof AioConstructorRobotEntity r && owner.equals(r.getOwnerUUID())) {
                count++;
            } else if (e instanceof com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity d && owner.equals(d.getOwnerUUID())) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        ConstructorRobotData data = getRobotData(stack);
        if (data.powerCell().isPresent() && !data.powerCell().get().isEmpty()
                && data.powerCell().get().getItem() instanceof RobotPowerCellItem cellItem) {
            ItemStack cellStack = data.powerCell().get();
            int stored = RobotPowerCellItem.getStoredEnergy(cellStack);
            int max = cellItem.getTier().getMaxEnergy();
            tooltipAdder.accept(Component.literal("Power Cell: " + cellStack.getHoverName().getString())
                    .withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Battery: %,d / %,d FE",
                    stored, max)).withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Battery: %,d / %,d FE",
                    data.energy(), ConstructorRobotData.MAX_ENERGY)).withStyle(ChatFormatting.AQUA));
        }
        if (data.terminalPos().isPresent()) {
            BlockPos tp = data.terminalPos().get();
            tooltipAdder.accept(Component.literal(String.format("Linked Terminal: (%d, %d, %d)",
                    tp.getX(), tp.getY(), tp.getZ())).withStyle(ChatFormatting.GREEN));
        } else {
            tooltipAdder.accept(Component.literal("Shift-Right-Click an AIO Terminal Block to link")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (data.chargePadPos().isPresent()) {
            BlockPos cp = data.chargePadPos().get();
            tooltipAdder.accept(Component.literal(String.format("Linked Charge Pad: (%d, %d, %d)",
                    cp.getX(), cp.getY(), cp.getZ())).withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.literal("Shift-Right-Click a Charge Pad to bind")
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltipAdder.accept(Component.literal("Queued Tasks: " + data.tasks().size())
                .withStyle(ChatFormatting.GRAY));
    }
}
