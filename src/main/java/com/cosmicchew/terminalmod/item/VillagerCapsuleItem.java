package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.function.Consumer;

public class VillagerCapsuleItem extends Item {
    public VillagerCapsuleItem(Properties properties) {
        super(properties);
    }

    public static boolean hasVillager(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof VillagerCapsuleItem)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.contains("VillagerData");
    }

    public static CompoundTag getVillagerTag(ItemStack stack) {
        if (!hasVillager(stack)) return new CompoundTag();
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getCompound("VillagerData").orElse(new CompoundTag());
    }

    public static void setVillagerTag(ItemStack stack, CompoundTag villagerData, String profession, int level, int xp) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.put("VillagerData", villagerData);
        tag.putString("Profession", profession);
        tag.putInt("Level", level);
        tag.putInt("XP", xp);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static String getProfession(ItemStack stack) {
        if (!hasVillager(stack)) return "";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getStringOr("Profession", "Villager");
    }

    public static int getLevel(ItemStack stack) {
        if (!hasVillager(stack)) return 1;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getIntOr("Level", 1);
    }

    public static boolean isPiglin(ItemStack stack) {
        if (!hasVillager(stack)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getStringOr("EntityType", "villager").equalsIgnoreCase("piglin");
    }

    public static boolean matchesProfession(ItemStack stack, String requiredProfession) {
        if (!hasVillager(stack) || isPiglin(stack)) return false;
        String prof = getProfession(stack);
        return prof.equalsIgnoreCase(requiredProfession);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Villager villager && !villager.isBaby()) {
            if (!hasVillager(stack)) {
                if (!player.level().isClientSide()) {
                    TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.level().registryAccess());
                    villager.saveWithoutId(out);
                    CompoundTag vTag = out.buildResult();

                    VillagerData data = villager.getVillagerData();
                    String prof = data.profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("unemployed");
                    int lvl = data.level();
                    int xp = villager.getVillagerXp();

                    ItemStack filled = new ItemStack(ModItems.VILLAGER_CAPSULE.get());
                    setVillagerTag(filled, vTag, prof, lvl, xp);

                    player.level().playSound(null, villager.blockPosition(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.2F);
                    villager.discard();
                    player.setItemInHand(hand, filled);
                }
                return InteractionResult.SUCCESS;
            }
        } else if (target instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin && !piglin.isBaby()) {
            if (!hasVillager(stack)) {
                if (!player.level().isClientSide()) {
                    TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.level().registryAccess());
                    piglin.saveWithoutId(out);
                    CompoundTag pTag = out.buildResult();

                    ItemStack filled = new ItemStack(ModItems.VILLAGER_CAPSULE.get());
                    setVillagerTag(filled, pTag, "Piglin Barterer", 1, 0);
                    CustomData customData = filled.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
                    CompoundTag tag = customData.copyTag();
                    tag.putString("EntityType", "piglin");
                    filled.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

                    player.level().playSound(null, piglin.blockPosition(), SoundEvents.PIGLIN_ADMIRING_ITEM, SoundSource.PLAYERS, 1.0F, 1.0F);
                    piglin.discard();
                    player.setItemInHand(hand, filled);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        if (hasVillager(stack)) {
            Level level = context.getLevel();
            if (!level.isClientSide()) {
                BlockPos spawnPos = context.getClickedPos().relative(context.getClickedFace());
                CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
                boolean isPiglin = customData.copyTag().getStringOr("EntityType", "villager").equals("piglin");

                if (isPiglin) {
                    net.minecraft.world.entity.monster.piglin.Piglin piglin = EntityType.PIGLIN.create(level, EntitySpawnReason.TRIGGERED);
                    if (piglin != null) {
                        CompoundTag vTag = getVillagerTag(stack);
                        ValueInput in = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), vTag);
                        piglin.load(in);
                        piglin.snapTo(spawnPos, context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F, 0.0F);
                        level.addFreshEntity(piglin);
                        level.playSound(null, spawnPos, SoundEvents.PIGLIN_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                        stack.remove(DataComponents.CUSTOM_DATA);
                    }
                } else {
                    Villager villager = EntityType.VILLAGER.create(level, EntitySpawnReason.TRIGGERED);
                    if (villager != null) {
                        CompoundTag vTag = getVillagerTag(stack);
                        ValueInput in = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), vTag);
                        villager.load(in);
                        villager.snapTo(spawnPos, context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F, 0.0F);
                        level.addFreshEntity(villager);
                        level.playSound(null, spawnPos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
                        stack.remove(DataComponents.CUSTOM_DATA);
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        if (!hasVillager(stack)) {
            tooltipAdder.accept(Component.literal("Villager Capsule (Empty)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal("Right-click a Villager or Piglin to safely store them in the capsule.").withStyle(ChatFormatting.GRAY));
        } else {
            CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag tag = customData.copyTag();
            boolean isPiglin = tag.getStringOr("EntityType", "villager").equals("piglin");

            if (isPiglin) {
                tooltipAdder.accept(Component.literal("Villager Capsule (Piglin Barterer)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltipAdder.accept(Component.literal("  Species: Piglin").withStyle(ChatFormatting.YELLOW));
                tooltipAdder.accept(Component.literal("  Specialty: Nether Bartering").withStyle(ChatFormatting.GREEN));
                tooltipAdder.accept(Component.empty());
                tooltipAdder.accept(Component.literal("• Place into Terminal Stall #14 to barter with Gold!").withStyle(ChatFormatting.AQUA));
                tooltipAdder.accept(Component.literal("• Right-click ground to release Piglin into the world.").withStyle(ChatFormatting.GRAY));
            } else {
                String prof = tag.getStringOr("Profession", "Villager");
                int lvl = tag.getIntOr("Level", 1);
                int xp = tag.getIntOr("XP", 0);

                tooltipAdder.accept(Component.literal("Villager Capsule (Occupied)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltipAdder.accept(Component.literal("  Profession: " + capitalize(prof)).withStyle(ChatFormatting.GREEN));
                tooltipAdder.accept(Component.literal("  Level: " + lvl + " (" + getLevelTitle(lvl) + ")").withStyle(ChatFormatting.YELLOW));
                tooltipAdder.accept(Component.literal("  XP: " + xp).withStyle(ChatFormatting.DARK_GREEN));
                tooltipAdder.accept(Component.empty());
                tooltipAdder.accept(Component.literal("• Place into Terminal Trading Hall to trade remotely!").withStyle(ChatFormatting.AQUA));
                tooltipAdder.accept(Component.literal("• Right-click ground to release villager into the world.").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "None";
        return Character.toUpperCase(str.charAt(0)) + str.substring(1).toLowerCase();
    }

    public static String getLevelTitle(int level) {
        return switch (level) {
            case 1 -> "Novice";
            case 2 -> "Apprentice";
            case 3 -> "Journeyman";
            case 4 -> "Expert";
            case 5 -> "Master";
            default -> "Level " + level;
        };
    }
}
