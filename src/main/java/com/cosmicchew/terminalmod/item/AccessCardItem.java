package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.security.AccessRole;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class AccessCardItem extends Item {
    public static final String TAG_BOUND_UUID = "BoundUUID";
    public static final String TAG_BOUND_NAME = "BoundName";
    public static final String TAG_ACCESS_ROLE = "AccessRole";

    public AccessCardItem(Properties properties) {
        super(properties);
    }

    public static boolean isBound(ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return false;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return false;
        CompoundTag tag = customData.copyTag();
        return tag.contains(TAG_BOUND_UUID) && !tag.getString(TAG_BOUND_UUID).orElse("").isEmpty();
    }

    public static UUID getBoundUUID(ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return null;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return null;
        CompoundTag tag = customData.copyTag();
        String uuidStr = tag.getString(TAG_BOUND_UUID).orElse("");
        if (uuidStr.isEmpty()) return null;
        try {
            return UUID.fromString(uuidStr);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String getBoundName(ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return "";
        CompoundTag tag = customData.copyTag();
        return tag.getString(TAG_BOUND_NAME).orElse("");
    }

    public static AccessRole getRole(ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return AccessRole.FULL_ACCESS;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return AccessRole.FULL_ACCESS;
        CompoundTag tag = customData.copyTag();
        int roleId = tag.getIntOr(TAG_ACCESS_ROLE, AccessRole.FULL_ACCESS.getId());
        return AccessRole.byId(roleId);
    }

    public static void setRole(ItemStack stack, AccessRole role) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putInt(TAG_ACCESS_ROLE, role.getId());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void bind(ItemStack stack, UUID uuid, String name) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putString(TAG_BOUND_UUID, uuid.toString());
        tag.putString(TAG_BOUND_NAME, name);
        if (!tag.contains(TAG_ACCESS_ROLE)) {
            tag.putInt(TAG_ACCESS_ROLE, AccessRole.FULL_ACCESS.getId());
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            // Cycle role: READ_ONLY -> DEPOSIT_ONLY -> FULL_ACCESS -> READ_ONLY
            AccessRole currentRole = getRole(stack);
            AccessRole nextRole = currentRole.nextCardRole();
            setRole(stack, nextRole);

            if (!level.isClientSide()) {
                player.sendOverlayMessage(
                        Component.literal("Access Card Role: ").withStyle(ChatFormatting.GRAY)
                                .append(nextRole.getFormattedComponent())
                );
            }
            level.playSound(player, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_BUTTON_CLICK, SoundSource.PLAYERS, 0.6F, 1.2F);
            return InteractionResult.SUCCESS;
        } else {
            // Bind to self
            bind(stack, player.getUUID(), player.getName().getString());
            AccessRole role = getRole(stack);

            if (!level.isClientSide()) {
                player.sendOverlayMessage(
                        Component.literal("Access Card bound to: ").withStyle(ChatFormatting.GREEN)
                                .append(Component.literal(player.getName().getString()).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                                .append(Component.literal(" [").withStyle(ChatFormatting.GRAY))
                                .append(role.getFormattedComponent())
                                .append(Component.literal("]").withStyle(ChatFormatting.GRAY))
                );
            }
            level.playSound(player, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.5F);
            return InteractionResult.SUCCESS;
        }
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Player targetPlayer) {
            bind(stack, targetPlayer.getUUID(), targetPlayer.getName().getString());
            AccessRole role = getRole(stack);

            if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(
                        Component.literal("Access Card bound to: ").withStyle(ChatFormatting.GREEN)
                                .append(Component.literal(targetPlayer.getName().getString()).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                                .append(Component.literal(" [").withStyle(ChatFormatting.GRAY))
                                .append(role.getFormattedComponent())
                                .append(Component.literal("]").withStyle(ChatFormatting.GRAY))
                );
                if (targetPlayer instanceof ServerPlayer targetSp && !sp.getUUID().equals(targetSp.getUUID())
                        && !com.cosmicchew.terminalmod.security.BodycamConsentSavedData.isAuthorized(
                        sp.level().getServer(), targetSp.getUUID(), sp.getUUID())) {
                    BodycamServerManager.requestBodycamConsent(sp, targetSp);
                }
            }
            player.level().playSound(player, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.5F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.tagline").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        if (isBound(stack)) {
            String name = getBoundName(stack);
            tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.bound", name).withStyle(ChatFormatting.GREEN));
        } else {
            tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.unbound").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }

        AccessRole role = getRole(stack);
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.role", role.getLabel()).withStyle(role.getColor()));

        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.hint_self").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.hint_player").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.hint_cycle").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.access_card.hint_terminal").withStyle(ChatFormatting.AQUA));
    }
}
