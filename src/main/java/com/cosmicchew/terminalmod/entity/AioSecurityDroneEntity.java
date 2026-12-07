package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioSecurityDroneItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellTier;
import com.cosmicchew.terminalmod.item.SecurityDroneData;
import com.cosmicchew.terminalmod.menu.SecurityDroneMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Autonomous Sentry & Structural Repair Micro-Drone:
 * - Hot-swappable modular Power Cell slot (15m / 30m / 60m IRL tiers) + <=3% Charge Station Plate docking.
 * - Dual modes: Sentry + Repair (0), Sentry Only (1), Repair Only (2).
 * - Watches ExplosionEvent.Detonate around its anchor and welds damaged blocks using its linked AIO Terminal.
 * - Patrols 24-block perimeter and fires electric stun/damage arcs at hostile Monsters.
 */
@EventBusSubscriber(modid = TerminalMod.MODID)
public class AioSecurityDroneEntity extends PathfinderMob implements MenuProvider {
    public static final int MODE_SENTRY_AND_REPAIR = 0;
    public static final int MODE_SENTRY_ONLY = 1;
    public static final int MODE_REPAIR_ONLY = 2;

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
    public static final int PATROL_RADIUS = 24;
    public static final float LOW_BATTERY_THRESHOLD = 0.03F;

    private static final DustParticleOptions ARC_CYAN = new DustParticleOptions(0xFF00E5FF, 0.9F);
    private static final DustParticleOptions WELD_AMBER = new DustParticleOptions(0xFFF59E0B, 0.9F);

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

    private record RepairTarget(BlockPos pos, BlockState state) {}

