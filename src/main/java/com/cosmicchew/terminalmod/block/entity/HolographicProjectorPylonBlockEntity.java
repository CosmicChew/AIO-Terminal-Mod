package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.HolographicProjectorPylonBlock;
import com.cosmicchew.terminalmod.entity.HologramDecoyEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.item.AioBlueprintItem;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.cosmicchew.terminalmod.menu.HolographicProjectorPylonMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Holographic Projector Pylon:
 * - Decoy Mode (0=Player Decoy, 1=Decoy Turret): Taunts hostile Monsters within 24 blocks.
 * - Blueprint Hologram Mode (2): Projects a 1:1 walkable hard-light structure preview from an inserted
 *   AIO Blueprint or AIO Blueprint Scanner, and broadcasts it to nearby AIO Constructor Robots.
 */
public class HolographicProjectorPylonBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_ENERGY = 500_000;
    public static final int CONTINUOUS_DRAIN = 150;
    public static final int HIT_ABSORB_DRAIN = 500;
    public static final int TAUNT_RADIUS = 24;
    public static final int MODE_PLAYER = 0;
    public static final int MODE_TURRET = 1;
    public static final int MODE_BLUEPRINT = 2;

    private int storedEnergy = 0;
    private boolean active = true;
    private int decoyMode = MODE_PLAYER;
    private int projectionRange = 3; // 2..8
    private int blueprintRotation = 0; // 0=N, 1=E, 2=S, 3=W
    private int offsetX = 0;
    private int offsetY = 0;
    private int offsetZ = 2;
    private boolean broadcastToRobots = true;
    private long completionPulseUntil = 0L;

    @Nullable
    private UUID ownerUuid = null;
    @Nullable
    private UUID decoyUuid = null;
    @Nullable
    private StructureBlueprintData clientSyncedBlueprint = null;

    // Per-pylon cooperative block reservations for Constructor Robots
    private final Map<BlockPos, UUID> reservedBlocks = new HashMap<>();
    private final Map<BlockPos, Long> reservationExpiry = new HashMap<>();

    private final SimpleContainer blueprintInventory = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            return AioBlueprintItem.isBlueprintSource(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            ItemStack st = getItem(0);
            if (!st.isEmpty() && st.get(ModDataComponents.STRUCTURE_BLUEPRINT.get()) != null) {
                if (decoyMode != MODE_BLUEPRINT) {
                    decoyMode = MODE_BLUEPRINT;
                }
            } else if (decoyMode == MODE_BLUEPRINT) {
                decoyMode = MODE_PLAYER;
            }
            syncState();
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(10_000, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy;
                case 1 -> active ? 1 : 0;
                case 2 -> decoyMode;
                case 3 -> projectionRange;
                case 4 -> blueprintRotation;
                case 5 -> offsetX;
                case 6 -> offsetY;
                case 7 -> offsetZ;
                case 8 -> broadcastToRobots ? 1 : 0;
                case 9 -> getBlueprintData() != null ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> storedEnergy = value;
                case 1 -> active = value != 0;
                case 2 -> decoyMode = value;
                case 3 -> projectionRange = value;
                case 4 -> blueprintRotation = value;
                case 5 -> offsetX = value;
                case 6 -> offsetY = value;
                case 7 -> offsetZ = value;
                case 8 -> broadcastToRobots = value != 0;
                default -> {}
            }
        }

        @Override public int getCount() { return 10; }
    };

    public HolographicProjectorPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HOLOGRAPHIC_PROJECTOR_PYLON_BLOCK_ENTITY.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ContainerData getContainerData() { return data; }
    public SimpleContainer getBlueprintInventory() { return blueprintInventory; }
    public boolean isActiveSetting() { return active; }
    public boolean isActivePowered() { return active && storedEnergy >= CONTINUOUS_DRAIN; }
    public int getDecoyMode() { return decoyMode; }
    public int getProjectionRange() { return projectionRange; }
    public int getBlueprintRotation() { return blueprintRotation; }
    public int getOffsetX() { return offsetX; }
    public int getOffsetY() { return offsetY; }
    public int getOffsetZ() { return offsetZ; }
    public boolean isBroadcastEnabled() { return broadcastToRobots; }
    public long getCompletionPulseUntil() { return completionPulseUntil; }

    @Nullable
    public UUID getOwnerUuid() { return ownerUuid; }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
        setChanged();
    }

    public void discardDecoy(ServerLevel level) {
        if (this.decoyUuid != null) {
            Entity existing = level.getEntity(this.decoyUuid);
            if (existing != null) existing.discard();
            this.decoyUuid = null;
        }
    }

    @Nullable
    public StructureBlueprintData getBlueprintData() {
        ItemStack st = blueprintInventory.getItem(0);
        if (!st.isEmpty()) {
            StructureBlueprintData bp = st.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
            if (bp != null) return bp;
        }
        return clientSyncedBlueprint;
    }

    public boolean isBlueprintModeActive() {
        return isActivePowered() && decoyMode == MODE_BLUEPRINT && getBlueprintData() != null;
    }

    public boolean isBroadcastingToRobots() {
        return isBlueprintModeActive() && broadcastToRobots;
    }

    public BlockPos getBlueprintAnchorWorldPos() {
        return worldPosition.offset(offsetX, offsetY, offsetZ);
    }

    public Direction getBlueprintFacing() {
        return switch (blueprintRotation & 3) {
            case 1 -> Direction.EAST;
            case 2 -> Direction.SOUTH;
            case 3 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    public boolean tryReserveBlock(BlockPos targetPos, UUID robotUuid, long gameTime) {
        Iterator<Map.Entry<BlockPos, Long>> it = reservationExpiry.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (gameTime > e.getValue()) {
                reservedBlocks.remove(e.getKey());
                it.remove();
            }
        }
        UUID holder = reservedBlocks.get(targetPos);
        if (holder != null && !holder.equals(robotUuid)) {
            return false;
        }
        BlockPos key = targetPos.immutable();
        reservedBlocks.put(key, robotUuid);
        reservationExpiry.put(key, gameTime + 60L);
        return true;
    }

    public void releaseReservation(BlockPos targetPos, UUID robotUuid) {
        UUID holder = reservedBlocks.get(targetPos);
        if (holder != null && holder.equals(robotUuid)) {
            reservedBlocks.remove(targetPos);
            reservationExpiry.remove(targetPos);
        }
    }

    public void markCompleted(ServerLevel level) {
        if (level.getGameTime() <= this.completionPulseUntil) return;
        this.completionPulseUntil = level.getGameTime() + 100L; // 5s green completion pulse
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.35F);
        Vec3 c = Vec3.atCenterOf(worldPosition);
        for (int i = 0; i < 16; i++) {
            double ang = (Math.PI * 2.0 * i) / 16.0;
            level.sendParticles(
                    new DustParticleOptions(0xFF4ADE80, 1.0F),
                    c.x + Math.cos(ang) * 1.1, c.y + 0.8, c.z + Math.sin(ang) * 1.1,
                    1, 0.0, 0.08, 0.0, 0.0
            );
        }
        syncState();
    }

    public Vec3 getProjectedWorldPos() {
        Direction facing = getBlockState().hasProperty(HolographicProjectorPylonBlock.FACING)
                ? getBlockState().getValue(HolographicProjectorPylonBlock.FACING)
                : Direction.NORTH;
        double tx = worldPosition.getX() + 0.5 + facing.getStepX() * projectionRange;
        double tz = worldPosition.getZ() + 0.5 + facing.getStepZ() * projectionRange;
        double ty = worldPosition.getY() + 0.12;
        if (level != null) {
            BlockPos footPos = BlockPos.containing(tx, worldPosition.getY(), tz);
            if (!level.getBlockState(footPos).isAir() && !level.getBlockState(footPos).canBeReplaced()) {
                ty = worldPosition.getY() + 1.12;
            }
        }
        return new Vec3(tx, ty, tz);
    }

    public void setActive(boolean active) {
        this.active = active;
        syncState();
    }

    public void toggleMode() {
        int maxModes = getBlueprintData() != null ? 3 : 2;
        this.decoyMode = (this.decoyMode + 1) % maxModes;
        syncState();
    }

    public void adjustRange(int delta) {
        this.projectionRange = Mth.clamp(this.projectionRange + delta, 2, 8);
        syncState();
    }

    public void rotateBlueprint() {
        this.blueprintRotation = (this.blueprintRotation + 1) & 3;
        syncState();
    }

    public void adjustOffset(int dx, int dy, int dz) {
        this.offsetX = Mth.clamp(this.offsetX + dx, -16, 16);
        this.offsetY = Mth.clamp(this.offsetY + dy, -8, 16);
        this.offsetZ = Mth.clamp(this.offsetZ + dz, -16, 16);
        syncState();
    }

    public void toggleBroadcast() {
        this.broadcastToRobots = !this.broadcastToRobots;
        syncState();
    }

    public boolean absorbDecoyHit() {
        if (!active || storedEnergy < HIT_ABSORB_DRAIN) return false;
        storedEnergy -= HIT_ABSORB_DRAIN;
        setChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HolographicProjectorPylonBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean running = be.isActivePowered();
        if (state.getValue(HolographicProjectorPylonBlock.ACTIVE) != running) {
            serverLevel.setBlock(pos, state.setValue(HolographicProjectorPylonBlock.ACTIVE, running), 3);
            be.syncState();
        }

        if (!running) {
            be.discardDecoy(serverLevel);
            return;
        }
        be.storedEnergy -= CONTINUOUS_DRAIN;

        if (be.decoyMode == MODE_BLUEPRINT) {
            be.discardDecoy(serverLevel);
            be.setChanged();
            return;
        }

        // Ensure the visible Hard-Light Decoy exists immediately once powered
        HologramDecoyEntity decoy = be.ensureDecoy(serverLevel);

        if (serverLevel.getGameTime() % 20 == 0 && decoy != null) {
            Vec3 center = be.getProjectedWorldPos();
            AABB box = new AABB(center.x - TAUNT_RADIUS, center.y - 12, center.z - TAUNT_RADIUS,
                    center.x + TAUNT_RADIUS, center.y + 12, center.z + TAUNT_RADIUS);
            List<Monster> mobs = serverLevel.getEntitiesOfClass(Monster.class, box);
            boolean tauntedAny = false;
            for (Monster mob : mobs) {
                if (mob.isAlive()) {
                    if (mob.getTarget() != decoy) {
                        mob.setTarget(decoy);
                    }
                    tauntedAny = true;
                    Vec3 mobPos = mob.position().add(0, mob.getBbHeight() * 0.6, 0);
                    Vec3 dir = mobPos.subtract(center);
                    int steps = 5;
                    for (int s = 1; s <= steps; s++) {
                        double t = s / (double) steps;
                        serverLevel.sendParticles(
                                new DustParticleOptions(0xFF00E5FF, 0.85F),
                                center.x + dir.x * t, center.y + 0.9 + dir.y * t, center.z + dir.z * t,
                                1, 0.04, 0.04, 0.04, 0.0
                        );
                    }
                }
            }
            int ringPts = tauntedAny ? 12 : 6;
            double radius = tauntedAny ? 1.35 : 0.85;
            for (int i = 0; i < ringPts; i++) {
                double ang = (Math.PI * 2.0 * i) / ringPts;
                serverLevel.sendParticles(
                        new DustParticleOptions(tauntedAny ? 0xFFA855F7 : 0xFF00E5FF, 0.75F),
                        center.x + Math.cos(ang) * radius, center.y + 0.15, center.z + Math.sin(ang) * radius,
                        1, 0.0, 0.02, 0.0, 0.0
                );
            }
        }
        be.setChanged();
    }

    @Nullable
    private HologramDecoyEntity ensureDecoy(ServerLevel level) {
        if (decoyUuid != null) {
            Entity existing = level.getEntity(decoyUuid);
            if (existing instanceof HologramDecoyEntity decoy && decoy.isAlive()) {
                decoy.setDecoyMode(this.decoyMode);
                if (this.ownerUuid != null) {
                    decoy.setOwnerUuid(this.ownerUuid);
                }
                return decoy;
            }
        }
        HologramDecoyEntity decoy = new HologramDecoyEntity(ModEntities.HOLOGRAM_DECOY.get(), level);
        decoy.setPylonPos(worldPosition);
        decoy.setDecoyMode(this.decoyMode);
        if (this.ownerUuid != null) {
            decoy.setOwnerUuid(this.ownerUuid);
        }
        Direction facing = getBlockState().hasProperty(HolographicProjectorPylonBlock.FACING)
                ? getBlockState().getValue(HolographicProjectorPylonBlock.FACING)
                : Direction.NORTH;
        float yaw = facing.toYRot();
        Vec3 p = getProjectedWorldPos();
        decoy.setPos(p.x, p.y, p.z);
        decoy.setYRot(yaw);
        decoy.setYHeadRot(yaw);
        decoy.yBodyRot = yaw;
        level.addFreshEntity(decoy);
        this.decoyUuid = decoy.getUUID();
        return decoy;
    }

    private void syncState() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override public Component getDisplayName() { return Component.translatable("block.aioterminalmod.holographic_projector_pylon"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new HolographicProjectorPylonMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putBoolean("Active", active);
        output.putInt("Mode", decoyMode);
        output.putInt("Range", projectionRange);
        output.putInt("BpRotation", blueprintRotation);
        output.putInt("OffsetX", offsetX);
        output.putInt("OffsetY", offsetY);
        output.putInt("OffsetZ", offsetZ);
        output.putBoolean("BroadcastRobots", broadcastToRobots);
        output.putLong("CompletionPulseUntil", completionPulseUntil);
        if (ownerUuid != null) {
            output.putString("OwnerUUID", ownerUuid.toString());
        }
        ItemStack bpStack = blueprintInventory.getItem(0);
        if (!bpStack.isEmpty()) {
            output.store("BlueprintSlot", ItemStack.OPTIONAL_CODEC, bpStack);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.active = input.getBooleanOr("Active", true);
        this.decoyMode = input.getIntOr("Mode", MODE_PLAYER);
        this.projectionRange = Mth.clamp(input.getIntOr("Range", 3), 2, 8);
        this.blueprintRotation = input.getIntOr("BpRotation", 0) & 3;
        this.offsetX = Mth.clamp(input.getIntOr("OffsetX", 0), -16, 16);
        this.offsetY = Mth.clamp(input.getIntOr("OffsetY", 0), -8, 16);
        this.offsetZ = Mth.clamp(input.getIntOr("OffsetZ", 2), -16, 16);
        this.broadcastToRobots = input.getBooleanOr("BroadcastRobots", true);
        this.completionPulseUntil = input.getLongOr("CompletionPulseUntil", 0L);
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try {
                this.ownerUuid = UUID.fromString(ownerStr);
            } catch (IllegalArgumentException ignored) {}
        }
        input.read("BlueprintSlot", ItemStack.OPTIONAL_CODEC).ifPresent(st -> this.blueprintInventory.setItem(0, st));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Active", active);
        tag.putInt("StoredEnergy", storedEnergy);
        tag.putInt("Mode", decoyMode);
        tag.putInt("Range", projectionRange);
        tag.putInt("BpRotation", blueprintRotation);
        tag.putInt("OffsetX", offsetX);
        tag.putInt("OffsetY", offsetY);
        tag.putInt("OffsetZ", offsetZ);
        tag.putBoolean("BroadcastRobots", broadcastToRobots);
        tag.putLong("CompletionPulseUntil", completionPulseUntil);
        StructureBlueprintData bp = getBlueprintData();
        if (bp != null) {
            StructureBlueprintData.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), bp)
                    .result().ifPresent(nbt -> tag.put("HoloBlueprint", nbt));
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        this.active = input.getBooleanOr("Active", true);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.decoyMode = input.getIntOr("Mode", MODE_PLAYER);
        this.projectionRange = Mth.clamp(input.getIntOr("Range", 3), 2, 8);
        this.blueprintRotation = input.getIntOr("BpRotation", 0) & 3;
        this.offsetX = Mth.clamp(input.getIntOr("OffsetX", 0), -16, 16);
        this.offsetY = Mth.clamp(input.getIntOr("OffsetY", 0), -8, 16);
        this.offsetZ = Mth.clamp(input.getIntOr("OffsetZ", 2), -16, 16);
        this.broadcastToRobots = input.getBooleanOr("BroadcastRobots", true);
        this.completionPulseUntil = input.getLongOr("CompletionPulseUntil", 0L);
        this.clientSyncedBlueprint = input.read("HoloBlueprint", StructureBlueprintData.CODEC).orElse(null);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
