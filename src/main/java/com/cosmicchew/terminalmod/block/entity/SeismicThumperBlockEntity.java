package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.SeismicThumperBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.SeismicThumperMenu;
import com.cosmicchew.terminalmod.network.SeismicThumperSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Subsurface Seismic Thumper:
 * - Slams hydraulic piston every 40 ticks while scanning over 600 ticks (30s IRL).
 * - Samples the 3x3 chunk column below for #c:ores and Crude Oil pockets.
 * - Syncs a compressed 3D cluster map for the holographic renderer and Directional Core Drill Rig.
 */
public class SeismicThumperBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_ENERGY = 200_000;
    public static final int ENERGY_PER_TICK = 200;
    public static final int SCAN_DURATION_TICKS = 600;
    public static final int THUMP_INTERVAL_TICKS = 40;
    private static final TagKey<Block> C_ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    private int storedEnergy = 0;
    private boolean active = false;
    private int scanProgress = 0;
    private long lastThumpGameTime = 0L;
    private int selectedVeinIndex = 0;
    private final List<SeismicVeinEntry> veins = new ArrayList<>();

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return MAX_ENERGY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(4_000, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy;
                case 1 -> MAX_ENERGY;
                case 2 -> scanProgress;
                case 3 -> active ? 1 : 0;
                case 4 -> selectedVeinIndex;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> storedEnergy = value;
                case 2 -> scanProgress = value;
                case 3 -> active = value != 0;
                case 4 -> selectedVeinIndex = value;
            }
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    public SeismicThumperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SEISMIC_THUMPER_BLOCK_ENTITY.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return energyHandler;
    }

    public ContainerData getContainerData() {
        return data;
    }

    public int getStoredEnergy() { return storedEnergy; }
    public boolean isActive() { return active; }
    public int getScanProgress() { return scanProgress; }
    public long getLastThumpGameTime() { return lastThumpGameTime; }
    public int getSelectedVeinIndex() { return selectedVeinIndex; }
    public List<SeismicVeinEntry> getVeins() { return veins; }

    @Nullable
    public SeismicVeinEntry getSelectedVein() {
        if (veins.isEmpty()) return null;
        int idx = Math.clamp(selectedVeinIndex, 0, veins.size() - 1);
        return veins.get(idx);
    }

    public void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            if (active && this.scanProgress >= SCAN_DURATION_TICKS) {
                this.scanProgress = 0;
            }
            syncBlockStateAndClient();
        }
    }

    public void setSelectedVeinIndex(int idx) {
        if (veins.isEmpty()) {
            this.selectedVeinIndex = 0;
        } else {
            this.selectedVeinIndex = Math.clamp(idx, 0, veins.size() - 1);
        }
        syncBlockStateAndClient();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SeismicThumperBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean running = be.active && be.storedEnergy >= ENERGY_PER_TICK;
        if (state.getValue(SeismicThumperBlock.ACTIVE) != running) {
            serverLevel.setBlock(pos, state.setValue(SeismicThumperBlock.ACTIVE, running), 3);
        }

        if (!running) return;

        be.storedEnergy -= ENERGY_PER_TICK;
        be.scanProgress++;

        if (be.scanProgress % THUMP_INTERVAL_TICKS == 1) {
            be.lastThumpGameTime = serverLevel.getGameTime();
            serverLevel.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.45F, 0.55F);
            be.syncBlockStateAndClient();
        }

        if (be.scanProgress >= SCAN_DURATION_TICKS) {
            be.performSubsurfaceScan(serverLevel);
            be.scanProgress = SCAN_DURATION_TICKS;
            be.active = false;
            serverLevel.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8F, 1.3F);
            be.syncBlockStateAndClient();
        } else {
            be.setChanged();
        }
    }

    private void performSubsurfaceScan(ServerLevel level) {
        this.veins.clear();
        BlockPos origin = this.worldPosition;
        int minY = level.getMinY();
        int maxY = Math.max(minY + 1, origin.getY() - 1);

        // Cluster by 6x6x6 cells across the 3x3 chunk column (-24..+23 X/Z)
        record ClusterKey(int cx, int cy, int cz, int type) {}
        record ClusterAcc(BlockPos samplePos, int count, String label) {}
        Map<ClusterKey, ClusterAcc> clusters = new HashMap<>();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -24; dx < 24; dx += 2) {
            for (int dz = -24; dz < 24; dz += 2) {
                int wx = origin.getX() + dx;
                int wz = origin.getZ() + dz;
                if (!level.isLoaded(new BlockPos(wx, origin.getY(), wz))) continue;

                for (int y = minY; y <= maxY; y += 2) {
                    cursor.set(wx, y, wz);
                    BlockState bs = level.getBlockState(cursor);
                    int foundType = -1;
                    String label = "";
                    if (bs.is(C_ORES)) {
                        foundType = SeismicVeinEntry.TYPE_ORE;
                        label = bs.getBlock().getName().getString();
                    } else if (bs.getFluidState().is(ModFluids.SOURCES.get(FluidType.CRUDE_OIL).get())) {
                        foundType = SeismicVeinEntry.TYPE_OIL;
                        label = "Crude Oil Pocket";
                    }

                    if (foundType >= 0) {
                        ClusterKey key = new ClusterKey(Math.floorDiv(wx, 6), Math.floorDiv(y, 6), Math.floorDiv(wz, 6), foundType);
                        ClusterAcc prev = clusters.get(key);
                        if (prev == null) {
                            clusters.put(key, new ClusterAcc(cursor.immutable(), 1, label));
                        } else {
                            clusters.put(key, new ClusterAcc(prev.samplePos(), prev.count() + 1, prev.label()));
                        }
                    }
                }
            }
        }

        List<SeismicVeinEntry> sorted = new ArrayList<>();
        for (var entry : clusters.entrySet()) {
            sorted.add(new SeismicVeinEntry(
                    entry.getValue().samplePos(),
                    entry.getKey().type(),
                    entry.getValue().count(),
                    entry.getValue().label()
            ));
        }
        sorted.sort(Comparator.comparingInt(SeismicVeinEntry::count).reversed());
        int limit = Math.min(32, sorted.size());
        for (int i = 0; i < limit; i++) {
            this.veins.add(sorted.get(i));
        }
        this.selectedVeinIndex = 0;
    }

    private void syncBlockStateAndClient() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void sendSyncToPlayer(ServerPlayer sp) {
        PacketDistributor.sendToPlayer(sp, new SeismicThumperSyncPayload(
                this.worldPosition,
                this.storedEnergy,
                this.scanProgress,
                this.active,
                this.selectedVeinIndex,
                List.copyOf(this.veins)
        ));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.seismic_thumper");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SeismicThumperMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putBoolean("Active", active);
        output.putInt("ScanProgress", scanProgress);
        output.putLong("LastThump", lastThumpGameTime);
        output.putInt("SelectedVein", selectedVeinIndex);
        output.store("Veins", SeismicVeinEntry.CODEC.listOf(), List.copyOf(veins));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.active = input.getBooleanOr("Active", false);
        this.scanProgress = input.getIntOr("ScanProgress", 0);
        this.lastThumpGameTime = input.getLongOr("LastThump", 0L);
        this.selectedVeinIndex = input.getIntOr("SelectedVein", 0);
        this.veins.clear();
        input.read("Veins", SeismicVeinEntry.CODEC.listOf()).ifPresent(this.veins::addAll);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("StoredEnergy", storedEnergy);
        tag.putBoolean("Active", active);
        tag.putInt("ScanProgress", scanProgress);
        tag.putLong("LastThump", lastThumpGameTime);
        tag.putInt("SelectedVein", selectedVeinIndex);
        tag.putInt("VeinCount", veins.size());
        for (int i = 0; i < veins.size(); i++) {
            SeismicVeinEntry v = veins.get(i);
            CompoundTag vt = new CompoundTag();
            vt.putLong("Pos", v.pos().asLong());
            vt.putInt("Type", v.type());
            vt.putInt("Count", v.count());
            vt.putString("Label", v.label());
            tag.put("Vein_" + i, vt);
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.active = input.getBooleanOr("Active", false);
        this.scanProgress = input.getIntOr("ScanProgress", 0);
        this.lastThumpGameTime = input.getLongOr("LastThump", 0L);
        this.selectedVeinIndex = input.getIntOr("SelectedVein", 0);
        int count = Math.min(32, input.getIntOr("VeinCount", 0));
        this.veins.clear();
        for (int i = 0; i < count; i++) {
            int idx = i;
            input.child("Vein_" + idx).ifPresent(vt -> {
                BlockPos vp = BlockPos.of(vt.getLongOr("Pos", 0L));
                int type = vt.getIntOr("Type", 0);
                int cnt = vt.getIntOr("Count", 1);
                String lbl = vt.getStringOr("Label", "Ore Vein");
                this.veins.add(new SeismicVeinEntry(vp, type, cnt, lbl));
            });
        }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
