package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.AioMekSwordItem;
import com.cosmicchew.terminalmod.item.EnergyChargeHelper;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.item.MekFollowerData;
import com.cosmicchew.terminalmod.item.MekFollowerItem;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.cosmicchew.terminalmod.menu.MekFollowerMenu;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import com.cosmicchew.terminalmod.network.MekCalloutPayload;
import com.cosmicchew.terminalmod.network.SonarPulseResultPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Mind-Chip AIO Mek Follower:
 * Bipedal humanoid companion programmable via swappable Mind-Chips (Combat, Miner, Logistics, Medic, Sentry),
 * equipped with 4 armor slots, mainhand/offhand, Power Cell slot, and 18-slot cargo pack.
 */
public class MekFollowerEntity extends PathfinderMob implements MenuProvider {
    public static final int SLOT_BOOTS = 0;
    public static final int SLOT_LEGS = 1;
    public static final int SLOT_CHEST = 2;
    public static final int SLOT_HEAD = 3;
    public static final int SLOT_MAINHAND = 4;
    public static final int SLOT_OFFHAND = 5;
    public static final int SLOT_MIND_CHIP = 6;
    public static final int SLOT_POWER_CELL = 7;
    public static final int CARGO_START = 8;
    public static final int INVENTORY_SIZE = MekFollowerData.INVENTORY_SIZE; // 26

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_FOLLOWING = 2;
    public static final int STATUS_LOW_BATTERY = 3;
    public static final int STATUS_CHARGING = 4;
    public static final int STATUS_DISABLED = 5;
    public static final int STATUS_NO_MIND_CHIP = 6;

    private static final TagKey<Block> C_ORES_TAG =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    private static final DustParticleOptions CYAN_SPARK = new DustParticleOptions(0xFF00E5FF, 0.85F);

    private static final EntityDataAccessor<Integer> DATA_STATUS =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ENERGY =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_ENERGY =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COMMAND_MODE =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MIND_CHIP_TYPE =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PVP_GUARD =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CHIP_COMPLETED =
            SynchedEntityData.defineId(MekFollowerEntity.class, EntityDataSerializers.BOOLEAN);

