package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock;
import com.cosmicchew.terminalmod.block.SteamTurbinePortBlock;
import com.cosmicchew.terminalmod.block.TurbineCasingBlock;
import com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModTags;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.SteamTurbineMenu;
import com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Industrial Steam Turbine Controller BlockEntity (3x3x3 to 18x18x18):
 * - Consumes Superheated Steam, spins Rotor Blades & Copper Coils (0 -> 1,800 RPM)
 * - Generates 50,000 FE/t base scaling up to 2,000,000,000 FE/t on 18x18x18 builds
 * - Condenses exhaust Steam (25 mB Steam -> 1 mB Heavy Water Condensate)
 * - Exports FE and Condensate via Steam Turbine Ports
 */
public class SteamTurbineControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int STEAM_CAPACITY = 256_000;
    public static final int CONDENSATE_CAPACITY = 64_000;
    public static final int MAX_RPM = 1800;
    public static final int DATA_COUNT = 16;
    public static final int EXCESS_THROTTLE = 0;
    public static final int EXCESS_VENT = 1;

    private static final TagKey<Fluid> STEAM_TAG = ModTags.Fluids.commonFluidTag("steam");

    private long storedEnergy = 0L;
    private int steamAmount = 0;
    private int condensateAmount = 0;
    private int rpm = 0;
    private long activeGeneration = 0L;
    private boolean formed = false;
    private int mbSizeX = 0, mbSizeY = 0, mbSizeZ = 0;
    private int mbMinX = 0, mbMinY = 0, mbMinZ = 0;
    private int mbMaxX = 0, mbMaxY = 0, mbMaxZ = 0;
    private long syncedCapacity = 50_000_000L;
    private int rotorCount = 0;
    private int rotorShaftHeight = 0;
    private int coilCount = 0;
    private int activeSteamFlow = 0;
    private int maxSteamFlow = 0;
    private int scanTicks = 0;
    private int steamRemainder = 0;
    private int excessMode = EXCESS_THROTTLE;
    private int lastSyncedRpm = -1;
    private float rotationAngle = 0.0F;
    private float prevRotationAngle = 0.0F;

    private SteamTurbineMultiblock.ValidationResult multiblock =
            SteamTurbineMultiblock.ValidationResult.invalid("Standalone 1x1x1");
    private final List<BlockPos> formedShellPositions = new ArrayList<>();

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            int clampedE = (int) Math.min(Integer.MAX_VALUE, storedEnergy);
            int clampedCap = (int) Math.min(Integer.MAX_VALUE, getEnergyCapacity());
            int clampedGen = (int) Math.min(Integer.MAX_VALUE, activeGeneration);
            return switch (index) {
                case 0 -> clampedE & 0xFFFF;
                case 1 -> (clampedE >>> 16) & 0xFFFF;
                case 2 -> clampedCap & 0xFFFF;
                case 3 -> (clampedCap >>> 16) & 0xFFFF;
                case 4 -> steamAmount & 0xFFFF;
                case 5 -> (steamAmount >>> 16) & 0xFFFF;
                case 6 -> condensateAmount & 0xFFFF;
                case 7 -> rpm;
                case 8 -> clampedGen & 0xFFFF;
                case 9 -> (clampedGen >>> 16) & 0xFFFF;
                case 10 -> formed ? 1 : 0;
                case 11 -> (mbSizeX & 0x1F) | ((mbSizeY & 0x1F) << 5) | ((mbSizeZ & 0x1F) << 10);
                case 12 -> excessMode;
                case 13 -> rotorShaftHeight;
                case 14 -> activeSteamFlow;
                case 15 -> maxSteamFlow;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int u = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFFL) | u;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFFL) | ((long) u << 16);
                case 2 -> syncedCapacity = (syncedCapacity & ~0xFFFFL) | u;
                case 3 -> syncedCapacity = (syncedCapacity & 0xFFFFL) | ((long) u << 16);
                case 4 -> steamAmount = (steamAmount & ~0xFFFF) | u;
                case 5 -> steamAmount = (steamAmount & 0xFFFF) | (u << 16);
                case 6 -> condensateAmount = value;
                case 7 -> rpm = value;
                case 8 -> activeGeneration = (activeGeneration & ~0xFFFFL) | u;
                case 9 -> activeGeneration = (activeGeneration & 0xFFFFL) | ((long) u << 16);
                case 10 -> formed = (value != 0);
                case 11 -> {
                    mbSizeX = value & 0x1F;
                    mbSizeY = (value >>> 5) & 0x1F;
                    mbSizeZ = (value >>> 10) & 0x1F;
                }
                case 12 -> excessMode = value;
                case 13 -> rotorShaftHeight = value;
                case 14 -> activeSteamFlow = value;
                case 15 -> maxSteamFlow = value;
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return formed ? storedEnergy : 0L;
        }

        @Override
        public long getCapacityAsLong() {
            return formed ? getEnergyCapacity() : 0L;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (!formed || amount <= 0 || storedEnergy <= 0L) return 0;
            int toExtract = (int) Math.min((long) amount, storedEnergy);
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy = Math.max(0L, storedEnergy - toExtract);
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 2;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index == 0 && steamAmount > 0) {
                return FluidResource.of(ModFluids.SOURCES.get(FluidType.STEAM).get());
            }
            if (index == 1 && condensateAmount > 0) {
                return FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
            }
            return FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return switch (index) {
                case 0 -> steamAmount;
                case 1 -> condensateAmount;
                default -> 0L;
            };
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return switch (index) {
                case 0 -> STEAM_CAPACITY;
                case 1 -> CONDENSATE_CAPACITY;
                default -> 0L;
            };
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            if (resource.isEmpty()) return false;
            if (index == 0) {
                return resource.getFluid().defaultFluidState().is(STEAM_TAG)
                        || resource.getFluid() == ModFluids.SOURCES.get(FluidType.STEAM).get();
            }
            return false;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!formed || index != 0 || !isValid(index, resource) || amount <= 0) return 0;
            int space = STEAM_CAPACITY - steamAmount;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                steamAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!formed || index != 1 || amount <= 0 || condensateAmount <= 0) return 0;
            FluidResource hwRes = FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
            if (!resource.isEmpty() && !resource.equals(hwRes)) return 0;
            int toExtract = Math.min(amount, condensateAmount);
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                condensateAmount -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public SteamTurbineControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get(), pos, state);
    }

    public boolean isFormed() { return formed; }
    public long getStoredEnergyLong() { return storedEnergy; }
    public long getEnergyCapacity() {
        if (level != null && level.isClientSide() && formed && syncedCapacity > 0L) return syncedCapacity;
        return multiblock.valid() ? multiblock.computeEnergyCapacity() : 50_000_000L;
    }
    public int getSteamAmount() { return steamAmount; }
    public int getCondensateAmount() { return condensateAmount; }
    public int getRpm() { return rpm; }
    public long getActiveGeneration() { return activeGeneration; }
    public int getMbSizeX() { return mbSizeX; }
    public int getMbSizeY() { return mbSizeY; }
    public int getMbSizeZ() { return mbSizeZ; }
    public int getExcessMode() { return excessMode; }

    public void cycleExcessMode() {
        this.excessMode = (this.excessMode == EXCESS_THROTTLE) ? EXCESS_VENT : EXCESS_THROTTLE;
        syncToClient();
    }

    public void consumeCondensate(int amount) {
        if (amount > 0) {
            this.condensateAmount = Math.max(0, this.condensateAmount - amount);
            setChanged();
        }
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return formed ? energyHandler : null;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return formed ? fluidHandler : null;
    }

    public int getMbMinX() { return mbMinX; }
    public int getMbMinY() { return mbMinY; }
    public int getMbMinZ() { return mbMinZ; }
    public int getMbMaxX() { return mbMaxX; }
    public int getMbMaxY() { return mbMaxY; }
    public int getMbMaxZ() { return mbMaxZ; }
    public float getRotationAngle() { return rotationAngle; }
    public float getPrevRotationAngle() { return prevRotationAngle; }

    public void clientTick(Level level, BlockPos pos, BlockState state) {
        if (!level.isClientSide()) return;
        this.prevRotationAngle = this.rotationAngle;
        float speedRatio = this.formed ? Math.clamp((float) this.rpm / (float) MAX_RPM, 0.0F, 1.0F) : 0.0F;
        if (this.formed && this.rpm > 0) {
            float degPerTick = speedRatio * 24.0F;
            this.rotationAngle = (this.rotationAngle + degPerTick) % 360.0F;
        }
        if (this.formed && speedRatio > 0.02F) {
            com.cosmicchew.terminalmod.client.audio.SteamTurbineClientEffects.tickEffects(level, this, speedRatio);
        }
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public SteamTurbineMultiblock.ValidationResult revalidateMultiblock() {
        if (level == null || level.isClientSide()) return multiblock;
        boolean wasFormed = this.formed;
        var res = SteamTurbineMultiblock.validate(level, worldPosition);
        this.multiblock = res;

        if (res.valid()) {
            this.formed = true;
            this.mbSizeX = res.sizeX();
            this.mbSizeY = res.sizeY();
            this.mbSizeZ = res.sizeZ();
            this.mbMinX = res.minX();
            this.mbMinY = res.minY();
            this.mbMinZ = res.minZ();
            this.mbMaxX = res.maxX();
            this.mbMaxY = res.maxY();
            this.mbMaxZ = res.maxZ();
            this.rotorCount = res.rotorCount();
            this.rotorShaftHeight = res.rotorShaftHeight();
            this.coilCount = res.coilCount();
            this.maxSteamFlow = res.computeMaxSteamPerTick();
            this.syncedCapacity = res.computeEnergyCapacity();

            for (BlockPos oldPos : this.formedShellPositions) {
                if (!res.shellPositions().contains(oldPos)) {
                    setFormedState(level, oldPos, false);
                    if (level.getBlockEntity(oldPos) instanceof SteamTurbinePortBlockEntity portBe) {
                        portBe.setControllerPos(null);
                    }
                }
            }
            this.formedShellPositions.clear();
            this.formedShellPositions.addAll(res.shellPositions());

            for (BlockPos sPos : res.shellPositions()) {
                setFormedState(level, sPos, true);
            }
            setInteriorRotorFormed(level, res.minX(), res.minY(), res.minZ(), res.maxX(), res.maxY(), res.maxZ(), true);
            for (BlockPos pPos : res.portPositions()) {
                if (level.getBlockEntity(pPos) instanceof SteamTurbinePortBlockEntity portBe) {
                    portBe.setControllerPos(worldPosition);
                }
            }

            if (!wasFormed) {
                level.invalidateCapabilities(worldPosition);
                onNewlyFormed(level, res);
            }
            syncToClient();
        } else if (wasFormed) {
            unformAll();
        }
        return res;
    }

    public void unformAll() {
        if (level == null || level.isClientSide()) return;
        if (this.mbMaxX > this.mbMinX) {
            setInteriorRotorFormed(level, this.mbMinX, this.mbMinY, this.mbMinZ, this.mbMaxX, this.mbMaxY, this.mbMaxZ, false);
        }
        this.formed = false;
        this.mbSizeX = this.mbSizeY = this.mbSizeZ = 0;
        this.mbMinX = this.mbMinY = this.mbMinZ = 0;
        this.mbMaxX = this.mbMaxY = this.mbMaxZ = 0;
        this.rotorCount = this.rotorShaftHeight = this.coilCount = 0;
        this.activeSteamFlow = this.maxSteamFlow = 0;
        this.activeGeneration = 0L;
        this.rpm = 0;
        setFormedState(level, worldPosition, false);
        for (BlockPos sPos : this.formedShellPositions) {
            setFormedState(level, sPos, false);
            if (level.getBlockEntity(sPos) instanceof SteamTurbinePortBlockEntity portBe) {
                portBe.setControllerPos(null);
            }
        }
        this.formedShellPositions.clear();
        level.invalidateCapabilities(worldPosition);
        syncToClient();
    }

    private static void setInteriorRotorFormed(Level level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean isFormed) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX + 1; x < maxX; x++) {
            for (int y = minY + 1; y < maxY; y++) {
                for (int z = minZ + 1; z < maxZ; z++) {
                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);
                    if (st.hasProperty(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED)
                            && st.getValue(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED) != isFormed) {
                        level.setBlock(cursor, st.setValue(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED, isFormed), 3);
                    }
                }
            }
        }
    }

    private static void setFormedState(Level level, BlockPos pos, boolean isFormed) {
        BlockState st = level.getBlockState(pos);
        if (st.hasProperty(SteamTurbineControllerBlock.FORMED) && st.getValue(SteamTurbineControllerBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(SteamTurbineControllerBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(SteamTurbinePortBlock.FORMED) && st.getValue(SteamTurbinePortBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(SteamTurbinePortBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(TurbineCasingBlock.FORMED) && st.getValue(TurbineCasingBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(TurbineCasingBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED)
                && st.getValue(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock.FORMED, isFormed), 3);
        }
    }

    private void onNewlyFormed(Level level, SteamTurbineMultiblock.ValidationResult res) {
        if (level instanceof ServerLevel serverLevel) {
            DustParticleOptions redDust = new DustParticleOptions(0xFFFF2A2A, 1.35F);
            for (int x = res.minX(); x <= res.maxX(); x++) {
                for (int y = res.minY(); y <= res.maxY(); y++) {
                    for (int z = res.minZ(); z <= res.maxZ(); z++) {
                        int edges = ((x == res.minX() || x == res.maxX()) ? 1 : 0)
                                + ((y == res.minY() || y == res.maxY()) ? 1 : 0)
                                + ((z == res.minZ() || z == res.maxZ()) ? 1 : 0);
                        if (edges >= 2) {
                            serverLevel.sendParticles(redDust, x + 0.5, y + 0.5, z + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
                        }
                    }
                }
            }
            level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.85F, 0.75F);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.65F, 1.2F);
        }

        Component msg = Component.literal("Industrial Steam Turbine Online ("
                        + res.sizeX() + "x" + res.sizeY() + "x" + res.sizeZ() + ")")
                .withStyle(ChatFormatting.GREEN);
        for (Player p : level.players()) {
            if (p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 24.0 * 24.0) {
                p.sendOverlayMessage(msg);
                p.sendSystemMessage(msg);
            }
        }
    }

    public void runDiagnosticScan(Player player) {
        if (level == null || level.isClientSide() || player == null) return;
        revalidateMultiblock();
        var diag = SteamTurbineMultiblock.validateWithDiagnostics(level, worldPosition);
        if (diag.valid()) {
            player.sendSystemMessage(Component.literal("Steam Turbine Valid ("
                            + diag.sizeX() + "x" + diag.sizeY() + "x" + diag.sizeZ()
                            + ") | Stages: " + diag.rotorShaftHeight()
                            + " | Coils: " + diag.coilCount()
                            + " | Max Flow: " + diag.computeMaxSteamPerTick() + " mB/t"
                            + " | Peak: " + String.format("%,d FE/t", diag.computeMaxGeneration()))
                    .withStyle(ChatFormatting.GREEN));
            return;
        }
        sendDiagnosticToPlayer(level, player, diag);
    }

    public static void sendDiagnosticToPlayer(Level level, Player player, SteamTurbineMultiblock.ValidationResult diag) {
        if (!(player instanceof ServerPlayer sp)) return;
        player.sendSystemMessage(Component.literal("Steam Turbine Diagnostic: " + diag.message()).withStyle(ChatFormatting.RED));
        List<BlockPos> positions = new ArrayList<>();
        List<Boolean> flags = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (var issue : diag.issues()) {
            positions.add(issue.pos());
            flags.add(issue.interior());
            labels.add(issue.expected());
            if (positions.size() >= 128) break;
        }
        if (!positions.isEmpty()) {
            PacketDistributor.sendToPlayer(sp, new ReactorDiagnosticPayload(positions, flags, labels));
        }
    }

    public void openMenu(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(this, buffer -> {
                CompoundTag tag = new CompoundTag();
                tag.putLong("BlockPos", getBlockPos().asLong());
                buffer.writeNbt(tag);
            });
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        if (++this.scanTicks >= 40) {
            this.scanTicks = 0;
            revalidateMultiblock();
        }

        if (!formed || !multiblock.valid()) {
            this.activeGeneration = 0L;
            this.activeSteamFlow = 0;
            if (this.rpm > 0) this.rpm = Math.max(0, this.rpm - 5);
            return;
        }

        long cap = getEnergyCapacity();
        int steamPerTick = multiblock.computeMaxSteamPerTick();
        this.maxSteamFlow = steamPerTick;
        boolean canRun = (this.steamAmount >= 25) && (this.excessMode == EXCESS_VENT
                || (this.storedEnergy < cap && this.condensateAmount < CONDENSATE_CAPACITY));

        if (canRun) {
            int used = Math.min(this.steamAmount, steamPerTick);
            this.steamAmount -= used;
            this.activeSteamFlow = used;
            // 100% lossless closed-loop condenser: 25 mB Steam -> 1 mB Heavy Water Condensate
            this.steamRemainder += used;
            int condensed = this.steamRemainder / 25;
            if (condensed > 0) {
                this.steamRemainder %= 25;
                this.condensateAmount = Math.min(CONDENSATE_CAPACITY, this.condensateAmount + condensed);
            }
            this.rpm = Math.min(MAX_RPM, this.rpm + 8);
            double rpmRatio = (double) this.rpm / (double) MAX_RPM;
            double steamRatio = Math.clamp((double) used / (double) Math.max(1, steamPerTick), 0.10, 1.0);
            long maxGen = multiblock.computeMaxGeneration();
            long gen = Math.max(1000L, Math.round(maxGen * rpmRatio * steamRatio));
            this.activeGeneration = gen;
            this.storedEnergy = Math.min(cap, this.storedEnergy + gen);
        } else {
            this.activeGeneration = 0L;
            this.activeSteamFlow = 0;
            if (this.rpm > 0) {
                this.rpm = Math.max(0, this.rpm - 2);
            }
        }

        // Export FE from Controller and all linked Turbine Ports
        if (this.storedEnergy > 0L) {
            pushEnergyFrom(level, pos);
            for (BlockPos pPos : multiblock.portPositions()) {
                if (this.storedEnergy <= 0L) break;
                pushEnergyFrom(level, pPos);
            }
        }

        boolean wasLit = state.getValue(SteamTurbineControllerBlock.LIT);
        boolean isLit = this.rpm > 0 && this.activeGeneration > 0L;
        if (wasLit != isLit) {
            level.setBlock(pos, state.setValue(SteamTurbineControllerBlock.LIT, isLit), 3);
        }
        if (this.lastSyncedRpm < 0
                || Math.abs(this.rpm - this.lastSyncedRpm) >= 15
                || (this.rpm == 0 && this.lastSyncedRpm != 0)) {
            this.lastSyncedRpm = this.rpm;
            syncToClient();
        } else {
            setChanged();
        }
    }

    private void pushEnergyFrom(Level level, BlockPos sourcePos) {
        for (Direction dir : Direction.values()) {
            if (this.storedEnergy <= 0L) break;
            BlockPos targetPos = sourcePos.relative(dir);
            if (!FtbSecurityCompat.canAutomateAt(level, sourcePos, targetPos)) continue;
            EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
            if (neighbor == null) continue;
            int budget = (int) Math.min((long) Integer.MAX_VALUE, this.storedEnergy);
            try (Transaction tx = Transaction.open(null)) {
                int accepted = neighbor.insert(budget, tx);
                if (accepted > 0) {
                    tx.commit();
                    this.storedEnergy = Math.max(0L, this.storedEnergy - accepted);
                }
            }
        }
    }

    public int getRotorShaftHeight() { return rotorShaftHeight; }
    public int getActiveSteamFlow() { return activeSteamFlow; }
    public int getMaxSteamFlow() { return maxSteamFlow; }
    public long getStoredEnergy() { return storedEnergy; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.steam_turbine_controller");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SteamTurbineMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("StoredEnergyLong", storedEnergy);
        output.putInt("SteamAmount", steamAmount);
        output.putInt("CondensateAmount", condensateAmount);
        output.putInt("Rpm", rpm);
        output.putInt("ExcessMode", excessMode);
        output.putBoolean("Formed", formed);
        output.putInt("MbSizeX", mbSizeX);
        output.putInt("MbSizeY", mbSizeY);
        output.putInt("MbSizeZ", mbSizeZ);
        output.putInt("MbMinX", mbMinX);
        output.putInt("MbMinY", mbMinY);
        output.putInt("MbMinZ", mbMinZ);
        output.putInt("MbMaxX", mbMaxX);
        output.putInt("MbMaxY", mbMaxY);
        output.putInt("MbMaxZ", mbMaxZ);
        output.putLong("EffectiveCapacity", syncedCapacity);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.formed = input.getBooleanOr("Formed", false);
        this.mbSizeX = Math.max(0, input.getIntOr("MbSizeX", 0));
        this.mbSizeY = Math.max(0, input.getIntOr("MbSizeY", 0));
        this.mbSizeZ = Math.max(0, input.getIntOr("MbSizeZ", 0));
        this.mbMinX = input.getIntOr("MbMinX", 0);
        this.mbMinY = input.getIntOr("MbMinY", 0);
        this.mbMinZ = input.getIntOr("MbMinZ", 0);
        this.mbMaxX = input.getIntOr("MbMaxX", 0);
        this.mbMaxY = input.getIntOr("MbMaxY", 0);
        this.mbMaxZ = input.getIntOr("MbMaxZ", 0);
        this.syncedCapacity = Math.max(1L, input.getLongOr("EffectiveCapacity", 50_000_000L));
        this.storedEnergy = Math.max(0L, Math.min(getEnergyCapacity(), input.getLongOr("StoredEnergyLong", 0L)));
        this.steamAmount = Math.max(0, Math.min(STEAM_CAPACITY, input.getIntOr("SteamAmount", 0)));
        this.condensateAmount = Math.max(0, Math.min(CONDENSATE_CAPACITY, input.getIntOr("CondensateAmount", 0)));
        this.rpm = Math.max(0, Math.min(MAX_RPM, input.getIntOr("Rpm", 0)));
        this.excessMode = Math.max(0, Math.min(1, input.getIntOr("ExcessMode", EXCESS_THROTTLE)));
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("StoredEnergyLong", storedEnergy);
        tag.putInt("SteamAmount", steamAmount);
        tag.putInt("CondensateAmount", condensateAmount);
        tag.putInt("Rpm", rpm);
        tag.putBoolean("Formed", formed);
        tag.putInt("MbSizeX", mbSizeX);
        tag.putInt("MbSizeY", mbSizeY);
        tag.putInt("MbSizeZ", mbSizeZ);
        tag.putInt("MbMinX", mbMinX);
        tag.putInt("MbMinY", mbMinY);
        tag.putInt("MbMinZ", mbMinZ);
        tag.putInt("MbMaxX", mbMaxX);
        tag.putInt("MbMaxY", mbMaxY);
        tag.putInt("MbMaxZ", mbMaxZ);
        tag.putLong("EffectiveCapacity", getEnergyCapacity());
        return tag;
    }
}
