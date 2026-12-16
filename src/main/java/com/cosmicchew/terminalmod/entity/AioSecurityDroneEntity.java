package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioSecurityDroneItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellTier;
import com.cosmicchew.terminalmod.item.SecurityDroneData;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import com.cosmicchew.terminalmod.menu.SecurityDroneMenu;
import com.cosmicchew.terminalmod.network.MekCalloutPayload;
import com.cosmicchew.terminalmod.network.SecurityDroneFirePayload;
import com.cosmicchew.terminalmod.network.SonarPulseResultPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Autonomous Sentry & Structural Repair Micro-Drone:
 * - Hot-swappable modular Power Cell slot (15m / 30m / 60m IRL tiers) + <=15% Charge Station Plate docking.
 * - Combat/Repair modes: Sentry + Repair (0), Sentry Only (1), Repair Only (2).
 * - Flight/Duty modes: Guard/Patrol Perimeter (0), Escort/Follow Owner (1), Hover/Overwatch (2), Return to Pad/Recall (3).
 * - Throttled 10-tick threat scanning with client-safe Sonar highlights, Tactical HUD alerts, and 5s 250 FE stun/damage arcs.
 * - Anti-stuck terrain clearance, leaf suffocation immunity, and lossless Sneak+Right-Click pickup.
 */
@EventBusSubscriber(modid = TerminalMod.MODID)
public class AioSecurityDroneEntity extends PathfinderMob implements MenuProvider {
    public static final int MODE_SENTRY_AND_REPAIR = 0;
    public static final int MODE_SENTRY_ONLY = 1;
    public static final int MODE_REPAIR_ONLY = 2;

    public static final int FLIGHT_PATROL = 0;
    public static final int FLIGHT_FOLLOW = 1;
    public static final int FLIGHT_HOVER = 2;
    public static final int FLIGHT_RETURN = 3;

    public static final int PATROL_ROUTE_NONE = 0;
    public static final int PATROL_ROUTE_LOITER = 1;
    public static final int PATROL_ROUTE_LOOP = 2;
    public static final int PATROL_ROUTE_PING_PONG = 3;

    public static final int ACCESS_OWNER_ONLY = 0;
    public static final int ACCESS_TEAM_LOCKED = 1;
    public static final int ACCESS_PUBLIC = 2;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_PATROL = 1;
    public static final int STATUS_COMBAT = 2;
    public static final int STATUS_REPAIRING = 3;
    public static final int STATUS_LOW_BATTERY = 4;
    public static final int STATUS_CHARGING = 5;
    public static final int STATUS_DEPLETED = 6;
    public static final int STATUS_NO_POWER_CELL = 7;

    public static final int ACTIVE_DRAIN_PER_TICK = 20;
    public static final int IDLE_DRAIN_PER_TICK = 2;
    public static final int ARC_SHOT_COST = 250;
    public static final int ARC_COOLDOWN_TICKS = 100; // 5s cooldown
    public static final int PATROL_RADIUS = 24;
    public static final float LOW_BATTERY_THRESHOLD = 0.15F;

    private static final DustParticleOptions ARC_CYAN = new DustParticleOptions(0xFF00E5FF, 0.9F);
    private static final DustParticleOptions WELD_AMBER = new DustParticleOptions(0xFFF59E0B, 0.9F);
    private static final DustParticleOptions ALERT_RED = new DustParticleOptions(0xFFEF4444, 1.0F);

    private static final EntityDataAccessor<Integer> DATA_STATUS =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ENERGY =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_ENERGY =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CELL_TIER =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLIGHT_MODE =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PATROL_RADIUS =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HOVER_ALTITUDE =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SONAR_HIGHLIGHT =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALERT_NOTIFICATIONS =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PVP_ALERT =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ACCESS_LOCK =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_BOUND_PAD =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_MONITORED_BLOCKS =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHOW_ZONE_WIREFRAME =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SHOW_GHOST_PREVIEW =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STRICT_OVERWRITE =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> DATA_LAST_FIRE_TICK =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_FIRE_BARREL_SIDE =
            SynchedEntityData.defineId(AioSecurityDroneEntity.class, EntityDataSerializers.INT);

    private int fireShotCounter = 0;

