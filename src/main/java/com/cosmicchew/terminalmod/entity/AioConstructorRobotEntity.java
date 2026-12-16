package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioConstructorRobotItem;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.menu.ConstructorRobotMenu;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Flying autonomous AIO Constructor Robot with IRL-calibrated 360,000 FE battery (15 min active at 20 FE/t),
 * automatic <=3% Charge Station Plate docking, 100% recharge cycle, and Terminal restocking.
 */
public class AioConstructorRobotEntity extends PathfinderMob implements MenuProvider {
    public static final int STATUS_IDLE = 0;
    public static final int STATUS_BUILDING = 1;
    public static final int STATUS_RESTOCKING = 2;
    public static final int STATUS_MISSING_ITEMS = 3;
    public static final int STATUS_LOW_BATTERY = 4; // Returning to Charge Pad (<3%)
    public static final int STATUS_CHARGING = 5;    // Charging on Pad (X% -> 100%)
    public static final int STATUS_RETURNING = 6;
    public static final int STATUS_DEPLETED = 7;
    public static final int STATUS_NO_POWER_CELL = 8;
    public static final int STATUS_NO_TERMINAL = 9;
    public static final int STATUS_AT_TERMINAL = 10;
    public static final int STATUS_BUILD_COMPLETE_UNLINKED = 11;

    public static final int ACTIVE_DRAIN_PER_TICK = 20;
    public static final int IDLE_DRAIN_PER_TICK = 2;
    public static final float LOW_BATTERY_THRESHOLD = 0.03F;

    private static final DustParticleOptions BEAM_CYAN = new DustParticleOptions(0xFF00E5FF, 0.9F);