    private final SimpleContainer powerCellContainer = new SimpleContainer(1) {
        @Override public boolean canPlaceItem(int index, ItemStack stack) { return RobotPowerCellItem.isPowerCell(stack); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { super.setChanged(); syncFromPowerCell(); }
    };

    private final List<RepairTarget> repairQueue = new ArrayList<>();
    private int energy = 0;
    private int mode = MODE_SENTRY_AND_REPAIR;
    private int status = STATUS_NO_POWER_CELL;
    private BlockPos homeAnchor = BlockPos.ZERO;
    @Nullable private BlockPos linkedTerminalPos = null;
    @Nullable private String linkedTerminalDim = null;
    @Nullable private UUID ownerUUID = null;
    @Nullable private BlockPos targetChargerPos = null;
    private int actionCooldown = 0;
    private int patrolAngleIdx = 0;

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
                default -> 0;
            };
        }

        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 6; }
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
                .add(Attributes.FLYING_SPEED, 0.70)
                .add(Attributes.MOVEMENT_SPEED, 0.38);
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
    }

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
    public int getStatus() { return level().isClientSide() ? entityData.get(DATA_STATUS) : status; }
    public void setHomeAnchor(BlockPos pos) { this.homeAnchor = pos.immutable(); }
    @Nullable public UUID getOwnerUUID() { return ownerUUID; }
    public void setOwnerUUID(@Nullable UUID uuid) { this.ownerUUID = uuid; }

    public void cycleMode() {
        this.mode = (this.mode + 1) % 3;
        if (!level().isClientSide()) entityData.set(DATA_MODE, this.mode);
    }

    private void setStatus(int newStatus) {
        this.status = newStatus;
        if (!level().isClientSide()) entityData.set(DATA_STATUS, newStatus);
    }

    private void syncFromPowerCell() {
        if (level().isClientSide()) return;
        ItemStack cell = getInstalledPowerCell();
        if (RobotPowerCellItem.isPowerCell(cell)) {
            this.energy = RobotPowerCellItem.getStoredEnergy(cell);
            entityData.set(DATA_MAX_ENERGY, getPowerCellTier().getMaxEnergy());
            entityData.set(DATA_ENERGY, this.energy);
            entityData.set(DATA_CELL_TIER, getPowerCellTier().getIndex());
            if (this.energy > 0 && (status == STATUS_NO_POWER_CELL || status == STATUS_DEPLETED)) {
                setNoGravity(true);
                setStatus(STATUS_PATROL);
            }
        } else {
            this.energy = 0;
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_NO_POWER_CELL);
            entityData.set(DATA_MAX_ENERGY, 0);
            entityData.set(DATA_ENERGY, 0);
            entityData.set(DATA_CELL_TIER, -1);
        }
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
        AABB box = new AABB(center.x - 28, center.y - 20, center.z - 28, center.x + 28, center.y + 20, center.z + 28);
        List<AioSecurityDroneEntity> drones = serverLevel.getEntitiesOfClass(AioSecurityDroneEntity.class, box);
        if (drones.isEmpty()) return;

        for (BlockPos bp : event.getAffectedBlocks()) {
            BlockState bs = serverLevel.getBlockState(bp);
            if (bs.isAir() || bs.liquid()) continue;
            for (AioSecurityDroneEntity drone : drones) {
                if (drone.mode == MODE_SENTRY_ONLY) continue;
                BlockPos anchor = drone.getEffectiveAnchor();
                if (bp.distSqr(anchor) <= PATROL_RADIUS * PATROL_RADIUS && drone.repairQueue.size() < 128) {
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

        if (!hasPowerCell()) {
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_NO_POWER_CELL);
            entityData.set(DATA_ENERGY, 0);
            entityData.set(DATA_MAX_ENERGY, 0);
            entityData.set(DATA_CELL_TIER, -1);
            return;
        }

        boolean isCharging = (status == STATUS_CHARGING);
        if (!isCharging && energy > 0) {
            int activeDrain = (int) Math.max(0, Math.round(ACTIVE_DRAIN_PER_TICK * com.cosmicchew.terminalmod.config.ServerConfig.getRobotActiveDrainMultiplier()));
            int drain = (status == STATUS_COMBAT || status == STATUS_REPAIRING || status == STATUS_LOW_BATTERY)
                    ? activeDrain : IDLE_DRAIN_PER_TICK;
            setCellEnergy(Math.max(0, energy - drain));
        }

        if (energy <= 0 && !isCharging) {
            getNavigation().stop();
            setNoGravity(false);
            setStatus(STATUS_DEPLETED);
            entityData.set(DATA_ENERGY, 0);
            return;
        } else if (!isNoGravity()) {
            setNoGravity(true);
        }

        int maxE = getMaxEnergy();
        entityData.set(DATA_ENERGY, energy);
        entityData.set(DATA_MAX_ENERGY, maxE);
        entityData.set(DATA_CELL_TIER, getPowerCellTier().getIndex());
        entityData.set(DATA_MODE, mode);

        if (++actionCooldown < 5) return;
        actionCooldown = 0;

        float speedMult = getPowerCellTier().getFlightSpeedMultiplier();

        if (status == STATUS_CHARGING) {
            getNavigation().stop();
            if (energy >= maxE) {
                setCellEnergy(maxE);
                targetChargerPos = null;
                serverLevel.playSound(null, blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.7F, 1.5F);
                setStatus(STATUS_PATROL);
            }
            return;
        }

        if (energy <= Math.round(maxE * LOW_BATTERY_THRESHOLD) && status != STATUS_LOW_BATTERY) {
            setStatus(STATUS_LOW_BATTERY);
            targetChargerPos = findNearestPoweredChargePlate(serverLevel);
        }

        if (status == STATUS_LOW_BATTERY) {
            if (targetChargerPos == null || !(serverLevel.getBlockEntity(targetChargerPos) instanceof ChargeStationPlateBlockEntity p)
                    || p.getStoredEnergy() <= 0) {
                targetChargerPos = findNearestPoweredChargePlate(serverLevel);
            }
            if (targetChargerPos != null) {
                Vec3 pad = new Vec3(targetChargerPos.getX() + 0.5, targetChargerPos.getY() + 0.25, targetChargerPos.getZ() + 0.5);
                if (position().distanceToSqr(pad) > 1.44) {
                    getNavigation().moveTo(pad.x, pad.y, pad.z, 1.25 * speedMult);
                } else {
                    getNavigation().stop();
                    setPos(pad.x, targetChargerPos.getY() + 0.20, pad.z);
                    setStatus(STATUS_CHARGING);
                }
            }
            return;
        }

        BlockPos anchor = getEffectiveAnchor();

        // 1. Structural Repair priority
        if (mode != MODE_SENTRY_ONLY && !repairQueue.isEmpty()) {
            RepairTarget target = repairQueue.get(0);
            if (!serverLevel.getBlockState(target.pos()).isAir() && !serverLevel.getBlockState(target.pos()).canBeReplaced()) {
                repairQueue.remove(0);
            } else {
                setStatus(STATUS_REPAIRING);
                Vec3 tVec = Vec3.atCenterOf(target.pos());
                if (distanceToSqr(tVec) > 16.0) {
                    getNavigation().moveTo(tVec.x, tVec.y + 1.5, tVec.z, 1.2 * speedMult);
                } else {
                    getNavigation().stop();
                    if (extractBlockFromTerminal(serverLevel, target.state().getBlock().asItem())) {
                        serverLevel.setBlock(target.pos(), target.state(), 3);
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

        // 2. Perimeter Defense against hostile Monsters
        if (mode != MODE_REPAIR_ONLY && energy >= ARC_SHOT_COST) {
            AABB patrolBox = new AABB(anchor.getX() - PATROL_RADIUS, anchor.getY() - 12, anchor.getZ() - PATROL_RADIUS,
                    anchor.getX() + PATROL_RADIUS, anchor.getY() + 12, anchor.getZ() + PATROL_RADIUS);
            List<Monster> hostiles = serverLevel.getEntitiesOfClass(Monster.class, patrolBox, Monster::isAlive);
            if (!hostiles.isEmpty()) {
                Monster target = hostiles.get(0);
                setStatus(STATUS_COMBAT);
                if (distanceToSqr(target) > 64.0) {
                    getNavigation().moveTo(target.getX(), target.getY() + 2.0, target.getZ(), 1.3 * speedMult);
                } else {
                    getNavigation().stop();
                    if (serverLevel.getGameTime() % 15 == 0) {
                        fireElectricArc(serverLevel, target);
                    }
                }
                return;
            }
        }

        // 3. Perimeter Patrol orbit
        setStatus(STATUS_PATROL);
        if (getNavigation().isDone() || serverLevel.getGameTime() % 40 == 0) {
            patrolAngleIdx = (patrolAngleIdx + 1) % 8;
            double angle = (Math.PI * 2.0 * patrolAngleIdx) / 8.0;
            double px = anchor.getX() + 0.5 + Math.cos(angle) * 6.0;
            double py = anchor.getY() + 2.5;
            double pz = anchor.getZ() + 0.5 + Math.sin(angle) * 6.0;
            getNavigation().moveTo(px, py, pz, 1.0 * speedMult);
        }
    }

    private void fireElectricArc(ServerLevel level, Monster target) {
        setCellEnergy(Math.max(0, energy - ARC_SHOT_COST));
        target.hurtServer(level, level.damageSources().magic(), 8.0F);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
        Vec3 start = position().add(0, 0.35, 0);
        Vec3 end = target.position().add(0, target.getBbHeight() * 0.5, 0);
        for (int i = 0; i <= 8; i++) {
            double t = i / 8.0;
            level.sendParticles(ARC_CYAN,
                    start.x + (end.x - start.x) * t,
                    start.y + (end.y - start.y) * t,
                    start.z + (end.z - start.z) * t,
                    1, 0.04, 0.04, 0.04, 0.01);
        }
        level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.45F, 1.7F);
    }

    private boolean extractBlockFromTerminal(ServerLevel level, net.minecraft.world.item.Item item) {
        if (linkedTerminalPos == null || !level.isLoaded(linkedTerminalPos)) return false;
        if (!(level.getBlockEntity(linkedTerminalPos) instanceof TerminalBlockEntity terminal)) return false;
        var net = terminal.getStorageNetwork();
        if (net == null) return false;
        ItemStack extracted = net.extractItemFromAttached(level, new ItemStack(item), 1, false);
        return !extracted.isEmpty();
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
        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
                ItemStack drop = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
                AioSecurityDroneItem.setDroneData(drop, saveToData());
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
        this.linkedTerminalPos = data.terminalPos().orElse(null);
        this.linkedTerminalDim = data.terminalDim().orElse(null);
        if (data.powerCell().isPresent() && RobotPowerCellItem.isPowerCell(data.powerCell().get())) {
            this.powerCellContainer.setItem(0, data.powerCell().get().copy());
        } else {
            this.powerCellContainer.setItem(0, ItemStack.EMPTY);
        }
        syncFromPowerCell();
    }

    public SecurityDroneData saveToData() {
        Optional<ItemStack> cellCopy = hasPowerCell() ? Optional.of(getInstalledPowerCell().copy()) : Optional.empty();
        return new SecurityDroneData(mode, Optional.ofNullable(linkedTerminalPos), Optional.ofNullable(linkedTerminalDim), cellCopy);
    }

    @Override public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public Component getDisplayName() { return Component.translatable("entity.aioterminalmod.aio_security_drone"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SecurityDroneMenu(containerId, playerInventory, this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("HomeAnchor", homeAnchor.asLong());
        if (ownerUUID != null) output.putString("OwnerUUID", ownerUUID.toString());
        output.store("DroneData", SecurityDroneData.CODEC, saveToData());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.homeAnchor = BlockPos.of(input.getLongOr("HomeAnchor", 0L));
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try { this.ownerUUID = UUID.fromString(ownerStr); } catch (IllegalArgumentException ignored) {}
        }
        input.read("DroneData", SecurityDroneData.CODEC).ifPresent(this::loadFromData);
    }
}
