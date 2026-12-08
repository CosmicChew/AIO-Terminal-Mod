package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.entity.RazorSlashEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.init.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * High-tier FE-powered AIO Mek Sword:
 * - Deals 2x base Netherite Sword damage (16.0 total attack damage at -2.4 attack speed)
 * - Stores 10,000,000 FE and never breaks
 * - Accepts 7 modular Sword Enchantment Chips in the AIO Workbench
 * - Right-click fires a piercing red crescent Razor Slash projectile
 */
public class AioMekSwordItem extends Item {
    public static final int MAX_ENERGY = 10_000_000;
    public static final int MAX_CHARGE_RATE = 500_000;
    public static final int MELEE_FE_COST = 100;
    public static final int RAZOR_SLASH_FE_COST = 2_500;
    public static final int RAZOR_SLASH_COOLDOWN_TICKS = 12;
    public static final float BASE_TOTAL_DAMAGE = 16.0F;

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return EnergyChargeHelper.shouldReequip(oldStack, newStack, slotChanged);
    }

    /**
     * ToolMaterial with +11.0F attack damage bonus; combined with +4.0F sword bonus and 1.0F base
     * yields 16.0F total attack damage (2x Netherite Sword's 8.0F).
     */
    public static final ToolMaterial AIO_MEK_SWORD_MATERIAL = new ToolMaterial(
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            2031,
            10.0F,
            11.0F,
            1,
            ModTags.Items.commonItemTag("plates/titanium")
    );

    public AioMekSwordItem(Properties properties) {
        super(properties);
    }

    public AioMekSwordEnergyHandler getEnergyHandler(ItemAccess access) {
        return new AioMekSwordEnergyHandler(access);
    }

    public static int getStoredEnergy(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return 0;
        return stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
    }

    public static void setStoredEnergy(ItemStack stack, int energy) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return;
        int clamped = Math.max(0, Math.min(energy, MAX_ENERGY));
        stack.set(ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static int consumeEnergy(ItemStack stack, int amount) {
        if (amount <= 0 || stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return 0;
        int current = getStoredEnergy(stack);
        int taken = Math.min(amount, current);
        if (taken > 0) {
            setStoredEnergy(stack, current - taken);
        }
        return taken;
    }

    public static ItemStack createChargedStack(Item item) {
        ItemStack stack = new ItemStack(item);
        setStoredEnergy(stack, MAX_ENERGY);
        return stack;
    }

    public static MekSwordModuleData getModuleData(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return MekSwordModuleData.EMPTY;
        return stack.getOrDefault(ModDataComponents.MEK_SWORD_MODULES.get(), MekSwordModuleData.EMPTY);
    }

    public static void setModuleData(ItemStack stack, MekSwordModuleData data, HolderLookup.Provider registries) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return;
        MekSwordModuleData safe = data != null ? data : MekSwordModuleData.EMPTY;
        stack.set(ModDataComponents.MEK_SWORD_MODULES.get(), safe);
        syncEnchantments(stack, safe, registries);
    }

    public static void syncEnchantments(ItemStack stack, MekSwordModuleData data, HolderLookup.Provider registries) {
        Optional<? extends HolderLookup.RegistryLookup<Enchantment>> enchLookupOpt = registries.lookup(Registries.ENCHANTMENT);
        if (enchLookupOpt.isEmpty()) return;
        HolderLookup.RegistryLookup<Enchantment> enchLookup = enchLookupOpt.get();

        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (SwordEnchantModule mod : SwordEnchantModule.ALL) {
            int level = data.getLevel(mod);
            if (level > 0) {
                Optional<Holder.Reference<Enchantment>> holder = enchLookup.get(mod.getEnchantmentKey());
                holder.ifPresent(h -> mutable.set(h, level));
            }
        }
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!(attacker instanceof Player player && player.getAbilities().instabuild)) {
            consumeEnergy(stack, MELEE_FE_COST);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            boolean creative = player.getAbilities().instabuild;
            if (!creative && getStoredEnergy(stack) < RAZOR_SLASH_FE_COST) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.2F);
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.aio_mek_sword.low_energy", RAZOR_SLASH_FE_COST)
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            if (!triggerAioSwordSpecial(level, player, hand, stack, null)) {
                return InteractionResult.FAIL;
            }
            player.getCooldowns().addCooldown(stack, RAZOR_SLASH_COOLDOWN_TICKS);
        }

        return InteractionResult.SUCCESS;
    }

    /**
     * Fires the AIO Mek Sword's Razor Slash special ability for either a {@link Player}
     * or a non-player {@link LivingEntity} (such as {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}).
     */
    public static boolean triggerAioSwordSpecial(Level level, LivingEntity user, InteractionHand hand,
                                                  ItemStack stack, @org.jetbrains.annotations.Nullable LivingEntity target) {
        if (level.isClientSide() || stack.isEmpty() || !(stack.getItem() instanceof AioMekSwordItem)) return false;

        boolean creative = user instanceof Player p && p.getAbilities().instabuild;
        if (!creative) {
            if (getStoredEnergy(stack) >= RAZOR_SLASH_FE_COST) {
                consumeEnergy(stack, RAZOR_SLASH_FE_COST);
            } else if (user instanceof com.cosmicchew.terminalmod.entity.MekFollowerEntity mek
                    && mek.getEnergy() >= RAZOR_SLASH_FE_COST) {
                mek.consumeSpecialEnergy(RAZOR_SLASH_FE_COST);
            } else {
                return false;
            }
        }

        Vec3 eye = user.getEyePosition();
        Vec3 look = (target != null)
                ? target.getEyePosition().subtract(eye).normalize()
                : user.getLookAngle().normalize();
        Vec3 spawnPos = eye.add(look.scale(1.1)).subtract(0.0, 0.12, 0.0);

        RazorSlashEntity slash = new RazorSlashEntity(ModEntities.RAZOR_SLASH.get(), level);
        slash.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        float rollAngle = ((user.tickCount % 2 == 0) ? 28.0F : -28.0F) + (level.getRandom().nextFloat() - 0.5F) * 14.0F;
        slash.configure(user, look, BASE_TOTAL_DAMAGE, getModuleData(stack), rollAngle);
        level.addFreshEntity(slash);

        SoundSource src = user instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL;
        level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, src, 0.9F, 1.35F);
        level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.TRIDENT_THROW.value(), src, 0.55F, 1.65F);
        user.swing(hand, true);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        return Math.round((float) Math.min(stored, MAX_ENERGY) * 13.0F / (float) MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        float pct = (float) stored / (float) MAX_ENERGY;
        if (pct > 0.5F) return 0x00E5FF;
        if (pct > 0.15F) return 0xFFD43B;
        return 0xCC2929;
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
        double pct = (stored * 100.0) / MAX_ENERGY;

        tooltipAdder.accept(Component.literal("Energy: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(Locale.US, "%,d / %,d FE (%.1f%%)", stored, MAX_ENERGY, pct))
                        .withStyle(stored > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)));

        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.aio_mek_sword.razor_slash", RAZOR_SLASH_FE_COST)
                .withStyle(ChatFormatting.RED));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.aio_mek_sword.unbreakable")
                .withStyle(ChatFormatting.DARK_GRAY));

        MekSwordModuleData modules = getModuleData(stack);
        if (!modules.isEmpty()) {
            tooltipAdder.accept(Component.literal("Installed Sword Modules (" + modules.installedCount() + "):")
                    .withStyle(ChatFormatting.AQUA));
            for (SwordEnchantModule mod : SwordEnchantModule.ALL) {
                int lvl = modules.getLevel(mod);
                if (lvl > 0) {
                    tooltipAdder.accept(Component.literal("  • " + mod.getShortName() + " " + SwordEnchantModule.toRoman(lvl))
                            .withStyle(mod.getChatColor()));
                }
            }
        } else {
            tooltipAdder.accept(Component.literal("• Module Slots: 0 Installed (Use AIO Workbench)")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
