package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.PowerBankBlock;
import com.cosmicchew.terminalmod.block.PowerBankTier;
import com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Multi-tier Multiblock Capacitor & Transformer Bank BlockEntity.
 * Stores trillions of FE using long precision while safely clamping single-tick NeoForge EnergyHandler transfers to int.
 */
public class PowerBankBlockEntity extends BlockEntity {
    private final PowerBankTier tier;
    private long storedEnergy = 0L;
    private PowerBankMultiblock.ValidationResult multiblock =
            PowerBankMultiblock.ValidationResult.invalid("Standalone 1x1x1");
    private boolean formed = false;
    private int mbSizeX = 0, mbSizeY = 0, mbSizeZ = 0;
    private long syncedCapacity = 0L;
    private int syncedTransferRate = 0;
    private final java.util.Set<BlockPos> linkedPorts = new java.util.HashSet<>();
    private int scanTicks = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return getEffectiveCapacity();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0) return 0;
            long cap = getEffectiveCapacity();
            long space = Math.max(0L, cap - storedEnergy);
            if (space <= 0L) return 0;
            int toInsert = (int) Math.min((long) amount, Math.min(space, (long) getEffectiveTransferRate()));
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy = Math.min(cap, storedEnergy + toInsert);
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0L) return 0;
            int toExtract = (int) Math.min((long) amount, Math.min(storedEnergy, (long) getEffectiveTransferRate()));
            if (toExtract <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy = Math.max(0L, storedEnergy - toExtract);
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public PowerBankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER_BANK_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof PowerBankBlock pb) ? pb.getTier() : PowerBankTier.LEAD_ACID;
    }

    public PowerBankTier getTier() { return tier; }
    public long getStoredEnergyLong() { return storedEnergy; }
    public long getEffectiveCapacity() {
        if (level != null && level.isClientSide() && formed && syncedCapacity > 0L) {
            return syncedCapacity;
        }
        return multiblock.computeCapacity(tier.getBaseCapacity());
    }
    public int getEffectiveTransferRate() {
        if (level != null && level.isClientSide() && formed && syncedTransferRate > 0) {
            return syncedTransferRate;
        }
        return multiblock.computeTransferRate(tier.getTransferRate());
    }
    public PowerBankMultiblock.ValidationResult getMultiblock() { return multiblock; }

    public int getMbSizeX() { return mbSizeX; }
    public int getMbSizeY() { return mbSizeY; }
    public int getMbSizeZ() { return mbSizeZ; }

    public boolean isFormed() { return formed; }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public PowerBankMultiblock.ValidationResult revalidateMultiblock() {
        if (level == null) return multiblock;
        boolean wasFormed = this.formed;
        var res = PowerBankMultiblock.validate(level, worldPosition);
        this.multiblock = res;
        this.formed = res.valid();

        if (res.valid()) {
            this.mbSizeX = res.sizeX();
            this.mbSizeY = res.sizeY();
            this.mbSizeZ = res.sizeZ();
            this.syncedCapacity = res.computeCapacity(tier.getBaseCapacity());
            this.syncedTransferRate = res.computeTransferRate(tier.getTransferRate());
            for (BlockPos oldPort : this.linkedPorts) {
                if (!res.portPositions().contains(oldPort) && level.getBlockEntity(oldPort) instanceof PowerBankPortBlockEntity portBe) {
                    portBe.setControllerPos(null);
                }
            }
            this.linkedPorts.clear();
            for (BlockPos pPos : res.portPositions()) {
                this.linkedPorts.add(pPos);
                if (level.getBlockEntity(pPos) instanceof PowerBankPortBlockEntity portBe) {
                    portBe.setControllerPos(worldPosition);
                }
            }
            if (!wasFormed) {
                level.invalidateCapabilities(worldPosition);
                onNewlyFormed(level, res);
            }
            syncToClient();
        } else if (wasFormed) {
            this.mbSizeX = 0;
            this.mbSizeY = 0;
            this.mbSizeZ = 0;
            this.syncedCapacity = 0L;
            this.syncedTransferRate = 0;
            for (BlockPos oldPort : this.linkedPorts) {
                if (level.getBlockEntity(oldPort) instanceof PowerBankPortBlockEntity portBe) {
                    portBe.setControllerPos(null);
                }
            }
            this.linkedPorts.clear();
            level.invalidateCapabilities(worldPosition);
            syncToClient();
        }
        return res;
    }

    private void onNewlyFormed(Level level, PowerBankMultiblock.ValidationResult res) {
        if (level instanceof ServerLevel serverLevel) {
            DustParticleOptions redDust = new DustParticleOptions(0xFFFF2A2A, 1.35F);
            int minX = res.minX(), maxX = res.maxX();
            int minY = res.minY(), maxY = res.maxY();
            int minZ = res.minZ(), maxZ = res.maxZ();
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int edges = ((x == minX || x == maxX) ? 1 : 0)
                                + ((y == minY || y == maxY) ? 1 : 0)
                                + ((z == minZ || z == maxZ) ? 1 : 0);
                        if (edges >= 2) {
                            serverLevel.sendParticles(redDust, x + 0.5, y + 0.5, z + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
                        } else if (edges == 1 && serverLevel.getRandom().nextInt(3) == 0) {
                            serverLevel.sendParticles(redDust, x + 0.5, y + 0.5, z + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                        }
                    }
                }
            }
            level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.85F, 0.75F);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.65F, 1.2F);
        }

        Component msg = Component.translatable("aioterminalmod.message.power_bank.formed",
                        res.sizeX(), res.sizeY(), res.sizeZ())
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
        var diag = PowerBankMultiblock.validateWithDiagnostics(level, worldPosition);
        if (diag.valid()) {
            Component ok = Component.translatable("aioterminalmod.message.power_bank.diagnostic.valid",
                            diag.sizeX(), diag.sizeY(), diag.sizeZ(),
                            diag.windingCores(), diag.bushings(),
                            String.format(java.util.Locale.US, "%,d", getEffectiveCapacity()))
                    .withStyle(ChatFormatting.GREEN);
            player.sendOverlayMessage(ok);
            player.sendSystemMessage(ok);
            return;
        }
        sendDiagnosticToPlayer(level, player, diag);
    }

    public static void sendDiagnosticToPlayer(
            Level level,
            Player player,
            PowerBankMultiblock.ValidationResult diag
    ) {
        var issues = diag.issues();
        if (level instanceof ServerLevel serverLevel) {
            DustParticleOptions redDust = new DustParticleOptions(0xFFFF2A2A, 1.25F);
            int limit = Math.min(issues.size(), 120);
            for (int i = 0; i < limit; i++) {
                BlockPos ip = issues.get(i).pos();
                serverLevel.sendParticles(redDust, ip.getX() + 0.5, ip.getY() + 0.5, ip.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.01);
            }
        }
        if (player instanceof ServerPlayer sp) {
            java.util.List<BlockPos> posList = new java.util.ArrayList<>(issues.size());
            java.util.List<Boolean> flags = new java.util.ArrayList<>(issues.size());
            java.util.List<String> reasons = new java.util.ArrayList<>(issues.size());
            for (var iss : issues) {
                posList.add(iss.pos());
                flags.add(iss.invalidInterior());
                reasons.add(iss.expected());
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                    sp, new com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload(posList, flags, reasons));
        }

        if (!issues.isEmpty()) {
            var first = issues.get(0);
            Component msg = Component.translatable("aioterminalmod.message.power_bank.diagnostic.invalid",
                            issues.size(),
                            first.pos().getX(), first.pos().getY(), first.pos().getZ(),
                            first.expected())
                    .withStyle(ChatFormatting.RED);
            player.sendOverlayMessage(msg);
            player.sendSystemMessage(msg);
        } else {
            Component msg = Component.literal("Power Bank Diagnostic: " + diag.message()).withStyle(ChatFormatting.YELLOW);
            player.sendOverlayMessage(msg);
            player.sendSystemMessage(msg);
        }
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        if (++this.scanTicks >= 40) {
            this.scanTicks = 0;
            revalidateMultiblock();
        }

        boolean changed = false;
        long cap = getEffectiveCapacity();
        if (this.storedEnergy > cap) {
            this.storedEnergy = cap;
            changed = true;
        }

        // Auto-push FE from controller and any linked Power Bank Ports
        if (this.storedEnergy > 0L) {
            int maxPush = getEffectiveTransferRate();
            changed |= pushFromPos(level, pos, maxPush);
            if (multiblock.valid()) {
                for (BlockPos pPos : multiblock.portPositions()) {
                    if (this.storedEnergy <= 0L) break;
                    changed |= pushFromPos(level, pPos, maxPush);
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean pushFromPos(Level level, BlockPos originPos, int rate) {
        boolean moved = false;
        for (Direction dir : Direction.values()) {
            if (this.storedEnergy <= 0L) break;
            BlockPos targetPos = originPos.relative(dir);
            if (!FtbSecurityCompat.canAutomateAt(level, originPos, targetPos)) continue;
            EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
            if (neighbor != null) {
                int budget = (int) Math.min(this.storedEnergy, (long) rate);
                if (budget <= 0) break;
                try (Transaction tx = Transaction.open(null)) {
                    int accepted = neighbor.insert(budget, tx);
                    if (accepted > 0) {
                        tx.commit();
                        this.storedEnergy -= accepted;
                        moved = true;
                    }
                }
            }
        }
        return moved;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("StoredEnergyLong", storedEnergy);
        output.putBoolean("Formed", formed);
        output.putInt("MbSizeX", mbSizeX);
        output.putInt("MbSizeY", mbSizeY);
        output.putInt("MbSizeZ", mbSizeZ);
        output.putLong("EffectiveCapacity", syncedCapacity);
        output.putInt("EffectiveTransferRate", syncedTransferRate);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long loaded = input.getLongOr("StoredEnergyLong", -1L);
        if (loaded < 0L) {
            loaded = Math.max(0L, input.getIntOr("StoredEnergy", 0));
        }
        this.formed = input.getBooleanOr("Formed", false);
        this.mbSizeX = Math.max(0, input.getIntOr("MbSizeX", 0));
        this.mbSizeY = Math.max(0, input.getIntOr("MbSizeY", 0));
        this.mbSizeZ = Math.max(0, input.getIntOr("MbSizeZ", 0));
        this.syncedCapacity = Math.max(0L, input.getLongOr("EffectiveCapacity", 0L));
        this.syncedTransferRate = Math.max(0, input.getIntOr("EffectiveTransferRate", 0));
        this.storedEnergy = Math.max(0L, Math.min(getEffectiveCapacity(), loaded));
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("StoredEnergyLong", storedEnergy);
        tag.putBoolean("Formed", formed);
        tag.putInt("MbSizeX", mbSizeX);
        tag.putInt("MbSizeY", mbSizeY);
        tag.putInt("MbSizeZ", mbSizeZ);
        tag.putLong("EffectiveCapacity", getEffectiveCapacity());
        tag.putInt("EffectiveTransferRate", getEffectiveTransferRate());
        return tag;
    }
}