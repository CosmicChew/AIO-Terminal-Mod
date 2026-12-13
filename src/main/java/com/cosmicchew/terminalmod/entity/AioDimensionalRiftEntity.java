package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.item.TinSnippersItem;
import com.cosmicchew.terminalmod.item.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary glowing sci-fi dimensional doorway spawned by the AIO Dimensional Rift Chip.
 * Enforces a strict IRL lifetime of 30s (600 ticks) or 45s (900 ticks) with simultaneous
 * paired collapse, Shift-Right-Click manual closure, and safe 3x3 landing pad fallback.
 */
public class AioDimensionalRiftEntity extends Entity {
    public static final int DEFAULT_LIFETIME_TICKS = 600;
    public static final int EXTENDED_LIFETIME_TICKS = 900;
    private static final int TELEPORT_COOLDOWN_TICKS = 40;

    private static final Map<UUID, Long> PLAYER_TP_COOLDOWN = new ConcurrentHashMap<>();

    private static final EntityDataAccessor<String> DATA_TARGET_DIM =
            SynchedEntityData.defineId(AioDimensionalRiftEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_REMAINING_TICKS =
            SynchedEntityData.defineId(AioDimensionalRiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TOTAL_TICKS =
            SynchedEntityData.defineId(AioDimensionalRiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_PORTAL_YAW =
            SynchedEntityData.defineId(AioDimensionalRiftEntity.class, EntityDataSerializers.FLOAT);

    private int remainingTicks = DEFAULT_LIFETIME_TICKS;
    private int totalTicks = DEFAULT_LIFETIME_TICKS;
    private float portalYaw = 0.0F;
    private String targetDimension = "minecraft:the_nether";
    @Nullable
    private UUID ownerUuid = null;
    @Nullable
    private UUID pairedRiftUuid = null;
    @Nullable
    private String pairedRiftDim = null;

    public AioDimensionalRiftEntity(EntityType<? extends AioDimensionalRiftEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TARGET_DIM, "minecraft:the_nether");
        builder.define(DATA_REMAINING_TICKS, DEFAULT_LIFETIME_TICKS);
        builder.define(DATA_TOTAL_TICKS, DEFAULT_LIFETIME_TICKS);
        builder.define(DATA_PORTAL_YAW, 0.0F);
    }

    public void configure(String targetDim, int lifetimeTicks, float yaw, @Nullable UUID owner) {
        this.targetDimension = targetDim;
        this.remainingTicks = Math.max(20, lifetimeTicks);
        this.totalTicks = this.remainingTicks;
        this.portalYaw = yaw;
        this.ownerUuid = owner;
        this.setYRot(yaw);
        if (!level().isClientSide()) {
            this.entityData.set(DATA_TARGET_DIM, this.targetDimension);
            this.entityData.set(DATA_REMAINING_TICKS, this.remainingTicks);
            this.entityData.set(DATA_TOTAL_TICKS, this.totalTicks);
            this.entityData.set(DATA_PORTAL_YAW, this.portalYaw);
        }
    }

    public void setPairedRift(@Nullable UUID pairedUuid, @Nullable String pairedDim) {
        this.pairedRiftUuid = pairedUuid;
        this.pairedRiftDim = pairedDim;
    }

    public String getTargetDimension() {
        return level().isClientSide() ? entityData.get(DATA_TARGET_DIM) : targetDimension;
    }

    public int getRemainingTicks() {
        return level().isClientSide() ? entityData.get(DATA_REMAINING_TICKS) : remainingTicks;
    }

    public int getTotalTicks() {
        return level().isClientSide() ? entityData.get(DATA_TOTAL_TICKS) : totalTicks;
    }

    public float getPortalYaw() {
        return level().isClientSide() ? entityData.get(DATA_PORTAL_YAW) : portalYaw;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean validTool = held.isEmpty() || held.getItem() instanceof WrenchItem || held.getItem() instanceof TinSnippersItem;
        if (!validTool) return InteractionResult.PASS;
        if (this.ownerUuid != null && !player.getUUID().equals(this.ownerUuid)) return InteractionResult.PASS;

        if (!level().isClientSide() && level() instanceof ServerLevel serverLevel) {
            player.sendOverlayMessage(Component.literal("Dimensional Rift collapsed manually.")
                    .withStyle(ChatFormatting.YELLOW));
            collapseWithPaired(serverLevel);
        }
        return InteractionResult.SUCCESS;
    }

    private void collapseWithPaired(ServerLevel level) {
        if (this.isRemoved()) return;
        playCollapseEffects(level);
        UUID pUuid = this.pairedRiftUuid;
        String pDim = this.pairedRiftDim;
        this.pairedRiftUuid = null;
        this.pairedRiftDim = null;
        this.discard();

        if (pUuid != null && pDim != null) {
            Identifier dimId = Identifier.tryParse(pDim);
            if (dimId != null) {
                ServerLevel otherLevel = level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
                if (otherLevel != null) {
                    Entity other = otherLevel.getEntity(pUuid);
                    if (other instanceof AioDimensionalRiftEntity paired && !paired.isRemoved()) {
                        paired.pairedRiftUuid = null;
                        paired.pairedRiftDim = null;
                        paired.playCollapseEffects(otherLevel);
                        paired.discard();
                    }
                }
            }
        }
    }

    private void playCollapseEffects(ServerLevel level) {
        level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.85F, 1.5F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.4, getZ(), 24, 0.4, 0.9, 0.4, 0.08);
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide()) {
            spawnClientParticles();
            if (this.tickCount % 30 == 0) {
                level().playLocalSound(getX(), getY() + 1.4, getZ(),
                        SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.25F, 1.35F, false);
            }
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) return;

        if (--this.remainingTicks <= 0) {
            collapseWithPaired(serverLevel);
            return;
        }
        this.entityData.set(DATA_REMAINING_TICKS, this.remainingTicks);

        if (this.tickCount % 2 == 0) {
            long now = serverLevel.getServer().getTickCount();
            for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.15))) {
                long lastTp = PLAYER_TP_COOLDOWN.getOrDefault(sp.getUUID(), -999L);
                if (now - lastTp < TELEPORT_COOLDOWN_TICKS) continue;
                teleportPlayerThroughRift(sp, serverLevel, now);
            }
        }
    }

    private void spawnClientParticles() {
        String dim = getTargetDimension();
        int rgb = switch (dim) {
            case "minecraft:the_nether" -> 0xFFFF6B2B;
            case "minecraft:the_end" -> 0xFFA855F7;
            default -> 0xFF00E5FF;
        };
        if (this.tickCount % 2 == 0) {
            double ang = (this.tickCount * 0.35);
            double r = 0.65;
            level().addParticle(
                    new DustParticleOptions(rgb, 0.9F),
                    getX() + Math.cos(ang) * r,
                    getY() + 0.3 + (this.random.nextDouble() * 2.2),
                    getZ() + Math.sin(ang) * r,
                    0, 0.03, 0
            );
            level().addParticle(
                    ParticleTypes.PORTAL,
                    getX() + (this.random.nextDouble() - 0.5) * 1.1,
                    getY() + 0.4 + this.random.nextDouble() * 2.0,
                    getZ() + (this.random.nextDouble() - 0.5) * 1.1,
                    (this.random.nextDouble() - 0.5) * 0.2,
                    0.05,
                    (this.random.nextDouble() - 0.5) * 0.2
            );
        }
    }

    private void teleportPlayerThroughRift(ServerPlayer sp, ServerLevel sourceLevel, long serverTickNow) {
        MinecraftServer server = sourceLevel.getServer();
        Identifier targetId = Identifier.tryParse(this.targetDimension);
        if (targetId == null) return;
        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, targetId);
        ServerLevel targetLevel = server.getLevel(targetKey);
        if (targetLevel == null || targetLevel == sourceLevel) return;

        double tx = sp.getX();
        double tz = sp.getZ();
        double ty = sp.getY();

        if (sourceLevel.dimension() == Level.OVERWORLD && targetLevel.dimension() == Level.NETHER) {
            tx = tx / 8.0;
            tz = tz / 8.0;
            ty = Mth.clamp(ty, 36.0, 115.0);
        } else if (sourceLevel.dimension() == Level.NETHER && targetLevel.dimension() == Level.OVERWORLD) {
            tx = tx * 8.0;
            tz = tz * 8.0;
            ty = Mth.clamp(ty, 64.0, 220.0);
        } else if (targetLevel.dimension() == Level.END && Math.abs(tx) < 64 && Math.abs(tz) < 64) {
            tx = 100.5;
            ty = 50.0;
            tz = 0.5;
        }

        BlockPos arrival = findOrCreateSafeLanding(targetLevel, BlockPos.containing(tx, ty, tz));

        PLAYER_TP_COOLDOWN.put(sp.getUUID(), serverTickNow);
        sourceLevel.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.1F);

        sp.teleportTo(targetLevel, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5,
                Set.of(), sp.getYRot(), sp.getXRot(), false);

        targetLevel.playSound(null, arrival, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.2F);

        // Spawn linked return doorway inheriting the exact remainingTicks so both ends close simultaneously
        if (this.pairedRiftUuid == null) {
            Vec3 back = Vec3.directionFromRotation(0.0F, sp.getYRot() + 180.0F).scale(2.5);
            BlockPos returnPos = BlockPos.containing(arrival.getX() + 0.5 + back.x, arrival.getY(), arrival.getZ() + 0.5 + back.z);
            AioDimensionalRiftEntity returnRift = new AioDimensionalRiftEntity(ModEntities.AIO_DIMENSIONAL_RIFT.get(), targetLevel);
            returnRift.setPos(returnPos.getX() + 0.5, returnPos.getY(), returnPos.getZ() + 0.5);
            String sourceDim = sourceLevel.dimension().identifier().toString();
            returnRift.configure(sourceDim, this.remainingTicks, sp.getYRot(), this.ownerUuid);
            returnRift.totalTicks = this.totalTicks;
            returnRift.entityData.set(DATA_TOTAL_TICKS, this.totalTicks);
            returnRift.setPairedRift(this.getUUID(), sourceDim);
            targetLevel.addFreshEntity(returnRift);

            this.setPairedRift(returnRift.getUUID(), this.targetDimension);
        }
    }

    private static BlockPos findOrCreateSafeLanding(ServerLevel level, BlockPos approx) {
        int minY = level.getMinY() + 2;
        int maxY = level.dimension() == Level.NETHER ? 120 : level.getMaxY() - 4;
        int baseX = approx.getX();
        int baseY = Mth.clamp(approx.getY(), minY + 2, maxY - 2);
        int baseZ = approx.getZ();

        for (int dy = 0; dy <= 16; dy++) {
            for (int sign : new int[]{1, -1}) {
                int y = baseY + dy * sign;
                if (y < minY || y > maxY) continue;
                for (int r = 0; r <= 5; r++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                            BlockPos feet = new BlockPos(baseX + dx, y, baseZ + dz);
                            if (isSafeStandingSpot(level, feet)) {
                                return feet;
                            }
                        }
                    }
                }
            }
        }

        BlockPos padCenter = new BlockPos(baseX, baseY, baseZ);
        BlockState padState = ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get().defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(padCenter.offset(dx, -1, dz), padState, 3);
                for (int h = 0; h <= 2; h++) {
                    BlockPos clearPos = padCenter.offset(dx, h, dz);
                    if (!level.getBlockState(clearPos).isAir()) {
                        level.removeBlock(clearPos, false);
                    }
                }
            }
        }
        return padCenter;
    }

    private static boolean isSafeStandingSpot(ServerLevel level, BlockPos feet) {
        BlockState floor = level.getBlockState(feet.below());
        if (floor.isAir() || !floor.getFluidState().isEmpty() || !floor.blocksMotion()) return false;
        BlockState body = level.getBlockState(feet);
        BlockState head = level.getBlockState(feet.above());
        return body.isAir() && head.isAir() && body.getFluidState().isEmpty() && head.getFluidState().isEmpty();
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.targetDimension = input.getStringOr("TargetDim", "minecraft:the_nether");
        this.remainingTicks = Math.max(1, input.getIntOr("RemainingTicks", DEFAULT_LIFETIME_TICKS));
        this.totalTicks = Math.max(this.remainingTicks, input.getIntOr("TotalTicks", DEFAULT_LIFETIME_TICKS));
        this.portalYaw = input.getFloatOr("PortalYaw", this.getYRot());
        this.setYRot(this.portalYaw);
        String ownerStr = input.getStringOr("OwnerUuid", "");
        if (!ownerStr.isEmpty()) {
            try { this.ownerUuid = UUID.fromString(ownerStr); } catch (IllegalArgumentException ignored) {}
        }
        String pairedStr = input.getStringOr("PairedRiftUuid", "");
        if (!pairedStr.isEmpty()) {
            try { this.pairedRiftUuid = UUID.fromString(pairedStr); } catch (IllegalArgumentException ignored) {}
        }
        String pDim = input.getStringOr("PairedRiftDim", "");
        this.pairedRiftDim = pDim.isEmpty() ? null : pDim;

        this.entityData.set(DATA_TARGET_DIM, this.targetDimension);
        this.entityData.set(DATA_REMAINING_TICKS, this.remainingTicks);
        this.entityData.set(DATA_TOTAL_TICKS, this.totalTicks);
        this.entityData.set(DATA_PORTAL_YAW, this.portalYaw);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("TargetDim", this.targetDimension);
        output.putInt("RemainingTicks", this.remainingTicks);
        output.putInt("TotalTicks", this.totalTicks);
        output.putFloat("PortalYaw", this.portalYaw);
        if (this.ownerUuid != null) output.putString("OwnerUuid", this.ownerUuid.toString());
        if (this.pairedRiftUuid != null) output.putString("PairedRiftUuid", this.pairedRiftUuid.toString());
        if (this.pairedRiftDim != null) output.putString("PairedRiftDim", this.pairedRiftDim);
    }
}