    private record RepairTarget(BlockPos pos, BlockState state) {
        static final com.mojang.serialization.Codec<RepairTarget> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(inst -> inst.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(RepairTarget::pos),
                BlockState.CODEC.fieldOf("state").forGetter(RepairTarget::state)
        ).apply(inst, RepairTarget::new));
    }

    private final SimpleContainer powerCellContainer = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            if (index == 0) return RobotPowerCellItem.isPowerCell(stack);
            if (index == 1) return com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(stack);
            return false;
        }
        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { super.setChanged(); syncFromPowerCell(); }
    };

    private final List<RepairTarget> repairQueue = new ArrayList<>();
    private final java.util.Map<BlockPos, BlockState> baseSnapshot = new java.util.LinkedHashMap<>();
    private int snapshotScanTick = 0;
    private int overlaySyncTick = 0;
    private boolean showZoneWireframe = false;
    private boolean showGhostPreview = true;
    private boolean strictOverwrite = false;
    private int energy = 0;
    private int mode = MODE_SENTRY_AND_REPAIR;
    private int flightMode = FLIGHT_PATROL;
    private int resumeFlightMode = FLIGHT_PATROL;
    private int status = STATUS_NO_POWER_CELL;
    private BlockPos homeAnchor = BlockPos.ZERO;
    @Nullable private BlockPos linkedTerminalPos = null;
    @Nullable private String linkedTerminalDim = null;
    @Nullable private BlockPos boundChargerPos = null;
    @Nullable private UUID ownerUUID = null;
    @Nullable private BlockPos targetChargerPos = null;

    private int patrolRadius = SecurityDroneData.DEFAULT_PATROL_RADIUS;
    private int hoverAltitude = SecurityDroneData.DEFAULT_HOVER_ALTITUDE;
    private boolean sonarHighlight = true;
    private boolean alertNotifications = true;
    private boolean pvpAlert = false;
    private int accessLock = ACCESS_OWNER_ONLY;

    @Nullable private Vec3 hoverLockPos = null;
    private float hoverYaw = 0.0F;
    private float hoverPitch = 0.0F;

    private int scanTickCounter = 0;
    private int patrolWaypointIdx = 0;
    private int arcCooldownTicks = 0;
    private int alertCooldownTicks = 0;
    private int sonarSyncCooldownTicks = 0;
    @Nullable private LivingEntity activeThreat = null;

    // --- Tactical Table Custom Patrol Route & Server-Authoritative Remote Piloting ---
    private final List<BlockPos> customWaypoints = new ArrayList<>();
    private int customPatrolMode = PATROL_ROUTE_NONE;
    private int customWaypointIndex = 0;
    private int customPatrolDir = 1;

    @Nullable private UUID activePilotUuid = null;
    @Nullable private BlockPos activePilotTablePos = null;
    private long lastPilotInputTick = Long.MIN_VALUE;
    private float pilotForward = 0.0F;
    private float pilotStrafe = 0.0F;
    private float pilotVertical = 0.0F;
    private float pilotYawDelta = 0.0F;
    private float pilotPitchDelta = 0.0F;

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy;
                case 1 -> getMaxEnergy();
                case 2 -> getCellTierIndex();
                case 3 -> status;
                case 4 -> mode;
                case 5 -> repairQueue.size();
                case 6 -> flightMode;
                case 7 -> patrolRadius;
                case 8 -> hoverAltitude;
                case 9 -> sonarHighlight ? 1 : 0;
                case 10 -> alertNotifications ? 1 : 0;
                case 11 -> pvpAlert ? 1 : 0;
                case 12 -> accessLock;
                case 13 -> getMonitoredBlockCount();
                case 14 -> showZoneWireframe ? 1 : 0;
                case 15 -> showGhostPreview ? 1 : 0;
                case 16 -> strictOverwrite ? 1 : 0;
                default -> 0;
            };
        }

        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 17; }
    };

    public AioSecurityDroneEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.FLYING_SPEED, 0.78)
                .add(Attributes.MOVEMENT_SPEED, 0.42);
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
        builder.define(DATA_MODE, MODE_SENTRY_AND_REPAIR);
        builder.define(DATA_FLIGHT_MODE, FLIGHT_PATROL);
        builder.define(DATA_PATROL_RADIUS, SecurityDroneData.DEFAULT_PATROL_RADIUS);
        builder.define(DATA_HOVER_ALTITUDE, SecurityDroneData.DEFAULT_HOVER_ALTITUDE);
        builder.define(DATA_SONAR_HIGHLIGHT, true);
        builder.define(DATA_ALERT_NOTIFICATIONS, true);
        builder.define(DATA_PVP_ALERT, false);
        builder.define(DATA_ACCESS_LOCK, ACCESS_OWNER_ONLY);
        builder.define(DATA_HAS_BOUND_PAD, false);
        builder.define(DATA_MONITORED_BLOCKS, 0);
        builder.define(DATA_SHOW_ZONE_WIREFRAME, false);
        builder.define(DATA_SHOW_GHOST_PREVIEW, true);
        builder.define(DATA_STRICT_OVERWRITE, false);
        builder.define(DATA_LAST_FIRE_TICK, -100L);
        builder.define(DATA_FIRE_BARREL_SIDE, 0);
    }

    public long getLastFireTick() { return entityData.get(DATA_LAST_FIRE_TICK); }
    public int getFireBarrelSide() { return entityData.get(DATA_FIRE_BARREL_SIDE); }

    public SimpleContainer getPowerCellContainer() { return powerCellContainer; }
    public ContainerData getMenuData() { return menuData; }
    public ItemStack getInstalledPowerCell() { return powerCellContainer.getItem(0); }
    public boolean hasPowerCell() { return RobotPowerCellItem.isPowerCell(getInstalledPowerCell()); }
    public RobotPowerCellTier getPowerCellTier() { return RobotPowerCellItem.getTier(getInstalledPowerCell()); }
    public int getCellTierIndex() { return level().isClientSide() ? entityData.get(DATA_CELL_TIER) : (hasPowerCell() ? getPowerCellTier().getIndex() : -1); }
    public int getMaxEnergy() { return level().isClientSide() ? entityData.get(DATA_MAX_ENERGY) : (hasPowerCell() ? getPowerCellTier().getMaxEnergy() : 0); }
    public int getEnergy() { return level().isClientSide() ? entityData.get(DATA_ENERGY) : energy; }
    public int getMaxChargeIntake() { return hasPowerCell() ? getPowerCellTier().getMaxChargeIntake() : 0; }
    public int getMode() { return level().isClientSide() ? entityData.get(DATA_MODE) : mode; }
    public int getFlightMode() { return level().isClientSide() ? entityData.get(DATA_FLIGHT_MODE) : flightMode; }
    public int getPatrolRadius() { return level().isClientSide() ? entityData.get(DATA_PATROL_RADIUS) : patrolRadius; }
    public int getHoverAltitude() { return level().isClientSide() ? entityData.get(DATA_HOVER_ALTITUDE) : hoverAltitude; }
    public boolean isSonarHighlight() { return level().isClientSide() ? entityData.get(DATA_SONAR_HIGHLIGHT) : sonarHighlight; }
    public boolean isAlertNotifications() { return level().isClientSide() ? entityData.get(DATA_ALERT_NOTIFICATIONS) : alertNotifications; }
    public boolean isPvpAlert() { return level().isClientSide() ? entityData.get(DATA_PVP_ALERT) : pvpAlert; }
    public int getAccessLock() { return level().isClientSide() ? entityData.get(DATA_ACCESS_LOCK) : accessLock; }
    public boolean isShowZoneWireframe() { return level().isClientSide() ? entityData.get(DATA_SHOW_ZONE_WIREFRAME) : showZoneWireframe; }
    public boolean isShowGhostPreview() { return level().isClientSide() ? entityData.get(DATA_SHOW_GHOST_PREVIEW) : showGhostPreview; }
    public boolean isStrictOverwrite() { return level().isClientSide() ? entityData.get(DATA_STRICT_OVERWRITE) : strictOverwrite; }
    public boolean isStrictOverwriteEffective() {
        return strictOverwrite && com.cosmicchew.terminalmod.config.ServerConfig.isMekRepairDroneAllowStrictOverwrite();
    }
    public boolean hasBoundChargerPad() { return level().isClientSide() ? entityData.get(DATA_HAS_BOUND_PAD) : boundChargerPos != null; }
    public ItemStack getInstalledBlueprint() { return powerCellContainer.getItem(1); }
    public int getMonitoredBlockCount() {
        if (level().isClientSide()) return entityData.get(DATA_MONITORED_BLOCKS);
        int bpCount = 0;
        var bp = com.cosmicchew.terminalmod.item.AioBlueprintItem.getBlueprint(getInstalledBlueprint());
        if (bp != null) bpCount = bp.blocks().size();
        return baseSnapshot.size() + bpCount;
    }
    public int getStatus() { return level().isClientSide() ? entityData.get(DATA_STATUS) : status; }
    public void setHomeAnchor(BlockPos pos) { this.homeAnchor = pos.immutable(); }
    @Nullable public UUID getOwnerUUID() { return ownerUUID; }
    public void setOwnerUUID(@Nullable UUID uuid) { this.ownerUUID = uuid; }
    @Nullable public BlockPos getBoundChargerPos() { return boundChargerPos; }

    public int getCurrentDrainPerTick() {
        if (!hasPowerCell() || energy <= 0 || status == STATUS_CHARGING) return 0;
        int activeDrain = (int) Math.max(0, Math.round(ACTIVE_DRAIN_PER_TICK * com.cosmicchew.terminalmod.config.ServerConfig.getRobotActiveDrainMultiplier()));
        return (status == STATUS_COMBAT || status == STATUS_REPAIRING || status == STATUS_LOW_BATTERY)
                ? activeDrain : IDLE_DRAIN_PER_TICK;
    }

    public boolean returnToChargePadCommand(ServerLevel level) {
        BlockPos pad = resolveChargePad(level);
        if (pad == null) {
            return false;
        }
        this.targetChargerPos = pad;
        setFlightMode(FLIGHT_RETURN);
        setStatus(STATUS_LOW_BATTERY);
        return true;
    }

    public void cycleMode() {
        this.mode = (this.mode + 1) % 3;
        if (!level().isClientSide()) entityData.set(DATA_MODE, this.mode);
    }

    public void setFlightMode(int newFlightMode) {
        int clamped = Math.clamp(newFlightMode, FLIGHT_PATROL, FLIGHT_RETURN);
        if (clamped != FLIGHT_RETURN) {
            this.resumeFlightMode = clamped;
        }
        this.flightMode = clamped;
        if (clamped == FLIGHT_HOVER) {
            this.hoverLockPos = this.position();
            this.hoverYaw = this.getYRot();
            this.hoverPitch = this.getXRot();
        } else if (clamped == FLIGHT_PATROL) {
            this.homeAnchor = this.blockPosition();
        }
        if (!level().isClientSide()) entityData.set(DATA_FLIGHT_MODE, this.flightMode);
    }

    public void setPatrolRadius(int radius) {
        int maxR = Math.max(24, com.cosmicchew.terminalmod.config.ServerConfig.getMekDroneSensorRadius());
        this.patrolRadius = Math.clamp(radius, 8, maxR);
        if (!level().isClientSide()) entityData.set(DATA_PATROL_RADIUS, this.patrolRadius);
    }

    public void setHoverAltitude(int alt) {
        this.hoverAltitude = Math.clamp(alt, 2, 12);
        if (!level().isClientSide()) entityData.set(DATA_HOVER_ALTITUDE, this.hoverAltitude);
    }

    public void toggleSonarHighlight() {
        this.sonarHighlight = !this.sonarHighlight;
        if (!level().isClientSide()) entityData.set(DATA_SONAR_HIGHLIGHT, this.sonarHighlight);
    }

    public void toggleAlertNotifications() {
        this.alertNotifications = !this.alertNotifications;
        if (!level().isClientSide()) entityData.set(DATA_ALERT_NOTIFICATIONS, this.alertNotifications);
    }

    public void togglePvpAlert() {
        this.pvpAlert = !this.pvpAlert;
        if (!level().isClientSide()) entityData.set(DATA_PVP_ALERT, this.pvpAlert);
    }

    public void toggleZoneWireframe() {
        this.showZoneWireframe = !this.showZoneWireframe;
        if (!level().isClientSide()) {
            entityData.set(DATA_SHOW_ZONE_WIREFRAME, this.showZoneWireframe);
            if (level() instanceof ServerLevel sl) {
                sendSnapshotOverlayUpdate(sl);
            }
        }
    }

    public void setZoneWireframe(boolean show) {
        this.showZoneWireframe = show;
        if (!level().isClientSide()) {
            entityData.set(DATA_SHOW_ZONE_WIREFRAME, this.showZoneWireframe);
            if (level() instanceof ServerLevel sl) {
                sendSnapshotOverlayUpdate(sl);
            }
        }
    }

    public void toggleGhostPreview() {
        this.showGhostPreview = !this.showGhostPreview;
        if (!level().isClientSide()) {
            entityData.set(DATA_SHOW_GHOST_PREVIEW, this.showGhostPreview);
        }
    }

    public boolean toggleStrictOverwrite() {
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isMekRepairDroneAllowStrictOverwrite()) {
            this.strictOverwrite = false;
            if (!level().isClientSide()) entityData.set(DATA_STRICT_OVERWRITE, false);
            return false;
        }
        this.strictOverwrite = !this.strictOverwrite;
        if (!level().isClientSide()) {
            entityData.set(DATA_STRICT_OVERWRITE, this.strictOverwrite);
            if (level() instanceof ServerLevel sl) {
                sendSnapshotOverlayUpdate(sl);
            }
        }
        return this.strictOverwrite;
    }

    public void cycleAccessLock() {
        this.accessLock = (this.accessLock + 1) % 3;
        if (!level().isClientSide()) entityData.set(DATA_ACCESS_LOCK, this.accessLock);
    }

    public boolean canAccess(Player player) {
        if (player == null) return false;
        if (accessLock == ACCESS_PUBLIC) return true;
        if (ownerUUID == null || ownerUUID.equals(player.getUUID())) return true;
        if (player.getAbilities().instabuild) return true;
        if (player.level().getServer() != null && player.level().getServer().getPlayerList().isOp(player.nameAndId())) {
            return true;
        }
        if (accessLock == ACCESS_TEAM_LOCKED && player.level() instanceof ServerLevel sl) {
            Player owner = sl.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.isAlliedTo(player)) return true;
            if (FtbSecurityCompat.isFtbTeamsLoaded() && owner instanceof ServerPlayer ownerSp) {
                UUID teamId = FtbSecurityCompat.getPlayerTeamId(ownerSp);
                if (teamId != null && FtbSecurityCompat.isPlayerInOrAlliedWithTeam(teamId, player.getUUID())) {
                    return true;
                }
            }
        }
        return false;
    }

    private void setStatus(int newStatus) {
        this.status = newStatus;
        if (!level().isClientSide()) entityData.set(DATA_STATUS, newStatus);
    }

    private void syncAllEntityData() {
        if (level().isClientSide()) return;
        entityData.set(DATA_STATUS, status);
        entityData.set(DATA_ENERGY, energy);
        entityData.set(DATA_MAX_ENERGY, getMaxEnergy());
        entityData.set(DATA_CELL_TIER, hasPowerCell() ? getPowerCellTier().getIndex() : -1);
        entityData.set(DATA_MODE, mode);
        entityData.set(DATA_FLIGHT_MODE, flightMode);
        entityData.set(DATA_PATROL_RADIUS, patrolRadius);
        entityData.set(DATA_HOVER_ALTITUDE, hoverAltitude);
        entityData.set(DATA_SONAR_HIGHLIGHT, sonarHighlight);
        entityData.set(DATA_ALERT_NOTIFICATIONS, alertNotifications);
        entityData.set(DATA_PVP_ALERT, pvpAlert);
        entityData.set(DATA_ACCESS_LOCK, accessLock);
        entityData.set(DATA_HAS_BOUND_PAD, boundChargerPos != null);
        entityData.set(DATA_MONITORED_BLOCKS, getMonitoredBlockCount());
        entityData.set(DATA_SHOW_ZONE_WIREFRAME, showZoneWireframe);
        entityData.set(DATA_SHOW_GHOST_PREVIEW, showGhostPreview);
        entityData.set(DATA_STRICT_OVERWRITE, strictOverwrite);
    }

    private void syncFromPowerCell() {
        if (level().isClientSide()) return;
        ItemStack cell = getInstalledPowerCell();
        if (RobotPowerCellItem.isPowerCell(cell)) {
            this.energy = RobotPowerCellItem.getStoredEnergy(cell);
            if (this.energy > 0 && (status == STATUS_NO_POWER_CELL || status == STATUS_DEPLETED)) {
                setNoGravity(true);
                setStatus(STATUS_PATROL);
            }
        } else {
            this.energy = 0;
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_NO_POWER_CELL);
        }
        syncAllEntityData();
    }

    private void setCellEnergy(int newEnergy) {
        ItemStack cell = getInstalledPowerCell();
        if (!RobotPowerCellItem.isPowerCell(cell)) {
            this.energy = 0;
            if (!level().isClientSide()) entityData.set(DATA_ENERGY, 0);
            return;
        }
        RobotPowerCellItem.setStoredEnergy(cell, newEnergy);
        this.energy = RobotPowerCellItem.getStoredEnergy(cell);
        if (!level().isClientSide()) entityData.set(DATA_ENERGY, this.energy);
    }

    public void adminRechargeFull() {
        int maxE = getMaxEnergy();
        if (hasPowerCell()) {
            setCellEnergy(maxE);
        } else {
            this.energy = maxE;
            if (!level().isClientSide()) entityData.set(DATA_ENERGY, this.energy);
        }
        this.setHealth(this.getMaxHealth());
        this.removeAllEffects();
        if (this.energy > 0 && !this.isNoGravity()) setNoGravity(true);
        if (this.status == STATUS_LOW_BATTERY || this.status == STATUS_DEPLETED || this.status == STATUS_CHARGING) {
            setStatus(STATUS_PATROL);
        }
        syncAllEntityData();
    }

    public int receiveEnergy(int maxReceive) {
        if (maxReceive <= 0 || !hasPowerCell()) return 0;
        int maxE = getMaxEnergy();
        if (this.energy >= maxE) return 0;
        int accepted = Math.min(maxReceive, maxE - this.energy);
        setCellEnergy(this.energy + accepted);
        if (this.energy > 0 && !this.isNoGravity()) setNoGravity(true);
        if (this.status != STATUS_CHARGING && this.energy < maxE) setStatus(STATUS_CHARGING);
        return accepted;
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel serverLevel)) return;
        Vec3 center = event.getExplosion().center();
        AABB box = new AABB(center.x - 48, center.y - 24, center.z - 48, center.x + 48, center.y + 24, center.z + 48);
        List<AioSecurityDroneEntity> drones = serverLevel.getEntitiesOfClass(AioSecurityDroneEntity.class, box);
        if (drones.isEmpty()) return;

        for (BlockPos bp : event.getAffectedBlocks()) {
            BlockState bs = serverLevel.getBlockState(bp);
            if (bs.isAir() || bs.liquid()) continue;
            for (AioSecurityDroneEntity drone : drones) {
                if (drone.mode == MODE_SENTRY_ONLY) continue;
                BlockPos anchor = drone.getEffectiveAnchor();
                int r = Math.max(PATROL_RADIUS, drone.patrolRadius);
                if (bp.distSqr(anchor) <= (double) r * r && drone.repairQueue.size() < 128) {
                    drone.repairQueue.add(new RepairTarget(bp.immutable(), bs));
                    break;
                }
            }
        }
    }

    private BlockPos getEffectiveAnchor() {
        return linkedTerminalPos != null ? linkedTerminalPos : (homeAnchor.equals(BlockPos.ZERO) ? blockPosition() : homeAnchor);
    }

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);

        if (arcCooldownTicks > 0) arcCooldownTicks--;
        if (alertCooldownTicks > 0) alertCooldownTicks--;
        if (sonarSyncCooldownTicks > 0) sonarSyncCooldownTicks--;

        if (!hasPowerCell()) {
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_NO_POWER_CELL);
            syncAllEntityData();
            return;
        }

        boolean isCharging = (status == STATUS_CHARGING);
        if (!isCharging && energy > 0) {
            int drain = getCurrentDrainPerTick();
            setCellEnergy(Math.max(0, energy - drain));
        }

        if (energy <= 0 && !isCharging) {
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_DEPLETED);
            syncAllEntityData();
            return;
        } else if (!isNoGravity()) {
            setNoGravity(true);
        }

        int maxE = getMaxEnergy();
        syncAllEntityData();

        // Anti-stuck & terrain clearance every tick while airborne
        applyAntiStuckClearance(serverLevel);

        float speedMult = getPowerCellTier().getFlightSpeedMultiplier();

        if (status == STATUS_CHARGING) {
            getNavigation().stop();
            setDeltaMovement(Vec3.ZERO);
            if (energy >= maxE) {
                setCellEnergy(maxE);
                if (flightMode != FLIGHT_RETURN) {
                    targetChargerPos = null;
                    serverLevel.playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.7F, 1.5F);
                    setStatus(STATUS_PATROL);
                }
            }
            return;
        }

        // Low-battery auto-recall (< 15%)
        if (energy <= Math.round(maxE * LOW_BATTERY_THRESHOLD) && status != STATUS_LOW_BATTERY) {
            setStatus(STATUS_LOW_BATTERY);
            targetChargerPos = resolveChargePad(serverLevel);
        }

        if (status == STATUS_LOW_BATTERY || flightMode == FLIGHT_RETURN) {
            releaseRemotePilot();
            handleReturnToPadOrRecall(serverLevel, speedMult);
            return;
        }

        // 0. Server-Authoritative Remote Pilot Mode (pauses autonomous patrol/combat steering)
        if (activePilotUuid != null) {
            if (handleRemotePilotTick(serverLevel, speedMult)) {
                return;
            }
        }

        // 1. Throttled Perimeter Threat Scan (configurable ServerConfig interval, default 10 ticks)
        int scanInterval = com.cosmicchew.terminalmod.config.ServerConfig.getMekDroneScanIntervalTicks();
        if (++scanTickCounter >= scanInterval) {
            scanTickCounter = 0;
            performPerimeterThreatScan(serverLevel);
        }

        // 2. Smoothly track active visible threat & fire deterrent arc (5s cooldown, 250 FE)
        if (activeThreat != null && activeThreat.isAlive() && hasLineOfSight(activeThreat)) {
            lookAtEntitySmooth(activeThreat);
            setStatus(STATUS_COMBAT);
            if (serverLevel.getGameTime() % 10 == 0) {
                serverLevel.sendParticles(ALERT_RED, getX(), getY() + 0.55, getZ(), 2, 0.1, 0.1, 0.1, 0.01);
            }
            if (mode != MODE_REPAIR_ONLY && energy >= ARC_SHOT_COST) {
                if (distanceToSqr(activeThreat) > 100.0 && flightMode != FLIGHT_HOVER) {
                    Vec3 tPos = activeThreat.position().add(0, 2.5, 0);
                    safeMoveTo(serverLevel, tPos, 1.3 * speedMult);
                } else if (arcCooldownTicks <= 0) {
                    fireElectricArc(serverLevel, activeThreat);
                    arcCooldownTicks = ARC_COOLDOWN_TICKS;
                }
            }
        }

        // 3. Periodic Base Snapshot & Slotted Blueprint integrity scan (every 20 ticks)
        if (mode != MODE_SENTRY_ONLY && linkedTerminalPos != null && ++snapshotScanTick >= 20) {
            snapshotScanTick = 0;
            scanSnapshotAndBlueprintForRepairs(serverLevel);
        }

        // 3b. Throttled Holographic Zone Wireframe & Discrepancy Sync (every 20 ticks when enabled)
        if (++overlaySyncTick >= 20) {
            overlaySyncTick = 0;
            if (showZoneWireframe && getMonitoredBlockCount() > 0) {
                sendSnapshotOverlayUpdate(serverLevel);
            }
        }

        // 4. Structural Repair priority (if not actively firing and Repair is enabled)
        if (mode != MODE_SENTRY_ONLY && !repairQueue.isEmpty()) {
            RepairTarget target = repairQueue.get(0);
            if (!serverLevel.isLoaded(target.pos())) {
                return;
            }
            BlockState curState = serverLevel.getBlockState(target.pos());
            if (!isSafeToRepairOrOverwrite(serverLevel, target.pos(), curState)) {
                repairQueue.remove(0);
            } else {
                setStatus(STATUS_REPAIRING);
                Vec3 tVec = Vec3.atCenterOf(target.pos());
                if (distanceToSqr(tVec) > 16.0) {
                    safeMoveTo(serverLevel, tVec.add(0, 1.8, 0), 1.2 * speedMult);
                } else {
                    getNavigation().stop();
                    if (extractBlockFromTerminal(serverLevel, target.state().getBlock().asItem())) {
                        if (!curState.isAir() && !curState.canBeReplaced()) {
                            serverLevel.destroyBlock(target.pos(), true);
                        }
                        serverLevel.setBlock(target.pos(), target.state(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                        serverLevel.sendParticles(WELD_AMBER, tVec.x, tVec.y, tVec.z, 8, 0.25, 0.25, 0.25, 0.02);
                        serverLevel.playSound(null, target.pos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F, 1.5F);
                        repairQueue.remove(0);
                    } else {
                        repairQueue.remove(0);
                    }
                }
                return;
            }
        }

        // 4. Active Flight Duty Mode
        if (customPatrolMode != PATROL_ROUTE_NONE && !customWaypoints.isEmpty()) {
            handleCustomWaypointPatrol(serverLevel, speedMult);
        } else {
            switch (flightMode) {
                case FLIGHT_FOLLOW -> handleEscortFollow(serverLevel, speedMult);
                case FLIGHT_HOVER -> handleHoverOverwatch();
                default -> handlePerimeterPatrol(serverLevel, speedMult);
            }
        }
    }

    // ==================== REMOTE PILOT & CUSTOM WAYPOINT PATROL ====================

    public boolean isRemotePiloted() {
        return activePilotUuid != null;
    }

    @Nullable
    public UUID getActivePilotUuid() {
        return activePilotUuid;
    }

    public boolean tryClaimRemotePilot(ServerPlayer pilot, BlockPos tablePos) {
        if (pilot == null || !canAccess(pilot)) return false;
        if (status == STATUS_NO_POWER_CELL || status == STATUS_DEPLETED || status == STATUS_LOW_BATTERY) return false;
        if (activePilotUuid != null && !activePilotUuid.equals(pilot.getUUID())) {
            // Check if previous pilot went offline or timed out
            var server = pilot.level().getServer();
            ServerPlayer prev = server != null ? server.getPlayerList().getPlayer(activePilotUuid) : null;
            if (prev != null && prev.isAlive() && (level().getGameTime() - lastPilotInputTick) < 40L) {
                return false; // Single-pilot lock held by another player
            }
        }
        this.activePilotUuid = pilot.getUUID();
        this.activePilotTablePos = tablePos != null ? tablePos.immutable() : null;
        this.lastPilotInputTick = level().getGameTime();
        this.pilotForward = 0.0F;
        this.pilotStrafe = 0.0F;
        this.pilotVertical = 0.0F;
        this.pilotYawDelta = 0.0F;
        this.pilotPitchDelta = 0.0F;
        getNavigation().stop();
        return true;
    }

    public void releaseRemotePilot() {
        this.activePilotUuid = null;
        this.activePilotTablePos = null;
        this.pilotForward = 0.0F;
        this.pilotStrafe = 0.0F;
        this.pilotVertical = 0.0F;
        this.pilotYawDelta = 0.0F;
        this.pilotPitchDelta = 0.0F;
    }

    public void releaseRemotePilotIfOwnedBy(UUID playerUuid) {
        if (activePilotUuid != null && activePilotUuid.equals(playerUuid)) {
            releaseRemotePilot();
        }
    }

    public boolean applyRemotePilotInput(ServerPlayer pilot, float forward, float strafe, float vertical, float yawDelta, float pitchDelta) {
        if (pilot == null || activePilotUuid == null || !activePilotUuid.equals(pilot.getUUID())) {
            return false;
        }
        float safeFwd = Float.isFinite(forward) ? forward : 0.0F;
        float safeStrafe = Float.isFinite(strafe) ? strafe : 0.0F;
        float safeVert = Float.isFinite(vertical) ? vertical : 0.0F;
        float safeYaw = Float.isFinite(yawDelta) ? yawDelta : 0.0F;
        float safePitch = Float.isFinite(pitchDelta) ? pitchDelta : 0.0F;
        this.lastPilotInputTick = level().getGameTime();
        this.pilotForward = Mth.clamp(safeFwd, -1.0F, 1.0F);
        this.pilotStrafe = Mth.clamp(safeStrafe, -1.0F, 1.0F);
        this.pilotVertical = Mth.clamp(safeVert, -1.0F, 1.0F);
        this.pilotYawDelta = Mth.clamp(this.pilotYawDelta + Mth.clamp(safeYaw, -25.0F, 25.0F), -45.0F, 45.0F);
        this.pilotPitchDelta = Mth.clamp(this.pilotPitchDelta + Mth.clamp(safePitch, -20.0F, 20.0F), -35.0F, 35.0F);
        return true;
    }

    private boolean handleRemotePilotTick(ServerLevel serverLevel, float speedMult) {
        long now = serverLevel.getGameTime();
        if (activePilotUuid == null || (now - lastPilotInputTick) > 40L) {
            releaseRemotePilot();
            return false;
        }
        var server = serverLevel.getServer();
        ServerPlayer pilot = server != null ? server.getPlayerList().getPlayer(activePilotUuid) : null;
        if (pilot == null || !pilot.isAlive()
                || !(pilot.containerMenu instanceof com.cosmicchew.terminalmod.menu.AioTacticalTableMenu tableMenu)) {
            releaseRemotePilot();
            return false;
        }
        if (activePilotTablePos != null) {
            if (!activePilotTablePos.equals(tableMenu.getTablePos())
                    || pilot.distanceToSqr(Vec3.atCenterOf(activePilotTablePos)) > 100.0) {
                releaseRemotePilot();
                return false;
            }
            if (!(pilot.level().getBlockEntity(activePilotTablePos)
                    instanceof com.cosmicchew.terminalmod.block.entity.AioTacticalTableBlockEntity table)
                    || (table.getStoredEnergy() <= 0 && !pilot.getAbilities().instabuild)
                    || !table.isDroneInPilotRange(this, now)) {
                releaseRemotePilot();
                return false;
            }
        }

        getNavigation().stop();
        setStatus(STATUS_PATROL);

        // Apply server-clamped gimbal rotation
        float newYaw = Mth.wrapDegrees(getYRot() + pilotYawDelta);
        float newPitch = Mth.clamp(getXRot() + pilotPitchDelta, -75.0F, 75.0F);
        pilotYawDelta = 0.0F;
        pilotPitchDelta = 0.0F;
        setYRot(newYaw);
        setYHeadRot(newYaw);
        this.yBodyRot = newYaw;
        setXRot(newPitch);

        // Compute server-clamped horizontal + vertical flight velocity
        double yawRad = Math.toRadians(newYaw);
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        double rx = Math.cos(yawRad);
        double rz = Math.sin(yawRad);

        double maxSpeed = Mth.clamp(0.42 * speedMult, 0.25, 0.55);
        double vx = (fx * pilotForward + rx * pilotStrafe) * maxSpeed;
        double vz = (fz * pilotForward + rz * pilotStrafe) * maxSpeed;
        double vy = pilotVertical * (maxSpeed * 0.78);
        if ((getY() <= serverLevel.getMinY() + 1 && vy < 0.0) || (getY() >= serverLevel.getMaxY() - 2 && vy > 0.0)) {
            vy = 0.0;
        }

        // Soft damping when inputs release
        pilotForward *= 0.65F;
        pilotStrafe *= 0.65F;
        pilotVertical *= 0.65F;

        setDeltaMovement(vx, vy, vz);
        this.move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        releaseRemotePilot();
        super.remove(reason);
    }

    public List<BlockPos> getCustomWaypoints() {
        return List.copyOf(customWaypoints);
    }

    public int getCustomPatrolMode() {
        return customPatrolMode;
    }

    public int getCustomWaypointIndex() {
        return customWaypointIndex;
    }

    public boolean addCustomWaypoint(BlockPos wp, int maxWaypoints) {
        if (wp == null) return false;
        int cap = Math.max(1, maxWaypoints);
        if (customWaypoints.size() >= cap) return false;
        customWaypoints.add(wp.immutable());
        if (customPatrolMode == PATROL_ROUTE_NONE) {
            customPatrolMode = PATROL_ROUTE_LOITER;
            customWaypointIndex = customWaypoints.size() - 1;
        }
        return true;
    }

    public void setCustomPatrolRoute(int mode, List<BlockPos> waypoints) {
        customWaypoints.clear();
        int cap = com.cosmicchew.terminalmod.config.ServerConfig.getDroneMaxWaypoints();
        if (waypoints != null) {
            for (BlockPos p : waypoints) {
                if (p != null && customWaypoints.size() < cap) {
                    customWaypoints.add(p.immutable());
                }
            }
        }
        if (customWaypoints.isEmpty()) {
            this.customPatrolMode = PATROL_ROUTE_NONE;
            this.customWaypointIndex = 0;
            this.customPatrolDir = 1;
        } else {
            this.customPatrolMode = Mth.clamp(mode, PATROL_ROUTE_NONE, PATROL_ROUTE_PING_PONG);
            this.customWaypointIndex = Mth.clamp(this.customWaypointIndex, 0, customWaypoints.size() - 1);
            this.customPatrolDir = 1;
        }
    }

    public void setCustomPatrolMode(int mode) {
        if (customWaypoints.isEmpty()) {
            this.customPatrolMode = PATROL_ROUTE_NONE;
            return;
        }
        this.customPatrolMode = Mth.clamp(mode, PATROL_ROUTE_NONE, PATROL_ROUTE_PING_PONG);
        this.customWaypointIndex = Mth.clamp(this.customWaypointIndex, 0, customWaypoints.size() - 1);
        this.customPatrolDir = 1;
    }

    public void removeCustomWaypoint(int index) {
        if (index < 0 || index >= customWaypoints.size()) return;
        customWaypoints.remove(index);
        if (customWaypoints.isEmpty()) {
            customPatrolMode = PATROL_ROUTE_NONE;
            customWaypointIndex = 0;
        } else {
            customWaypointIndex = Mth.clamp(customWaypointIndex, 0, customWaypoints.size() - 1);
        }
    }

    public void moveCustomWaypoint(int index, int delta) {
        int target = index + delta;
        if (index < 0 || index >= customWaypoints.size() || target < 0 || target >= customWaypoints.size()) return;
        BlockPos tmp = customWaypoints.get(index);
        customWaypoints.set(index, customWaypoints.get(target));
        customWaypoints.set(target, tmp);
    }

    public void clearCustomWaypoints() {
        customWaypoints.clear();
        customPatrolMode = PATROL_ROUTE_NONE;
        customWaypointIndex = 0;
        customPatrolDir = 1;
    }

    private void handleCustomWaypointPatrol(ServerLevel level, float speedMult) {
        if (customWaypoints.isEmpty()) {
            customPatrolMode = PATROL_ROUTE_NONE;
            return;
        }
        customWaypointIndex = Mth.clamp(customWaypointIndex, 0, customWaypoints.size() - 1);
        BlockPos targetBp = customWaypoints.get(customWaypointIndex);
        Vec3 targetVec = new Vec3(targetBp.getX() + 0.5, targetBp.getY() + 0.5, targetBp.getZ() + 0.5);
        double distSq = position().distanceToSqr(targetVec);

        if (customPatrolMode == PATROL_ROUTE_LOITER) {
            if (distSq > 1.5) {
                if (activeThreat == null) setStatus(STATUS_PATROL);
                safeMoveTo(level, targetVec, 1.15 * speedMult);
            } else {
                if (activeThreat == null) setStatus(STATUS_IDLE);
                getNavigation().stop();
                setDeltaMovement(Vec3.ZERO);
                if (activeThreat == null) {
                    setYRot(getYRot() + 1.2F);
                    setYHeadRot(getYRot());
                }
            }
            return;
        }

        if (activeThreat == null) setStatus(STATUS_PATROL);
        if (distSq <= 2.25) {
            if (customWaypoints.size() > 1) {
                if (customPatrolMode == PATROL_ROUTE_LOOP) {
                    customWaypointIndex = (customWaypointIndex + 1) % customWaypoints.size();
                } else if (customPatrolMode == PATROL_ROUTE_PING_PONG) {
                    int next = customWaypointIndex + customPatrolDir;
                    if (next >= customWaypoints.size()) {
                        customPatrolDir = -1;
                        next = customWaypoints.size() - 2;
                    } else if (next < 0) {
                        customPatrolDir = 1;
                        next = 1;
                    }
                    customWaypointIndex = Mth.clamp(next, 0, customWaypoints.size() - 1);
                }
            }
            targetBp = customWaypoints.get(customWaypointIndex);
            targetVec = new Vec3(targetBp.getX() + 0.5, targetBp.getY() + 0.5, targetBp.getZ() + 0.5);
            safeMoveTo(level, targetVec, 1.1 * speedMult);
        } else if (getNavigation().isDone() || level.getGameTime() % 20 == 0) {
            safeMoveTo(level, targetVec, 1.1 * speedMult);
        }

        if (activeThreat == null) {
            Vec3 delta = targetVec.subtract(position());
            if (delta.horizontalDistanceSqr() > 0.05) {
                float desiredYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
                setYRot(Mth.rotLerp(0.18F, getYRot(), desiredYaw));
                setYHeadRot(getYRot());
            }
        }
    }

    private void handleReturnToPadOrRecall(ServerLevel level, float speedMult) {
        if (targetChargerPos == null || !level.isLoaded(targetChargerPos)
                || !(level.getBlockEntity(targetChargerPos) instanceof ChargeStationPlateBlockEntity p)
                || (p.getStoredEnergy() <= 0 && status == STATUS_LOW_BATTERY)) {
            targetChargerPos = resolveChargePad(level);
        }

        if (targetChargerPos != null && level.isLoaded(targetChargerPos)) {
            Vec3 pad = new Vec3(targetChargerPos.getX() + 0.5, targetChargerPos.getY() + 0.35, targetChargerPos.getZ() + 0.5);
            if (position().distanceToSqr(pad) > 1.44) {
                safeMoveTo(level, pad, 1.3 * speedMult);
            } else {
                getNavigation().stop();
                setDeltaMovement(Vec3.ZERO);
                setPos(pad.x, targetChargerPos.getY() + 0.20, pad.z);
                this.boundChargerPos = targetChargerPos.immutable();
                entityData.set(DATA_HAS_BOUND_PAD, true);
                setStatus(STATUS_CHARGING);
            }
            return;
        }

        // Fallback if recalled manually with no Charge Pad available: return to owner's inventory
        if (flightMode == FLIGHT_RETURN && ownerUUID != null) {
            Player owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.level() == level) {
                Vec3 ownerTarget = owner.position().add(0, 1.4, 0);
                if (position().distanceToSqr(ownerTarget) > 4.0) {
                    safeMoveTo(level, ownerTarget, 1.4 * speedMult);
                } else {
                    ItemStack drop = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
                    AioSecurityDroneItem.setDroneData(drop, saveToData());
                    if (this.hasCustomName()) drop.set(DataComponents.CUSTOM_NAME, this.getCustomName());
                    if (!owner.getInventory().add(drop)) {
                        level.addFreshEntity(new ItemEntity(level, owner.getX(), owner.getY() + 0.3, owner.getZ(), drop));
                    }
                    level.playSound(null, owner.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.2F);
                    this.discard();
                }
            }
        }
    }

    private void handleEscortFollow(ServerLevel level, float speedMult) {
        if (activeThreat == null) setStatus(STATUS_PATROL);
        if (ownerUUID == null) {
            handlePerimeterPatrol(level, speedMult);
            return;
        }
        Player owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner == null || owner.level() != level) {
            setStatus(STATUS_IDLE);
            getNavigation().stop();
            return;
        }

        // Shoulder/eye height offset (+2.5 above ground/feet, 3.0 blocks behind/beside look direction)
        Vec3 look = owner.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0, look.z);
        if (horizontalLook.lengthSqr() < 1.0E-4) horizontalLook = new Vec3(0, 0, 1);
        horizontalLook = horizontalLook.normalize();
        Vec3 side = new Vec3(-horizontalLook.z, 0, horizontalLook.x);
        Vec3 targetPos = owner.position()
                .subtract(horizontalLook.scale(2.4))
                .add(side.scale(1.8))
                .add(0, 2.5, 0);

        double distSq = position().distanceToSqr(targetPos);
        if (distSq > 2304.0) { // > 48 blocks: safe catchup teleport
            BlockPos tpPos = BlockPos.containing(targetPos);
            if (level.isLoaded(tpPos) && level.getBlockState(tpPos).isAir()) {
                setPos(targetPos.x, targetPos.y, targetPos.z);
                getNavigation().stop();
            }
        } else if (distSq > 4.0) {
            double catchupMult = distSq > 144.0 ? 1.5 : 1.15;
            safeMoveTo(level, targetPos, catchupMult * speedMult);
        } else {
            getNavigation().stop();
            if (activeThreat == null) {
                setYRot(Mth.rotLerp(0.15F, getYRot(), owner.getYRot()));
            }
        }
    }

    private void handleHoverOverwatch() {
        if (activeThreat == null) setStatus(STATUS_IDLE);
        if (hoverLockPos == null) {
            hoverLockPos = position();
            hoverYaw = getYRot();
            hoverPitch = getXRot();
        }
        if (position().distanceToSqr(hoverLockPos) > 0.35) {
            getNavigation().moveTo(hoverLockPos.x, hoverLockPos.y, hoverLockPos.z, 1.0);
        } else {
            getNavigation().stop();
            setDeltaMovement(Vec3.ZERO);
        }
        if (activeThreat == null) {
            setYRot(Mth.rotLerp(0.12F, getYRot(), hoverYaw));
            setXRot(Mth.lerp(0.12F, getXRot(), hoverPitch));
        }
    }

    private void handlePerimeterPatrol(ServerLevel level, float speedMult) {
        if (activeThreat == null) setStatus(STATUS_PATROL);
        BlockPos anchor = getEffectiveAnchor();
        double sweepRadius = Math.max(6.0, patrolRadius * 0.65);

        if (getNavigation().isDone() || level.getGameTime() % 60 == 0) {
            patrolWaypointIdx = (patrolWaypointIdx + 1) % 8;
            double angle = (Math.PI * 2.0 * patrolWaypointIdx) / 8.0;
            int px = (int) Math.round(anchor.getX() + 0.5 + Math.cos(angle) * sweepRadius);
            int pz = (int) Math.round(anchor.getZ() + 0.5 + Math.sin(angle) * sweepRadius);
            BlockPos col = new BlockPos(px, anchor.getY(), pz);
            if (!level.isLoaded(col)) return;

            int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
            double py = Math.max(groundY, anchor.getY()) + hoverAltitude;
            safeMoveTo(level, new Vec3(px + 0.5, py, pz + 0.5), 1.05 * speedMult);
        }

        // Smoothly pan sensor head during patrol
        if (activeThreat == null) {
            setYRot(getYRot() + 1.5F);
        }
    }

    private void performPerimeterThreatScan(ServerLevel level) {
        int maxR = Math.max(24, com.cosmicchew.terminalmod.config.ServerConfig.getMekDroneSensorRadius());
        int r = Math.clamp(patrolRadius, 8, maxR);
        Vec3 center = position();
        AABB scanBox = new AABB(center.x - r, center.y - 20, center.z - r,
                center.x + r, center.y + 20, center.z + r);

        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, scanBox,
                e -> e.isAlive() && isHostileThreat(e));

        LivingEntity bestThreat = null;
        double bestDistSq = Double.MAX_VALUE;
        List<SonarPulseResultPayload.PulsedPlayerTarget> sonarTargets = new ArrayList<>();

        for (LivingEntity e : candidates) {
            double dSq = distanceToSqr(e);
            if (dSq > (double) r * r) continue;
            if (sonarHighlight) {
                sonarTargets.add(new SonarPulseResultPayload.PulsedPlayerTarget(e.getId(), e.getX(), e.getY(), e.getZ()));
            }
            if (hasLineOfSight(e) && dSq < bestDistSq) {
                bestDistSq = dSq;
                bestThreat = e;
            }
        }

        this.activeThreat = bestThreat;

        if (bestThreat != null) {
            if (alertNotifications && alertCooldownTicks <= 0) {
                alertCooldownTicks = 100; // 5s rate limit
                level.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.45F, 1.75F);
                sendDroneAlertToAuthorized(level, bestThreat);
            }
            // Relay spotted threat to nearby owned Mek Followers (Mek validates path reachability)
            if (sonarHighlight && ownerUUID != null) {
                List<MekFollowerEntity> nearbyMeks = level.getEntitiesOfClass(MekFollowerEntity.class,
                        this.getBoundingBox().inflate(24.0),
                        f -> f.isAlive() && ownerUUID.equals(f.getOwnerUUID()) && f.distanceToSqr(this) <= 576.0);
                for (MekFollowerEntity mek : nearbyMeks) {
                    mek.acceptDroneThreatRelay(level, bestThreat);
                }
            }
        }

        if (sonarHighlight && !sonarTargets.isEmpty() && sonarSyncCooldownTicks <= 0) {
            sonarSyncCooldownTicks = 20;
            sendSonarHighlightsToAuthorized(level, sonarTargets);
        }
    }

    private boolean isHostileThreat(LivingEntity entity) {
        if (isAlliedEntity(entity)) return false;
        if (entity instanceof Monster || entity instanceof Enemy) return true;
        if (pvpAlert && entity instanceof Player p && !p.isCreative() && !p.isSpectator()) {
            return true;
        }
        return false;
    }

    public boolean isAlliedEntity(@Nullable Entity target) {
        if (target == null) return false;
        if (target == this) return true;
        if (ownerUUID != null && target.getUUID().equals(ownerUUID)) return true;
        if (target instanceof MekFollowerEntity f && ownerUUID != null && ownerUUID.equals(f.getOwnerUUID())) return true;
        if (target instanceof AioConstructorRobotEntity r && ownerUUID != null && ownerUUID.equals(r.getOwnerUUID())) return true;
        if (target instanceof AioSecurityDroneEntity d && ownerUUID != null && ownerUUID.equals(d.getOwnerUUID())) return true;
        if (target instanceof Player targetPlayer && ownerUUID != null && level() instanceof ServerLevel sl) {
            Player owner = sl.getServer().getPlayerList().getPlayer(ownerUUID);
            if (owner != null && owner.isAlliedTo(targetPlayer)) return true;
            if (FtbSecurityCompat.isFtbTeamsLoaded() && owner instanceof ServerPlayer ownerSp) {
                UUID teamId = FtbSecurityCompat.getPlayerTeamId(ownerSp);
                if (teamId != null && FtbSecurityCompat.isPlayerInOrAlliedWithTeam(teamId, targetPlayer.getUUID())) {
                    return true;
                }
            }
        }
        return false;
    }

    private void sendDroneAlertToAuthorized(ServerLevel level, LivingEntity threat) {
        String droneName = getDisplayName().getString();
        BlockPos tp = threat.blockPosition();
        String msg = String.format("[DRONE ALERT] %s: %s spotted at %d, %d, %d",
                droneName, threat.getDisplayName().getString(), tp.getX(), tp.getY(), tp.getZ());
        int sev = distanceToSqr(threat) <= 100.0
                ? MekCalloutPayload.Severity.CRITICAL.ordinal()
                : MekCalloutPayload.Severity.WARNING.ordinal();
        MekCalloutPayload payload = new MekCalloutPayload(
                getId(), droneName, 4,
                MekCalloutPayload.Category.COMBAT_CONTACT.getIdx(),
                sev, msg, tp, level.getGameTime()
        );
        for (ServerPlayer sp : getAuthorizedOnlinePlayers(level)) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    private void sendSonarHighlightsToAuthorized(ServerLevel level, List<SonarPulseResultPayload.PulsedPlayerTarget> targets) {
        SonarPulseResultPayload payload = new SonarPulseResultPayload(
                getX(), getY(), getZ(), 0.0F, 30, List.of(), targets
        );
        for (ServerPlayer sp : getAuthorizedOnlinePlayers(level)) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    private List<ServerPlayer> getAuthorizedOnlinePlayers(ServerLevel level) {
        List<ServerPlayer> list = new ArrayList<>();
        if (ownerUUID == null) return list;
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.level() != level) continue;
            if (sp.getUUID().equals(ownerUUID)) {
                list.add(sp);
            } else if (accessLock == ACCESS_TEAM_LOCKED && isAlliedEntity(sp)) {
                list.add(sp);
            }
        }
        return list;
    }

    private void lookAtEntitySmooth(LivingEntity target) {
        Vec3 diff = target.getEyePosition().subtract(this.getEyePosition());
        double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * (180.0 / Math.PI)) - 90.0F;
        float targetPitch = (float) -(Mth.atan2(diff.y, horiz) * (180.0 / Math.PI));
        setYRot(Mth.rotLerp(0.35F, getYRot(), targetYaw));
        setXRot(Mth.lerp(0.35F, getXRot(), targetPitch));
    }

    private void applyAntiStuckClearance(ServerLevel level) {
        Vec3 vel = getDeltaMovement();
        if (isInWater() || level.getBlockState(blockPosition()).liquid()) {
            setDeltaMovement(vel.x, Math.max(vel.y, 0.14), vel.z);
            return;
        }
        // Maintain +1.5m minimum hover floor above water surfaces unless repairing an underwater coordinate
        boolean repairUnderwater = !repairQueue.isEmpty() && !level.getFluidState(repairQueue.get(0).pos()).isEmpty();
        if (!repairUnderwater && level.isLoaded(blockPosition().below()) && !level.getFluidState(blockPosition().below()).isEmpty()) {
            double waterSurfaceY = blockPosition().getY();
            if (getY() < waterSurfaceY + 1.5) {
                setDeltaMovement(vel.x, Math.max(vel.y, 0.10), vel.z);
                return;
            }
        }
        if (vel.lengthSqr() > 0.0005) {
            Vec3 dir = vel.normalize();
            Vec3 start = position().add(0, 0.25, 0);
            Vec3 end = start.add(dir.scale(1.5));
            var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                BlockPos upPos = blockPosition().above();
                if (level.isLoaded(upPos) && level.getBlockState(upPos).isAir()) {
                    setDeltaMovement(vel.x * 0.5, 0.12, vel.z * 0.5);
                }
            }
        }
    }

    private void safeMoveTo(ServerLevel level, Vec3 target, double speed) {
        BlockPos bp = BlockPos.containing(target);
        if (!level.isLoaded(bp)) return;
        getNavigation().moveTo(target.x, target.y, target.z, speed);
    }

    private void fireElectricArc(ServerLevel level, LivingEntity target) {
        if (isAlliedEntity(target)) return;
        setCellEnergy(Math.max(0, energy - ARC_SHOT_COST));
        target.hurtServer(level, level.damageSources().magic(), 8.0F);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));

        fireShotCounter++;
        // Alternate left cyan (0) and right crimson (1), with twin synchronized burst (2) every 4th shot
        int fireMode = (fireShotCounter % 4 == 0) ? 2 : (fireShotCounter & 1);

        Vec3 targetPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Vec3 droneCenter = position().add(0.0, 0.32, 0.0);
        Vec3 toTarget = targetPos.subtract(droneCenter);
        Vec3 forward = toTarget.lengthSqr() > 1.0E-4
                ? toTarget.normalize()
                : Vec3.directionFromRotation(getXRot(), getYRot());
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() > 1.0E-4 ? right.normalize() : new Vec3(1.0, 0.0, 0.0);

        Vec3 muzzleBase = droneCenter.add(forward.scale(0.38));
        Vec3 leftMuzzle = muzzleBase.subtract(right.scale(0.08));
        Vec3 rightMuzzle = muzzleBase.add(right.scale(0.08));

        entityData.set(DATA_LAST_FIRE_TICK, (long) this.tickCount);
        entityData.set(DATA_FIRE_BARREL_SIDE, fireMode);

        PacketDistributor.sendToPlayersTrackingEntity(
                this,
                new SecurityDroneFirePayload(getId(), leftMuzzle, rightMuzzle, targetPos, fireMode));

        level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.35F, 1.85F);
    }

    private boolean extractBlockFromTerminal(ServerLevel level, net.minecraft.world.item.Item item) {
        if (item == net.minecraft.world.item.Items.AIR) return false;
        if (linkedTerminalPos == null || !level.isLoaded(linkedTerminalPos)) return false;
        if (!(level.getBlockEntity(linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return false;
        ItemStack prototype = new ItemStack(item);
        var storageNet = terminal.getStorageNetwork();
        if (storageNet != null) {
            ItemStack extracted = storageNet.extractItemFromAttached(level, prototype, 1, false, false, null);
            if (!extracted.isEmpty()) return true;
        }
        // Fallback: check Capabilities.Item.BLOCK on the 6 adjacent blocks next to the linked Terminal
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            BlockPos adj = linkedTerminalPos.relative(dir);
            if (!level.isLoaded(adj)) continue;
            var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, adj, dir.getOpposite());
            if (handler == null) {
                handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, adj, null);
            }
            if (handler == null) continue;
            for (int s = 0; s < handler.size(); s++) {
                var res = handler.getResource(s);
                long amt = handler.getAmountAsLong(s);
                if (!res.isEmpty() && amt > 0L && ItemStack.isSameItem(res.toStack(1), prototype)) {
                    try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                        int taken = handler.extract(s, res, 1, tx);
                        if (taken > 0) {
                            tx.commit();
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Nullable
    private BlockPos resolveChargePad(ServerLevel level) {
        if (boundChargerPos != null && level.isLoaded(boundChargerPos)
                && level.getBlockEntity(boundChargerPos) instanceof ChargeStationPlateBlockEntity) {
            return boundChargerPos;
        }
        return findNearestPoweredChargePlate(level);
    }

    @Nullable
    private BlockPos findNearestPoweredChargePlate(ServerLevel level) {
        BlockPos c = getEffectiveAnchor();
        int minCx = (c.getX() - 48) >> 4, maxCx = (c.getX() + 48) >> 4;
        int minCz = (c.getZ() - 48) >> 4, maxCz = (c.getZ() + 48) >> 4;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChargeStationPlateBlockEntity plate && plate.getStoredEnergy() > 0) {
                        double d = plate.getBlockPos().distSqr(blockPosition());
                        if (d < bestDist) {
                            bestDist = d;
                            best = plate.getBlockPos();
                        }
                    }
                }
            }
        }
        return best;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (NetworkSecurityHelper.isEntityBindingOrCommandTool(held)
                || (hand == InteractionHand.MAIN_HAND && NetworkSecurityHelper.isEntityBindingOrCommandTool(player.getOffhandItem()))) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            if (!canAccess(sp)) {
                sp.sendOverlayMessage(Component.literal("Access Denied: Drone locked to owner/team.").withStyle(net.minecraft.ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            if (player.isShiftKeyDown()
                    && !NetworkSecurityHelper.hasEntityBindingOrCommandTool(player)
                    && (held.isEmpty() || NetworkSecurityHelper.isWrench(held))) {
                ItemStack drop = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
                AioSecurityDroneItem.setDroneData(drop, saveToData());
                if (this.hasCustomName()) {
                    drop.set(DataComponents.CUSTOM_NAME, this.getCustomName());
                }
                level().addFreshEntity(new ItemEntity(level(), getX(), getY() + 0.3, getZ(), drop));
                this.discard();
                return InteractionResult.SUCCESS;
            }
            sp.openMenu(this, buf -> {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putInt("EntityId", this.getId());
                buf.writeNbt(tag);
            });
        }
        return InteractionResult.SUCCESS;
    }

    public void loadFromData(SecurityDroneData data) {
        this.mode = data.mode();
        this.flightMode = Math.clamp(data.flightMode(), FLIGHT_PATROL, FLIGHT_RETURN);
        this.resumeFlightMode = (this.flightMode == FLIGHT_RETURN) ? FLIGHT_PATROL : this.flightMode;
        this.linkedTerminalPos = data.terminalPos().orElse(null);
        this.linkedTerminalDim = data.terminalDim().orElse(null);
        this.boundChargerPos = data.chargePadPos()
                .filter(gp -> this.level() == null || gp.dimension().equals(this.level().dimension()))
                .map(GlobalPos::pos)
                .map(BlockPos::immutable)
                .orElse(null);
        this.patrolRadius = Math.clamp(data.patrolRadius(), 8, 48);
        this.hoverAltitude = Math.clamp(data.hoverAltitude(), 2, 12);
        this.sonarHighlight = data.sonarHighlight();
        this.alertNotifications = data.alertNotifications();
        this.pvpAlert = data.pvpAlert();
        this.accessLock = Math.clamp(data.accessLock(), ACCESS_OWNER_ONLY, ACCESS_PUBLIC);
        this.hoverYaw = data.hoverYaw();
        this.hoverPitch = data.hoverPitch();
        data.customName().ifPresent(name -> {
            if (!name.isBlank()) this.setCustomName(Component.literal(name));
        });
        if (data.powerCell().isPresent() && RobotPowerCellItem.isPowerCell(data.powerCell().get())) {
            this.powerCellContainer.setItem(0, data.powerCell().get().copy());
        } else {
            this.powerCellContainer.setItem(0, ItemStack.EMPTY);
        }
        syncFromPowerCell();
    }

    public SecurityDroneData saveToData() {
        Optional<ItemStack> cellCopy = hasPowerCell() ? Optional.of(getInstalledPowerCell().copy()) : Optional.empty();
        Optional<GlobalPos> padGlobal = boundChargerPos != null && this.level() != null
                ? Optional.of(GlobalPos.of(this.level().dimension(), boundChargerPos.immutable()))
                : Optional.empty();
        Optional<String> nameOpt = this.hasCustomName() ? Optional.of(this.getCustomName().getString()) : Optional.empty();
        return new SecurityDroneData(
                mode, flightMode,
                Optional.ofNullable(linkedTerminalPos), Optional.ofNullable(linkedTerminalDim),
                padGlobal, cellCopy, nameOpt,
                patrolRadius, hoverAltitude, sonarHighlight, alertNotifications, pvpAlert, accessLock,
                hoverYaw, hoverPitch
        );
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypes.IN_WALL)) {
            BlockState state = level.getBlockState(blockPosition());
            if (state.is(BlockTags.LEAVES)) return true;
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public Component getDisplayName() {
        return this.hasCustomName() ? this.getCustomName() : Component.translatable("entity.aioterminalmod.aio_security_drone");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SecurityDroneMenu(containerId, playerInventory, this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("HomeAnchor", homeAnchor.asLong());
        if (boundChargerPos != null) output.putLong("BoundChargerPos", boundChargerPos.asLong());
        if (ownerUUID != null) output.putString("OwnerUUID", ownerUUID.toString());
        output.putBoolean("ShowZoneWireframe", showZoneWireframe);
        output.putBoolean("ShowGhostPreview", showGhostPreview);
        output.putBoolean("StrictOverwrite", strictOverwrite);
        output.putInt("CustomPatrolMode", customPatrolMode);
        output.putInt("CustomWaypointIndex", customWaypointIndex);
        output.putInt("CustomPatrolDir", customPatrolDir);
        if (!customWaypoints.isEmpty()) {
            ValueOutput.TypedOutputList<BlockPos> wpList = output.list("CustomWaypoints", BlockPos.CODEC);
            for (BlockPos wp : customWaypoints) {
                wpList.add(wp);
            }
        }
        output.store("DroneData", SecurityDroneData.CODEC, saveToData());
        ItemStack bpStack = getInstalledBlueprint();
        if (!bpStack.isEmpty()) {
            output.store("BlueprintItem", ItemStack.OPTIONAL_CODEC, bpStack);
        }
        if (!baseSnapshot.isEmpty()) {
            ValueOutput.TypedOutputList<RepairTarget> snapList = output.list("BaseSnapshot", RepairTarget.CODEC);
            for (var entry : baseSnapshot.entrySet()) {
                snapList.add(new RepairTarget(entry.getKey(), entry.getValue()));
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.homeAnchor = BlockPos.of(input.getLongOr("HomeAnchor", 0L));
        input.getLong("BoundChargerPos").ifPresent(l -> this.boundChargerPos = BlockPos.of(l));
        this.showZoneWireframe = input.getBooleanOr("ShowZoneWireframe", false);
        this.showGhostPreview = input.getBooleanOr("ShowGhostPreview", true);
        this.strictOverwrite = input.getBooleanOr("StrictOverwrite", false);
        this.customPatrolMode = Mth.clamp(input.getIntOr("CustomPatrolMode", PATROL_ROUTE_NONE), PATROL_ROUTE_NONE, PATROL_ROUTE_PING_PONG);
        this.customWaypointIndex = Math.max(0, input.getIntOr("CustomWaypointIndex", 0));
        this.customPatrolDir = input.getIntOr("CustomPatrolDir", 1) < 0 ? -1 : 1;
        this.customWaypoints.clear();
        input.list("CustomWaypoints", BlockPos.CODEC).ifPresent(list -> {
            for (BlockPos wp : list) {
                if (this.customWaypoints.size() < 16) {
                    this.customWaypoints.add(wp.immutable());
                }
            }
        });
        if (this.customWaypoints.isEmpty()) {
            this.customPatrolMode = PATROL_ROUTE_NONE;
            this.customWaypointIndex = 0;
        } else {
            this.customWaypointIndex = Mth.clamp(this.customWaypointIndex, 0, this.customWaypoints.size() - 1);
        }
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try { this.ownerUUID = UUID.fromString(ownerStr); } catch (IllegalArgumentException ignored) {}
        }
        input.read("DroneData", SecurityDroneData.CODEC).ifPresent(this::loadFromData);
        input.read("BlueprintItem", ItemStack.OPTIONAL_CODEC).ifPresent(st -> this.powerCellContainer.setItem(1, st));
        this.baseSnapshot.clear();
        for (RepairTarget rt : input.listOrEmpty("BaseSnapshot", RepairTarget.CODEC)) {
            this.baseSnapshot.put(rt.pos().immutable(), rt.state());
        }
        syncAllEntityData();
    }

    public int recordBaseSnapshot(ServerLevel level) {
        BlockPos anchor = getEffectiveAnchor();
        baseSnapshot.clear();
        int minX = anchor.getX() - 8, maxX = anchor.getX() + 7;
        int minY = anchor.getY() - 4, maxY = anchor.getY() + 11;
        int minZ = anchor.getZ() - 8, maxZ = anchor.getZ() + 7;
        for (int y = minY; y <= maxY && baseSnapshot.size() < 2048; y++) {
            for (int x = minX; x <= maxX && baseSnapshot.size() < 2048; x++) {
                for (int z = minZ; z <= maxZ && baseSnapshot.size() < 2048; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.isLoaded(p)) continue;
                    BlockState st = level.getBlockState(p);
                    if (isSkippedSnapshotBlock(level, p, st)) continue;
                    baseSnapshot.put(p.immutable(), st);
                }
            }
        }
        syncAllEntityData();
        sendSnapshotOverlayUpdate(level);
        level.playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.7F, 1.35F);
        return baseSnapshot.size();
    }

    public void sendSnapshotOverlayUpdate(ServerLevel level) {
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.level() == level && canAccess(sp) && sp.distanceToSqr(this) <= 2304.0) { // <= 48 blocks
                viewers.add(sp);
            }
        }
        if (viewers.isEmpty()) return;

        boolean hasSnap = getMonitoredBlockCount() > 0;
        if (!hasSnap || !showZoneWireframe) {
            var emptyPayload = new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload(
                    getId(), hasSnap, showZoneWireframe, BlockPos.ZERO, BlockPos.ZERO, null, List.of(), List.of());
            for (ServerPlayer sp : viewers) {
                PacketDistributor.sendToPlayer(sp, emptyPayload);
            }
            return;
        }

        BlockPos anchor = getEffectiveAnchor();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        java.util.Map<BlockState, Integer> paletteMap = new java.util.LinkedHashMap<>();
        List<BlockState> palette = new ArrayList<>();
        List<com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.DiscrepancyEntry> diffs = new ArrayList<>();

        for (var entry : baseSnapshot.entrySet()) {
            BlockPos p = entry.getKey();
            minX = Math.min(minX, p.getX()); minY = Math.min(minY, p.getY()); minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
            if (diffs.size() < com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.MAX_DISCREPANCIES
                    && level.isLoaded(p)) {
                BlockState cur = level.getBlockState(p);
                BlockState expected = entry.getValue();
                if (cur.isAir() || cur.canBeReplaced()) {
                    if (level.getBlockEntity(p) == null) {
                        int pIdx = paletteMap.computeIfAbsent(expected, k -> { palette.add(k); return palette.size() - 1; });
                        diffs.add(new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.DiscrepancyEntry(
                                p, com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.STATUS_MISSING, pIdx));
                    }
                } else if (!isRuntimeEquivalentState(cur, expected) && isStrictOverwriteEffective() && isSafeToRepairOrOverwrite(level, p, cur)) {
                    int pIdx = paletteMap.computeIfAbsent(expected, k -> { palette.add(k); return palette.size() - 1; });
                    diffs.add(new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.DiscrepancyEntry(
                            p, com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.STATUS_MISMATCHED, pIdx));
                }
            }
        }

        var bp = com.cosmicchew.terminalmod.item.AioBlueprintItem.getBlueprint(getInstalledBlueprint());
        if (bp != null) {
            for (var b : bp.blocks()) {
                if (b.paletteIndex() < 0 || b.paletteIndex() >= bp.palette().size()) continue;
                BlockPos wp = anchor.offset(b.relPos());
                minX = Math.min(minX, wp.getX()); minY = Math.min(minY, wp.getY()); minZ = Math.min(minZ, wp.getZ());
                maxX = Math.max(maxX, wp.getX()); maxY = Math.max(maxY, wp.getY()); maxZ = Math.max(maxZ, wp.getZ());
                if (diffs.size() < com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.MAX_DISCREPANCIES
                        && level.isLoaded(wp)) {
                    BlockState cur = level.getBlockState(wp);
                    BlockState expected = bp.palette().get(b.paletteIndex());
                    if (cur.isAir() || cur.canBeReplaced()) {
                        if (level.getBlockEntity(wp) == null) {
                            int pIdx = paletteMap.computeIfAbsent(expected, k -> { palette.add(k); return palette.size() - 1; });
                            diffs.add(new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.DiscrepancyEntry(
                                    wp, com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.STATUS_MISSING, pIdx));
                        }
                    } else if (!isRuntimeEquivalentState(cur, expected) && isStrictOverwriteEffective() && isSafeToRepairOrOverwrite(level, wp, cur)) {
                        int pIdx = paletteMap.computeIfAbsent(expected, k -> { palette.add(k); return palette.size() - 1; });
                        diffs.add(new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.DiscrepancyEntry(
                                wp, com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.STATUS_MISMATCHED, pIdx));
                    }
                }
            }
        }

        if (minX == Integer.MAX_VALUE) {
            minX = anchor.getX() - 8; minY = anchor.getY() - 4; minZ = anchor.getZ() - 8;
            maxX = anchor.getX() + 7; maxY = anchor.getY() + 11; maxZ = anchor.getZ() + 7;
        }
        BlockPos activeTarget = !repairQueue.isEmpty() ? repairQueue.get(0).pos() : null;
        var payload = new com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload(
                getId(), true, true, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ),
                activeTarget, palette, diffs);
        for (ServerPlayer sp : viewers) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    private static final java.util.Set<String> TRANSIENT_STATE_PROPERTIES = java.util.Set.of(
            "lit", "powered", "formed", "active", "working", "enabled",
            "triggered", "open", "occupied", "power", "charging", "online", "connected", "busy"
    );

    private static boolean isRuntimeEquivalentState(BlockState cur, BlockState expected) {
        if (cur.equals(expected)) return true;
        if (cur.getBlock() != expected.getBlock()) return false;
        for (var prop : expected.getProperties()) {
            if (TRANSIENT_STATE_PROPERTIES.contains(prop.getName())) continue;
            if (!cur.hasProperty(prop) || !cur.getValue(prop).equals(expected.getValue(prop))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSkippedSnapshotBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return true;
        var block = state.getBlock();
        if (block == net.minecraft.world.level.block.Blocks.BEDROCK
                || block == net.minecraft.world.level.block.Blocks.COMMAND_BLOCK
                || block == net.minecraft.world.level.block.Blocks.CHAIN_COMMAND_BLOCK
                || block == net.minecraft.world.level.block.Blocks.REPEATING_COMMAND_BLOCK
                || block == net.minecraft.world.level.block.Blocks.SPAWNER
                || block == net.minecraft.world.level.block.Blocks.BARRIER
                || block == net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK
                || block == net.minecraft.world.level.block.Blocks.JIGSAW) {
            return true;
        }
        if (state.getDestroySpeed(level, pos) < 0.0F) return true;
        String regPath = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (regPath.contains("contraption") || regPath.contains("moving_piston") || regPath.contains("piston_head")) {
            return true;
        }
        if (state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.SAND) || state.is(BlockTags.LEAVES)) {
            return true;
        }
        return block == net.minecraft.world.level.block.Blocks.GRASS_BLOCK
                || block == net.minecraft.world.level.block.Blocks.GRAVEL
                || block == net.minecraft.world.level.block.Blocks.CLAY
                || block == net.minecraft.world.level.block.Blocks.SNOW
                || block == net.minecraft.world.level.block.Blocks.SNOW_BLOCK;
    }

    private void scanSnapshotAndBlueprintForRepairs(ServerLevel level) {
        if (repairQueue.size() >= 128) return;
        for (var entry : baseSnapshot.entrySet()) {
            if (repairQueue.size() >= 128) break;
            BlockPos p = entry.getKey();
            if (!level.isLoaded(p)) continue;
            BlockState cur = level.getBlockState(p);
            BlockState expected = entry.getValue();
            boolean needsRepair = ((cur.isAir() || cur.canBeReplaced()) && level.getBlockEntity(p) == null)
                    || (isStrictOverwriteEffective() && !isRuntimeEquivalentState(cur, expected) && isSafeToRepairOrOverwrite(level, p, cur));
            if (needsRepair && !isQueuedForRepair(p)) {
                repairQueue.add(new RepairTarget(p, expected));
            }
        }
        var bp = com.cosmicchew.terminalmod.item.AioBlueprintItem.getBlueprint(getInstalledBlueprint());
        if (bp != null) {
            BlockPos origin = getEffectiveAnchor();
            for (var b : bp.blocks()) {
                if (repairQueue.size() >= 128) break;
                if (b.paletteIndex() < 0 || b.paletteIndex() >= bp.palette().size()) continue;
                BlockPos worldPos = origin.offset(b.relPos());
                if (!level.isLoaded(worldPos)) continue;
                BlockState cur = level.getBlockState(worldPos);
                BlockState expected = bp.palette().get(b.paletteIndex());
                boolean needsRepair = ((cur.isAir() || cur.canBeReplaced()) && level.getBlockEntity(worldPos) == null)
                        || (isStrictOverwriteEffective() && !isRuntimeEquivalentState(cur, expected) && isSafeToRepairOrOverwrite(level, worldPos, cur));
                if (needsRepair && !isQueuedForRepair(worldPos)) {
                    repairQueue.add(new RepairTarget(worldPos.immutable(), expected));
                }
            }
        }
    }

    private boolean isSafeToRepairOrOverwrite(ServerLevel level, BlockPos pos, BlockState cur) {
        if (level.getBlockEntity(pos) != null) return false;
        if (cur.isAir() || cur.canBeReplaced()) return true;
        if (!isStrictOverwriteEffective()) return false;
        if (cur.getDestroySpeed(level, pos) < 0.0F) return false;
        if (cur.is(BlockTags.BEDS) || cur.is(BlockTags.PORTALS)) return false;
        var b = cur.getBlock();
        return b != net.minecraft.world.level.block.Blocks.NETHER_PORTAL
                && b != net.minecraft.world.level.block.Blocks.END_PORTAL
                && b != net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME;
    }

    private boolean isWithinSnapshotZone(BlockPos pos) {
        if (baseSnapshot.isEmpty()) return false;
        BlockPos anchor = getEffectiveAnchor();
        return pos.getX() >= anchor.getX() - 8 && pos.getX() <= anchor.getX() + 7
                && pos.getY() >= anchor.getY() - 4 && pos.getY() <= anchor.getY() + 11
                && pos.getZ() >= anchor.getZ() - 8 && pos.getZ() <= anchor.getZ() + 7;
    }

    private void onAuthorizedPlayerPlace(ServerLevel level, BlockPos pos, BlockState placed) {
        if (!isWithinSnapshotZone(pos)) return;
        repairQueue.removeIf(rt -> rt.pos().equals(pos));
        if (isSkippedSnapshotBlock(level, pos, placed)) {
            baseSnapshot.remove(pos);
        } else if (baseSnapshot.size() < 2048 || baseSnapshot.containsKey(pos)) {
            baseSnapshot.put(pos.immutable(), placed);
        }
        syncAllEntityData();
        if (showZoneWireframe) sendSnapshotOverlayUpdate(level);
    }

    private void onAuthorizedPlayerBreak(ServerLevel level, BlockPos pos) {
        if (!isWithinSnapshotZone(pos)) return;
        repairQueue.removeIf(rt -> rt.pos().equals(pos));
        if (baseSnapshot.remove(pos) != null) {
            syncAllEntityData();
            if (showZoneWireframe) sendSnapshotOverlayUpdate(level);
        }
    }

    @SubscribeEvent
    public static void onBlockPlacedByPlayer(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        BlockPos pos = event.getPos();
        AABB box = new AABB(pos).inflate(64.0);
        for (AioSecurityDroneEntity drone : serverLevel.getEntitiesOfClass(AioSecurityDroneEntity.class, box)) {
            if (!drone.baseSnapshot.isEmpty() && drone.canAccess(sp)) {
                drone.onAuthorizedPlayerPlace(serverLevel, pos, event.getPlacedBlock());
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBrokenByPlayer(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        BlockPos pos = event.getPos();
        AABB box = new AABB(pos).inflate(64.0);
        for (AioSecurityDroneEntity drone : serverLevel.getEntitiesOfClass(AioSecurityDroneEntity.class, box)) {
            if (!drone.baseSnapshot.isEmpty() && drone.canAccess(sp)) {
                drone.onAuthorizedPlayerBreak(serverLevel, pos);
            }
        }
    }

    private boolean isQueuedForRepair(BlockPos pos) {
        for (RepairTarget rt : repairQueue) {
            if (rt.pos().equals(pos)) return true;
        }
        return false;
    }
}
