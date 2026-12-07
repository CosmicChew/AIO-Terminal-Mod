package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModTags;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.NuclearReactorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Tiered Nuclear Reactor BlockEntity:
 * - 1 Fuel Input Slot (Uranium Fuel Rod), 1 Depleted Rod Output Slot
 * - 16,000 mB Heavy Water Coolant Tank
 * - Safe Overheat Throttling when coolant runs dry (never explodes/griefs)
 * - Redstone Control toggle (IGNORED / HIGH / LOW)
 * - Auto-pushes FE to all 6 sides
 */
public class NuclearReactorBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_DEPLETED = 1;
    public static final int SLOT_WASTE = 2;
    public static final int TOTAL_SLOTS = 3;
    public static final int COOLANT_CAPACITY = 16_000;
    public static final int STEAM_CAPACITY = 128_000;
    public static final int DATA_COUNT = 17;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_OVERHEAT_THROTTLED = 2;
    public static final int STATUS_REDSTONE_OFF = 3;
    public static final int STATUS_OUTPUT_FULL = 4;
    public static final int STATUS_INCOMPLETE = 5;
    public static final int STATUS_SCRAMMED = 6;

    public static final int SCRAM_OFF = 0;
    public static final int SCRAM_OVERHEAT = 1;
    public static final int SCRAM_LOW_COOLANT = 2;

    public static final int REDSTONE_IGNORED = 0;
    public static final int REDSTONE_HIGH = 1;
    public static final int REDSTONE_LOW = 2;

    private static final TagKey<Fluid> HEAVY_WATER_TAG = ModTags.Fluids.commonFluidTag("heavy_water");
    private static final int[] ALL_SLOTS = new int[]{SLOT_FUEL, SLOT_DEPLETED, SLOT_WASTE};

    private final MachineTier tier;
    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedEnergy = 0;
    private int coolantAmount = 0;
    private int steamAmount = 0;
    private int fuelBurnRemaining = 0;
    private int fuelBurnMax = 4000;
    private int temperature = 200; // 200 = ambient 20C, 650 = optimal 65C, 950 = throttled 95C
    private boolean activeFuelIsMox = false;
    private int activeGeneration = 0;
    private int status = STATUS_IDLE;
    private int redstoneMode = REDSTONE_IGNORED;
    private int scramMode = SCRAM_OFF;
    private boolean scrammed = false;
    private com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult multiblock =
            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult.invalid("Standalone 1x1x1");
    private int multiblockScanTicks = 0;
    private boolean formed = false;
    private int mbMinX, mbMinY, mbMinZ, mbMaxX, mbMaxY, mbMaxZ;
    private int coolantSyncTicks = 0;
    private final java.util.List<BlockPos> formedShellPositions = new java.util.ArrayList<>();

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            int maxE = getMaxEnergy();
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >>> 16) & 0xFFFF;
                case 2 -> maxE & 0xFFFF;
                case 3 -> (maxE >>> 16) & 0xFFFF;
                case 4 -> coolantAmount;
                case 5 -> fuelBurnRemaining;
                case 6 -> fuelBurnMax;
                case 7 -> temperature;
                case 8 -> activeGeneration & 0xFFFF;
                case 9 -> (activeGeneration >>> 16) & 0xFFFF;
                case 10 -> status;
                case 11 -> redstoneMode;
                case 12 -> tier.getTierIndex();
                case 13 -> steamAmount & 0xFFFF;
                case 14 -> (steamAmount >>> 16) & 0xFFFF;
                case 15 -> scramMode;
                case 16 -> scrammed ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int u = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | u;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (u << 16);
                case 4 -> coolantAmount = value;
                case 5 -> fuelBurnRemaining = value;
                case 6 -> fuelBurnMax = value;
                case 7 -> temperature = value;
                case 8 -> activeGeneration = (activeGeneration & ~0xFFFF) | u;
                case 9 -> activeGeneration = (activeGeneration & 0xFFFF) | (u << 16);
                case 10 -> status = value;
                case 11 -> redstoneMode = value;
                case 13 -> steamAmount = (steamAmount & ~0xFFFF) | u;
                case 14 -> steamAmount = (steamAmount & 0xFFFF) | (u << 16);
                case 15 -> scramMode = value;
                case 16 -> scrammed = (value != 0);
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
            return isMultiblockFormed() ? storedEnergy : 0L;
        }

        @Override
        public long getCapacityAsLong() {
            return isMultiblockFormed() ? getMaxEnergy() : 0L;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (!isMultiblockFormed() || amount <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(amount, Math.min(storedEnergy, getMaxExtract()));
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    private final ResourceHandler<FluidResource> coolantHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index != 0 || coolantAmount <= 0) return FluidResource.EMPTY;
            return FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
        }

        @Override
        public long getAmountAsLong(int index) {
            return index == 0 ? coolantAmount : 0;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return index == 0 ? COOLANT_CAPACITY : 0;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return index == 0 && !resource.isEmpty() && resource.getFluid().defaultFluidState().is(HEAVY_WATER_TAG);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isMultiblockFormed() || !isValid(index, resource) || amount <= 0) return 0;
            int space = COOLANT_CAPACITY - coolantAmount;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                coolantAmount += toInsert;
                syncToClient();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0; // Coolant is consumed inside the reactor core
        }
    };

    private final ResourceHandler<FluidResource> steamPortHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 2;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index == 0 && steamAmount > 0) {
                return FluidResource.of(ModFluids.SOURCES.get(FluidType.STEAM).get());
            }
            if (index == 1 && coolantAmount > 0) {
                return FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
            }
            return FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return switch (index) {
                case 0 -> steamAmount;
                case 1 -> coolantAmount;
                default -> 0L;
            };
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return switch (index) {
                case 0 -> STEAM_CAPACITY;
                case 1 -> COOLANT_CAPACITY;
                default -> 0L;
            };
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            if (resource.isEmpty()) return false;
            return index == 1 && resource.getFluid().defaultFluidState().is(HEAVY_WATER_TAG);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isMultiblockFormed() || amount <= 0 || resource.isEmpty()) return 0;
            if (!resource.getFluid().defaultFluidState().is(HEAVY_WATER_TAG)) return 0;
            int space = COOLANT_CAPACITY - coolantAmount;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                coolantAmount += toInsert;
                syncToClient();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isMultiblockFormed() || index != 0 || amount <= 0 || steamAmount <= 0) return 0;
            FluidResource steamRes = FluidResource.of(ModFluids.SOURCES.get(FluidType.STEAM).get());
            if (!resource.isEmpty() && !resource.equals(steamRes)) return 0;
            int toExtract = Math.min(amount, steamAmount);
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                steamAmount -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public int getSteamAmount() { return steamAmount; }

    public void consumeSteam(int amount) {
        if (amount > 0) {
            this.steamAmount = Math.max(0, this.steamAmount - amount);
            setChanged();
        }
    }

    @Nullable
    public ResourceHandler<FluidResource> getSteamFluidHandler(@Nullable Direction side) {
        return isMultiblockFormed() ? this.steamPortHandler : null;
    }

    public NuclearReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof NuclearReactorBlock nr) ? nr.getTier() : MachineTier.BASIC;
        this.fuelBurnMax = getRodBurnTicks(tier);
    }

    public MachineTier getTier() { return tier; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getCoolantAmount() { return coolantAmount; }
    public boolean isFormed() { return formed; }
    public boolean isMultiblockFormed() { return formed && multiblock.valid(); }
    public int getMbMinX() { return mbMinX; }
    public int getMbMinY() { return mbMinY; }
    public int getMbMinZ() { return mbMinZ; }
    public int getMbMaxX() { return mbMaxX; }
    public int getMbMaxY() { return mbMaxY; }
    public int getMbMaxZ() { return mbMaxZ; }

    public int getEffectiveCoolantPerTick() {
        double mult = com.cosmicchew.terminalmod.config.ServerConfig.getReactorHeavyWaterConsumptionMultiplier();
        if (mult <= 0.0) return 0;
        int rods = (formed && multiblock.valid()) ? Math.max(1, multiblock.fuelRods()) : 1;
        int base = getCoolantPerTick(tier);
        double tierFactor = switch (tier) {
            case BASIC -> 1.0;
            case ADVANCED -> 1.5;
            case ELITE -> 2.0;
            case ULTIMATE -> 2.5;
        };
        int scaled = base + (int) Math.ceil(Math.sqrt(rods) * tierFactor);
        return Math.max(1, (int) Math.round(scaled * mult));
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
    public int getFuelBurnRemaining() { return fuelBurnRemaining; }
    public int getFuelBurnMax() { return fuelBurnMax; }
    public int getTemperature() { return temperature; }
    public int getActiveGeneration() { return activeGeneration; }
    public int getStatus() { return status; }
    public int getRedstoneMode() { return redstoneMode; }

    public void cycleRedstoneMode() {
        this.redstoneMode = (this.redstoneMode + 1) % 3;
        setChanged();
    }

    public void cycleScramMode() {
        this.scramMode = (this.scramMode + 1) % 3;
        setChanged();
    }

    public void toggleScram() {
        this.scrammed = !this.scrammed;
        if (this.scrammed) {
            this.status = STATUS_SCRAMMED;
            this.activeGeneration = 0;
        }
        syncToClient();
    }

    public int getComparatorOutput() {
        if (!isMultiblockFormed()) return 0;
        return Math.clamp((this.temperature - 200) * 15 / 750, 0, 15);
    }

    public static int getPeakGeneration(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 4_800_000;
            case ADVANCED -> 12_000_000;
            case ELITE -> 25_000_000;
            case ULTIMATE -> 50_000_000;
        };
    }

    public static int getMaxEnergy(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 250_000_000;
            case ADVANCED -> 500_000_000;
            case ELITE -> 1_000_000_000;
            case ULTIMATE -> 2_000_000_000;
        };
    }

    public static int getCoolantPerTick(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 4;
            case ADVANCED -> 8;
            case ELITE -> 16;
            case ULTIMATE -> 32;
        };
    }

    public static int getRodBurnTicks(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 4_000;
            case ADVANCED -> 3_600;
            case ELITE -> 3_200;
            case ULTIMATE -> 2_800;
        };
    }

    public com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult revalidateMultiblock() {
        if (level == null || level.isClientSide()) return multiblock;
        boolean wasFormed = this.formed;
        var res = com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.validate(level, worldPosition);
        this.multiblock = res;

        if (res.valid()) {
            this.formed = true;
            this.mbMinX = res.minX();
            this.mbMinY = res.minY();
            this.mbMinZ = res.minZ();
            this.mbMaxX = res.maxX();
            this.mbMaxY = res.maxY();
            this.mbMaxZ = res.maxZ();
            // Unmark any old positions no longer in shell
            for (BlockPos oldPos : this.formedShellPositions) {
                if (!res.shellPositions().contains(oldPos)) {
                    setFormedState(level, oldPos, false);
                    if (level.getBlockEntity(oldPos) instanceof ReactorPortBlockEntity portBe) {
                        portBe.setControllerPos(null);
                    } else if (level.getBlockEntity(oldPos) instanceof ReactorSteamPortBlockEntity steamBe) {
                        steamBe.setControllerPos(null);
                    }
                }
            }
            this.formedShellPositions.clear();
            this.formedShellPositions.addAll(res.shellPositions());

            for (BlockPos sPos : res.shellPositions()) {
                setFormedState(level, sPos, true);
            }
            for (BlockPos pPos : res.portPositions()) {
                if (level.getBlockEntity(pPos) instanceof ReactorPortBlockEntity portBe) {
                    portBe.setControllerPos(worldPosition);
                } else if (level.getBlockEntity(pPos) instanceof ReactorSteamPortBlockEntity steamBe) {
                    steamBe.setControllerPos(worldPosition);
                }
            }

            if (!wasFormed) {
                level.invalidateCapabilities(worldPosition);
                onNewlyFormed(level, res);
                syncToClient();
            } else {
                syncToClient();
            }
        } else {
            if (wasFormed) {
                unformAll();
            }
        }
        return res;
    }

    public void unformAll() {
        if (level == null || level.isClientSide()) return;
        this.formed = false;
        this.mbMinX = this.mbMinY = this.mbMinZ = 0;
        this.mbMaxX = this.mbMaxY = this.mbMaxZ = 0;
        setFormedState(level, worldPosition, false);
        for (BlockPos sPos : this.formedShellPositions) {
            setFormedState(level, sPos, false);
            if (level.getBlockEntity(sPos) instanceof ReactorPortBlockEntity portBe) {
                portBe.setControllerPos(null);
            } else if (level.getBlockEntity(sPos) instanceof ReactorSteamPortBlockEntity steamBe) {
                steamBe.setControllerPos(null);
            }
        }
        this.formedShellPositions.clear();
        level.invalidateCapabilities(worldPosition);
        syncToClient();
    }

    private static void setFormedState(Level level, BlockPos pos, boolean isFormed) {
        BlockState st = level.getBlockState(pos);
        if (st.hasProperty(NuclearReactorBlock.FORMED) && st.getValue(NuclearReactorBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(NuclearReactorBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(com.cosmicchew.terminalmod.block.ReactorPortBlock.FORMED)
                && st.getValue(com.cosmicchew.terminalmod.block.ReactorPortBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(com.cosmicchew.terminalmod.block.ReactorPortBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(com.cosmicchew.terminalmod.block.ReactorSteamPortBlock.FORMED)
                && st.getValue(com.cosmicchew.terminalmod.block.ReactorSteamPortBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(com.cosmicchew.terminalmod.block.ReactorSteamPortBlock.FORMED, isFormed), 3);
        } else if (st.hasProperty(com.cosmicchew.terminalmod.block.ReactorCasingBlock.FORMED)
                && st.getValue(com.cosmicchew.terminalmod.block.ReactorCasingBlock.FORMED) != isFormed) {
            level.setBlock(pos, st.setValue(com.cosmicchew.terminalmod.block.ReactorCasingBlock.FORMED, isFormed), 3);
        }
    }

    private void onNewlyFormed(Level level, com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult res) {
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.core.particles.DustParticleOptions redDust =
                    new net.minecraft.core.particles.DustParticleOptions(0xFFFF2A2A, 1.35F);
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

        Component msg = Component.translatable("aioterminalmod.message.reactor.formed",
                res.sizeX(), res.sizeY(), res.sizeZ())
                .withStyle(net.minecraft.ChatFormatting.GREEN);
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
        var diag = com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.validateWithDiagnostics(level, worldPosition);
        if (diag.valid()) {
            Component ok = Component.translatable("aioterminalmod.message.reactor.diagnostic.valid",
                    diag.sizeX(), diag.sizeY(), diag.sizeZ(),
                    diag.fuelRods(), diag.adjacentGraphite(),
                    String.format(java.util.Locale.US, "%,d", getPeakGeneration()))
                    .withStyle(net.minecraft.ChatFormatting.GREEN);
            player.sendOverlayMessage(ok);
            player.sendSystemMessage(ok);
            return;
        }
        sendDiagnosticToPlayer(level, player, diag);
    }

    public static void sendDiagnosticToPlayer(
            Level level,
            Player player,
            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult diag
    ) {
        var issues = diag.issues();
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.core.particles.DustParticleOptions redDust =
                    new net.minecraft.core.particles.DustParticleOptions(0xFFFF2A2A, 1.25F);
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
            Component msg = Component.translatable("aioterminalmod.message.reactor.diagnostic.invalid",
                    issues.size(),
                    first.pos().getX(), first.pos().getY(), first.pos().getZ(),
                    first.expected())
                    .withStyle(net.minecraft.ChatFormatting.RED);
            player.sendOverlayMessage(msg);
            player.sendSystemMessage(msg);
        } else {
            Component msg = Component.literal("Reactor Diagnostic: " + diag.message()).withStyle(net.minecraft.ChatFormatting.YELLOW);
            player.sendOverlayMessage(msg);
            player.sendSystemMessage(msg);
        }
    }

    public com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult getMultiblock() {
        return multiblock;
    }

    public int getPeakGeneration() {
        long scaled = Math.round((double) getPeakGeneration(tier) * multiblock.computeOutputMultiplier());
        return (int) Math.min(2_000_000_000L, Math.max(1L, scaled));
    }
    public int getMaxEnergy() { return getMaxEnergy(tier); }
    public int getMaxExtract() { return getPeakGeneration() * 4; }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return isMultiblockFormed() ? this.energyHandler : null;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return isMultiblockFormed() ? this.coolantHandler : null;
    }

    @Nullable
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return isMultiblockFormed() ? new WorldlyContainerWrapper(this, side != null ? side : Direction.UP) : null;
    }

    public static boolean isHeavyWaterBucket(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BucketItem bucket)) return false;
        return bucket.content.defaultFluidState().is(HEAVY_WATER_TAG);
    }

    public boolean tryFillCoolantBucket(Player player, InteractionHand hand, ItemStack stack) {
        if (!isHeavyWaterBucket(stack)) return false;
        if (!isMultiblockFormed()) {
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.reactor.incomplete")
                    .withStyle(net.minecraft.ChatFormatting.RED));
            return false;
        }
        if (this.coolantAmount > COOLANT_CAPACITY - 1000) return false;
        this.coolantAmount += 1000;
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        syncToClient();
        return true;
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

    public void tick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;
        boolean wasLit = state.getValue(NuclearReactorBlock.LIT);
        if (++this.multiblockScanTicks >= 40) {
            this.multiblockScanTicks = 0;
            revalidateMultiblock();
        }
        if (!isMultiblockFormed()) {
            if (this.status != STATUS_INCOMPLETE) {
                this.status = STATUS_INCOMPLETE;
                changed = true;
            }
            this.activeGeneration = 0;
            if (this.temperature > 200) {
                this.temperature = Math.max(200, this.temperature - 5);
                changed = true;
            }
            if (wasLit) {
                level.setBlock(pos, state.setValue(NuclearReactorBlock.LIT, false), 3);
                changed = true;
            }
            if (changed) {
                setChanged();
            }
            return;
        }

        int maxE = getMaxEnergy();

        boolean powered = level.hasNeighborSignal(pos);
        boolean redstoneAllowed = switch (redstoneMode) {
            case REDSTONE_HIGH -> powered;
            case REDSTONE_LOW -> !powered;
            default -> true;
        };

        if (!redstoneAllowed) {
            this.status = STATUS_REDSTONE_OFF;
            this.activeGeneration = 0;
            if (this.temperature > 200) {
                this.temperature = Math.max(200, this.temperature - 5);
                changed = true;
            }
        } else if (this.scrammed
                || (this.scramMode == SCRAM_OVERHEAT && this.temperature >= 850)
                || (this.scramMode == SCRAM_LOW_COOLANT && this.coolantAmount < (COOLANT_CAPACITY / 10))) {
            this.scrammed = true;
            this.status = STATUS_SCRAMMED;
            this.activeGeneration = 0;
            if (this.temperature > 200) {
                this.temperature = Math.max(200, this.temperature - 6);
                changed = true;
            }
        } else {
            // Try loading a new fuel rod if empty and outputs have room
            if (this.fuelBurnRemaining <= 0 && this.storedEnergy < maxE && this.steamAmount < STEAM_CAPACITY) {
                ItemStack fuel = this.items.get(SLOT_FUEL);
                if (isValidFuelRod(fuel)) {
                    if (canAcceptDepletedRod()) {
                        this.activeFuelIsMox = fuel.is(ModItems.MOX_FUEL_ROD.get());
                        fuel.shrink(1);
                        this.fuelBurnMax = getRodBurnTicks(tier);
                        this.fuelBurnRemaining = this.fuelBurnMax;
                        changed = true;
                    } else {
                        this.status = STATUS_OUTPUT_FULL;
                        this.activeGeneration = 0;
                    }
                }
            }

            if (this.fuelBurnRemaining > 0) {
                if (this.steamAmount >= STEAM_CAPACITY || this.storedEnergy >= maxE) {
                    this.status = STATUS_OUTPUT_FULL;
                    this.activeGeneration = 0;
                } else {
                    int coolantNeed = getEffectiveCoolantPerTick();
                    if (this.coolantAmount >= coolantNeed) {
                        // Normal cooled fission: boil Heavy Water -> 25x Superheated Steam (1.5x for MOX)
                        this.status = STATUS_ACTIVE;
                        this.coolantAmount -= coolantNeed;
                        double moxMult = this.activeFuelIsMox ? 1.5 : 1.0;
                        double tempFactor = Math.max(0.5, this.temperature / 650.0);
                        double modFactor = Math.min(2.0, multiblock.computeOutputMultiplier());
                        int steamGen = (int) Math.round(coolantNeed * 25.0 * tempFactor * modFactor * moxMult);
                        this.steamAmount = Math.min(STEAM_CAPACITY, this.steamAmount + steamGen);
                        this.fuelBurnRemaining--;
                        int gen = (int) Math.min((long) Integer.MAX_VALUE, Math.round(getPeakGeneration() * moxMult));
                        this.activeGeneration = gen;
                        this.storedEnergy = (int) Math.min((long) maxE, (long) this.storedEnergy + gen);
                        // Stabilize temperature near optimal 650 (65C); MOX runs hotter (+50% heat)
                        int baseTarget = this.activeFuelIsMox ? 820 : 650;
                        int targetTemp = Math.max(550, baseTarget - multiblock.adjacentGraphite() * 4);
                        int heatDelta = this.activeFuelIsMox ? 6 : 4;
                        if (this.temperature < targetTemp) this.temperature = Math.min(targetTemp, this.temperature + heatDelta);
                        else if (this.temperature > targetTemp) this.temperature = Math.max(targetTemp, this.temperature - 6);

                        if (this.fuelBurnRemaining == 0) {
                            insertDepletedRod();
                        }
                        if (++this.coolantSyncTicks >= 5 || this.coolantAmount == 0) {
                            this.coolantSyncTicks = 0;
                            level.sendBlockUpdated(pos, state, state, 3);
                        }
                        changed = true;
                    } else {
                        // Safe Overheat Throttled Mode: pauses rod burn, outputs 10% trickle, never explodes
                        this.status = STATUS_OVERHEAT_THROTTLED;
                        int trickle = Math.max(10, getPeakGeneration() / 10);
                        this.activeGeneration = trickle;
                        this.storedEnergy = (int) Math.min((long) maxE, (long) this.storedEnergy + trickle);
                        int heatStep = Math.min(20, 5 + Math.max(0, multiblock.fuelRods() - 1));
                        if (this.temperature < 950) {
                            this.temperature = Math.min(950, this.temperature + heatStep);
                        }
                        changed = true;
                    }
                }
            } else {
                if (this.status != STATUS_OUTPUT_FULL) {
                    this.status = STATUS_IDLE;
                }
                this.activeGeneration = 0;
                if (this.temperature > 200) {
                    this.temperature = Math.max(200, this.temperature - 4);
                    changed = true;
                }
            }
        }

        // Auto-push FE to all 6 neighbors
        if (this.storedEnergy > 0) {
            int budget = Math.min(getMaxExtract(), this.storedEnergy);
            for (Direction dir : Direction.values()) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                BlockPos targetPos = pos.relative(dir);
                if (!FtbSecurityCompat.canAutomateAt(level, pos, targetPos)) continue;
                EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
                if (neighbor != null) {
                    try (Transaction tx = Transaction.open(null)) {
                        int accepted = neighbor.insert(budget, tx);
                        if (accepted > 0) {
                            tx.commit();
                            this.storedEnergy -= accepted;
                            budget -= accepted;
                            changed = true;
                        }
                    }
                }
            }
        }

        boolean isNowLit = (this.status == STATUS_ACTIVE || this.status == STATUS_OVERHEAT_THROTTLED);
        if (wasLit != isNowLit) {
            level.setBlock(pos, state.setValue(NuclearReactorBlock.LIT, isNowLit), 3);
            changed = true;
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean canAcceptDepletedRod() {
        ItemStack out = this.items.get(SLOT_DEPLETED);
        boolean depOk = out.isEmpty() || (out.is(ModItems.DEPLETED_URANIUM_ROD.get()) && out.getCount() < out.getMaxStackSize());
        ItemStack waste = this.items.get(SLOT_WASTE);
        boolean wasteOk = waste.isEmpty() || (waste.is(ModItems.NUCLEAR_WASTE.get()) && waste.getCount() < waste.getMaxStackSize());
        return depOk && wasteOk;
    }

    private void insertDepletedRod() {
        ItemStack out = this.items.get(SLOT_DEPLETED);
        if (out.isEmpty()) {
            this.items.set(SLOT_DEPLETED, new ItemStack(ModItems.DEPLETED_URANIUM_ROD.get(), 1));
        } else if (out.is(ModItems.DEPLETED_URANIUM_ROD.get()) && out.getCount() < out.getMaxStackSize()) {
            out.grow(1);
        }
        ItemStack waste = this.items.get(SLOT_WASTE);
        if (waste.isEmpty()) {
            this.items.set(SLOT_WASTE, new ItemStack(ModItems.NUCLEAR_WASTE.get(), 1));
        } else if (waste.is(ModItems.NUCLEAR_WASTE.get()) && waste.getCount() < waste.getMaxStackSize()) {
            waste.grow(1);
        }
    }

    // ==================== WorldlyContainer ====================
    @Override public int[] getSlotsForFace(Direction side) { return ALL_SLOTS; }

    public static boolean isValidFuelRod(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ModItems.URANIUM_FUEL_ROD.get())
                || stack.is(ModItems.REPROCESSED_URANIUM_ROD.get())
                || stack.is(ModItems.MOX_FUEL_ROD.get()));
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return isMultiblockFormed() && slot == SLOT_FUEL && isValidFuelRod(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return isMultiblockFormed() && (slot == SLOT_DEPLETED || slot == SLOT_WASTE);
    }

    @Override public int getContainerSize() { return TOTAL_SLOTS; }

    @Override
    public boolean isEmpty() {
        return items.get(0).isEmpty() && items.get(1).isEmpty() && items.get(2).isEmpty();
    }

    @Override public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize(stack)) stack.setCount(getMaxStackSize(stack));
        setChanged();
    }

    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod." + tier.getId() + "_nuclear_reactor");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new NuclearReactorMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("Coolant", coolantAmount);
        output.putInt("SteamAmount", steamAmount);
        output.putInt("FuelBurnRemaining", fuelBurnRemaining);
        output.putInt("FuelBurnMax", fuelBurnMax);
        output.putInt("Temperature", temperature);
        output.putInt("RedstoneMode", redstoneMode);
        output.putInt("ScramMode", scramMode);
        output.putBoolean("Scrammed", scrammed);
        output.putBoolean("Formed", formed);
        output.putBoolean("ActiveFuelMox", activeFuelIsMox);
        output.putInt("MbMinX", mbMinX);
        output.putInt("MbMinY", mbMinY);
        output.putInt("MbMinZ", mbMinZ);
        output.putInt("MbMaxX", mbMaxX);
        output.putInt("MbMaxY", mbMaxY);
        output.putInt("MbMaxZ", mbMaxZ);
        ContainerHelper.saveAllItems(output.child("Items"), items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        this.coolantAmount = Math.max(0, Math.min(COOLANT_CAPACITY, input.getIntOr("Coolant", 0)));
        this.steamAmount = Math.max(0, Math.min(STEAM_CAPACITY, input.getIntOr("SteamAmount", 0)));
        this.fuelBurnRemaining = Math.max(0, input.getIntOr("FuelBurnRemaining", 0));
        this.fuelBurnMax = Math.max(1, input.getIntOr("FuelBurnMax", getRodBurnTicks(tier)));
        this.temperature = Math.max(200, Math.min(1000, input.getIntOr("Temperature", 200)));
        this.redstoneMode = Math.max(0, Math.min(2, input.getIntOr("RedstoneMode", REDSTONE_IGNORED)));
        this.scramMode = Math.max(0, Math.min(2, input.getIntOr("ScramMode", SCRAM_OFF)));
        this.scrammed = input.getBooleanOr("Scrammed", false);
        this.formed = input.getBooleanOr("Formed", false);
        this.activeFuelIsMox = input.getBooleanOr("ActiveFuelMox", false);
        this.activeGeneration = Math.max(0, input.getIntOr("ActiveGeneration", this.activeGeneration));
        this.status = Math.max(0, input.getIntOr("Status", this.status));
        this.mbMinX = input.getIntOr("MbMinX", 0);
        this.mbMinY = input.getIntOr("MbMinY", 0);
        this.mbMinZ = input.getIntOr("MbMinZ", 0);
        this.mbMaxX = input.getIntOr("MbMaxX", 0);
        this.mbMaxY = input.getIntOr("MbMaxY", 0);
        this.mbMaxZ = input.getIntOr("MbMaxZ", 0);
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), items);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("StoredEnergy", storedEnergy);
        tag.putInt("Coolant", coolantAmount);
        tag.putInt("SteamAmount", steamAmount);
        tag.putInt("ActiveGeneration", activeGeneration);
        tag.putInt("Status", status);
        tag.putBoolean("Formed", formed);
        tag.putInt("MbMinX", mbMinX);
        tag.putInt("MbMinY", mbMinY);
        tag.putInt("MbMinZ", mbMinZ);
        tag.putInt("MbMaxX", mbMaxX);
        tag.putInt("MbMaxY", mbMaxY);
        tag.putInt("MbMaxZ", mbMaxZ);
        return tag;
    }
}