    private static final EntityDataAccessor<Integer> DATA_STATUS =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ENERGY =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_ENERGY =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CELL_TIER =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ACTIVE =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_AUTO_HOLOGRAM =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_ACTIVE_HOLO_PYLON =
            SynchedEntityData.defineId(AioConstructorRobotEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    private final SimpleContainer cargo = new SimpleContainer(ConstructorRobotData.CARGO_SLOTS);
    private final SimpleContainer powerCellContainer = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            return com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            syncFromPowerCell();
        }
    };
    private final SimpleContainer blueprintContainer = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            return com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };
    private final List<ConstructorRobotData.RobotBuildTask> tasks = new ArrayList<>();
    private int energy = 0;
    @Nullable
    private BlockPos linkedTerminalPos = null;
    @Nullable
    private String linkedTerminalDim = null;
    @Nullable
    private BlockPos linkedChargePadPos = null;
    @Nullable
    private String linkedChargePadDim = null;
    private String missingItemName = "";
    private long nextMissingRecheckTick = 0L;
    @Nullable
    private UUID ownerUUID = null;
    private boolean running = false;
    private boolean wasRunningBeforeCharge = false;
    private int status = STATUS_NO_POWER_CELL;
    private int aiCooldown = 0;
    private int placementCooldown = 0;
    private int taskProgressIndex = 0;
    private int taskTotalSteps = 0;
    @Nullable
    private BlockPos targetChargerPos = null;
    private boolean autoDetectHolograms = true;
    @Nullable
    private BlockPos activeHologramPylonPos = null;
    @Nullable
    private BlockPos reservedTargetPos = null;
    @Nullable
    private Vec3 phaseTargetPos = null;
    private float phaseSpeedFactor = 1.0F;

    public AioConstructorRobotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.FLYING_SPEED, 0.65)
                .add(Attributes.MOVEMENT_SPEED, 0.35);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATUS, STATUS_NO_POWER_CELL);
        builder.define(DATA_ENERGY, 0);
        builder.define(DATA_MAX_ENERGY, 0);
        builder.define(DATA_CELL_TIER, -1);
        builder.define(DATA_ACTIVE, false);
        builder.define(DATA_AUTO_HOLOGRAM, true);
        builder.define(DATA_ACTIVE_HOLO_PYLON, Optional.empty());
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return true;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public void aiStep() {
        this.setJumping(false);
        super.aiStep();
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.noPhysics) {
            this.calculateEntityAnimation(false);
            return;
        }
        super.travel(travelVector);
    }

    public SimpleContainer getCargo() { return cargo; }
    public SimpleContainer getPowerCellContainer() { return powerCellContainer; }
    public SimpleContainer getBlueprintContainer() { return blueprintContainer; }
    public ItemStack getInstalledBlueprint() { return blueprintContainer.getItem(0); }
    public ItemStack getInstalledPowerCell() { return powerCellContainer.getItem(0); }
    public boolean hasPowerCell() { return com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(getInstalledPowerCell()); }
    public com.cosmicchew.terminalmod.item.RobotPowerCellTier getPowerCellTier() {
        return com.cosmicchew.terminalmod.item.RobotPowerCellItem.getTier(getInstalledPowerCell());
    }
    public int getCellTierIndex() {
        if (level().isClientSide()) return entityData.get(DATA_CELL_TIER);
        return hasPowerCell() ? getPowerCellTier().getIndex() : -1;
    }
    public int getMaxEnergy() {
        if (level().isClientSide()) return entityData.get(DATA_MAX_ENERGY);
        return hasPowerCell() ? getPowerCellTier().getMaxEnergy() : 0;
    }
    public int getMaxChargeIntake() {
        return hasPowerCell() ? getPowerCellTier().getMaxChargeIntake() : 0;
    }
    public float getFlightSpeedMultiplier() {
        return hasPowerCell() ? getPowerCellTier().getFlightSpeedMultiplier() : 1.0F;
    }
    public int getPlacementIntervalTicks() {
        return hasPowerCell() ? getPowerCellTier().getPlacementIntervalTicks() : 10;
    }
    public int getLowBatteryThresholdFe() {
        return Math.round(getMaxEnergy() * LOW_BATTERY_THRESHOLD);
    }
    public List<ConstructorRobotData.RobotBuildTask> getTasks() { return tasks; }
    public int getEnergy() { return level().isClientSide() ? entityData.get(DATA_ENERGY) : energy; }
    public int getStatus() { return level().isClientSide() ? entityData.get(DATA_STATUS) : status; }
    public boolean isActiveWork() { return level().isClientSide() ? entityData.get(DATA_ACTIVE) : (running && !tasks.isEmpty()); }
    public boolean isRunning() { return running; }

    public int getCommandModeIndex() {
        if (this.status == STATUS_CHARGING) {
            return this.energy >= getMaxEnergy() ? 4 : 3;
        }
        if (this.status == STATUS_RETURNING || this.status == STATUS_LOW_BATTERY) return 2;
        return this.running ? 1 : 0;
    }

    public boolean tryReturnToChargePad(ServerLevel level) {
        BlockPos pad = null;
        if (this.linkedChargePadPos != null && isSameChargePadDimension(level)
                && isChargePadAvailable(level, this.linkedChargePadPos)) {
            pad = this.linkedChargePadPos;
        } else {
            pad = findNearestAvailableChargePlate(level,
                    com.cosmicchew.terminalmod.config.ServerConfig.getRobotChargePadSearchRadius());
        }
        if (pad == null) {
            return false;
        }
        this.running = false;
        this.wasRunningBeforeCharge = false;
        this.targetChargerPos = pad;
        setStatus(STATUS_RETURNING);
        return true;
    }

    public void cycleCommandMode(ServerLevel serverLevel) {
        int next = (getCommandModeIndex() + 1) % 3;
        switch (next) {
            case 1 -> {
                setRunning(true);
                if (this.status != STATUS_BUILDING && this.status != STATUS_RESTOCKING) {
                    setStatus(STATUS_BUILDING);
                }
            }
            case 2 -> returnToChargePad(serverLevel);
            default -> {
                setRunning(false);
                setStatus(STATUS_IDLE);
            }
        }
    }
    public void setRunning(boolean running) {
        this.running = running;
        if (!running && status != STATUS_RETURNING && status != STATUS_CHARGING && status != STATUS_LOW_BATTERY) {
            setStatus(STATUS_IDLE);
        }
    }
    @Nullable public BlockPos getLinkedTerminalPos() { return linkedTerminalPos; }
    @Nullable public String getLinkedTerminalDim() { return linkedTerminalDim; }
    public String getMissingItemName() { return missingItemName; }
    public void setLinkedTerminal(@Nullable BlockPos pos, @Nullable String dim) {
        this.linkedTerminalPos = pos != null ? pos.immutable() : null;
        this.linkedTerminalDim = dim;
    }
    @Nullable public UUID getOwnerUUID() { return ownerUUID; }
    public void setOwnerUUID(@Nullable UUID uuid) { this.ownerUUID = uuid; }
    public int getTaskProgressIndex() { return taskProgressIndex; }
    public int getTaskTotalSteps() { return taskTotalSteps; }
    public boolean isAutoDetectHolograms() {
        return level().isClientSide() ? entityData.get(DATA_AUTO_HOLOGRAM) : autoDetectHolograms;
    }
    public void setAutoDetectHolograms(boolean enabled) {
        this.autoDetectHolograms = enabled;
        if (!level().isClientSide()) {
            this.entityData.set(DATA_AUTO_HOLOGRAM, enabled);
        }
    }
    public Optional<BlockPos> getActiveHologramPylonPos() {
        return level().isClientSide() ? entityData.get(DATA_ACTIVE_HOLO_PYLON) : Optional.ofNullable(activeHologramPylonPos);
    }
    private void setActiveHologramPylonPos(@Nullable BlockPos pos) {
        this.activeHologramPylonPos = pos != null ? pos.immutable() : null;
        if (!level().isClientSide()) {
            this.entityData.set(DATA_ACTIVE_HOLO_PYLON, Optional.ofNullable(this.activeHologramPylonPos));
        }
    }

    private void syncFromPowerCell() {
        if (level().isClientSide()) return;
        ItemStack cell = getInstalledPowerCell();
        if (com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(cell)) {
            this.energy = com.cosmicchew.terminalmod.item.RobotPowerCellItem.getStoredEnergy(cell);
            int max = getPowerCellTier().getMaxEnergy();
            this.entityData.set(DATA_MAX_ENERGY, max);
            this.entityData.set(DATA_ENERGY, this.energy);
            this.entityData.set(DATA_CELL_TIER, getPowerCellTier().getIndex());
            if (this.energy > 0 && (this.status == STATUS_NO_POWER_CELL || this.status == STATUS_DEPLETED)) {
                this.setNoGravity(true);
                setStatus(STATUS_IDLE);
            }
        } else {
            this.energy = 0;
            this.running = false;
            this.getNavigation().stop();
            this.setNoGravity(false);
            setStatus(STATUS_NO_POWER_CELL);
            this.entityData.set(DATA_MAX_ENERGY, 0);
            this.entityData.set(DATA_ENERGY, 0);
            this.entityData.set(DATA_CELL_TIER, -1);
        }
    }

    private void setCellEnergy(int newEnergy) {
        ItemStack cell = getInstalledPowerCell();
        if (!com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(cell)) {
            this.energy = 0;
            if (!level().isClientSide()) {
                this.entityData.set(DATA_ENERGY, 0);
            }
            return;
        }
        com.cosmicchew.terminalmod.item.RobotPowerCellItem.setStoredEnergy(cell, newEnergy);
        this.energy = com.cosmicchew.terminalmod.item.RobotPowerCellItem.getStoredEnergy(cell);
        if (!level().isClientSide()) {
            this.entityData.set(DATA_ENERGY, this.energy);
        }
    }

    public void adminRechargeFull() {
        int maxE = getMaxEnergy();
        if (hasPowerCell()) {
            setCellEnergy(maxE);
        } else {
            this.energy = maxE;
            if (!level().isClientSide()) {
                this.entityData.set(DATA_ENERGY, this.energy);
            }
        }
        this.setHealth(this.getMaxHealth());
        this.removeAllEffects();
        if (this.energy > 0 && !this.isNoGravity()) {
            this.setNoGravity(true);
        }
        if (this.status == STATUS_LOW_BATTERY || this.status == STATUS_DEPLETED || this.status == STATUS_CHARGING) {
            setStatus(STATUS_IDLE);
        }
    }

    public int receiveEnergy(int maxReceive) {
        if (maxReceive <= 0 || !hasPowerCell()) return 0;
        int maxEnergy = getMaxEnergy();
        if (this.energy >= maxEnergy) return 0;
        int space = maxEnergy - this.energy;
        int accepted = Math.min(maxReceive, space);
        setCellEnergy(this.energy + accepted);
        if (this.energy > 0 && !this.isNoGravity()) {
            this.setNoGravity(true);
        }
        if (this.status != STATUS_CHARGING && this.energy < maxEnergy) {
            this.wasRunningBeforeCharge = this.running || this.wasRunningBeforeCharge;
            this.running = false;
            setStatus(STATUS_CHARGING);
        }
        return accepted;
    }

    private void setStatus(int newStatus) {
        this.status = newStatus;
        if (!level().isClientSide()) {
            this.entityData.set(DATA_STATUS, newStatus);
        }
    }

    public void recallToTerminal() {
        this.running = false;
        this.wasRunningBeforeCharge = false;
        setStatus(STATUS_RETURNING);
    }

    public int restockNow(ServerLevel level) {
        if (this.tasks.isEmpty()) return 0;
        if (this.linkedTerminalPos == null || !isSameDimension(level)) {
            this.missingItemName = "";
            setStatus(STATUS_NO_TERMINAL);
            return -1;
        }
        this.running = true;
        this.wasRunningBeforeCharge = false;
        this.nextMissingRecheckTick = 0L;
        var plan = RobotBlueprintHelper.buildPlan(this.tasks.get(0));
        java.util.Map<Item, Integer> neededMap = collectRemainingNeededItems(level, plan);
        if (neededMap.isEmpty()) {
            auditAndDepositExcessCargo(level);
            return 0;
        }
        Item firstNeeded = neededMap.keySet().iterator().next();
        this.missingItemName = "";
        setStatus(STATUS_RESTOCKING);
        int pulled = restockNeededItemsFromTerminal(level, firstNeeded, neededMap);
        if (countCargoItem(firstNeeded) > 0) {
            this.missingItemName = "";
            setStatus(STATUS_BUILDING);
        } else if (pulled > 0) {
            // Pulled later items even though firstNeeded wasn't present
            this.missingItemName = new ItemStack(firstNeeded).getHoverName().getString();
            setStatus(STATUS_MISSING_ITEMS);
        } else {
            this.missingItemName = new ItemStack(firstNeeded).getHoverName().getString();
            setStatus(STATUS_MISSING_ITEMS);
        }
        return pulled;
    }

    public void returnToChargePad(ServerLevel level) {
        initiatePostBuildReturn(level);
    }

    /**
     * Post-build / return priority chain:
     * 1. Linked Charge Pad (if bound, valid, and unoccupied)
     * 2. Nearest unoccupied Charge Pad within 48 blocks of robot or linked AIO Terminal
     * 3. Fallback to linked AIO Terminal
     * 4. Hold safely with STATUS_BUILD_COMPLETE_UNLINKED
     */
    public void initiatePostBuildReturn(ServerLevel level) {
        this.running = false;
        this.wasRunningBeforeCharge = false;
        if (this.linkedChargePadPos != null && isSameChargePadDimension(level)
                && isChargePadAvailable(level, this.linkedChargePadPos)) {
            this.targetChargerPos = this.linkedChargePadPos;
            setStatus(STATUS_LOW_BATTERY);
            return;
        }
        BlockPos openPad = findNearestAvailableChargePlate(level, 48);
        if (openPad != null) {
            this.targetChargerPos = openPad;
            setStatus(STATUS_LOW_BATTERY);
            return;
        }
        if (this.linkedTerminalPos != null && isSameDimension(level)) {
            this.targetChargerPos = null;
            setStatus(STATUS_RETURNING);
            return;
        }
        this.targetChargerPos = null;
        this.phaseTargetPos = null;
        setStatus(STATUS_BUILD_COMPLETE_UNLINKED);
    }

    private boolean isSameChargePadDimension(Level level) {
        return this.linkedChargePadDim == null
                || this.linkedChargePadDim.equals(level.dimension().identifier().toString());
    }

    private boolean isChargePadAvailable(ServerLevel level, BlockPos padPos) {
        if (!level.isLoaded(padPos)) return false;
        if (!(level.getBlockEntity(padPos) instanceof ChargeStationPlateBlockEntity)) return false;
        BlockState above = level.getBlockState(padPos.above());
        if (!above.isAir() && !above.canBeReplaced()) return false;
        Vec3 padCenter = Vec3.atCenterOf(padPos);
        for (AioConstructorRobotEntity other : level.getEntitiesOfClass(AioConstructorRobotEntity.class,
                new net.minecraft.world.phys.AABB(padPos).inflate(2.0))) {
            if (other != this && other.position().distanceToSqr(padCenter) < 2.25) {
                return false;
            }
        }
        return true;
    }

    public void resetTaskProgressForRelocation() {
        this.taskProgressIndex = 0;
        this.taskTotalSteps = 0;
        this.reservedTargetPos = null;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    public void clearAllTasks() {
        this.running = false;
        this.wasRunningBeforeCharge = false;
        this.tasks.clear();
        this.taskProgressIndex = 0;
        this.taskTotalSteps = 0;
        this.reservedTargetPos = null;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        setStatus(STATUS_IDLE);
    }

    public void recallToPlayer(ServerPlayer sp) {
        this.running = false;
        this.wasRunningBeforeCharge = false;
        this.targetChargerPos = null;
        this.reservedTargetPos = null;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        if (sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.ConstructorRobotMenu) {
            sp.closeContainer();
        }

        ItemStack drop = new ItemStack(ModItems.AIO_CONSTRUCTOR_ROBOT.get());
        AioConstructorRobotItem.setRobotData(drop, saveToData());
        if (!sp.getInventory().add(drop)) {
            sp.drop(drop, false);
        }

        ItemStack bp = this.blueprintContainer.getItem(0);
        if (!bp.isEmpty()) {
            ItemStack bpCopy = bp.copy();
            this.blueprintContainer.setItem(0, ItemStack.EMPTY);
            if (!sp.getInventory().add(bpCopy)) {
                sp.drop(bpCopy, false);
            }
        }

        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(BEAM_CYAN, getX(), getY() + 0.5, getZ(), 16, 0.25, 0.25, 0.25, 0.05);
            serverLevel.playSound(null, sp.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.15F);
        }
        sp.sendOverlayMessage(Component.translatable("aioterminalmod.message.constructor_bot.recalled")
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        this.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }

    public void loadFromData(ConstructorRobotData data) {
        this.linkedTerminalPos = data.terminalPos().orElse(null);
        this.linkedTerminalDim = data.terminalDim().orElse(null);
        this.linkedChargePadPos = data.chargePadPos().orElse(null);
        this.linkedChargePadDim = data.chargePadDim().orElse(null);
        this.tasks.clear();
        this.tasks.addAll(data.tasks());
        this.cargo.clearContent();
        for (int i = 0; i < Math.min(ConstructorRobotData.CARGO_SLOTS, data.cargo().size()); i++) {
            this.cargo.setItem(i, data.cargo().get(i).copy());
        }
        if (data.powerCell().isPresent() && com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(data.powerCell().get())) {
            this.powerCellContainer.setItem(0, data.powerCell().get().copy());
        } else if (data.energy() > 0) {
            ItemStack legacyCell = new ItemStack(com.cosmicchew.terminalmod.init.ModItems.HIGH_DENSITY_LI_ION_CELL.get());
            com.cosmicchew.terminalmod.item.RobotPowerCellItem.setStoredEnergy(legacyCell, data.energy());
            this.powerCellContainer.setItem(0, legacyCell);
        } else {
            this.powerCellContainer.setItem(0, ItemStack.EMPTY);
        }
        syncFromPowerCell();
    }

    public ConstructorRobotData saveToData() {
        List<ItemStack> cargoCopy = new ArrayList<>(ConstructorRobotData.CARGO_SLOTS);
        for (int i = 0; i < ConstructorRobotData.CARGO_SLOTS; i++) {
            cargoCopy.add(this.cargo.getItem(i).copy());
        }
        Optional<ItemStack> cellCopy = hasPowerCell() ? Optional.of(getInstalledPowerCell().copy()) : Optional.empty();
        return new ConstructorRobotData(
                this.energy,
                Optional.ofNullable(this.linkedTerminalPos),
                Optional.ofNullable(this.linkedTerminalDim),
                List.copyOf(this.tasks),
                cargoCopy,
                cellCopy,
                Optional.ofNullable(this.linkedChargePadPos),
                Optional.ofNullable(this.linkedChargePadDim)
        );
    }

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);

        // Require an installed Power Cell
        if (!hasPowerCell()) {
            if (this.status != STATUS_NO_POWER_CELL) {
                this.wasRunningBeforeCharge = this.running || this.wasRunningBeforeCharge;
                this.running = false;
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                this.noPhysics = false;
                this.setNoGravity(false);
                setStatus(STATUS_NO_POWER_CELL);
            }
            this.entityData.set(DATA_ENERGY, 0);
            this.entityData.set(DATA_MAX_ENERGY, 0);
            this.entityData.set(DATA_CELL_TIER, -1);
            this.entityData.set(DATA_ACTIVE, false);
            return;
        }

        // Water-clearance safeguard: never stall if submerged (unless building an explicit underwater target)
        if ((this.isInWater() || !serverLevel.getFluidState(blockPosition()).isEmpty())
                && (this.phaseTargetPos == null || this.phaseTargetPos.y >= blockPosition().getY())) {
            var vel = this.getDeltaMovement();
            this.setDeltaMovement(vel.x, Math.max(vel.y, 0.14), vel.z);
        }

        // Per-tick IRL-calibrated battery drain
        boolean isDockedCharging = (this.status == STATUS_CHARGING);
        if (!isDockedCharging && this.energy > 0) {
            boolean isActiveDrain = this.running || this.status == STATUS_LOW_BATTERY || this.status == STATUS_RETURNING
                    || this.phaseTargetPos != null;
            int activeDrain = (int) Math.max(0, Math.round(ACTIVE_DRAIN_PER_TICK * com.cosmicchew.terminalmod.config.ServerConfig.getRobotActiveDrainMultiplier()));
            int drain = isActiveDrain ? activeDrain : IDLE_DRAIN_PER_TICK;
            setCellEnergy(Math.max(0, this.energy - drain));
        }

        // If hit 0 FE mid-flight, gently settle to ground in DEPLETED state
        if (this.energy <= 0 && !isDockedCharging) {
            if (this.status != STATUS_DEPLETED) {
                this.wasRunningBeforeCharge = this.running || this.wasRunningBeforeCharge;
                this.running = false;
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                this.noPhysics = false;
                this.setNoGravity(false);
                setStatus(STATUS_DEPLETED);
            }
            this.entityData.set(DATA_ENERGY, 0);
            this.entityData.set(DATA_ACTIVE, false);
            return;
        } else {
            this.noPhysics = true;
            if (!this.isNoGravity()) {
                this.setNoGravity(true);
            }
        }

        // Smooth 20-TPS phase-through-blocks flight toward active target
        this.setJumping(false);
        if (this.phaseTargetPos != null) {
            applyPhaseFlightStep(this.phaseTargetPos, getFlightSpeedMultiplier() * this.phaseSpeedFactor);
        } else {
            this.setDeltaMovement(Vec3.ZERO);
        }

        int maxEnergy = getMaxEnergy();
        this.entityData.set(DATA_ENERGY, this.energy);
        this.entityData.set(DATA_MAX_ENERGY, maxEnergy);
        this.entityData.set(DATA_CELL_TIER, getPowerCellTier().getIndex());
        this.entityData.set(DATA_ACTIVE, this.running && !this.tasks.isEmpty());

        this.placementCooldown++;
        if (++this.aiCooldown < 2) return;
        this.aiCooldown = 0;

        float speedMult = getFlightSpeedMultiplier();

        // Handle Docked Charging until 100%
        if (this.status == STATUS_CHARGING) {
            this.phaseTargetPos = null;
            this.getNavigation().stop();
            if (this.energy >= maxEnergy) {
                setCellEnergy(maxEnergy);
                this.targetChargerPos = null;
                serverLevel.playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.8F, 1.5F);
                if (this.wasRunningBeforeCharge && !this.tasks.isEmpty()) {
                    this.running = true;
                    this.wasRunningBeforeCharge = false;
                    setStatus(STATUS_BUILDING);
                } else {
                    this.wasRunningBeforeCharge = false;
                    setStatus(STATUS_IDLE);
                }
            } else {
                // Spawn subtle cyan charging ring while docked
                if (serverLevel.getGameTime() % 5 == 0) {
                    for (int i = 0; i < 4; i++) {
                        double angle = (serverLevel.getGameTime() * 0.25) + (i * Math.PI * 0.5);
                        serverLevel.sendParticles(BEAM_CYAN,
                                getX() + Math.cos(angle) * 0.55,
                                getY() + 0.2,
                                getZ() + Math.sin(angle) * 0.55,
                                1, 0, 0, 0, 0);
                    }
                }
            }
            return;
        }

        // Trigger <= 3% Low-Battery Return to Nearest Charge Station Plate
        if (this.energy <= getLowBatteryThresholdFe() && this.status != STATUS_LOW_BATTERY) {
            this.wasRunningBeforeCharge = this.running || this.wasRunningBeforeCharge;
            this.running = false;
            setStatus(STATUS_LOW_BATTERY);
            this.targetChargerPos = findNearestPoweredChargePlate(serverLevel);
        }

        if (this.status == STATUS_LOW_BATTERY) {
            if (this.targetChargerPos == null || !(serverLevel.getBlockEntity(this.targetChargerPos) instanceof ChargeStationPlateBlockEntity plate)
                    || plate.getStoredEnergy() <= 0) {
                this.targetChargerPos = findNearestPoweredChargePlate(serverLevel);
            }
            if (this.targetChargerPos != null) {
                Vec3 padCenter = new Vec3(this.targetChargerPos.getX() + 0.5, this.targetChargerPos.getY() + 0.25, this.targetChargerPos.getZ() + 0.5);
                if (this.position().distanceToSqr(padCenter) > 1.44) {
                    setPhaseTarget(padCenter, 1.25F);
                } else {
                    this.phaseTargetPos = null;
                    this.getNavigation().stop();
                    this.setDeltaMovement(Vec3.ZERO);
                    this.setPos(padCenter.x, this.targetChargerPos.getY() + 0.20, padCenter.z);
                    setStatus(STATUS_CHARGING);
                }
            }
            return;
        }

        if (this.status == STATUS_RETURNING) {
            if (this.linkedTerminalPos == null || !isSameDimension(serverLevel)) {
                this.phaseTargetPos = null;
                setStatus(STATUS_IDLE);
                return;
            }
            Vec3 returnTarget = new Vec3(
                    this.linkedTerminalPos.getX() + 0.5,
                    this.linkedTerminalPos.getY() + 1.2,
                    this.linkedTerminalPos.getZ() + 0.5);
            if (distanceToSqr(returnTarget) > 4.0) {
                setPhaseTarget(returnTarget, 1.15F);
            } else {
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                auditAndDepositExcessCargo(serverLevel);
                setStatus(STATUS_AT_TERMINAL);
            }
            return;
        }

        if (!this.running || this.tasks.isEmpty()) {
            this.phaseTargetPos = null;
            if (this.autoDetectHolograms && this.tickCount % 20 == 0 && tryAdoptHologramTask(serverLevel)) {
                return;
            }
            if (this.status != STATUS_AT_TERMINAL && this.status != STATUS_BUILD_COMPLETE_UNLINKED) {
                setStatus(STATUS_IDLE);
            }
            return;
        }

        com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity activePylon = null;
        if (this.activeHologramPylonPos != null) {
            if (serverLevel.getBlockEntity(this.activeHologramPylonPos) instanceof com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity p
                    && p.isBroadcastingToRobots()) {
                activePylon = p;
            } else {
                setActiveHologramPylonPos(null);
                this.reservedTargetPos = null;
                if (!this.tasks.isEmpty()) this.tasks.remove(0);
                if (this.tasks.isEmpty()) {
                    this.running = false;
                    setStatus(STATUS_IDLE);
                }
                return;
            }
        }

        ConstructorRobotData.RobotBuildTask activeTask = this.tasks.get(0);
        List<RobotBlueprintHelper.PlacementStep> plan = RobotBlueprintHelper.buildPlan(activeTask);
        this.taskTotalSteps = plan.size();

        // Layer 2: Bottom-Up (Y Ascending) + Cargo-Aware Nearest-Neighbor Selection
        Player ownerPlayer = getTrackedOwnerPlayer(serverLevel);
        int completedCount = 0;
        int lowestIncompleteY = Integer.MAX_VALUE;
        List<RobotBlueprintHelper.PlacementStep> replaceable = new ArrayList<>();
        for (RobotBlueprintHelper.PlacementStep step : plan) {
            if (!serverLevel.isLoaded(step.pos())) continue;
            BlockState existing = serverLevel.getBlockState(step.pos());
            if (existing.equals(step.state()) || existing.is(step.state().getBlock())) {
                completedCount++;
                continue;
            }
            if (canClearOrReplace(serverLevel, step.pos(), existing, ownerPlayer)) {
                replaceable.add(step);
                if (step.pos().getY() < lowestIncompleteY) {
                    lowestIncompleteY = step.pos().getY();
                }
            }
        }
        this.taskProgressIndex = completedCount;

        RobotBlueprintHelper.PlacementStep nextStep = null;
        if (lowestIncompleteY != Integer.MAX_VALUE) {
            RobotBlueprintHelper.PlacementStep bestInCargo = null;
            double bestInCargoDist = Double.MAX_VALUE;
            RobotBlueprintHelper.PlacementStep bestFallback = null;
            double bestFallbackDist = Double.MAX_VALUE;

            for (RobotBlueprintHelper.PlacementStep step : replaceable) {
                if (step.pos().getY() != lowestIncompleteY) continue;
                double dSq = this.distanceToSqr(Vec3.atCenterOf(step.pos()));
                Item reqItem = step.state().getBlock().asItem();
                if (hasCargoItem(reqItem)) {
                    if (dSq < bestInCargoDist) {
                        if (activePylon == null || activePylon.tryReserveBlock(step.pos(), this.getUUID(), serverLevel.getGameTime())) {
                            bestInCargo = step;
                            bestInCargoDist = dSq;
                        }
                    }
                } else if (dSq < bestFallbackDist) {
                    if (activePylon == null || activePylon.tryReserveBlock(step.pos(), this.getUUID(), serverLevel.getGameTime())) {
                        bestFallback = step;
                        bestFallbackDist = dSq;
                    }
                }
            }
            nextStep = (bestInCargo != null) ? bestInCargo : bestFallback;
            if (nextStep != null) {
                this.reservedTargetPos = nextStep.pos();
            }
        }

        if (nextStep == null) {
            BlockPos controllerSweepPos = null;
            for (RobotBlueprintHelper.PlacementStep step : plan) {
                var blk = step.state().getBlock();
                if (blk instanceof com.cosmicchew.terminalmod.block.NuclearReactorBlock
                        || blk instanceof com.cosmicchew.terminalmod.block.PowerBankBlock
                        || blk instanceof com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock) {
                    controllerSweepPos = step.pos();
                    break;
                }
            }
            if (controllerSweepPos == null && !plan.isEmpty()) {
                controllerSweepPos = plan.get(0).pos();
            }
            if (controllerSweepPos != null) {
                com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.notifyNearbyReactors(serverLevel, controllerSweepPos);
                com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock.notifyNearbyPowerBanks(serverLevel, controllerSweepPos);
                com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock.notifyNearbyTurbines(serverLevel, controllerSweepPos);
            }
            if (activePylon != null) {
                if (completedCount >= plan.size()) {
                    activePylon.markCompleted(serverLevel);
                }
                setActiveHologramPylonPos(null);
                this.reservedTargetPos = null;
            }
            this.tasks.remove(0);
            serverLevel.playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.7F, 1.4F);
            if (this.tasks.isEmpty()) {
                initiatePostBuildReturn(serverLevel);
            }
            return;
        }

        // Layer 3: 4.0-Block Hover-Reach Placement + Soft-Clutter Handling
        Item neededItem = nextStep.state().getBlock().asItem();
        if (hasCargoItem(neededItem)) {
            setStatus(STATUS_BUILDING);
            Vec3 targetVec = Vec3.atCenterOf(nextStep.pos());
            Vec3 hoverVec = new Vec3(nextStep.pos().getX() + 0.5, nextStep.pos().getY() + 1.2, nextStep.pos().getZ() + 0.5);
            double distSq = this.distanceToSqr(targetVec);
            if (distSq > 16.0) {
                setPhaseTarget(hoverVec, 1.2F);
            } else {
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                faceToward(targetVec);
                if (this.placementCooldown >= getPlacementIntervalTicks()) {
                    if (!serverLevel.isLoaded(nextStep.pos())) return;
                    BlockState curState = serverLevel.getBlockState(nextStep.pos());
                    if (!curState.isAir() && !curState.canBeReplaced()) {
                        if (!instaMineObstruction(serverLevel, nextStep.pos(), curState, ownerPlayer)) {
                            return;
                        }
                        curState = serverLevel.getBlockState(nextStep.pos());
                    }
                    if ((curState.isAir() || curState.canBeReplaced()) && consumeCargoItem(neededItem)) {
                        this.placementCooldown = 0;
                        serverLevel.setBlock(nextStep.pos(), nextStep.state(), 3);
                        com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.notifyNearbyReactors(serverLevel, nextStep.pos());
                        com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock.notifyNearbyPowerBanks(serverLevel, nextStep.pos());
                        com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock.notifyNearbyTurbines(serverLevel, nextStep.pos());
                        serverLevel.playSound(null, nextStep.pos(), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.65F, 1.15F);
                        spawnPlacementBeam(serverLevel, targetVec);
                        if (activePylon != null) {
                            activePylon.releaseReservation(nextStep.pos(), this.getUUID());
                            this.reservedTargetPos = null;
                        }
                    }
                }
            }
        } else {
            if (this.linkedTerminalPos == null || !isSameDimension(serverLevel)) {
                this.missingItemName = "";
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                setStatus(STATUS_NO_TERMINAL);
                return;
            }
            if (this.status == STATUS_MISSING_ITEMS && serverLevel.getGameTime() < this.nextMissingRecheckTick) {
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                return;
            }
            if (countInLinkedTerminal(serverLevel, neededItem) <= 0) {
                this.missingItemName = new ItemStack(neededItem).getHoverName().getString();
                this.nextMissingRecheckTick = serverLevel.getGameTime() + 20L;
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                setStatus(STATUS_MISSING_ITEMS);
                return;
            }
            this.missingItemName = "";
            setStatus(STATUS_RESTOCKING);
            Vec3 termVec = Vec3.atCenterOf(this.linkedTerminalPos);
            Vec3 termHover = new Vec3(this.linkedTerminalPos.getX() + 0.5, this.linkedTerminalPos.getY() + 1.2, this.linkedTerminalPos.getZ() + 0.5);
            if (this.distanceToSqr(termVec) > 16.0) {
                setPhaseTarget(termHover, 1.2F);
            } else {
                this.phaseTargetPos = null;
                this.getNavigation().stop();
                faceToward(termVec);
                java.util.Map<Item, Integer> neededMap = collectRemainingNeededItems(serverLevel, plan);
                int extracted = restockNeededItemsFromTerminal(serverLevel, neededItem, neededMap);
                if (extracted <= 0) {
                    this.missingItemName = new ItemStack(neededItem).getHoverName().getString();
                    this.nextMissingRecheckTick = serverLevel.getGameTime() + 20L;
                    setStatus(STATUS_MISSING_ITEMS);
                }
            }
        }
    }

    private boolean tryAdoptHologramTask(ServerLevel level) {
        int workRange = com.cosmicchew.terminalmod.config.ServerConfig.getRobotMaxWorkRange();
        var pylon = findBroadcastingPylonNear(level, blockPosition(), workRange);
        if (pylon == null && this.linkedTerminalPos != null && isSameDimension(level)) {
            pylon = findBroadcastingPylonNear(level, this.linkedTerminalPos, workRange);
        }
        if (pylon == null) return false;
        var bp = pylon.getBlueprintData();
        if (bp == null) return false;

        int maxDim = Math.max(bp.dimensions().getX(), Math.max(bp.dimensions().getY(), bp.dimensions().getZ()));
        ConstructorRobotData.RobotBuildTask task = new ConstructorRobotData.RobotBuildTask(
                2, maxDim, pylon.getBlueprintAnchorWorldPos(), pylon.getBlueprintFacing(), true, Optional.of(bp));
        var plan = RobotBlueprintHelper.buildPlan(task);
        boolean hasUnplaced = false;
        for (var step : plan) {
            BlockState st = level.getBlockState(step.pos());
            if (!st.is(step.state().getBlock()) && (st.isAir() || st.canBeReplaced())) {
                hasUnplaced = true;
                break;
            }
        }
        if (!hasUnplaced) return false;
        this.tasks.add(task);
        setActiveHologramPylonPos(pylon.getBlockPos());
        this.running = true;
        return true;
    }

    @Nullable
    private static com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity findBroadcastingPylonNear(
            ServerLevel level, BlockPos center, int radius) {
        int minCx = (center.getX() - radius) >> 4;
        int maxCx = (center.getX() + radius) >> 4;
        int minCz = (center.getZ() - radius) >> 4;
        int maxCz = (center.getZ() + radius) >> 4;
        com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity best = null;
        double bestDistSq = (double) radius * radius;
        long gameTime = level.getGameTime();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                var chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity pylon
                            && pylon.isBroadcastingToRobots()
                            && gameTime > pylon.getCompletionPulseUntil()) {
                        double d = pylon.getBlockPos().distSqr(center);
                        if (d <= bestDistSq) {
                            bestDistSq = d;
                            best = pylon;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private BlockPos findNearestPoweredChargePlate(ServerLevel level) {
        int rad = com.cosmicchew.terminalmod.config.ServerConfig.getRobotChargePadSearchRadius();
        if (this.linkedChargePadPos != null && isSameChargePadDimension(level)
                && level.isLoaded(this.linkedChargePadPos)
                && level.getBlockEntity(this.linkedChargePadPos) instanceof ChargeStationPlateBlockEntity linkedPlate
                && linkedPlate.getStoredEnergy() > 0
                && isChargePadAvailable(level, this.linkedChargePadPos)) {
            return this.linkedChargePadPos;
        }
        BlockPos best = findPlateNear(level, blockPosition(), rad, Math.max(16, rad / 2), true);
        if (best == null && this.linkedTerminalPos != null && isSameDimension(level)) {
            best = findPlateNear(level, this.linkedTerminalPos, rad, Math.max(16, rad / 2), true);
        }
        return best;
    }

    @Nullable
    private BlockPos findNearestAvailableChargePlate(ServerLevel level, int rad) {
        BlockPos best = findPlateNear(level, blockPosition(), rad, Math.max(16, rad / 2), false);
        if (best == null && this.linkedTerminalPos != null && isSameDimension(level)) {
            best = findPlateNear(level, this.linkedTerminalPos, rad, Math.max(16, rad / 2), false);
        }
        return best;
    }

    @Nullable
    private BlockPos findPlateNear(ServerLevel level, BlockPos center, int hRadius, int vRadius, boolean requireEnergy) {
        int minChunkX = (center.getX() - hRadius) >> 4;
        int maxChunkX = (center.getX() + hRadius) >> 4;
        int minChunkZ = (center.getZ() - hRadius) >> 4;
        int maxChunkZ = (center.getZ() + hRadius) >> 4;

        BlockPos bestPos = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChargeStationPlateBlockEntity plate && (!requireEnergy || plate.getStoredEnergy() > 0)) {
                        BlockPos p = plate.getBlockPos();
                        if (Math.abs(p.getY() - center.getY()) > vRadius) continue;
                        if (!isChargePadAvailable(level, p)) continue;
                        double dSq = p.distSqr(center);
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            bestPos = p.immutable();
                        }
                    }
                }
            }
        }
        return bestPos;
    }

    private void setPhaseTarget(Vec3 target, float speedFactor) {
        this.phaseTargetPos = target;
        this.phaseSpeedFactor = speedFactor;
        this.getNavigation().stop();
    }

    private void applyPhaseFlightStep(Vec3 target, float speedMultiplier) {
        Vec3 delta = target.subtract(this.position());
        double dist = delta.length();
        if (dist < 1.0e-4) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        faceToward(target);
        // Direct 3D straight-line vector movement scaled by cell tier & state factor
        double stepDist = Math.min(dist, 0.25 * Math.max(0.5, speedMultiplier));
        Vec3 step = delta.scale(stepDist / dist);
        this.noPhysics = true;
        this.setDeltaMovement(step);
        this.move(MoverType.SELF, step);
    }

    private void faceToward(Vec3 target) {
        double dx = target.x - this.getX();
        double dz = target.z - this.getZ();
        if (dx * dx + dz * dz > 1.0e-5) {
            float targetYaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            this.setYRot(targetYaw);
            this.yBodyRot = targetYaw;
            this.yHeadRot = targetYaw;
        }
    }

    @Nullable
    private Player getTrackedOwnerPlayer(ServerLevel level) {
        if (this.ownerUUID == null || level.getServer() == null) return null;
        return level.getServer().getPlayerList().getPlayer(this.ownerUUID);
    }

    private boolean canClearOrReplace(ServerLevel level, BlockPos pos, BlockState existing, @Nullable Player ownerPlayer) {
        if (existing.isAir() || existing.canBeReplaced()) {
            return true;
        }
        if (existing.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (ownerPlayer != null && !NetworkSecurityHelper.canOpenDriveBay(level, pos, ownerPlayer)) {
            return false;
        }
        return true;
    }

    private boolean instaMineObstruction(ServerLevel level, BlockPos pos, BlockState curState, @Nullable Player ownerPlayer) {
        if (!canClearOrReplace(level, pos, curState, ownerPlayer)) {
            return false;
        }
        List<ItemStack> drops = Block.getDrops(curState, level, pos, level.getBlockEntity(pos), null, ItemStack.EMPTY);
        if (drops.isEmpty() && curState.getFluidState().isEmpty()) {
            Item fallbackItem = curState.getBlock().asItem();
            if (fallbackItem != Items.AIR) {
                drops = List.of(new ItemStack(fallbackItem));
            }
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            ItemStack overflow = insertIntoCargo(drop);
            if (!overflow.isEmpty()) {
                ItemEntity dropped = new ItemEntity(level, this.getX(), this.getY() + 0.3, this.getZ(), overflow);
                dropped.setDefaultPickUpDelay();
                level.addFreshEntity(dropped);
            }
        }
        level.levelEvent(2001, pos, Block.getId(curState));
        level.removeBlock(pos, false);
        if (this.energy > 0) {
            setCellEnergy(Math.max(0, this.energy - 50));
        }
        return true;
    }

    public java.util.Map<Item, Integer> collectRemainingNeededItems(ServerLevel level, List<RobotBlueprintHelper.PlacementStep> plan) {
        Player ownerPlayer = getTrackedOwnerPlayer(level);
        java.util.Map<Item, Integer> needed = new java.util.LinkedHashMap<>();
        for (var step : plan) {
            if (!level.isLoaded(step.pos())) continue;
            BlockState existing = level.getBlockState(step.pos());
            if (existing.is(step.state().getBlock())) continue;
            if (!canClearOrReplace(level, step.pos(), existing, ownerPlayer)) continue;
            Item item = step.state().getBlock().asItem();
            if (item == Items.AIR) continue;
            needed.merge(item, 1, Integer::sum);
        }
        java.util.Map<Item, Integer> remaining = new java.util.LinkedHashMap<>();
        for (var entry : needed.entrySet()) {
            int rem = Math.max(0, entry.getValue() - countCargoItem(entry.getKey()));
            if (rem > 0) {
                remaining.put(entry.getKey(), rem);
            }
        }
        return remaining;
    }

    public Map<Item, Integer> collectTotalIncompleteTaskItems(ServerLevel level) {
        Player ownerPlayer = getTrackedOwnerPlayer(level);
        Map<Item, Integer> totalNeeded = new LinkedHashMap<>();
        for (ConstructorRobotData.RobotBuildTask task : this.tasks) {
            List<RobotBlueprintHelper.PlacementStep> plan = RobotBlueprintHelper.buildPlan(task);
            for (RobotBlueprintHelper.PlacementStep step : plan) {
                if (!level.isLoaded(step.pos())) continue;
                BlockState existing = level.getBlockState(step.pos());
                if (existing.is(step.state().getBlock())) continue;
                if (!canClearOrReplace(level, step.pos(), existing, ownerPlayer)) continue;
                Item item = step.state().getBlock().asItem();
                if (item == Items.AIR) continue;
                totalNeeded.merge(item, 1, Integer::sum);
            }
        }
        return totalNeeded;
    }

    /**
     * Audits the 18-slot Cargo Inventory against all remaining incomplete blueprint tasks
     * and deposits any unneeded items or excess quantities into the bound AIO Terminal.
     */
    private void auditAndDepositExcessCargo(ServerLevel level) {
        if (this.linkedTerminalPos == null || !isSameDimension(level) || !level.isLoaded(this.linkedTerminalPos)) return;
        if (!(level.getBlockEntity(this.linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return;

        Map<Item, Integer> totalNeeded = collectTotalIncompleteTaskItems(level);
        Map<Item, Integer> retainedCounts = new HashMap<>();
        boolean depositedAny = false;

        for (int i = 0; i < this.cargo.getContainerSize(); i++) {
            ItemStack slotStack = this.cargo.getItem(i);
            if (slotStack.isEmpty()) continue;

            Item item = slotStack.getItem();
            int maxKeep = totalNeeded.getOrDefault(item, 0);
            int alreadyKept = retainedCounts.getOrDefault(item, 0);
            int keepFromSlot = Math.max(0, Math.min(slotStack.getCount(), maxKeep - alreadyKept));
            retainedCounts.put(item, alreadyKept + keepFromSlot);

            int excessCount = slotStack.getCount() - keepFromSlot;
            if (excessCount > 0) {
                ItemStack toDeposit = slotStack.copyWithCount(excessCount);
                int accepted = terminal.insertItemInternal(toDeposit, false, true, null);
                if (accepted > 0) {
                    slotStack.shrink(accepted);
                    if (slotStack.isEmpty()) {
                        this.cargo.setItem(i, ItemStack.EMPTY);
                    }
                    depositedAny = true;
                }
            }
        }

        if (depositedAny) {
            this.cargo.setChanged();
        }
    }

    private int restockNeededItemsFromTerminal(ServerLevel level, Item priorityItem, java.util.Map<Item, Integer> neededMap) {
        auditAndDepositExcessCargo(level);
        int totalPulled = restockFromTerminal(level, priorityItem, Math.min(64, neededMap.getOrDefault(priorityItem, 64)));
        for (var entry : neededMap.entrySet()) {
            Item item = entry.getKey();
            if (item == priorityItem) continue;
            int want = Math.min(64, entry.getValue());
            if (want > 0) {
                totalPulled += restockFromTerminal(level, item, want);
            }
        }
        return totalPulled;
    }

    private int restockFromTerminal(ServerLevel level, Item neededItem, int maxAmount) {
        if (this.linkedTerminalPos == null || !isSameDimension(level) || !level.isLoaded(this.linkedTerminalPos)) return 0;
        if (!(level.getBlockEntity(this.linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return 0;
        if (!terminal.canAutomatedRobotExtract(this.ownerUUID)) return 0;

        ItemStack proto = new ItemStack(neededItem);
        ItemStack extracted = terminal.extractItemFromDrives(proto, Math.clamp(maxAmount, 1, 64), false);
        if (extracted.isEmpty()) return 0;

        int count = extracted.getCount();
        ItemStack remainder = insertIntoCargo(extracted);
        if (!remainder.isEmpty()) {
            terminal.insertItemInternal(remainder, false, true, null);
            count -= remainder.getCount();
        }
        if (count > 0) {
            level.playSound(null, this.linkedTerminalPos, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
        return count;
    }

    public int countInLinkedTerminal(ServerLevel level, Item item) {
        if (this.linkedTerminalPos == null || !isSameDimension(level) || !level.isLoaded(this.linkedTerminalPos)) return 0;
        if (!(level.getBlockEntity(this.linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return 0;
        if (!terminal.canAutomatedRobotExtract(this.ownerUUID)) return 0;
        return terminal.getStoredItemCount(new ItemStack(item), false);
    }

    public ItemStack insertIntoCargo(ItemStack stack) {
        ItemStack rem = stack.copy();
        for (int i = 0; i < this.cargo.getContainerSize() && !rem.isEmpty(); i++) {
            ItemStack slot = this.cargo.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, rem)) {
                int space = slot.getMaxStackSize() - slot.getCount();
                int move = Math.min(space, rem.getCount());
                if (move > 0) {
                    slot.grow(move);
                    rem.shrink(move);
                }
            }
        }
        for (int i = 0; i < this.cargo.getContainerSize() && !rem.isEmpty(); i++) {
            if (this.cargo.getItem(i).isEmpty()) {
                this.cargo.setItem(i, rem.copy());
                rem.setCount(0);
            }
        }
        return rem;
    }

    private boolean hasCargoItem(Item item) {
        return countCargoItem(item) > 0;
    }

    public int countCargoItem(Item item) {
        int total = 0;
        for (int i = 0; i < this.cargo.getContainerSize(); i++) {
            ItemStack s = this.cargo.getItem(i);
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }

    private boolean consumeCargoItem(Item item) {
        for (int i = 0; i < this.cargo.getContainerSize(); i++) {
            ItemStack s = this.cargo.getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                s.shrink(1);
                if (s.isEmpty()) this.cargo.setItem(i, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private void spawnPlacementBeam(ServerLevel level, Vec3 target) {
        Vec3 start = this.position().add(0, 0.3, 0);
        for (int i = 1; i <= 6; i++) {
            double t = i / 6.0;
            Vec3 p = start.lerp(target, t);
            level.sendParticles(BEAM_CYAN, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    public boolean isSameDimension(Level level) {
        return this.linkedTerminalDim == null
                || this.linkedTerminalDim.equals(level.dimension().identifier().toString());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (NetworkSecurityHelper.hasEntityBindingOrCommandTool(player)) {
            return InteractionResult.PASS;
        }

        if (held.getItem() instanceof com.cosmicchew.terminalmod.item.AioBlueprintScannerItem) {
            var bp = com.cosmicchew.terminalmod.item.AioBlueprintScannerItem.getBlueprint(held);
            if (bp != null) {
                if (!level().isClientSide()) {
                    BlockPos anchor = this.blockPosition().relative(player.getDirection(), 2);
                    int maxDim = Math.max(bp.dimensions().getX(), Math.max(bp.dimensions().getY(), bp.dimensions().getZ()));
                    this.tasks.add(new ConstructorRobotData.RobotBuildTask(
                            2, maxDim, anchor, player.getDirection().getOpposite(), true, Optional.of(bp)));
                    level().playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
                    player.sendOverlayMessage(Component.translatable("aioterminalmod.message.robot.blueprint_loaded",
                            bp.name(), bp.dimensions().getX(), bp.dimensions().getY(), bp.dimensions().getZ(), bp.blocks().size())
                            .withStyle(ChatFormatting.GREEN));
                }
                return InteractionResult.SUCCESS;
            }
        } else if (held.getItem() instanceof com.cosmicchew.terminalmod.item.StructureBlueprintItem sbp) {
            if (!level().isClientSide()) {
                BlockPos anchor = this.blockPosition().relative(player.getDirection(), 2);
                int sz = sbp.getDefaultSize();
                this.tasks.add(new ConstructorRobotData.RobotBuildTask(
                        sbp.getStructureType(), sz, anchor, player.getDirection().getOpposite(), true));
                level().playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
                var bpPreview = com.cosmicchew.terminalmod.item.StructureBlueprintItem.buildBlueprintData(sbp.getStructureType(), sz);
                player.sendOverlayMessage(Component.translatable("aioterminalmod.message.robot.blueprint_loaded",
                        bpPreview.name(), sz, sz, sz, bpPreview.blocks().size())
                        .withStyle(ChatFormatting.GREEN));
            }
            return InteractionResult.SUCCESS;
        }

        if (player.isShiftKeyDown()
                && !NetworkSecurityHelper.hasEntityBindingOrCommandTool(player)
                && (held.isEmpty() || NetworkSecurityHelper.isWrench(held))) {
            if (!level().isClientSide()) {
                ItemStack drop = new ItemStack(ModItems.AIO_CONSTRUCTOR_ROBOT.get());
                AioConstructorRobotItem.setRobotData(drop, saveToData());
                if (!player.getInventory().add(drop)) {
                    this.spawnAtLocation((ServerLevel) level(), drop);
                }
                level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.0F);
                this.discard();
            }
            return InteractionResult.SUCCESS;
        }

        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            sp.openMenu(this, buf -> {
                CompoundTag tag = new CompoundTag();
                tag.putInt("EntityId", this.getId());
                tag.putInt("Energy", this.energy);
                tag.putInt("Status", this.status);
                tag.putBoolean("Running", this.running);
                tag.putInt("StepIdx", this.taskProgressIndex);
                tag.putInt("StepTotal", this.taskTotalSteps);
                if (this.linkedTerminalPos != null) {
                    tag.putLong("TermPos", this.linkedTerminalPos.asLong());
                }
                buf.writeNbt(tag);
            });
            com.cosmicchew.terminalmod.network.ConstructorRobotActionPayload.sendSync(sp, (ServerLevel) level(), this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("entity.aioterminalmod.aio_constructor_robot");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ConstructorRobotMenu(containerId, playerInventory, this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("RobotEnergy", energy);
        output.putBoolean("RobotRunning", running);
        output.putBoolean("WasRunningBeforeCharge", wasRunningBeforeCharge);
        output.putBoolean("AutoHolograms", autoDetectHolograms);
        output.putInt("RobotStatus", status);
        if (linkedTerminalPos != null) output.putLong("TermPos", linkedTerminalPos.asLong());
        if (linkedTerminalDim != null) output.putString("TermDim", linkedTerminalDim);
        if (ownerUUID != null) output.putString("OwnerUUID", ownerUUID.toString());
        output.store("RobotData", ConstructorRobotData.CODEC, saveToData());
        ItemStack bpStack = blueprintContainer.getItem(0);
        if (!bpStack.isEmpty()) {
            output.store("BlueprintSlot", ItemStack.OPTIONAL_CODEC, bpStack);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setInvulnerable(true);
        this.running = input.getBooleanOr("RobotRunning", false);
        this.wasRunningBeforeCharge = input.getBooleanOr("WasRunningBeforeCharge", false);
        setAutoDetectHolograms(input.getBooleanOr("AutoHolograms", true));
        this.status = input.getIntOr("RobotStatus", STATUS_IDLE);
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try { this.ownerUUID = UUID.fromString(ownerStr); } catch (IllegalArgumentException ignored) {}
        }
        input.read("RobotData", ConstructorRobotData.CODEC).ifPresent(this::loadFromData);
        input.read("BlueprintSlot", ItemStack.OPTIONAL_CODEC).ifPresent(st -> this.blueprintContainer.setItem(0, st));
        if (!hasPowerCell()) {
            int legacyEnergy = input.getIntOr("RobotEnergy", 0);
            if (legacyEnergy > 0) {
                ItemStack legacyCell = new ItemStack(com.cosmicchew.terminalmod.init.ModItems.HIGH_DENSITY_LI_ION_CELL.get());
                com.cosmicchew.terminalmod.item.RobotPowerCellItem.setStoredEnergy(legacyCell, legacyEnergy);
                this.powerCellContainer.setItem(0, legacyCell);
                syncFromPowerCell();
            }
        }
    }
}
