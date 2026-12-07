package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Scanner Gun: Scans entities and blocks to train Mind-Chip Knowledge from 0/50 up to 50/50.
 * Enforces a per-target cooldown so players cannot cheese knowledge on a single mob/block.
 */
public class ScannerGunItem extends Item {
    private static final TagKey<Block> C_ORES_TAG =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    private static final DustParticleOptions SCAN_CYAN = new DustParticleOptions(0xFF00E5FF, 0.9F);
    private static final long TARGET_COOLDOWN_MS = 60_000L;

    private static final Map<UUID, Map<String, Long>> RECENT_SCANS = new ConcurrentHashMap<>();

    public ScannerGunItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;

        ItemStack chipStack = findTargetMindChip(player, target);
        if (chipStack.isEmpty() || !(chipStack.getItem() instanceof MindChipItem chipItem)) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.no_chip")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        MindChipType type = chipItem.getChipType();
        boolean valid = switch (type) {
            case COMBAT, SENTRY -> (target instanceof Monster || target instanceof Enemy || target instanceof MekFollowerEntity);
            case MEDIC, LOGISTICS -> true;
            case MINER -> target instanceof MekFollowerEntity;
        };
        if (!valid) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.invalid_target",
                    type.getDisplayName()).withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        String targetKey = "entity:" + target.getUUID();
        return applyScan(serverLevel, player, chipStack, chipItem, targetKey,
                target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;

        BlockPos pos = context.getClickedPos();
        BlockState state = serverLevel.getBlockState(pos);
        ItemStack chipStack = findTargetMindChip(player, null);
        if (chipStack.isEmpty() || !(chipStack.getItem() instanceof MindChipItem chipItem)) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.no_chip")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        MindChipType type = chipItem.getChipType();
        boolean valid = switch (type) {
            case MINER -> state.is(C_ORES_TAG) || state.getDestroySpeed(serverLevel, pos) > 0.0F;
            case LOGISTICS, MEDIC -> serverLevel.getBlockEntity(pos) != null || state.is(C_ORES_TAG);
            case COMBAT, SENTRY -> false;
        };
        if (!valid) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.invalid_target",
                    type.getDisplayName()).withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        String targetKey = "block:" + serverLevel.dimension().identifier() + ":" + pos.asLong();
        return applyScan(serverLevel, player, chipStack, chipItem, targetKey,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private InteractionResult applyScan(ServerLevel level, Player player, ItemStack chipStack, MindChipItem chipItem,
                                        String targetKey, double px, double py, double pz) {
        MindChipData data = MindChipItem.getChipData(chipStack);
        if (data.knowledge() >= MindChipData.MAX_KNOWLEDGE) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.maxed",
                    chipItem.getChipType().getDisplayName()).withStyle(ChatFormatting.GREEN));
            return InteractionResult.SUCCESS;
        }

        long now = System.currentTimeMillis();
        Map<String, Long> history = RECENT_SCANS.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
        Long last = history.get(targetKey);
        if (last != null && now - last < TARGET_COOLDOWN_MS) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.cooldown")
                    .withStyle(ChatFormatting.GOLD));
            return InteractionResult.FAIL;
        }
        if (history.size() > 256) history.clear();
        history.put(targetKey, now);

        int nextKnowledge = Math.min(MindChipData.MAX_KNOWLEDGE, data.knowledge() + 1);
        MindChipItem.setChipData(chipStack, data.withKnowledge(nextKnowledge));
        level.sendParticles(SCAN_CYAN, px, py, pz, 8, 0.25, 0.25, 0.25, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.4F);
        player.sendOverlayMessage(Component.translatable("message.aioterminalmod.scanner_gun.scanned",
                        chipItem.getChipType().getDisplayName(), nextKnowledge, MindChipData.MAX_KNOWLEDGE)
                .withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }

    private static ItemStack findTargetMindChip(Player player, @Nullable LivingEntity target) {
        if (target instanceof MekFollowerEntity follower && follower.isAlliedEntity(player)) {
            ItemStack slotted = follower.getFollowerInventory().getItem(MekFollowerEntity.SLOT_MIND_CHIP);
            if (!slotted.isEmpty() && slotted.getItem() instanceof MindChipItem) return slotted;
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && offhand.getItem() instanceof MindChipItem) return offhand;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.getItem() instanceof MindChipItem) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.scanner_gun.line1")
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.scanner_gun.line2")
                .withStyle(ChatFormatting.GRAY));
    }
}
