package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Tiered FE-powered Mining Drill with tag-based harvest gating and optional 3x3 AOE mode (Ultimate tier).
 * Drills never break when out of FE; they refuse to mine blocks until recharged.
 */
public class MiningDrillItem extends Item {
    private static final ThreadLocal<Boolean> BREAKING_AOE = ThreadLocal.withInitial(() -> false);

    private final DrillTier tier;

    public MiningDrillItem(DrillTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public DrillTier getTier() {
        return tier;
    }

    public MiningDrillEnergyHandler getEnergyHandler(ItemAccess itemAccess) {
        return new MiningDrillEnergyHandler(itemAccess, tier);
    }

    public static int getStoredEnergy(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof MiningDrillItem)) return 0;
        return stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
    }

    public static void setStoredEnergy(ItemStack stack, int energy) {
        if (stack.isEmpty() || !(stack.getItem() instanceof MiningDrillItem drill)) return;
        int clamped = Math.max(0, Math.min(energy, drill.tier.getEnergyCapacity()));
        stack.set(ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static boolean hasPowerToMine(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof MiningDrillItem drill)) return false;
        return getStoredEnergy(stack) >= drill.tier.getFePerBlock();
    }

    public static boolean is3x3Enabled(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof MiningDrillItem drill) || !drill.tier.supports3x3()) {
            return false;
        }
        return stack.getOrDefault(ModDataComponents.DRILL_AOE_MODE.get(), false);
    }

    public static ItemStack createChargedStack(MiningDrillItem item) {
        ItemStack stack = new ItemStack(item);
        setStoredEnergy(stack, item.tier.getEnergyCapacity());
        return stack;
    }

    public boolean canHarvestBlock(BlockState state) {
        if (!state.requiresCorrectToolForDrops()) {
            return true;
        }
        boolean mineable = state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
        if (!mineable) return false;
        if (tier.getIncorrectForTag() != null && state.is(tier.getIncorrectForTag())) {
            return false;
        }
        return true;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        if (!hasPowerToMine(stack)) return false;
        return canHarvestBlock(state);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!hasPowerToMine(stack)) {
            return 0.0F;
        }
        boolean mineable = state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
        if (mineable && canHarvestBlock(state)) {
            return tier.getMiningSpeed();
        }
        return 1.0F;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (tier.supports3x3()) {
            if (!level.isClientSide()) {
                boolean next = !is3x3Enabled(stack);
                stack.set(ModDataComponents.DRILL_AOE_MODE.get(), next);
                player.sendOverlayMessage(Component.literal("Ultimate Drill Mode: ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(next ? "3x3 Area" : "1x1 Single")
                                .withStyle(next ? ChatFormatting.AQUA : ChatFormatting.WHITE, ChatFormatting.BOLD)));
            }
            return InteractionResult.SUCCESS;
        }
        return super.use(level, player, hand);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F) {
            boolean creative = owner instanceof Player p && p.getAbilities().instabuild;
            if (!creative) {
                int current = getStoredEnergy(stack);
                setStoredEnergy(stack, Math.max(0, current - tier.getFePerBlock()));
            }

            // Ultimate Drill 3x3 AOE mining (disabled while sneaking for precision)
            if (tier.supports3x3()
                    && is3x3Enabled(stack)
                    && !BREAKING_AOE.get()
                    && owner instanceof ServerPlayer sp
                    && !sp.isShiftKeyDown()) {
                BREAKING_AOE.set(true);
                try {
                    mine3x3Neighbors(stack, level, pos, sp, creative);
                } finally {
                    BREAKING_AOE.set(false);
                }
            }
        }
        return true;
    }

    private void mine3x3Neighbors(ItemStack stack, Level level, BlockPos center, ServerPlayer player, boolean creative) {
        Direction.Axis planeNormal;
        float pitch = player.getXRot();
        if (Math.abs(pitch) > 45.0F) {
            planeNormal = Direction.Axis.Y;
        } else {
            planeNormal = player.getDirection().getAxis();
        }

        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                if (!creative && !hasPowerToMine(stack)) return;

                BlockPos target = switch (planeNormal) {
                    case Y -> center.offset(a, 0, b);
                    case Z -> center.offset(a, b, 0);
                    case X -> center.offset(0, b, a);
                };

                BlockState targetState = level.getBlockState(target);
                if (targetState.isAir()) continue;
                float hardness = targetState.getDestroySpeed(level, target);
                if (hardness < 0.0F || hardness > 60.0F) continue;
                if (!canHarvestBlock(targetState)) continue;
                if (!FtbSecurityCompat.canInteractInClaim(player, target)) continue;

                player.gameMode.destroyBlock(target);
            }
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        int cap = Math.max(1, tier.getEnergyCapacity());
        return Math.round((float) Math.min(stored, cap) * 13.0F / (float) cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return hasPowerToMine(stack) ? tier.getBarColor() : 0xCC2222;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int stored = getStoredEnergy(stack);
        int cap = tier.getEnergyCapacity();
        double pct = cap > 0 ? (stored * 100.0) / cap : 0.0;

        tooltipAdder.accept(Component.literal("Tier " + tier.getTierLevel() + " — " + tier.getHarvestLabel())
                .withStyle(tier.getChatColor(), ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("Energy: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(Locale.US, "%,d / %,d FE (%.1f%%)", stored, cap, pct))
                        .withStyle(stored >= tier.getFePerBlock() ? ChatFormatting.AQUA : ChatFormatting.RED)));
        tooltipAdder.accept(Component.literal(String.format(Locale.US, "Cost: %,d FE/block | Speed: %.1f", tier.getFePerBlock(), tier.getMiningSpeed()))
                .withStyle(ChatFormatting.DARK_GRAY));

        if (tier.supports3x3()) {
            boolean aoe = is3x3Enabled(stack);
            tooltipAdder.accept(Component.literal("Mode: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(aoe ? "3x3 Area (Sneak for 1x1)" : "1x1 Single")
                            .withStyle(aoe ? ChatFormatting.GREEN : ChatFormatting.YELLOW))
                    .append(Component.literal(" [Right-Click to Toggle]").withStyle(ChatFormatting.DARK_GRAY)));
        }

        if (!hasPowerToMine(stack)) {
            tooltipAdder.accept(Component.literal("Out of Power — Recharge on a Charge Station Plate")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
