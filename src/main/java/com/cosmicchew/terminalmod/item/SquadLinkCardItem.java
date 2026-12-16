package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.function.Consumer;

/**
 * Squad Link Card (Local RF or Cross-Dimensional Quantum Subspace) for the AIO Mek Suit Helmet
 * Tactical Bodycam module and AIO Tactical Table.
 * - Right-Click an allied Player, owned/allied AIO Mek Follower, or owned/allied Scout Drone to bind it.
 * - Shift-Right-Click air to auto-link nearby owned/allied AIO Mek Followers and Scout Drones.
 * - Shift-Right-Click while looking straight down to clear linked channels.
 * - Install into the Helmet's Squad Link Bay (Slot 8) at the AIO Workbench or into the AIO Tactical Table.
 */
public class SquadLinkCardItem extends Item {
    private final boolean dimensional;

    public SquadLinkCardItem(boolean dimensional, Properties properties) {
        super(properties);
        this.dimensional = dimensional;
    }

    public boolean isDimensional() {
        return dimensional;
    }

    public static BodycamLinkData getCardData(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SquadLinkCardItem card)) {
            return BodycamLinkData.EMPTY;
        }
        BodycamLinkData raw = stack.getOrDefault(ModDataComponents.BODYCAM_LINK_DATA.get(), BodycamLinkData.EMPTY);
        if (raw.dimensional() != card.isDimensional() || raw.cardInstalled()) {
            return raw.asStandaloneCard(card.isDimensional());
        }
        return raw;
    }

    public static void setCardData(ItemStack stack, BodycamLinkData data) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SquadLinkCardItem card)) return;
        BodycamLinkData normalized = (data != null ? data : BodycamLinkData.EMPTY).asStandaloneCard(card.isDimensional());
        stack.set(ModDataComponents.BODYCAM_LINK_DATA.get(), normalized);
    }

    public static String classifyEntityKind(LivingEntity entity) {
        if (entity instanceof Player) return "player";
        if (entity instanceof MekFollowerEntity) return "mek";
        if (entity instanceof AioSecurityDroneEntity) return "drone";
        return "invalid";
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (player == null || target == null) return InteractionResult.PASS;
        // Client-side pre-check avoids misleading interaction swing on invalid mobs
        if (player.level().isClientSide()) {
            if (target == player || !NetworkSecurityHelper.isValidSquadLinkEntityType(target)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) {
            if (target == sp || !NetworkSecurityHelper.isValidSquadLinkEntityType(target)) {
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.invalid_target")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            if (target instanceof ServerPlayer targetSp) {
                var consent = BodycamServerManager.requestBodycamConsent(sp, targetSp);
                if (consent != BodycamServerManager.ConsentRequestResult.ALREADY_AUTHORIZED) {
                    return InteractionResult.SUCCESS;
                }
            } else if (!NetworkSecurityHelper.canLinkBodycamTarget(sp, target)) {
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.link_denied")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            ItemStack held = sp.getItemInHand(hand);
            if (!(held.getItem() instanceof SquadLinkCardItem)) {
                return InteractionResult.PASS;
            }
            BodycamLinkData current = BodycamServerManager.pruneInvalidCardTargets(sp.level().getServer(), sp, getCardData(held));
            String dim = target.level().dimension().identifier().toString();
            BodycamLinkData.TargetEntry entry = new BodycamLinkData.TargetEntry(
                    target.getUUID(),
                    target.getDisplayName().getString(),
                    classifyEntityKind(target),
                    dim
            );
            BodycamLinkData updated = current.withAddedOrUpdatedTarget(entry);
            setCardData(held, updated);

            sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.45F);
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.linked_target",
                            entry.displayName(), updated.targets().size(), BodycamLinkData.MAX_TARGETS)
                    .withStyle(dimensional ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }

        BodycamLinkData rawCurrent = getCardData(stack);
        BodycamLinkData current = BodycamServerManager.pruneInvalidCardTargets(serverLevel.getServer(), sp, rawCurrent);
        if (!current.equals(rawCurrent)) {
            setCardData(stack, current);
        }
        if (sp.isShiftKeyDown()) {
            // Looking straight down while sneaking clears the card
            if (sp.getXRot() > 70.0F) {
                setCardData(stack, current.withClearedTargets());
                serverLevel.playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 0.75F);
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.cleared")
                        .withStyle(ChatFormatting.YELLOW));
                return InteractionResult.SUCCESS;
            }

            // Shift-Right-Click air: auto-link nearby owned/allied AIO Mek Followers and Scout Drones
            AABB box = sp.getBoundingBox().inflate(64.0);
            BodycamLinkData updated = current;
            int added = 0;
            String dim = serverLevel.dimension().identifier().toString();

            List<MekFollowerEntity> meks = serverLevel.getEntitiesOfClass(MekFollowerEntity.class, box,
                    m -> m.isAlive() && NetworkSecurityHelper.canLinkBodycamTarget(sp, m));
            for (MekFollowerEntity m : meks) {
                if (updated.targets().size() >= BodycamLinkData.MAX_TARGETS) break;
                boolean already = updated.targets().stream().anyMatch(t -> t.entityUuid().equals(m.getUUID()));
                updated = updated.withAddedOrUpdatedTarget(new BodycamLinkData.TargetEntry(
                        m.getUUID(), m.getDisplayName().getString(), "mek", dim));
                if (!already) added++;
            }

            List<AioSecurityDroneEntity> drones = serverLevel.getEntitiesOfClass(AioSecurityDroneEntity.class, box,
                    d -> d.isAlive() && NetworkSecurityHelper.canLinkBodycamTarget(sp, d));
            for (AioSecurityDroneEntity d : drones) {
                if (updated.targets().size() >= BodycamLinkData.MAX_TARGETS) break;
                boolean already = updated.targets().stream().anyMatch(t -> t.entityUuid().equals(d.getUUID()));
                updated = updated.withAddedOrUpdatedTarget(new BodycamLinkData.TargetEntry(
                        d.getUUID(), d.getDisplayName().getString(), "drone", dim));
                if (!already) added++;
            }

            setCardData(stack, updated);
            serverLevel.playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.3F);
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.squad_synced",
                            added, updated.targets().size(), BodycamLinkData.MAX_TARGETS)
                    .withStyle(dimensional ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA));
            return InteractionResult.SUCCESS;
        }

        // Plain right-click air: cycle active channel preview on card
        if (current.hasTargets()) {
            BodycamLinkData cycled = current.withCycledChannel(1);
            setCardData(stack, cycled);
            BodycamLinkData.TargetEntry active = cycled.getActiveTarget();
            if (active != null) {
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.card_channel",
                                cycled.activeIndex() + 1, cycled.targets().size(), active.displayName())
                        .withStyle(ChatFormatting.AQUA));
            }
        } else {
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.card_empty_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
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
        BodycamLinkData data = getCardData(stack);
        if (dimensional) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.dimensional_squad_link_card.tier")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.squad_link_card.tier")
                    .withStyle(ChatFormatting.AQUA));
        }

        if (data.hasTargets()) {
            tooltipAdder.accept(Component.literal("Linked Channels (" + data.targets().size() + "/" + BodycamLinkData.MAX_TARGETS + "):")
                    .withStyle(ChatFormatting.GRAY));
            for (int i = 0; i < data.targets().size(); i++) {
                BodycamLinkData.TargetEntry e = data.targets().get(i);
                boolean active = (i == data.activeIndex());
                tooltipAdder.accept(Component.literal((active ? " > " : " • ") + e.displayName() + " [" + e.entityKind().toUpperCase() + "]")
                        .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            }
        } else {
            tooltipAdder.accept(Component.literal("Linked Channels: None (0/" + BodycamLinkData.MAX_TARGETS + ")")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }

        tooltipAdder.accept(Component.literal("• Right-Click allied Player, Mek Follower, or Scout Drone to bind").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("• Shift+Right-Click air to auto-link nearby Mek Followers & Scout Drones").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("• Shift+Right-Click looking down to clear channels").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.literal("• Dock in AIO Mek Suit Helmet (Workbench) or AIO Tactical Table").withStyle(ChatFormatting.YELLOW));
    }
}
