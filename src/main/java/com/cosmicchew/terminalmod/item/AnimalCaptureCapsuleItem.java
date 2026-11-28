package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import java.util.Locale;
import java.util.function.Consumer;

public class AnimalCaptureCapsuleItem extends Item {
    public AnimalCaptureCapsuleItem(Properties properties) {
        super(properties);
    }

    public static boolean hasAnimal(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AnimalCaptureCapsuleItem)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.contains("AnimalData") && tag.contains("AnimalType");
    }

    public static CompoundTag getAnimalTag(ItemStack stack) {
        if (!hasAnimal(stack)) return new CompoundTag();
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getCompound("AnimalData").orElse(new CompoundTag());
    }

    public static RanchAnimalType getAnimalType(ItemStack stack) {
        if (!hasAnimal(stack)) return null;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        String typeName = customData.copyTag().getStringOr("AnimalType", "");
        try {
            return RanchAnimalType.valueOf(typeName);
        } catch (Exception e) {
            return null;
        }
    }

    public static String getEntityType(ItemStack stack) {
        if (!hasAnimal(stack)) return "";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getStringOr("EntityType", "");
    }

    public static DyeColor getDyeColor(ItemStack stack) {
        if (!hasAnimal(stack)) return DyeColor.WHITE;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        String colorName = customData.copyTag().getStringOr("DyeColor", "white");
        return DyeColor.byName(colorName, DyeColor.WHITE);
    }

    public static String getFrogVariant(ItemStack stack) {
        if (!hasAnimal(stack)) return "temperate";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getStringOr("FrogVariant", "temperate");
    }

    public static boolean isGlowSquid(ItemStack stack) {
        if (!hasAnimal(stack)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getBooleanOr("IsGlowSquid", false);
    }

    public static String getAnimalDisplayName(ItemStack stack) {
        RanchAnimalType type = getAnimalType(stack);
        if (type == null) return "Unknown Animal";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return switch (type) {
            case COW -> "Cow";
            case SHEEP -> {
                String colorName = tag.getStringOr("DyeColor", "white");
                yield capitalize(colorName) + " Sheep";
            }
            case CHICKEN -> "Chicken";
            case BEE -> "Bee";
            case SQUID -> tag.getBooleanOr("IsGlowSquid", false) ? "Glow Squid" : "Squid";
            case FROG -> {
                String variant = tag.getStringOr("FrogVariant", "temperate");
                String vLabel = variant.toLowerCase(Locale.ROOT).contains("warm") ? "Warm"
                        : (variant.toLowerCase(Locale.ROOT).contains("cold") ? "Cold" : "Temperate");
                yield vLabel + " Frog";
            }
            case SNIFFER -> "Sniffer";
        };
    }

    public static boolean isSupportedAnimal(LivingEntity target) {
        if (target == null || target.isBaby()) return false;
        return (target instanceof Cow)
                || (target instanceof Sheep)
                || (target instanceof Chicken)
                || (target instanceof Bee)
                || (target instanceof Squid)
                || (target instanceof GlowSquid)
                || (target instanceof Frog)
                || (target instanceof Sniffer);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (isSupportedAnimal(target) && !hasAnimal(stack)) {
            if (!player.level().isClientSide()) {
                RanchAnimalType ranchType = RanchAnimalType.fromEntity(target);
                if (ranchType == null) return InteractionResult.PASS;

                TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.level().registryAccess());
                target.saveWithoutId(out);
                CompoundTag entityTag = out.buildResult();

                ItemStack filled = new ItemStack(ModItems.ANIMAL_CAPTURE_CAPSULE.get());
                CompoundTag tag = new CompoundTag();
                tag.put("AnimalData", entityTag);
                tag.putString("AnimalType", ranchType.name());
                tag.putString("EntityType", BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());

                if (target instanceof Sheep sheep) {
                    tag.putString("DyeColor", sheep.getColor().getName());
                } else if (target instanceof Frog frog) {
                    String vName = frog.getVariant().unwrapKey().map(k -> k.identifier().getPath()).orElse("temperate");
                    tag.putString("FrogVariant", vName);
                } else if (target instanceof GlowSquid) {
                    tag.putBoolean("IsGlowSquid", true);
                }

                filled.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

                player.level().playSound(null, target.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.2F);
                target.discard();

                if (stack.getCount() == 1) {
                    player.setItemInHand(hand, filled);
                } else {
                    stack.shrink(1);
                    if (!player.getInventory().add(filled)) {
                        player.drop(filled, false);
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown() && hasAnimal(stack)) {
            Level level = context.getLevel();
            if (!level.isClientSide()) {
                BlockPos spawnPos = context.getClickedPos().relative(context.getClickedFace());
                String entityTypeId = getEntityType(stack);
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(Identifier.tryParse(entityTypeId)).map(Holder::value).orElse(null);

                if (type == null) {
                    RanchAnimalType aType = getAnimalType(stack);
                    if (aType != null) {
                        type = switch (aType) {
                            case COW -> EntityType.COW;
                            case SHEEP -> EntityType.SHEEP;
                            case CHICKEN -> EntityType.CHICKEN;
                            case BEE -> EntityType.BEE;
                            case SQUID -> isGlowSquid(stack) ? EntityType.GLOW_SQUID : EntityType.SQUID;
                            case FROG -> EntityType.FROG;
                            case SNIFFER -> EntityType.SNIFFER;
                        };
                    }
                }

                if (type != null) {
                    Entity entity = type.create(level, EntitySpawnReason.TRIGGERED);
                    if (entity != null) {
                        CompoundTag aTag = getAnimalTag(stack);
                        ValueInput in = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), aTag);
                        entity.load(in);
                        entity.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5,
                                player.getYRot(), 0.0F);
                        level.addFreshEntity(entity);
                        level.playSound(null, spawnPos, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 1.0F, 0.8F);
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

        if (!hasAnimal(stack)) {
            tooltipAdder.accept(Component.literal("Animal Capture Capsule (Empty)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal("Right-click a supported adult animal to safely store it.").withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("• Supported: Cow, Sheep, Chicken, Bee, Squid, Frog, Sniffer").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            RanchAnimalType type = getAnimalType(stack);
            CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag tag = customData.copyTag();

            String name = getAnimalDisplayName(stack);
            tooltipAdder.accept(Component.literal("Animal Capture Capsule (" + name + ")").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

            if (type != null) {
                tooltipAdder.accept(Component.literal("  Species: " + type.getDisplayName()).withStyle(ChatFormatting.YELLOW));
                if (type == RanchAnimalType.SHEEP) {
                    String color = tag.getStringOr("DyeColor", "white");
                    tooltipAdder.accept(Component.literal("  Wool Color: " + capitalize(color)).withStyle(ChatFormatting.AQUA));
                } else if (type == RanchAnimalType.FROG) {
                    String variant = tag.getStringOr("FrogVariant", "temperate");
                    tooltipAdder.accept(Component.literal("  Variant: " + capitalize(variant)).withStyle(ChatFormatting.GREEN));
                } else if (type == RanchAnimalType.SQUID && tag.getBooleanOr("IsGlowSquid", false)) {
                    tooltipAdder.accept(Component.literal("  Type: Bioluminescent (Glow)").withStyle(ChatFormatting.AQUA));
                }
                tooltipAdder.accept(Component.literal("  Drops: " + type.getDropsDescription(tag)).withStyle(ChatFormatting.GREEN));
            }

            tooltipAdder.accept(Component.empty());
            tooltipAdder.accept(Component.literal("• Insert into Terminal Ranching bay to harvest drops.").withStyle(ChatFormatting.AQUA));
            tooltipAdder.accept(Component.literal("• Shift-Right-Click on ground to release animal.").withStyle(ChatFormatting.GRAY));
        }
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        return Character.toUpperCase(str.charAt(0)) + str.substring(1).toLowerCase(Locale.ROOT);
    }
}
