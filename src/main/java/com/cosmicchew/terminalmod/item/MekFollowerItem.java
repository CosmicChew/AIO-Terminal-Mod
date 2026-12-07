package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.ChargeStationPlateBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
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
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Deployable & recoverable Mind-Chip AIO Mek Follower Chassis item.
 */
public class MekFollowerItem extends Item {
    public MekFollowerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static MekFollowerData getFollowerData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.MEK_FOLLOWER_DATA.get(), MekFollowerData.EMPTY);
    }

    public static void setFollowerData(ItemStack stack, MekFollowerData data) {
        stack.set(ModDataComponents.MEK_FOLLOWER_DATA.get(), data);
    }

    public static int countActiveFollowers(ServerLevel level, UUID ownerUuid) {
        int count = 0;
        for (var entity : level.getAllEntities()) {
            if (entity instanceof MekFollowerEntity follower && ownerUuid.equals(follower.getOwnerUUID())) {
                count++;
            }
        }
        return count;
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
                setFollowerData(stack, getFollowerData(stack).withTerminal(clickedPos, dim));
                level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.linked_terminal",
                        clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()).withStyle(ChatFormatting.AQUA));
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
                    setFollowerData(stack, getFollowerData(stack).withChargePad(padPos));
                    level.playSound(null, clickedPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.45F);
                    Component msg = Component.literal("Bound Mek Follower to Charge Station Plate at "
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
                int cap = ServerConfig.getMaxActiveMekFollowersPerPlayer();
                int cur = countActiveFollowers(serverLevel, player.getUUID());
                if (cur >= cap) {
                    player.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.limit_reached", cur, cap)
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
            }

            BlockPos spawnPos = clickedPos.relative(context.getClickedFace());
            MekFollowerEntity follower = new MekFollowerEntity(ModEntities.MEK_FOLLOWER.get(), serverLevel);
            follower.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
            follower.setGuardAnchor(spawnPos);
            follower.loadFromData(getFollowerData(stack));
            if (player != null) {
                follower.setYRot(player.getYRot());
                if (follower.getOwnerUUID() == null) {
                    follower.setOwnerUUID(player.getUUID());
                }
            }
            if (stack.has(DataComponents.CUSTOM_NAME)) {
                follower.setCustomName(stack.getHoverName());
            }
            if (follower.getEnergy() <= 0 && player != null && player.isCreative()) {
                follower.receiveEnergy(follower.getMaxEnergy());
            }
            serverLevel.addFreshEntity(follower);
            serverLevel.playSound(null, spawnPos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.9F, 1.1F);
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
        MekFollowerData data = getFollowerData(stack);
        int maxE = ServerConfig.getMekFollowerBaseEnergyBuffer();
        tooltipAdder.accept(Component.literal(String.format(Locale.US, "Energy: %,d / %,d FE", data.energy(), maxE))
                .withStyle(ChatFormatting.AQUA));
        data.getInstalledChipType().ifPresentOrElse(
                chip -> tooltipAdder.accept(Component.literal("Mind-Chip: " + chip.getDisplayName()).withStyle(ChatFormatting.GOLD)),
                () -> tooltipAdder.accept(Component.literal("Mind-Chip: None Installed").withStyle(ChatFormatting.GRAY))
        );
        if (data.terminalPos().isPresent()) {
            BlockPos tp = data.terminalPos().get();
            tooltipAdder.accept(Component.literal(String.format("Linked Terminal: (%d, %d, %d)",
                    tp.getX(), tp.getY(), tp.getZ())).withStyle(ChatFormatting.GREEN));
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mek_follower.link_hint")
                    .withStyle(ChatFormatting.YELLOW));
        }
        data.chargePadPos().ifPresent(gp -> {
            BlockPos cp = gp.pos();
            tooltipAdder.accept(Component.literal(String.format("Bound Charge Pad: (%d, %d, %d)",
                    cp.getX(), cp.getY(), cp.getZ())).withStyle(ChatFormatting.GREEN));
        });
    }
}