    private final SimpleContainer inventory = new SimpleContainer(INVENTORY_SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!level().isClientSide()) {
                syncEquipmentFromInventory();
                syncDataToClient();
            }
        }
    };

    private int energy = 0;
    private int status = STATUS_IDLE;
    private MekFollowerCommandMode commandMode = MekFollowerCommandMode.FOLLOW;
    private boolean pvpGuard = false;
    private boolean disabled = false;
    @Nullable private UUID ownerUUID = null;
    @Nullable private BlockPos linkedTerminalPos = null;
    @Nullable private String linkedTerminalDim = null;
    private BlockPos guardAnchor = BlockPos.ZERO;
    @Nullable private BlockPos targetChargerPos = null;
    @Nullable private BlockPos boundChargerPos = null;
    @Nullable private net.minecraft.world.phys.Vec3 cachedFormationTarget = null;
    private int jumpCooldown = 0;
    private int actionCooldown = 0;
    private int aioSwordSpecialCooldown = 0;
    private int taskTimer = 0;
    private boolean syncingEquipment = false;

    // Session Sortie Counters & Callout Cooldowns
    private int statKills = 0;
    private int statDamageDealt = 0;
    private int statDamageTaken = 0;
    private int statBlocksMined = 0;
    private int statItemsRestocked = 0;
    private int statStimsApplied = 0;
    private long statFeConsumed = 0L;
    private final long[] lastCalloutMs = new long[MekCalloutPayload.Category.values().length];
    private final java.util.Map<UUID, Long> unreachableTargetCooldowns = new java.util.HashMap<>();
    @Nullable private UUID activeTargetUuid = null;
    private int targetLosLostTicks = 0;
    private int targetPathCheckTicks = 0;
    @Nullable private UUID droneRelayedThreatUuid = null;
    private long droneRelayedThreatExpiresAt = 0L;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return energy;
        }

        @Override
        public long getCapacityAsLong() {
            return getMaxEnergy();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            int maxE = getMaxEnergy();
            if (amount <= 0 || energy >= maxE) return 0;
            int toInsert = Math.min(amount, maxE - energy);
            new RootCommitJournal(() -> receiveEnergy(toInsert)).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private final ResourceHandler<ItemResource> itemResourceHandler = VanillaContainerWrapper.of(inventory);

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy;
                case 1 -> getMaxEnergy();
                case 2 -> status;
                case 3 -> commandMode.getIndex();
                case 4 -> getInstalledChipOrdinal();
                case 5 -> pvpGuard ? 1 : 0;
                case 6 -> linkedTerminalPos != null ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 7;
        }
    };

    public MekFollowerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.moveControl = new AmphibiousMekMoveControl(this);
        this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0.0F);
        this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER_BORDER, 0.0F);
        this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.LAVA, -1.0F);
        this.setPersistenceRequired();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0F);
        }
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation nav =
                new net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation(this, level);
        nav.setCanFloat(false);
        return nav;
    }

    private static final net.minecraft.world.entity.EntityDimensions SWIMMING_DIMENSIONS =
            net.minecraft.world.entity.EntityDimensions.scalable(0.6F, 0.6F);

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        if (pose == net.minecraft.world.entity.Pose.SWIMMING) {
            return SWIMMING_DIMENSIONS;
        }
        return super.getDefaultDimensions(pose);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATUS, STATUS_IDLE);
        builder.define(DATA_ENERGY, 0);
        builder.define(DATA_MAX_ENERGY, 500_000);
        builder.define(DATA_COMMAND_MODE, 0);
        builder.define(DATA_MIND_CHIP_TYPE, -1);
        builder.define(DATA_PVP_GUARD, false);
        builder.define(DATA_CHIP_COMPLETED, false);
    }

    // --- Accessors ---

    public SimpleContainer getFollowerInventory() { return inventory; }
    public ContainerData getMenuData() { return menuData; }
    public EnergyHandler getEnergyHandler() { return energyHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler() { return itemResourceHandler; }

    public int getEnergy() {
        return level().isClientSide() ? entityData.get(DATA_ENERGY) : energy;
    }

    public int getMaxEnergy() {
        if (level().isClientSide()) return Math.max(1, entityData.get(DATA_MAX_ENERGY));
        int base = ServerConfig.getMekFollowerBaseEnergyBuffer();
        ItemStack cell = inventory.getItem(SLOT_POWER_CELL);
        if (RobotPowerCellItem.isPowerCell(cell)) {
            base += RobotPowerCellItem.getMaxEnergy(cell);
        }
        return Math.max(1, base);
    }

    public int getMaxChargeIntake() {
        return Math.max(0, getMaxEnergy() - energy);
    }

    public int getStatus() {
        return level().isClientSide() ? entityData.get(DATA_STATUS) : status;
    }

    public MekFollowerCommandMode getCommandMode() {
        return level().isClientSide()
                ? MekFollowerCommandMode.byIndex(entityData.get(DATA_COMMAND_MODE))
                : commandMode;
    }

    public void setCommandMode(MekFollowerCommandMode mode) {
        if (!level().isClientSide() && !hasCompletedMindChip() && mode != MekFollowerCommandMode.HOLD) {
            mode = MekFollowerCommandMode.HOLD;
            this.status = STATUS_NO_MIND_CHIP;
            this.setTarget(null);
            this.getNavigation().stop();
        }
        this.commandMode = mode;
        if (mode == MekFollowerCommandMode.HOLD || mode == MekFollowerCommandMode.GUARD) {
            this.guardAnchor = this.blockPosition();
        }
        if (!level().isClientSide()) {
            entityData.set(DATA_COMMAND_MODE, mode.getIndex());
        }
    }

    /**
     * Authoritative check: true only when a valid Mind-Chip with 100% Scanner Gun knowledge (50/50)
     * is installed in {@link #SLOT_MIND_CHIP}.
     */
    public boolean hasCompletedMindChip() {
        if (level().isClientSide()) {
            return entityData.get(DATA_CHIP_COMPLETED);
        }
        ItemStack chip = inventory.getItem(SLOT_MIND_CHIP);
        if (chip.isEmpty() || !(chip.getItem() instanceof MindChipItem)) return false;
        return MindChipItem.getChipData(chip).knowledge() >= MindChipData.MAX_KNOWLEDGE;
    }

    public boolean isPvpGuard() {
        return level().isClientSide() ? entityData.get(DATA_PVP_GUARD) : pvpGuard;
    }

    public void setPvpGuard(boolean pvpGuard) {
        this.pvpGuard = pvpGuard;
        if (!level().isClientSide()) {
            entityData.set(DATA_PVP_GUARD, pvpGuard);
        }
    }

    @Nullable
    public MindChipType getInstalledMindChip() {
        if (level().isClientSide()) {
            return MindChipType.byIndex(entityData.get(DATA_MIND_CHIP_TYPE));
        }
        ItemStack chip = inventory.getItem(SLOT_MIND_CHIP);
        return (!chip.isEmpty() && chip.getItem() instanceof MindChipItem item) ? item.getChipType() : null;
    }

    public MindChipData getInstalledMindChipData() {
        ItemStack chip = inventory.getItem(SLOT_MIND_CHIP);
        return (!chip.isEmpty() && chip.getItem() instanceof MindChipItem)
                ? MindChipItem.getChipData(chip)
                : MindChipData.DEFAULT;
    }

    public int getInstalledChipOrdinal() {
        MindChipType type = getInstalledMindChip();
        return type != null ? type.ordinal() : -1;
    }

    public boolean isDisabled() { return disabled; }
    @Nullable public UUID getOwnerUUID() { return ownerUUID; }
    public void setOwnerUUID(@Nullable UUID ownerUUID) { this.ownerUUID = ownerUUID; }
    @Nullable public BlockPos getLinkedTerminalPos() { return linkedTerminalPos; }
    @Nullable public String getLinkedTerminalDim() { return linkedTerminalDim; }
    public BlockPos getGuardAnchor() { return guardAnchor; }
    public void setGuardAnchor(BlockPos anchor) { this.guardAnchor = anchor.immutable(); }

    public void setLinkedTerminal(@Nullable BlockPos pos, @Nullable String dim) {
        this.linkedTerminalPos = pos != null ? pos.immutable() : null;
        this.linkedTerminalDim = dim;
    }

    public int getStatKills() { return statKills; }
    public int getStatDamageDealt() { return statDamageDealt; }
    public int getStatDamageTaken() { return statDamageTaken; }
    public int getStatBlocksMined() { return statBlocksMined; }
    public int getStatItemsRestocked() { return statItemsRestocked; }
    public int getStatStimsApplied() { return statStimsApplied; }
    public long getStatFeConsumed() { return statFeConsumed; }

    public void resetSortieStats() {
        statKills = 0;
        statDamageDealt = 0;
        statDamageTaken = 0;
        statBlocksMined = 0;
        statItemsRestocked = 0;
        statStimsApplied = 0;
        statFeConsumed = 0L;
    }

    public void consumeSpecialEnergy(int amount) {
        consumeInternalFe(amount);
    }

    private void consumeInternalFe(int amount) {
        if (amount <= 0 || energy <= 0) return;
        int spent = Math.min(energy, amount);
        energy -= spent;
        statFeConsumed += spent;
    }

    private void emitCallout(ServerLevel level, MekCalloutPayload.Category cat, MekCalloutPayload.Severity sev, String msg) {
        if (!ServerConfig.isMekEnableTacticalCallouts() || ownerUUID == null) return;
        long now = System.currentTimeMillis();
        long cdMs = (sev == MekCalloutPayload.Severity.CRITICAL) ? 0L : ServerConfig.getMekCalloutCooldownSeconds() * 1000L;
        if (now - lastCalloutMs[cat.getIdx()] < cdMs) return;
        lastCalloutMs[cat.getIdx()] = now;

        MekCalloutPayload pkt = new MekCalloutPayload(
                this.getId(),
                this.getDisplayName().getString(),
                getInstalledChipOrdinal(),
                cat.getIdx(),
                sev.ordinal(),
                msg,
                this.blockPosition(),
                level.getGameTime()
        );
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner != null && owner.level() == level) {
            PacketDistributor.sendToPlayer(owner, pkt);
        }
        if (ServerConfig.isMekShareCalloutsWithTeam()) {
            for (ServerPlayer sp : level.players()) {
                if (sp != owner && isAlliedEntity(sp) && sp.distanceToSqr(this) <= 16384.0) {
                    PacketDistributor.sendToPlayer(sp, pkt);
                }
            }
        }
    }

    public void adminRechargeFull() {
        int maxE = getMaxEnergy();
        this.energy = maxE;
        this.disabled = false;
        this.setHealth(this.getMaxHealth());
        this.removeAllEffects();
        if (this.status == STATUS_LOW_BATTERY || this.status == STATUS_DISABLED || this.status == STATUS_CHARGING) {
            this.status = hasCompletedMindChip() ? STATUS_IDLE : STATUS_NO_MIND_CHIP;
        }
        syncDataToClient();
    }

    public int receiveEnergy(int maxReceive) {
        int maxE = getMaxEnergy();
        if (maxReceive <= 0 || energy >= maxE) return 0;
        int accepted = Math.min(maxReceive, maxE - energy);
        energy += accepted;
        if (disabled && energy >= Math.round(maxE * 0.15F)) {
            disabled = false;
            this.setHealth(Math.max(10.0F, this.getMaxHealth() * 0.5F));
        }
        syncDataToClient();
        return accepted;
    }

    private void syncEquipmentFromInventory() {
        if (syncingEquipment) return;
        syncingEquipment = true;
        try {
            syncSlotPreservingComponents(EquipmentSlot.FEET, SLOT_BOOTS);
            syncSlotPreservingComponents(EquipmentSlot.LEGS, SLOT_LEGS);
            syncSlotPreservingComponents(EquipmentSlot.CHEST, SLOT_CHEST);
            syncSlotPreservingComponents(EquipmentSlot.HEAD, SLOT_HEAD);
            syncSlotPreservingComponents(EquipmentSlot.MAINHAND, SLOT_MAINHAND);
            syncSlotPreservingComponents(EquipmentSlot.OFFHAND, SLOT_OFFHAND);
        } finally {
            syncingEquipment = false;
        }
    }

    /**
     * Updates live {@link EquipmentSlot} stacks in-place when only {@link net.minecraft.core.component.DataComponents}
     * (such as FE energy) changed, avoiding new {@link ItemStack} allocations and client re-equip bobbing.
     */
    private void syncSlotPreservingComponents(EquipmentSlot slot, int invSlot) {
        ItemStack invStack = inventory.getItem(invSlot);
        ItemStack existing = this.getItemBySlot(slot);
        if (!invStack.isEmpty() && !existing.isEmpty()
                && ItemStack.isSameItem(existing, invStack)
                && existing.getCount() == invStack.getCount()) {
            if (!ItemStack.isSameItemSameComponents(existing, invStack)) {
                existing.applyComponents(invStack.getComponentsPatch());
            }
            return;
        }
        setItemSlot(slot, invStack.copy());
    }

    private void syncDataToClient() {
        if (level().isClientSide()) return;
        entityData.set(DATA_STATUS, status);
        entityData.set(DATA_ENERGY, energy);
        entityData.set(DATA_MAX_ENERGY, getMaxEnergy());
        entityData.set(DATA_COMMAND_MODE, commandMode.getIndex());
        entityData.set(DATA_MIND_CHIP_TYPE, getInstalledChipOrdinal());
        entityData.set(DATA_PVP_GUARD, pvpGuard);
        entityData.set(DATA_CHIP_COMPLETED, hasCompletedMindChip());
    }

    // --- Item Serialization & Pickup ---

    public MekFollowerData toData() {
        List<ItemStack> items = new ArrayList<>(INVENTORY_SIZE);
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            items.add(inventory.getItem(i).copy());
        }
        Optional<net.minecraft.core.GlobalPos> padGlobalPos = boundChargerPos != null && this.level() != null
                ? Optional.of(net.minecraft.core.GlobalPos.of(this.level().dimension(), boundChargerPos.immutable()))
                : Optional.empty();
        return new MekFollowerData(
                energy,
                commandMode.getIndex(),
                pvpGuard,
                Optional.ofNullable(ownerUUID).map(UUID::toString),
                this.hasCustomName() ? Optional.of(this.getCustomName().getString()) : Optional.empty(),
                Optional.ofNullable(linkedTerminalPos),
                Optional.ofNullable(linkedTerminalDim),
                padGlobalPos,
                items
        );
    }

    public void loadFromData(MekFollowerData data) {
        this.commandMode = MekFollowerCommandMode.byIndex(data.commandMode());
        this.pvpGuard = data.pvpGuard();
        data.ownerUuid().ifPresent(s -> {
            try { this.ownerUUID = UUID.fromString(s); } catch (IllegalArgumentException ignored) {}
        });
        data.customName().ifPresent(name -> {
            if (!name.isBlank()) this.setCustomName(Component.literal(name));
        });
        this.linkedTerminalPos = data.terminalPos().orElse(null);
        this.linkedTerminalDim = data.terminalDim().orElse(null);
        this.boundChargerPos = data.chargePadPos()
                .filter(gp -> this.level() == null || gp.dimension().equals(this.level().dimension()))
                .map(net.minecraft.core.GlobalPos::pos)
                .map(BlockPos::immutable)
                .orElse(null);
        List<ItemStack> items = data.inventory();
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            inventory.setItem(i, i < items.size() ? items.get(i).copy() : ItemStack.EMPTY);
        }
        this.energy = Math.clamp(data.energy(), 0, getMaxEnergy());
        syncEquipmentFromInventory();
        syncDataToClient();
    }

    public ItemStack createDroppedChassisItem() {
        ItemStack stack = new ItemStack(ModItems.MEK_FOLLOWER_CHASSIS.get());
        MekFollowerItem.setFollowerData(stack, toData());
        if (this.hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        return stack;
    }

    // --- Protection, Downed State & Interaction ---

    public boolean isAlliedEntity(@Nullable Entity target) {
        if (target == null) return false;
        if (target == this) return true;
        if (ownerUUID != null && target.getUUID().equals(ownerUUID)) return true;
        if (target instanceof MekFollowerEntity other) {
            if (ownerUUID != null && ownerUUID.equals(other.ownerUUID)) return true;
        }
        if (target instanceof AioConstructorRobotEntity robot && ownerUUID != null && ownerUUID.equals(robot.getOwnerUUID())) {
            return true;
        }
        if (target instanceof AioSecurityDroneEntity drone && ownerUUID != null && ownerUUID.equals(drone.getOwnerUUID())) {
            return true;
        }
        if (target instanceof Player targetPlayer && ownerUUID != null) {
            if (level() instanceof ServerLevel sl) {
                Player owner = sl.getServer().getPlayerList().getPlayer(ownerUUID);
                if (owner != null && owner.isAlliedTo(targetPlayer)) return true;
                if (FtbSecurityCompat.isFtbTeamsLoaded() && owner instanceof ServerPlayer sp) {
                    UUID teamId = FtbSecurityCompat.getPlayerTeamId(sp);
                    if (teamId != null && FtbSecurityCompat.isPlayerInOrAlliedWithTeam(teamId, targetPlayer.getUUID())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (isAlliedEntity(attacker)) {
            return false; // Owner & team friendly-fire protection
        }
        if (disabled) {
            return false; // Already downed; recoverable via pickup or reboot
        }
        if (this.getHealth() - amount <= 0.0F) {
            // Enter DISABLED / REBOOT REQUIRED state instead of deleting gear
            this.setHealth(1.0F);
            this.disabled = true;
            this.status = STATUS_DISABLED;
            this.getNavigation().stop();
            this.setTarget(null);
            syncDataToClient();
            level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 0.9F, 0.7F);
            if (ownerUUID != null) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
                if (owner != null) {
                    owner.sendSystemMessage(Component.translatable("message.aioterminalmod.mek_follower.disabled",
                            this.getDisplayName().getString()).withStyle(ChatFormatting.RED));
                }
            }
            emitCallout(level, MekCalloutPayload.Category.UNIT_DOWNED, MekCalloutPayload.Severity.CRITICAL,
                    String.format("CRITICAL: %s disabled at %d, %d, %d — reboot required!",
                            getDisplayName().getString(), blockPosition().getX(), blockPosition().getY(), blockPosition().getZ()));
            return false;
        }
        boolean hit = super.hurtServer(level, source, amount);
        if (hit) statDamageTaken += Math.round(amount);
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide()) {
            // Fallback safety: drop recoverable chassis item preserving all gear
            spawnAtLocation((ServerLevel) level(), createDroppedChassisItem());
        }
        super.die(source);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (NetworkSecurityHelper.isEntityBindingOrCommandTool(held)
                || (hand == InteractionHand.MAIN_HAND && NetworkSecurityHelper.isEntityBindingOrCommandTool(player.getOffhandItem()))) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (ownerUUID != null && !ownerUUID.equals(player.getUUID()) && !isAlliedEntity(player)) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.not_owner")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        if (player.isShiftKeyDown()
                && !NetworkSecurityHelper.hasEntityBindingOrCommandTool(player)
                && (held.isEmpty() || NetworkSecurityHelper.isWrench(held))) {
            // Sneak-right-click with empty hand or Wrench picks up the Mek Follower into item form with all data preserved
            ItemStack dropped = createDroppedChassisItem();
            if (!player.getInventory().add(dropped)) {
                player.drop(dropped, false);
            }
            level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
            this.discard();
            return InteractionResult.SUCCESS;
        }

        if (disabled && player instanceof ServerPlayer sp) {
            // Reboot if player has > 0 energy or sneak/right-click repair, or restore 15% HP with 10,000 FE
            if (energy >= 10_000 || player.isCreative()) {
                if (!player.isCreative()) energy -= 10_000;
                disabled = false;
                this.setHealth(this.getMaxHealth() * 0.5F);
                this.status = STATUS_IDLE;
                syncDataToClient();
                level().playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.9F, 1.2F);
                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.rebooted")
                        .withStyle(ChatFormatting.GREEN));
                return InteractionResult.SUCCESS;
            }
        }

        if (player instanceof ServerPlayer sp) {
            sp.openMenu(this, buf -> {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putInt("EntityId", this.getId());
                buf.writeNbt(tag);
            });
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getDisplayName() {
        return this.hasCustomName()
                ? this.getCustomName()
                : Component.translatable("entity.aioterminalmod.mek_follower");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new MekFollowerMenu(containerId, playerInv, this);
    }

    // --- Main AI & Energy Tick ---

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel serverLevel)) return;

        if (actionCooldown > 0) actionCooldown--;
        if (jumpCooldown > 0) jumpCooldown--;
        if (aioSwordSpecialCooldown > 0) aioSwordSpecialCooldown--;
        taskTimer++;

        // 1. Equipped Solar/Nuclear AIO Mek Suit armor generation & dual charging (internal FE + all inventory/equipment slots)
        tickEquippedMekSuitCharging(serverLevel);

        // 1b. Amphibious 3D hydro-thruster swimming, Pose.SWIMMING state & wake particles
        if (this.isInWater()) {
            this.setAirSupply(this.getMaxAirSupply());
            var vel = this.getDeltaMovement();
            boolean activelySwimming = vel.horizontalDistanceSqr() > 0.0025
                    || Math.abs(vel.y) > 0.03
                    || !this.getNavigation().isDone();
            if (activelySwimming) {
                if (!this.isSwimming()) this.setSwimming(true);
                if (this.getPose() != net.minecraft.world.entity.Pose.SWIMMING) {
                    this.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                }
                if (taskTimer % 2 == 0) {
                    serverLevel.sendParticles(ParticleTypes.BUBBLE,
                            getX(), getY() + 0.2, getZ(), 2, 0.22, 0.08, 0.22, 0.03);
                }
            } else {
                if (this.isSwimming()) this.setSwimming(false);
                if (this.getPose() == net.minecraft.world.entity.Pose.SWIMMING) {
                    this.setPose(net.minecraft.world.entity.Pose.STANDING);
                }
            }
        } else {
            if (this.isSwimming()) this.setSwimming(false);
            if (this.getPose() == net.minecraft.world.entity.Pose.SWIMMING) {
                this.setPose(net.minecraft.world.entity.Pose.STANDING);
            }
        }

        // 2. Wireless trickle charging from owner's Solar/Nuclear AIO Mek Suit piece (any 1+ piece)
        tryWirelessSuitCharge(serverLevel);

        if (disabled) {
            this.status = STATUS_DISABLED;
            this.getNavigation().stop();
            if (taskTimer % 20 == 0) {
                serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.1, getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                syncDataToClient();
            }
            return;
        }

        int maxE = getMaxEnergy();
        if (energy <= 0) {
            this.status = STATUS_LOW_BATTERY;
            this.getNavigation().stop();
            if (taskTimer % 10 == 0) syncDataToClient();
            return;
        }

        // Strict 100% Mind-Chip gate: empty or < 50/50 scanned chip immobilizes and locks to HOLD/Idle
        if (!hasCompletedMindChip()) {
            if (this.commandMode != MekFollowerCommandMode.HOLD) {
                setCommandMode(MekFollowerCommandMode.HOLD);
            }
            this.status = STATUS_NO_MIND_CHIP;
            this.setTarget(null);
            this.getNavigation().stop();
            if (taskTimer % 5 == 0) syncDataToClient();
            return;
        }

        // 2. Auto-charging threshold (chip rule 10%-40% or ServerConfig -> seek ChargeStationPlate until >= 95%)
        MindChipData chipData = getInstalledMindChipData();
        float lowThreshold = (getInstalledMindChip() != null
                ? chipData.returnToChargePercent()
                : ServerConfig.getMekFollowerLowBatteryPercent()) / 100.0F;
        boolean manualCharge = (commandMode == MekFollowerCommandMode.CHARGE);
        boolean chargingState = (status == STATUS_CHARGING || status == STATUS_LOW_BATTERY || manualCharge);
        int targetChargePct = manualCharge ? maxE : Math.round(maxE * 0.95F);
        if (energy <= Math.round(maxE * lowThreshold) || manualCharge) {
            this.setTarget(null);
            if (!manualCharge) {
                status = STATUS_LOW_BATTERY;
                int pct = maxE > 0 ? Math.round((energy * 100.0F) / maxE) : 0;
                emitCallout(serverLevel, MekCalloutPayload.Category.LOW_SUPPLIES, MekCalloutPayload.Severity.WARNING,
                        String.format("Low battery (%d%%) — returning to Charge Station Plate", pct));
            }
            if (energy < targetChargePct) {
                handleChargingNavigation(serverLevel, maxE);
                if (taskTimer % 5 == 0) syncDataToClient();
                return;
            }
            setCommandMode(MekFollowerCommandMode.FOLLOW);
            targetChargerPos = null;
        } else if (chargingState && energy < targetChargePct) {
            this.setTarget(null);
            handleChargingNavigation(serverLevel, maxE);
            if (taskTimer % 5 == 0) syncDataToClient();
            return;
        }

        // 3. Mind-Chip Behavior Execution
        MindChipType chip = getInstalledMindChip();
        boolean didWork = false;
        if (chip == null) {
            status = STATUS_NO_MIND_CHIP;
        } else {
            didWork = switch (chip) {
                case COMBAT -> runCombatAi(serverLevel, chipData);
                case MINER -> runMinerAi(serverLevel, chipData);
                case LOGISTICS -> runLogisticsAi(serverLevel, chipData);
                case MEDIC -> runMedicAi(serverLevel, chipData);
                case SENTRY -> runSentryAi(serverLevel, chipData);
            };
        }

        // Idle Sleep Mode: cuts idle FE draw by 75% when HOLD POSITION is active and no work/threats nearby
        int idleDrain = ServerConfig.getMekFollowerIdleFePerTick();
        if (idleDrain > 0) {
            if (!didWork && commandMode == MekFollowerCommandMode.HOLD && chip != null && chipData.idleSleepMode()) {
                idleDrain = Math.max(1, idleDrain / 4);
            }
            consumeInternalFe(idleDrain);
        }

        if (didWork) {
            status = STATUS_ACTIVE;
            consumeInternalFe(ServerConfig.getMekFollowerActionFePerTick());
        } else {
            handleMovementPosture(serverLevel);
        }

        if (taskTimer % 5 == 0) syncDataToClient();
    }

    private void tickEquippedMekSuitCharging(ServerLevel level) {
        if (!ServerConfig.isMekSinglePieceSolarSuitCharging()) return;
        int totalGenerated = 0;
        boolean hasAnyGenerator = false;

        // Check each of the 4 armor slots independently (no full 4-piece set required)
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            ItemStack armor = this.getItemBySlot(slot);
            if (!(armor.getItem() instanceof AioMekArmorItem)) continue;

            com.cosmicchew.terminalmod.item.SuitChargeModule module = AioMekArmorItem.getChargeModule(armor);
            if (module.supportsInventoryPowerSharing()) {
                hasAnyGenerator = true;
            }
            if (module == com.cosmicchew.terminalmod.item.SuitChargeModule.NUCLEAR) {
                totalGenerated += com.cosmicchew.terminalmod.config.CommonConfig.getMekSuitNuclearFePerTick();
            } else if (module == com.cosmicchew.terminalmod.item.SuitChargeModule.SOLAR) {
                if (level.dimensionType().hasSkyLight()
                        && level.isBrightOutside()
                        && level.canSeeSky(this.blockPosition().above())) {
                    int peak = com.cosmicchew.terminalmod.config.CommonConfig.getMekSuitSolarFePerTick();
                    int gen = level.isThundering()
                            ? Math.max(1, (int) Math.round(peak * 0.15))
                            : (level.isRaining() ? Math.max(1, (int) Math.round(peak * 0.40)) : peak);
                    totalGenerated += gen;
                }
            }
        }

        if (totalGenerated > 0) {
            AioMekArmorItem.distributeSuitEnergy(this, totalGenerated);
        }

        if (!hasAnyGenerator) return;

        // Collect all equipped Solar+ Mek Suit pieces that currently hold FE
        List<ItemStack> suppliers = new ArrayList<>(4);
        long totalSupplierFe = 0L;
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            ItemStack piece = this.getItemBySlot(slot);
            if (piece.getItem() instanceof AioMekArmorItem
                    && AioMekArmorItem.getChargeModule(piece).supportsInventoryPowerSharing()) {
                int stored = AioMekArmorItem.getStoredEnergy(piece);
                if (stored > 0) {
                    suppliers.add(piece);
                    totalSupplierFe += stored;
                }
            }
        }
        if (suppliers.isEmpty() || totalSupplierFe <= 0L) return;

        // Step 1: Charge Mek Follower's internal FE buffer whenever below 100%
        int maxE = getMaxEnergy();
        if (this.energy < maxE) {
            int bufferRate = Math.max(ServerConfig.getMekFollowerWirelessChargeRate(), 2000);
            int budget = (int) Math.min(Math.min(bufferRate, maxE - this.energy), totalSupplierFe);
            int pulled = pullFromSuitSuppliers(suppliers, budget);
            if (pulled > 0) {
                receiveEnergy(pulled);
                totalSupplierFe -= pulled;
                if (taskTimer % 10 == 0) {
                    level.sendParticles(CYAN_SPARK, getX(), getY() + 1.2, getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                }
            }
        }

        if (totalSupplierFe <= 0L) return;

        // Step 2: Charge all rechargeable items in mainhand, offhand, remaining armor slots, and 18-slot cargo/supply inventory
        // Throttled to every 5 ticks (with 5x per-tick budget) to cut packet/component churn while keeping identical FE/s
        if (taskTimer % 5 != 0) return;
        int shareCap = com.cosmicchew.terminalmod.config.CommonConfig.getMekSuitInventoryShareFePerTick();
        if (shareCap <= 0) return;

        long shareBudget = (long) shareCap * 5L;
        int remainingBudget = (int) Math.min(shareBudget, totalSupplierFe);
        int totalShared = 0;
        boolean touchedEquipMirror = false;
        boolean touchedInv = false;

        // Full internal inventory (armor mirror 0..3, mainhand/offhand mirror 4..5, chip/cell 6..7, and 18 cargo slots 8..25)
        for (int i = 0; i < INVENTORY_SIZE && remainingBudget > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || stack.getItem() instanceof AioMekArmorItem) continue;
            int moved = com.cosmicchew.terminalmod.item.MekSuitEventHandler.chargeInventoryItem(stack, remainingBudget);
            if (moved > 0) {
                remainingBudget -= moved;
                totalShared += moved;
                touchedInv = true;
                if (i <= 5) touchedEquipMirror = true;
            }
        }

        if (totalShared > 0) {
            pullFromSuitSuppliers(suppliers, totalShared);
            if (touchedInv) {
                inventory.setChanged();
            }
            if (touchedEquipMirror) {
                syncEquipmentFromInventory();
            }
        }
    }

    private static int pullFromSuitSuppliers(List<ItemStack> suppliers, int amount) {
        int remaining = amount;
        for (ItemStack supplier : suppliers) {
            if (remaining <= 0) break;
            remaining -= AioMekArmorItem.consumeEnergy(supplier, remaining);
        }
        return amount - remaining;
    }

    private void tryWirelessSuitCharge(ServerLevel level) {
        if (ownerUUID == null || energy >= getMaxEnergy()) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        int range = ServerConfig.getMekFollowerWirelessChargeRange();
        if (owner == null || owner.level() != level || owner.distanceToSqr(this) > (double) range * range) return;

        int budget = Math.min(ServerConfig.getMekFollowerWirelessChargeRate(), getMaxEnergy() - energy);
        int totalPulled = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (budget <= 0) break;
            ItemStack piece = owner.getItemBySlot(slot);
            if (!(piece.getItem() instanceof AioMekArmorItem)) continue;
            SuitChargeModule mod = AioMekArmorItem.getChargeModule(piece);
            if (!mod.supportsInventoryPowerSharing()) continue;
            int pulled = AioMekArmorItem.consumeEnergy(piece, budget);
            if (pulled > 0) {
                totalPulled += pulled;
                budget -= pulled;
            }
        }
        if (totalPulled > 0) {
            receiveEnergy(totalPulled);
            if (taskTimer % 10 == 0) {
                level.sendParticles(CYAN_SPARK, getX(), getY() + 1.2, getZ(), 2, 0.2, 0.2, 0.2, 0.01);
            }
        }
    }

    private void handleChargingNavigation(ServerLevel level, int maxE) {
        if (boundChargerPos != null && level.isLoaded(boundChargerPos)
                && level.getBlockEntity(boundChargerPos) instanceof ChargeStationPlateBlockEntity boundPad
                && (boundPad.getStoredEnergy() > 0 || commandMode == MekFollowerCommandMode.CHARGE)) {
            targetChargerPos = boundChargerPos;
        } else if (targetChargerPos == null || !(level.getBlockEntity(targetChargerPos) instanceof ChargeStationPlateBlockEntity pad)
                || (pad.getStoredEnergy() <= 0 && commandMode != MekFollowerCommandMode.CHARGE)) {
            targetChargerPos = findNearestChargePad(level);
        }
        if (targetChargerPos == null) {
            status = STATUS_LOW_BATTERY;
            return;
        }
        net.minecraft.world.phys.Vec3 padCenter = new net.minecraft.world.phys.Vec3(
                targetChargerPos.getX() + 0.5, targetChargerPos.getY() + 0.1, targetChargerPos.getZ() + 0.5);
        double distSq = this.distanceToSqr(padCenter);
        if (distSq <= 1.8) {
            this.getNavigation().stop();
            this.boundChargerPos = targetChargerPos.immutable();
            status = STATUS_CHARGING;
        } else {
            status = STATUS_LOW_BATTERY;
            this.getNavigation().moveTo(padCenter.x, padCenter.y, padCenter.z, 1.2);
            handleSmartMobility(level, padCenter, false);
        }
    }

    @Nullable
    private BlockPos findNearestChargePad(ServerLevel level) {
        int radius = Math.max(48, ServerConfig.getRobotChargePadSearchRadius());
        BlockPos origin = blockPosition();
        BlockPos bestPowered = null;
        double bestPoweredDist = Double.MAX_VALUE;
        BlockPos bestAny = null;
        double bestAnyDist = Double.MAX_VALUE;
        int chunkR = (radius >> 4) + 1;
        int minCx = (origin.getX() >> 4) - chunkR;
        int maxCx = (origin.getX() >> 4) + chunkR;
        int minCz = (origin.getZ() >> 4) - chunkR;
        int maxCz = (origin.getZ() >> 4) + chunkR;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof ChargeStationPlateBlockEntity pad) {
                        double d = pad.getBlockPos().distSqr(origin);
                        if (d > (double) radius * radius) continue;
                        if (pad.getStoredEnergy() > 0 && d < bestPoweredDist) {
                            bestPoweredDist = d;
                            bestPowered = pad.getBlockPos();
                        }
                        if (d < bestAnyDist) {
                            bestAnyDist = d;
                            bestAny = pad.getBlockPos();
                        }
                    }
                }
            }
        }
        return bestPowered != null ? bestPowered : bestAny;
    }

    /**
     * Orders this Mek Follower to navigate to its bound or nearest Charge Station Plate in range.
     * Requires a completed Mind Chip (100%).
     *
     * @return {@code true} if a Charge Station Plate was found in range and the order was applied
     */
    public boolean tryReturnToChargePad(ServerLevel level) {
        if (!hasCompletedMindChip()) {
            return false;
        }
        BlockPos pad = null;
        if (boundChargerPos != null && level.isLoaded(boundChargerPos)
                && level.getBlockEntity(boundChargerPos) instanceof ChargeStationPlateBlockEntity) {
            pad = boundChargerPos;
        } else {
            pad = findNearestChargePad(level);
        }
        if (pad == null) {
            return false;
        }
        this.targetChargerPos = pad.immutable();
        setCommandMode(MekFollowerCommandMode.CHARGE);
        return true;
    }

    private void handleMovementPosture(ServerLevel level) {
        if (commandMode == MekFollowerCommandMode.HOLD) {
            if (guardAnchor.equals(BlockPos.ZERO)) guardAnchor = blockPosition();
            if (blockPosition().distSqr(guardAnchor) > 4.0) {
                getNavigation().moveTo(guardAnchor.getX() + 0.5, guardAnchor.getY(), guardAnchor.getZ() + 0.5, 1.0);
                status = STATUS_FOLLOWING;
            } else {
                getNavigation().stop();
                status = STATUS_IDLE;
            }
            return;
        }

        if (commandMode == MekFollowerCommandMode.GUARD) {
            if (guardAnchor.equals(BlockPos.ZERO)) guardAnchor = blockPosition();
            if (ownerUUID != null) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
                if (owner != null && owner.level() == level) {
                    int interval = Math.max(5, ServerConfig.getMekSquadFormationUpdateIntervalTicks());
                    if (cachedFormationTarget == null || taskTimer % interval == 0) {
                        var squad = MekSquadManager.getOwnedFollowers(level, ownerUUID);
                        var squadData = MekSquadManager.getSquadData(owner);
                        cachedFormationTarget = MekSquadManager.computeFormationTarget(level, owner, this, squad, squadData);
                    }
                    if (this.distanceToSqr(cachedFormationTarget) > 3.0) {
                        getNavigation().moveTo(cachedFormationTarget.x, cachedFormationTarget.y, cachedFormationTarget.z, 1.05);
                        status = STATUS_FOLLOWING;
                    } else {
                        getNavigation().stop();
                        status = STATUS_IDLE;
                    }
                    return;
                }
            }
            if (blockPosition().distSqr(guardAnchor) > 196.0) {
                getNavigation().moveTo(guardAnchor.getX() + 0.5, guardAnchor.getY(), guardAnchor.getZ() + 0.5, 1.05);
                status = STATUS_FOLLOWING;
            } else {
                status = STATUS_IDLE;
            }
            return;
        }

        // FOLLOW (Squad Formation Target)
        if (ownerUUID == null) {
            status = STATUS_IDLE;
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner == null || owner.level() != level) {
            status = STATUS_IDLE;
            return;
        }
        int interval = Math.max(5, ServerConfig.getMekSquadFormationUpdateIntervalTicks());
        if (cachedFormationTarget == null || taskTimer % interval == 0) {
            var squad = MekSquadManager.getOwnedFollowers(level, ownerUUID);
            var squadData = MekSquadManager.getSquadData(owner);
            cachedFormationTarget = MekSquadManager.computeFormationTarget(level, owner, this, squad, squadData);
        }
        double distSq = this.distanceToSqr(owner);
        if (distSq > 784.0) { // > 28 blocks: teleport near formation target safely
            this.teleportTo(cachedFormationTarget.x, cachedFormationTarget.y, cachedFormationTarget.z);
            this.getNavigation().stop();
            this.setSprinting(false);
            status = STATUS_FOLLOWING;
        } else if (this.distanceToSqr(cachedFormationTarget) > 2.25) {
            boolean sprintFollow = distSq > 36.0 || owner.isSprinting();
            this.getNavigation().moveTo(cachedFormationTarget.x, cachedFormationTarget.y, cachedFormationTarget.z, sprintFollow ? 1.35 : 1.15);
            handleSmartMobility(level, cachedFormationTarget, sprintFollow);
            status = STATUS_FOLLOWING;
        } else {
            this.getNavigation().stop();
            this.setSprinting(false);
            status = STATUS_IDLE;
        }
    }

    /**
     * Smart obstacle lookahead, sprint-jumping, lava avoidance, and safe ground-gap "Leap of Faith".
     */
    private void handleSmartMobility(ServerLevel level, net.minecraft.world.phys.Vec3 dest, boolean shouldSprint) {
        this.setSprinting(shouldSprint);
        if (!this.onGround()) return;

        double dx = dest.x - this.getX();
        double dz = dest.z - this.getZ();
        double horizLen = Math.sqrt(dx * dx + dz * dz);
        if (horizLen < 0.5) return;
        double dirX = dx / horizLen;
        double dirZ = dz / horizLen;

        // 1. Check 1.2 blocks ahead for lava/fire hazard, 1-block step-up, or >=2 block drop
        BlockPos aheadFeet = BlockPos.containing(this.getX() + dirX * 1.2, this.getY(), this.getZ() + dirZ * 1.2);
        if (!level.isLoaded(aheadFeet)) return;

        if (isHazardBlock(level, aheadFeet) || isHazardBlock(level, aheadFeet.below())) {
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            return;
        }

        // 1-block ledge step-up auto-jump
        if (!level.getBlockState(aheadFeet).getCollisionShape(level, aheadFeet).isEmpty()
                && level.getBlockState(aheadFeet.above()).getCollisionShape(level, aheadFeet.above()).isEmpty()
                && jumpCooldown <= 0) {
            this.jumpFromGround();
            jumpCooldown = 10;
            return;
        }

        // 2. Ground-Gap Detection (>= 2 blocks deep) & Safe "Leap of Faith"
        if (level.getBlockState(aheadFeet).getCollisionShape(level, aheadFeet).isEmpty()
                && level.getBlockState(aheadFeet.below()).getCollisionShape(level, aheadFeet.below()).isEmpty()) {
            int maxSafeFall = ServerConfig.getMekFollowerMaxSafeFallBlocks();
            net.minecraft.world.phys.Vec3 landing = findSafeGapLanding(level, dirX, dirZ, maxSafeFall);
            if (landing != null && jumpCooldown <= 0) {
                this.setSprinting(true);
                this.setDeltaMovement(dirX * 0.44, 0.52, dirZ * 0.44);
                this.needsSync = true;
                jumpCooldown = 18;
            } else if (landing == null) {
                // Gap too wide or lethal drop: brake safely at ledge
                this.getNavigation().stop();
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            }
            return;
        }

        // 3. Timed forward sprint-jump on flat terrain when keeping up with sprinting owner
        if (shouldSprint && jumpCooldown <= 0 && horizLen > 6.0 && taskTimer % 16 == 0) {
            this.setDeltaMovement(dirX * 0.36, 0.42, dirZ * 0.36);
            this.needsSync = true;
            jumpCooldown = 14;
        }
    }

    @Nullable
    private net.minecraft.world.phys.Vec3 findSafeGapLanding(ServerLevel level, double dirX, double dirZ, int maxSafeFall) {
        double maxGap = ServerConfig.getMekMaxSafeGapJumpBlocks();
        for (double dist = 2.0; dist <= maxGap; dist += 0.75) {
            int lx = net.minecraft.util.Mth.floor(this.getX() + dirX * dist);
            int lz = net.minecraft.util.Mth.floor(this.getZ() + dirZ * dist);
            for (int dy = 1; dy >= -maxSafeFall; dy--) {
                BlockPos feet = new BlockPos(lx, net.minecraft.util.Mth.floor(this.getY()) + dy, lz);
                if (!level.isLoaded(feet)) continue;
                BlockState below = level.getBlockState(feet.below());
                BlockState atFeet = level.getBlockState(feet);
                BlockState head = level.getBlockState(feet.above());
                if (!isHazardBlock(level, feet) && !isHazardBlock(level, feet.below())
                        && !below.getCollisionShape(level, feet.below()).isEmpty()
                        && atFeet.getCollisionShape(level, feet).isEmpty()
                        && head.getCollisionShape(level, feet.above()).isEmpty()) {
                    return new net.minecraft.world.phys.Vec3(lx + 0.5, feet.getY(), lz + 0.5);
                }
            }
        }
        return null;
    }

    private static boolean isHazardBlock(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)
                || s.is(net.minecraft.world.level.block.Blocks.FIRE)
                || s.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE)
                || s.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }

    // --- Mind-Chip 1: COMBAT (MK-I / MK-II / MK-III) ---

    private boolean runCombatAi(ServerLevel level, MindChipData data) {
        LivingEntity target = validateOrAcquireTarget(level, data, data.chipTier() >= 3 ? 24.0 : 18.0);
        if (target == null) {
            this.setTarget(null);
            this.activeTargetUuid = null;
            this.targetLosLostTicks = 0;
            return false;
        }
        this.setTarget(target);
        if (!target.getUUID().equals(this.activeTargetUuid)) {
            this.activeTargetUuid = target.getUUID();
            this.targetLosLostTicks = 0;
            this.targetPathCheckTicks = 0;
            emitCallout(level, MekCalloutPayload.Category.COMBAT_CONTACT, MekCalloutPayload.Severity.ROUTINE,
                    String.format("Hostile contact: %s at %d, %d, %d.",
                            target.getDisplayName().getString(), target.blockPosition().getX(), target.blockPosition().getY(), target.blockPosition().getZ()));
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distSq = this.distanceToSqr(target);

        tryExecuteAioSwordSpecial(level, target, data);

        // Creeper safe distance rule
        if (target instanceof Creeper && data.creeperSafeDistance() && distSq < 12.25) {
            this.getNavigation().stop();
        } else if (distSq > 6.25 && commandMode != MekFollowerCommandMode.HOLD) {
            if (target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
                this.getNavigation().moveTo(target.getX(), this.getY(), target.getZ(), data.chipTier() >= 3 ? 1.35 : 1.25);
            } else {
                this.getNavigation().moveTo(target, data.chipTier() >= 3 ? 1.35 : 1.25);
            }
        }

        boolean inMeleeReach = distSq <= 10.5;
        if (!inMeleeReach && target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
            var reachBox = this.getBoundingBox().inflate(2.5);
            for (var part : dragon.getSubEntities()) {
                if (part.getBoundingBox().inflate(1.5).intersects(reachBox)) {
                    inMeleeReach = true;
                    break;
                }
            }
            if (!inMeleeReach && dragon.getBoundingBox().inflate(2.5).intersects(reachBox)) {
                inMeleeReach = true;
            }
        }

        if (inMeleeReach && actionCooldown <= 0) {
            if (data.chipTier() < 3) this.getNavigation().stop();
            this.swing(InteractionHand.MAIN_HAND);
            float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (data.chipTier() >= 2) dmg *= 1.15F;
            dmg *= (1.0F + 0.30F * (data.knowledge() / (float) MindChipData.MAX_KNOWLEDGE));
            dealMeleeAttack(level, target, dmg);
            statDamageDealt += Math.round(dmg);
            if (!target.isAlive()) {
                statKills++;
                emitCallout(level, MekCalloutPayload.Category.COMBAT_KILL, MekCalloutPayload.Severity.ROUTINE,
                        String.format("Neutralized %s.", target.getDisplayName().getString()));
            }
            actionCooldown = switch (data.chipTier()) {
                case 2 -> 12; // +25% cadence
                case 3 -> 9;  // +45% cadence
                default -> 16;
            };
            level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 0.7F, 1.0F);
        }
        return true;
    }

    private void tryExecuteAioSwordSpecial(ServerLevel level, LivingEntity target, MindChipData data) {
        if (!ServerConfig.isMekAllowAioSwordSpecial() || !data.allowAioSwordSpecial() || aioSwordSpecialCooldown > 0) {
            return;
        }
        InteractionHand swordHand = null;
        ItemStack swordStack = ItemStack.EMPTY;
        if (getMainHandItem().getItem() instanceof AioMekSwordItem) {
            swordHand = InteractionHand.MAIN_HAND;
            swordStack = getMainHandItem();
        } else if (getOffhandItem().getItem() instanceof AioMekSwordItem) {
            swordHand = InteractionHand.OFF_HAND;
            swordStack = getOffhandItem();
        }
        if (swordHand == null || !this.hasLineOfSight(target)) return;

        // Minimum battery reserve guard (prevents draining dry and forcing immediate retreat)
        int maxE = getMaxEnergy();
        int reserveThreshold = Math.round(maxE * (ServerConfig.getMekAioSwordMinBatteryPercent() / 100.0F));
        boolean swordHasFe = AioMekSwordItem.getStoredEnergy(swordStack) >= AioMekSwordItem.RAZOR_SLASH_FE_COST;
        boolean mekHasReserve = swordHasFe
                ? (energy >= reserveThreshold)
                : (energy - AioMekSwordItem.RAZOR_SLASH_FE_COST >= reserveThreshold);
        if (!mekHasReserve) return;

        // Threat threshold guard: crowd control, high-HP target, owner peel, or safe gap-close
        double distSq = this.distanceToSqr(target);
        boolean highHp = target.getHealth() >= 20.0F;
        int nearbyHostiles = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(5.0),
                e -> !isAlliedEntity(e) && com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.isHostileMob(e)).size();
        boolean crowdControl = nearbyHostiles >= 2;

        boolean ownerPeel = false;
        if (ownerUUID != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.level() == level) {
                ownerPeel = (owner.getLastHurtByMob() == target);
                if (!crowdControl) {
                    int nearOwner = level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(5.0),
                            e -> e.isAlive() && !isAlliedEntity(e) && (e instanceof Monster || e instanceof Enemy)).size();
                    if (nearOwner >= 2) crowdControl = true;
                }
            }
        }
        boolean gapClose = distSq >= 16.0 && distSq <= 100.0;
        if (!highHp && !crowdControl && !ownerPeel && !gapClose) return;

        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (AioMekSwordItem.triggerAioSwordSpecial(level, this, swordHand, swordStack, target)) {
            aioSwordSpecialCooldown = Math.max(
                    ServerConfig.getMekAioSwordSpecialCooldownTicks(),
                    AioMekSwordItem.RAZOR_SLASH_COOLDOWN_TICKS
            );
            emitCallout(level, MekCalloutPayload.Category.COMBAT_CONTACT, MekCalloutPayload.Severity.ROUTINE,
                    String.format("Executed AIO Sword special strike on %s.", target.getDisplayName().getString()));
        }
    }

    /**
     * Optical line-of-sight check using {@link net.minecraft.world.level.ClipContext.Block#VISUAL}
     * so glass, water, and fences allow sight while solid dirt, stone, and walls block sight.
     */
    public boolean hasVisualLineOfSight(@Nullable LivingEntity target) {
        if (target == null || target.level() != this.level()) return false;
        net.minecraft.world.phys.Vec3 eye = this.getEyePosition();
        net.minecraft.world.phys.Vec3 targetEye = target.getEyePosition();
        var hitEye = this.level().clip(new net.minecraft.world.level.ClipContext(
                eye, targetEye,
                net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                this));
        if (hitEye.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return true;
        net.minecraft.world.phys.Vec3 targetCenter = target.getBoundingBox().getCenter();
        var hitCenter = this.level().clip(new net.minecraft.world.level.ClipContext(
                eye, targetCenter,
                net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                this));
        return hitCenter.getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    public boolean isPathReachable(LivingEntity candidate) {
        if (candidate instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return this.distanceToSqr(candidate) <= 2304.0 && hasVisualLineOfSight(candidate);
        }
        if (this.distanceToSqr(candidate) <= 9.0) return true;
        if (commandMode == MekFollowerCommandMode.HOLD) {
            return this.distanceToSqr(candidate) <= 10.5;
        }
        net.minecraft.world.level.pathfinder.Path path = this.getNavigation().createPath(candidate, 0);
        return path != null && path.canReach();
    }

    private void dealMeleeAttack(ServerLevel level, LivingEntity target, float dmg) {
        if (target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
            net.minecraft.world.entity.boss.enderdragon.EnderDragonPart hitPart = dragon.head;
            double bestPartDistSq = Double.MAX_VALUE;
            for (var part : dragon.getSubEntities()) {
                double d = this.distanceToSqr(part);
                if (d < bestPartDistSq) {
                    bestPartDistSq = d;
                    hitPart = part;
                }
            }
            dragon.hurt(level, hitPart, this.damageSources().mobAttack(this), dmg);
        } else {
            target.hurtServer(level, this.damageSources().mobAttack(this), dmg);
        }
    }

    private boolean isTargetBlacklisted(ServerLevel level, LivingEntity candidate) {
        Long until = unreachableTargetCooldowns.get(candidate.getUUID());
        if (until == null) return false;
        if (level.getGameTime() >= until) {
            unreachableTargetCooldowns.remove(candidate.getUUID());
            return false;
        }
        return true;
    }

    private void blacklistTarget(ServerLevel level, LivingEntity candidate) {
        unreachableTargetCooldowns.put(candidate.getUUID(), level.getGameTime() + 100L);
    }

    /**
     * Accepts a threat spotted by an allied {@link AioSecurityDroneEntity} (with Sonar Highlight enabled)
     * only if this Mek Follower can physically path to the threat.
     */
    public void acceptDroneThreatRelay(ServerLevel level, LivingEntity threat) {
        if (!this.isAlive() || disabled || energy <= 0) return;
        MindChipType chip = getInstalledMindChip();
        if (chip != MindChipType.COMBAT && chip != MindChipType.SENTRY) return;
        MindChipData data = getInstalledMindChipData();
        if (!threat.isAlive() || isAlliedEntity(threat) || !isAllowedCombatTarget(threat, data)) return;
        if (isTargetBlacklisted(level, threat) || this.distanceToSqr(threat) > 576.0) return;
        if (!isPathReachable(threat)) {
            blacklistTarget(level, threat);
            return;
        }
        this.droneRelayedThreatUuid = threat.getUUID();
        this.droneRelayedThreatExpiresAt = level.getGameTime() + 60L;
    }

    @Nullable
    private LivingEntity validateOrAcquireTarget(ServerLevel level, MindChipData data, double scanRange) {
        LivingEntity current = this.getTarget();
        if (current != null) {
            boolean valid = current.isAlive()
                    && !isAlliedEntity(current)
                    && isAllowedCombatTarget(current, data)
                    && !isTargetBlacklisted(level, current)
                    && this.distanceToSqr(current) <= (current instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon ? 2304.0 : 1024.0);
            if (!valid) {
                this.setTarget(null);
                this.activeTargetUuid = null;
                this.targetLosLostTicks = 0;
                this.getNavigation().stop();
            } else {
                boolean canSee = hasVisualLineOfSight(current);
                boolean isRelayed = droneRelayedThreatUuid != null
                        && droneRelayedThreatUuid.equals(current.getUUID())
                        && level.getGameTime() < droneRelayedThreatExpiresAt;
                if (canSee || isRelayed) {
                    targetLosLostTicks = 0;
                } else {
                    targetLosLostTicks++;
                    if (targetLosLostTicks > 60) {
                        this.setTarget(null);
                        this.activeTargetUuid = null;
                        this.targetLosLostTicks = 0;
                        this.getNavigation().stop();
                        return null;
                    }
                }
                if (++targetPathCheckTicks >= 20) {
                    targetPathCheckTicks = 0;
                    if (!isPathReachable(current)) {
                        blacklistTarget(level, current);
                        this.setTarget(null);
                        this.activeTargetUuid = null;
                        this.targetLosLostTicks = 0;
                        this.getNavigation().stop();
                        return null;
                    }
                }
                return current;
            }
        }
        return findCombatTarget(level, data, scanRange);
    }

    @Nullable
    private LivingEntity findCombatTarget(ServerLevel level, MindChipData data, double scanRange) {
        int priority = data.chipTier() >= 2 ? data.targetPriority() : MindChipData.PRIORITY_CLOSEST;
        if (priority == MindChipData.PRIORITY_OWNER_THREAT && ownerUUID != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.level() == level) {
                LivingEntity attacker = owner.getLastHurtByMob();
                if (attacker != null && attacker.isAlive() && !isAlliedEntity(attacker)
                        && isAllowedCombatTarget(attacker, data)
                        && !isTargetBlacklisted(level, attacker)
                        && this.distanceToSqr(attacker) <= 400.0) {
                    boolean los = hasVisualLineOfSight(attacker);
                    if ((los || Math.abs(attacker.getY() - this.getY()) <= 8.0) && isPathReachable(attacker)) {
                        return attacker;
                    }
                    blacklistTarget(level, attacker);
                }
            }
        }
        // Short-term retaliation if this Mek was recently struck (even from behind/around a corner)
        LivingEntity lastHurtBy = this.getLastHurtByMob();
        if (lastHurtBy != null && (this.tickCount - this.getLastHurtByMobTimestamp()) <= 60
                && lastHurtBy.isAlive() && !isAlliedEntity(lastHurtBy)
                && isAllowedCombatTarget(lastHurtBy, data)
                && !isTargetBlacklisted(level, lastHurtBy)
                && this.distanceToSqr(lastHurtBy) <= 400.0) {
            if (isPathReachable(lastHurtBy)) {
                return lastHurtBy;
            }
            blacklistTarget(level, lastHurtBy);
        }
        // Optional Security Drone sensor relay (already path-verified, <= 24 blocks)
        if (droneRelayedThreatUuid != null && level.getGameTime() < droneRelayedThreatExpiresAt) {
            Entity relayedEnt = level.getEntity(droneRelayedThreatUuid);
            if (relayedEnt instanceof LivingEntity relayed && relayed.isAlive()
                    && !isAlliedEntity(relayed) && isAllowedCombatTarget(relayed, data)
                    && !isTargetBlacklisted(level, relayed)
                    && this.distanceToSqr(relayed) <= 576.0 && isPathReachable(relayed)) {
                return relayed;
            }
        }

        double effectiveBoxRange = Math.max(scanRange, 40.0);
        double maxDistSq = scanRange * scanRange;
        AABB box = this.getBoundingBox().inflate(effectiveBoxRange);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !isAlliedEntity(e) && isAllowedCombatTarget(e, data));
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity c : candidates) {
            boolean isDragon = c instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon;
            if (!isDragon && this.distanceToSqr(c) > maxDistSq) continue;
            if (isDragon && this.distanceToSqr(c) > 2304.0) continue;
            if (isTargetBlacklisted(level, c)) continue;
            boolean visible = hasVisualLineOfSight(c);
            if (!visible) continue; // Strictly enforce optical LOS so unalerted cave/wall mobs are ignored
            if (!isDragon && Math.abs(c.getY() - this.getY()) > 8.0 && !visible) continue;
            if (!isPathReachable(c)) {
                blacklistTarget(level, c);
                continue;
            }
            double score = (priority == MindChipData.PRIORITY_LOWEST_HP)
                    ? c.getHealth()
                    : this.distanceToSqr(c);
            if (score < bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private boolean isAllowedCombatTarget(LivingEntity e, MindChipData data) {
        if (e instanceof EnderMan) return data.targetEndermen();
        if (com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.isHostileMob(e)) {
            return data.targetHostileMobs();
        }
        return (pvpGuard || data.pvpGuard()) && e instanceof Player;
    }

    // --- Mind-Chip 2: MINER & GATHER (MK-I / MK-II / MK-III) ---

    private boolean runMinerAi(ServerLevel level, MindChipData data) {
        double pickupRange = data.chipTier() == 1 ? 8.0 : (data.chipTier() == 2 ? 12.0 : 16.0);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(pickupRange),
                e -> e.isAlive() && !e.getItem().isEmpty());
        for (ItemEntity drop : drops) {
            if (this.distanceToSqr(drop) <= 6.25) {
                ItemStack rem = insertIntoCargo(drop.getItem().copy());
                if (rem.isEmpty()) drop.discard();
                else drop.setItem(rem);
                return true;
            } else if (commandMode != MekFollowerCommandMode.HOLD) {
                this.getNavigation().moveTo(drop, 1.15);
                return true;
            }
        }

        if (isCargoFull() || (data.chipTier() >= 3 && taskTimer % 100 == 0)) {
            offloadCargoToTerminal(level);
            if (isCargoFull()) return true;
        }

        int scanRadius = data.chipTier() == 1 ? 10 : (data.chipTier() == 2 ? 16 : 24);
        BlockPos orePos = findNearestTargetBlock(level, scanRadius, data);
        if (orePos != null) {
            double distSq = this.distanceToSqr(orePos.getX() + 0.5, orePos.getY() + 0.5, orePos.getZ() + 0.5);
            if (distSq <= 9.0) {
                this.getNavigation().stop();
                if (actionCooldown <= 0) {
                    mineMatchingBlock(level, orePos);
                    if (data.chipTier() >= 3) {
                        // MK-III vein-miner chain harvest (up to 4 adjacent matching blocks)
                        int chained = 0;
                        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                            if (chained >= 4) break;
                            BlockPos adj = orePos.relative(dir);
                            if (level.isLoaded(adj) && matchesMinerFilter(level.getBlockState(adj), data)) {
                                mineMatchingBlock(level, adj);
                                chained++;
                            }
                        }
                    }
                    this.swing(InteractionHand.MAIN_HAND);
                    int knowBonus = Math.round(4.0F * (data.knowledge() / (float) MindChipData.MAX_KNOWLEDGE));
                    actionCooldown = Math.max(4, (data.chipTier() >= 2 ? 10 : 15) - knowBonus);
                }
            } else if (commandMode != MekFollowerCommandMode.HOLD) {
                this.getNavigation().moveTo(orePos.getX() + 0.5, orePos.getY(), orePos.getZ() + 0.5, 1.15);
            }
            return true;
        }
        return false;
    }

    private void mineMatchingBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        ItemStack tool = inventory.getItem(SLOT_MAINHAND);
        List<ItemStack> minedDrops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), this, tool);
        level.destroyBlock(pos, false, this);
        statBlocksMined++;
        int harvestedCount = 0;
        String firstDropName = state.getBlock().getName().getString();
        for (ItemStack d : minedDrops) {
            if (harvestedCount == 0 && !d.isEmpty()) firstDropName = d.getHoverName().getString();
            harvestedCount += d.getCount();
            ItemStack rem = insertIntoCargo(d);
            if (!rem.isEmpty()) spawnAtLocation(level, rem);
        }
        int usedSlots = 0;
        for (int i = CARGO_START; i < INVENTORY_SIZE; i++) {
            if (!inventory.getItem(i).isEmpty()) usedSlots++;
        }
        int fillPct = Math.round((usedSlots * 100.0F) / (INVENTORY_SIZE - CARGO_START));
        emitCallout(level, MekCalloutPayload.Category.MINING_HAUL, MekCalloutPayload.Severity.ROUTINE,
                String.format("Harvested %dx %s; cargo at %d%%.", Math.max(1, harvestedCount), firstDropName, fillPct));
    }

    private boolean matchesMinerFilter(BlockState state, MindChipData data) {
        if (state.isAir()) return false;
        if (data.skipVanillaStone() && (state.is(net.minecraft.world.level.block.Blocks.STONE)
                || state.is(net.minecraft.world.level.block.Blocks.DEEPSLATE))) {
            return false;
        }
        if (!data.blockFilterIds().isEmpty()) {
            String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()).toString();
            if (data.blockFilterIds().contains(itemId)) return true;
        }
        return data.oreTagFilter() && state.is(C_ORES_TAG);
    }

    @Nullable
    private BlockPos findNearestTargetBlock(ServerLevel level, int radius, MindChipData data) {
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -3; dy <= 4; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    if (!level.isLoaded(p)) continue;
                    if (matchesMinerFilter(level.getBlockState(p), data)) {
                        double d = p.distSqr(origin);
                        if (d < bestDist) {
                            bestDist = d;
                            best = p;
                        }
                    }
                }
            }
        }
        return best;
    }

    private ItemStack insertIntoCargo(ItemStack stack) {
        ItemStack rem = stack.copy();
        for (int i = CARGO_START; i < INVENTORY_SIZE && !rem.isEmpty(); i++) {
            ItemStack slot = inventory.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, rem)) {
                int space = slot.getMaxStackSize() - slot.getCount();
                if (space > 0) {
                    int move = Math.min(space, rem.getCount());
                    slot.grow(move);
                    rem.shrink(move);
                }
            }
        }
        for (int i = CARGO_START; i < INVENTORY_SIZE && !rem.isEmpty(); i++) {
            if (inventory.getItem(i).isEmpty()) {
                inventory.setItem(i, rem.copy());
                return ItemStack.EMPTY;
            }
        }
        return rem;
    }

    private boolean isCargoFull() {
        for (int i = CARGO_START; i < INVENTORY_SIZE; i++) {
            if (inventory.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    private void offloadCargoToTerminal(ServerLevel level) {
        if (linkedTerminalPos == null || !level.isLoaded(linkedTerminalPos)) return;
        if (!(level.getBlockEntity(linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return;
        for (int i = CARGO_START; i < INVENTORY_SIZE; i++) {
            ItemStack s = inventory.getItem(i);
            if (s.isEmpty()) continue;
            int accepted = terminal.insertItemInternal(s.copy(), false, true, null);
            if (accepted > 0) {
                s.shrink(accepted);
                if (s.isEmpty()) inventory.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    // --- Mind-Chip 3: LOGISTICS & RESTOCK (MK-I / MK-II / MK-III) ---

    private boolean runLogisticsAi(ServerLevel level, MindChipData data) {
        int interval = data.chipTier() == 1 ? 100 : 40;
        if (taskTimer % interval != 0 || !ServerConfig.isMekFollowerAllowTerminalRestock()) return false;
        if (ownerUUID == null || linkedTerminalPos == null || !level.isLoaded(linkedTerminalPos)) return false;
        if (!(level.getBlockEntity(linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return false;

        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        double maxRange = data.chipTier() == 1 ? 24.0 : (data.chipTier() == 2 ? 64.0 : 256.0);
        if (owner == null || owner.level() != level || owner.distanceToSqr(this) > maxRange * maxRange) return false;

        boolean restocked = false;
        Inventory inv = owner.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            int minStock = 0;
            if (s.has(DataComponents.FOOD)) minStock = data.minFoodThreshold();
            else if (s.is(Items.ARROW) || s.is(Items.SPECTRAL_ARROW)) minStock = data.minAmmoThreshold();
            else if (data.chipTier() >= 2 && s.is(Items.TORCH)) minStock = data.minTorchThreshold();
            else if (!data.customRestockIds().isEmpty()
                    && data.customRestockIds().contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString())) {
                minStock = Math.min(32, s.getMaxStackSize());
            } else if (data.chipTier() >= 2 && s.getMaxStackSize() >= 16) {
                minStock = Math.min(16, s.getMaxStackSize());
            }

            minStock = Math.min(minStock, s.getMaxStackSize());
            if (minStock > 0 && s.getCount() < minStock) {
                int needed = minStock - s.getCount();
                ItemStack pulled = terminal.extractItemFromDrives(s.copyWithCount(1), needed, false);
                if (!pulled.isEmpty()) {
                    s.grow(pulled.getCount());
                    statItemsRestocked += pulled.getCount();
                    restocked = true;
                    emitCallout(level, MekCalloutPayload.Category.LOGISTICS_RESTOCK, MekCalloutPayload.Severity.ROUTINE,
                            String.format("Restocked %dx %s to %s.", pulled.getCount(), pulled.getHoverName().getString(), owner.getName().getString()));
                }
            }
        }
        if (restocked) {
            level.sendParticles(CYAN_SPARK, owner.getX(), owner.getY() + 1.0, owner.getZ(), 4, 0.3, 0.3, 0.3, 0.01);
        }
        return restocked;
    }

    // --- Mind-Chip 4: MEDIC & SUPPORT (MK-I / MK-II / MK-III) ---

    private boolean runMedicAi(ServerLevel level, MindChipData data) {
        if (taskTimer % 20 != 0) return false;
        List<Player> allies = level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(16.0), p -> {
            if (!p.isAlive()) return false;
            if (data.medicSelfOnly()) return ownerUUID != null && ownerUUID.equals(p.getUUID());
            return isAlliedEntity(p);
        });
        boolean healed = false;
        float hpThreshold = data.medicHpPercent() / 100.0F;
        for (Player ally : allies) {
            boolean lowHp = ally.getHealth() < ally.getMaxHealth() * hpThreshold;
            boolean hasDebuff = data.chipTier() >= 2 && (ally.hasEffect(MobEffects.POISON) || ally.hasEffect(MobEffects.WITHER)
                    || ally.hasEffect(MobEffects.WEAKNESS) || ally.hasEffect(MobEffects.SLOWNESS)
                    || ally.hasEffect(MobEffects.BLINDNESS) || ally.hasEffect(MobEffects.HUNGER));
            boolean hazard = data.chipTier() >= 3 && (ally.isOnFire() || ally.isUnderWater());
            if (lowHp || hasDebuff || hazard) {
                if (data.chipTier() == 1) {
                    ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, false, true));
                } else if (data.chipTier() == 2) {
                    ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, true));
                    ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0, false, true));
                    clearNegativeEffects(ally);
                } else {
                    if (ally.getHealth() < ally.getMaxHealth() * 0.35F) ally.heal(6.0F);
                    ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1, false, true));
                    ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1, false, true));
                    clearNegativeEffects(ally);
                    if (ally.isOnFire()) ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, true));
                    if (ally.isUnderWater()) ally.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200, 0, false, true));
                }
                level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.4, ally.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
                statStimsApplied++;
                healed = true;
                emitCallout(level, MekCalloutPayload.Category.MEDIC_TRIAGE, MekCalloutPayload.Severity.ROUTINE,
                        String.format("Administered nano-stim to %s (HP restored).", ally.getName().getString()));
            }
        }
        return healed;
    }

    private static void clearNegativeEffects(Player ally) {
        ally.removeEffect(MobEffects.POISON);
        ally.removeEffect(MobEffects.WITHER);
        ally.removeEffect(MobEffects.WEAKNESS);
        ally.removeEffect(MobEffects.SLOWNESS);
        ally.removeEffect(MobEffects.BLINDNESS);
        ally.removeEffect(MobEffects.HUNGER);
    }

    // --- Mind-Chip 5: RECON & SENTRY (MK-I / MK-II / MK-III) ---

    private boolean runSentryAi(ServerLevel level, MindChipData data) {
        LivingEntity threat = validateOrAcquireTarget(level, data, 14.0);
        boolean engaged = false;
        if (threat != null && this.distanceToSqr(threat) <= 196.0) {
            this.setTarget(threat);
            this.getLookControl().setLookAt(threat, 30.0F, 30.0F);
            tryExecuteAioSwordSpecial(level, threat, data);
            if (this.distanceToSqr(threat) <= 9.0 && actionCooldown <= 0) {
                this.swing(InteractionHand.MAIN_HAND);
                float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                dealMeleeAttack(level, threat, dmg);
                actionCooldown = data.chipTier() >= 2 ? 14 : 18;
            }
            engaged = true;
        } else {
            this.setTarget(null);
            this.activeTargetUuid = null;
            this.targetLosLostTicks = 0;
        }

        float sonarRange = data.chipTier() == 1 ? 24.0F : (data.chipTier() == 2 ? 48.0F : 96.0F);
        if (taskTimer % 60 == 0 && ownerUUID != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.level() == level && owner.distanceToSqr(this) <= 4096.0) {
                List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(sonarRange),
                        e -> e.isAlive() && !isAlliedEntity(e) && isAllowedCombatTarget(e, data));
                if (!nearby.isEmpty()) {
                    List<SonarPulseResultPayload.PulsedPlayerTarget> targets = nearby.stream().limit(32)
                            .map(m -> new SonarPulseResultPayload.PulsedPlayerTarget(m.getId(), m.getX(), m.getY(), m.getZ()))
                            .toList();
                    PacketDistributor.sendToPlayer(owner, new SonarPulseResultPayload(
                            getX(), getY() + 1.0, getZ(), sonarRange, 65, List.of(), targets));
                    engaged = true;
                }
            }
        }
        return engaged;
    }

    // --- Save / Load ---

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Energy", energy);
        output.putInt("CommandMode", commandMode.getIndex());
        output.putBoolean("PvpGuard", pvpGuard);
        output.putBoolean("Disabled", disabled);
        if (ownerUUID != null) output.putString("OwnerUUID", ownerUUID.toString());
        if (linkedTerminalPos != null) output.putLong("TerminalPos", linkedTerminalPos.asLong());
        if (linkedTerminalDim != null) output.putString("TerminalDim", linkedTerminalDim);
        if (boundChargerPos != null) output.putLong("BoundChargerPos", boundChargerPos.asLong());
        output.putLong("GuardAnchor", guardAnchor.asLong());
        ValueOutput.TypedOutputList<ItemStack> invList = output.list("FollowerInventory", ItemStack.OPTIONAL_CODEC);
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            invList.add(inventory.getItem(i));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.energy = input.getIntOr("Energy", 0);
        this.commandMode = MekFollowerCommandMode.byIndex(input.getIntOr("CommandMode", 0));
        this.pvpGuard = input.getBooleanOr("PvpGuard", false);
        this.disabled = input.getBooleanOr("Disabled", false);
        input.getString("OwnerUUID").ifPresent(s -> {
            try { this.ownerUUID = UUID.fromString(s); } catch (IllegalArgumentException ignored) {}
        });
        input.getLong("TerminalPos").ifPresent(l -> this.linkedTerminalPos = BlockPos.of(l));
        input.getString("TerminalDim").ifPresent(d -> this.linkedTerminalDim = d);
        input.getLong("BoundChargerPos").ifPresent(l -> this.boundChargerPos = BlockPos.of(l));
        input.getLong("GuardAnchor").ifPresent(l -> this.guardAnchor = BlockPos.of(l));
        ValueInput.TypedInputList<ItemStack> invList = input.listOrEmpty("FollowerInventory", ItemStack.OPTIONAL_CODEC);
        int idx = 0;
        for (ItemStack s : invList) {
            if (idx < INVENTORY_SIZE) {
                inventory.setItem(idx++, s);
            }
        }
        syncEquipmentFromInventory();
        syncDataToClient();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)) {
            return true;
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public void travel(net.minecraft.world.phys.Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(0.085F, travelVector);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.86));
            if (this.horizontalCollision) {
                var vel = this.getDeltaMovement();
                this.setDeltaMovement(vel.x, Math.max(vel.y, 0.42), vel.z);
            }
            if (!level().isClientSide() && travelVector.horizontalDistanceSqr() > 1.0E-4 && energy > 1) {
                consumeInternalFe(1);
            }
            return;
        }
        super.travel(travelVector);
    }

    /**
     * Returns true when this Mek Follower has an active underwater objective (submerged owner,
     * combat target, charge pad, or 3D navigation target) and should dive rather than float.
     */
    private boolean shouldDiveUnderwater(ServerLevel level) {
        LivingEntity combatTarget = this.getTarget();
        if (combatTarget != null && combatTarget.isAlive()) {
            return combatTarget.isInWater() || combatTarget.getY() < this.getY() - 0.75;
        }
        if (this.targetChargerPos != null) {
            return this.targetChargerPos.getY() < this.getY() - 0.75
                    || !level.getFluidState(this.targetChargerPos).isEmpty();
        }
        if ((commandMode == MekFollowerCommandMode.FOLLOW || commandMode == MekFollowerCommandMode.GUARD)
                && ownerUUID != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.level() == level) {
                if (owner.isInWater() || owner.isUnderWater() || owner.getY() < this.getY() - 0.75) {
                    return true;
                }
            }
        }
        BlockPos navTarget = this.getNavigation().getTargetPos();
        if (navTarget != null) {
            return navTarget.getY() < this.getY() - 0.75 || !level.getFluidState(navTarget).isEmpty();
        }
        return false;
    }

    /**
     * Custom amphibious MoveControl providing 3D underwater diving/climbing toward submerged targets,
     * conditional surface buoyancy when idle, and shoreline ledge step-up.
     */
    private static class AmphibiousMekMoveControl extends net.minecraft.world.entity.ai.control.MoveControl {
        AmphibiousMekMoveControl(MekFollowerEntity mob) {
            super(mob);
        }

        @Override
        public void tick() {
            if (!this.mob.isInWater()) {
                super.tick();
                return;
            }
            if (!(this.mob.level() instanceof ServerLevel serverLevel)) return;

            MekFollowerEntity mek = (MekFollowerEntity) this.mob;
            boolean submerged = !serverLevel.getFluidState(mek.blockPosition().above()).isEmpty();
            boolean divingToTarget = mek.shouldDiveUnderwater(serverLevel);

            if (this.operation != Operation.MOVE_TO) {
                var vel = mek.getDeltaMovement();
                if (divingToTarget) {
                    // Maintain neutral buoyancy underwater when momentarily paused near target
                    mek.setDeltaMovement(vel.x, vel.y * 0.6, vel.z);
                } else if (submerged) {
                    // Gently float toward the surface when idle or when owner/target is above water
                    mek.setDeltaMovement(vel.x, Math.max(vel.y, 0.045), vel.z);
                }
                return;
            }

            double dx = this.wantedX - mek.getX();
            double dy = this.wantedY - mek.getY();
            double dz = this.wantedZ - mek.getZ();
            double horizSq = dx * dx + dz * dz;
            double dist3dSq = horizSq + dy * dy;
            if (dist3dSq < 0.04) {
                mek.setZza(0.0F);
                return;
            }

            float targetYaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            mek.setYRot(this.rotlerp(mek.getYRot(), targetYaw, 30.0F));
            float targetXRot = net.minecraft.util.Mth.clamp(
                    (float) (-net.minecraft.util.Mth.atan2(dy, Math.sqrt(horizSq)) * (180.0 / Math.PI)),
                    -65.0F, 65.0F);
            mek.setXRot(this.rotlerp(mek.getXRot(), targetXRot, 20.0F));

            float speed = (float) (this.speedModifier * mek.getAttributeValue(Attributes.MOVEMENT_SPEED));
            mek.setSpeed(Math.max(0.24F, speed));

            var vel = mek.getDeltaMovement();
            double yThrust;
            if (Math.abs(dy) > 0.15) {
                yThrust = net.minecraft.util.Mth.clamp(dy * 0.18, -0.22, 0.22);
            } else if (!divingToTarget && submerged) {
                yThrust = 0.045;
            } else {
                yThrust = 0.0;
            }

            if (mek.horizontalCollision) {
                mek.setDeltaMovement(vel.x, Math.max(vel.y, 0.42), vel.z);
            } else {
                mek.setDeltaMovement(vel.x, net.minecraft.util.Mth.lerp(0.35, vel.y, yThrust), vel.z);
            }
        }
    }
}
