package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock;
import com.cosmicchew.terminalmod.block.multiblock.SpaceElevatorMultiblock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.AioSpaceElevatorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Controller BlockEntity for the 11x11x9 AIO Orbital Space Elevator multiblock.
 * Manages 5-Phase Project Assembly deliveries, Heavy Water cooling, 10,000,000+ FE launch pulses,
 * orbital shuttle launches, and permanent endgame unlocks.
 */
public class AioSpaceElevatorControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_ENERGY = 25_000_000;
    public static final int LAUNCH_ENERGY_COST = 10_000_000;
    public static final int MAX_COOLANT = 64_000;
    public static final int LAUNCH_COOLANT_COST = 4_000;
    public static final int LAUNCH_ANIM_TICKS = 120;

    public record PhaseRequirement(Supplier<Item> item, int count) {}

    private int storedEnergy = 0;
    private int coolantAmount = 0;
    private int currentPhase = 1; // 1..5, 6 = all phases completed
    private final int[] delivered = new int[4];
    private boolean formed = false;
    private int launchAnimTicks = 0;
    private int activeMission = 0;
    private int missionTicks = 0;
    private BlockPos corePos = BlockPos.ZERO;
    private final List<BlockPos> outputPorts = new java.util.ArrayList<>();

    private final SimpleContainer inputSlot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            absorbManualInput();
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(500_000, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int index) {
            return coolantAmount > 0 ? FluidResource.of(getHeavyWater()) : FluidResource.EMPTY;
        }
        @Override public long getAmountAsLong(int index) { return coolantAmount; }
        @Override public long getCapacityAsLong(int index, FluidResource resource) { return MAX_COOLANT; }
        @Override public boolean isValid(int index, FluidResource resource) {
            return !resource.isEmpty() && resource.is(getHeavyWater());
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || !resource.is(getHeavyWater()) || amount <= 0) return 0;
            int toInsert = Math.min(amount, MAX_COOLANT - coolantAmount);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                coolantAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) { return 0; }
    };

    private final ResourceHandler<ItemResource> itemHandler = new ResourceHandler<>() {
        @Override public int size() { return 1; }
        @Override public ItemResource getResource(int index) { return ItemResource.EMPTY; }
        @Override public long getAmountAsLong(int index) { return 0; }
        @Override public long getCapacityAsLong(int index, ItemResource resource) { return 64; }
        @Override public boolean isValid(int index, ItemResource resource) {
            return !resource.isEmpty() && neededForItem(resource.getItem()) > 0;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0) return 0;
            int needed = neededForItem(resource.getItem());
            if (needed <= 0) return 0;
            int accept = Math.min(amount, needed);
            new RootCommitJournal(() -> addDelivered(resource.getItem(), accept)).updateSnapshots(transaction);
            return accept;
        }

        @Override public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) { return 0; }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy;
                case 1 -> coolantAmount;
                case 2 -> currentPhase;
                case 3 -> delivered[0];
                case 4 -> delivered[1];
                case 5 -> delivered[2];
                case 6 -> delivered[3];
                case 7 -> formed ? 1 : 0;
                case 8 -> launchAnimTicks;
                case 9 -> activeMission;
                case 10 -> missionTicks;
                default -> 0;
            };
        }

        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 12; }
    };

    public AioSpaceElevatorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(), pos, state);
    }

    private static Fluid getHeavyWater() { return ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get(); }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) { return itemHandler; }
    public Container getInputSlot() { return inputSlot; }
    public ContainerData getContainerData() { return data; }
    public boolean isFormed() { return formed; }
    public int getCurrentPhase() { return currentPhase; }
    public int getLaunchAnimTicks() { return launchAnimTicks; }
    public BlockPos getCorePos() { return corePos; }

    public static List<PhaseRequirement> getRequirementsForPhase(int phase) {
        double mult = com.cosmicchew.terminalmod.config.ServerConfig.getPhaseItemCostMultiplier();
        List<PhaseRequirement> base = switch (phase) {
            case 1 -> List.of(
                    new PhaseRequirement(ModItems.AIO_SMART_TITANIUM_PLATING, 250),
                    new PhaseRequirement(ModItems.AIO_INDUSTRIAL_CARBON_CABLE, 500)
            );
            case 2 -> List.of(
                    new PhaseRequirement(ModItems.AIO_SMART_TITANIUM_PLATING, 1000),
                    new PhaseRequirement(ModItems.AIO_MODULAR_CARBON_FRAME, 1000),
                    new PhaseRequirement(ModItems.AIO_PRECISION_SERVO_ASSEMBLY, 500)
            );
            case 3 -> List.of(
                    new PhaseRequirement(ModItems.AIO_MODULAR_CARBON_FRAME, 1500),
                    new PhaseRequirement(ModItems.AIO_CRYO_STABILIZED_ENGINE, 500),
                    new PhaseRequirement(ModItems.AIO_POSITRONIC_CONTROL_UNIT, 250)
            );
            case 4 -> List.of(
                    new PhaseRequirement(ModItems.AIO_ASSEMBLY_DIRECTOR_CORE, 500),
                    new PhaseRequirement(ModItems.AIO_SUPERCONDUCTING_FIELD_GENERATOR, 500),
                    new PhaseRequirement(ModItems.AIO_THERMAL_PROPULSION_THRUSTER, 250),
                    new PhaseRequirement(ModItems.AIO_DENSE_NEUTRONIUM_MATRIX, 100)
            );
            case 5 -> List.of(
                    new PhaseRequirement(ModItems.AIO_DENSE_NEUTRONIUM_MATRIX, 1000),
                    new PhaseRequirement(ModItems.AIO_QUANTUM_AI_SERVER_RACK, 500),
                    new PhaseRequirement(ModItems.AIO_ALCUBIERRE_WARP_CORE, 250)
            );
            default -> List.of();
        };
        if (Math.abs(mult - 1.0) < 1e-6 || base.isEmpty()) return base;
        List<PhaseRequirement> scaled = new java.util.ArrayList<>(base.size());
        for (PhaseRequirement r : base) {
            scaled.add(new PhaseRequirement(r.item(), Math.max(1, (int) Math.ceil(r.count() * mult))));
        }
        return scaled;
    }

    public static int getEffectiveLaunchEnergyCost() {
        return Math.max(1, (int) Math.round(LAUNCH_ENERGY_COST * com.cosmicchew.terminalmod.config.ServerConfig.getPhaseLaunchFeMultiplier()));
    }

    public static int getEffectiveLaunchCoolantCost() {
        return Math.max(1, (int) Math.round(LAUNCH_COOLANT_COST * com.cosmicchew.terminalmod.config.ServerConfig.getPhaseLaunchFeMultiplier()));
    }

    private int neededForItem(Item item) {
        List<PhaseRequirement> reqs = getRequirementsForPhase(currentPhase);
        for (int i = 0; i < reqs.size(); i++) {
            if (reqs.get(i).item().get() == item) {
                return Math.max(0, reqs.get(i).count() - delivered[i]);
            }
        }
        return 0;
    }

    private void addDelivered(Item item, int count) {
        List<PhaseRequirement> reqs = getRequirementsForPhase(currentPhase);
        for (int i = 0; i < reqs.size(); i++) {
            if (reqs.get(i).item().get() == item) {
                delivered[i] = Math.min(reqs.get(i).count(), delivered[i] + count);
                setChanged();
                return;
            }
        }
    }

    private void absorbManualInput() {
        if (level == null || level.isClientSide()) return;
        ItemStack s = inputSlot.getItem(0);
        if (s.isEmpty()) return;
        int needed = neededForItem(s.getItem());
        if (needed > 0) {
            int take = Math.min(needed, s.getCount());
            addDelivered(s.getItem(), take);
            s.shrink(take);
            if (s.isEmpty()) inputSlot.setItem(0, ItemStack.EMPTY);
        }
    }

    public SpaceElevatorMultiblock.ValidationResult revalidate() {
        if (level == null) {
            return new SpaceElevatorMultiblock.ValidationResult(false, worldPosition, worldPosition, List.of(), List.of(), "No level");
        }
        boolean wasFormed = this.formed;
        var res = SpaceElevatorMultiblock.validate(level, worldPosition);
        this.formed = res.valid();
        this.corePos = res.corePos();
        this.outputPorts.clear();
        this.outputPorts.addAll(res.outputPortPositions());
        if (res.valid()) {
            for (BlockPos pPos : res.portPositions()) {
                if (level.getBlockEntity(pPos) instanceof AioElevatorPortBlockEntity port) {
                    port.setControllerPos(worldPosition);
                }
            }
        }
        if (getBlockState().hasProperty(AioSpaceElevatorControllerBlock.FORMED)
                && getBlockState().getValue(AioSpaceElevatorControllerBlock.FORMED) != this.formed) {
            level.setBlock(worldPosition, getBlockState().setValue(AioSpaceElevatorControllerBlock.FORMED, this.formed), 3);
        }
        if (!wasFormed && this.formed) {
            onNewlyFormed(level, res);
        }
        syncState();
        return res;
    }

    private void onNewlyFormed(Level level, SpaceElevatorMultiblock.ValidationResult res) {
        if (level instanceof ServerLevel serverLevel) {
            net.minecraft.core.particles.DustParticleOptions redDust =
                    new net.minecraft.core.particles.DustParticleOptions(0xFFFF2A2A, 1.35F);
            Direction facing = getBlockState().hasProperty(AioSpaceElevatorControllerBlock.FACING)
                    ? getBlockState().getValue(AioSpaceElevatorControllerBlock.FACING)
                    : Direction.SOUTH;
            for (var lb : SpaceElevatorMultiblock.getBlueprintBlocks(facing)) {
                if (lb.y() == 0 || lb.y() == 8) {
                    BlockPos wp = SpaceElevatorMultiblock.localToWorld(worldPosition, lb.x(), lb.y(), lb.z(), facing);
                    serverLevel.sendParticles(redDust, wp.getX() + 0.5, wp.getY() + 0.5, wp.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.02);
                }
            }
            level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.85F, 0.75F);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.65F, 1.2F);
        }
        Component msg = Component.translatable("aioterminalmod.message.space_elevator.formed")
                .withStyle(net.minecraft.ChatFormatting.GREEN);
        for (Player p : level.players()) {
            if (p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 24.0 * 24.0) {
                p.sendOverlayMessage(msg);
                p.sendSystemMessage(msg);
            }
        }
    }

    public void runDiagnosticScan(Player player) {
        if (level == null || level.isClientSide() || !(player instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        var res = revalidate();
        if (res.valid()) {
            sp.sendSystemMessage(Component.translatable("aioterminalmod.message.space_elevator.formed")
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
            return;
        }
        Direction facing = getBlockState().hasProperty(AioSpaceElevatorControllerBlock.FACING)
                ? getBlockState().getValue(AioSpaceElevatorControllerBlock.FACING)
                : Direction.SOUTH;
        List<BlockPos> positions = new java.util.ArrayList<>();
        List<Boolean> flags = new java.util.ArrayList<>();
        List<String> labels = new java.util.ArrayList<>();
        String firstMissing = null;
        BlockPos firstPos = null;
        for (var lb : SpaceElevatorMultiblock.getBlueprintBlocks(facing)) {
            BlockPos wp = SpaceElevatorMultiblock.localToWorld(worldPosition, lb.x(), lb.y(), lb.z(), facing);
            BlockState actual = level.getBlockState(wp);
            if (!actual.is(lb.state().getBlock())) {
                if (firstMissing == null) {
                    firstMissing = lb.state().getBlock().getName().getString();
                    firstPos = wp;
                }
                positions.add(wp);
                flags.add(lb.y() > 0 && lb.y() < 8);
                labels.add(lb.state().getBlock().getName().getString());
                if (positions.size() >= 128) break;
            }
        }
        if (firstMissing != null && firstPos != null) {
            sp.sendSystemMessage(Component.translatable(
                            "aioterminalmod.message.space_elevator.diagnostic",
                            firstMissing,
                            firstPos.getX() - worldPosition.getX(),
                            firstPos.getY() - worldPosition.getY(),
                            firstPos.getZ() - worldPosition.getZ())
                    .withStyle(net.minecraft.ChatFormatting.RED));
        } else {
            sp.sendSystemMessage(Component.literal(res.message()).withStyle(net.minecraft.ChatFormatting.RED));
        }
        if (!positions.isEmpty()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                    sp, new com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload(positions, flags, labels));
        }
    }

    public boolean canLaunchCurrentPhase() {
        if (!formed || currentPhase > 5) return false;
        int launchFe = getEffectiveLaunchEnergyCost();
        int launchHw = getEffectiveLaunchCoolantCost();
        if (storedEnergy < launchFe || coolantAmount < launchHw) return false;
        List<PhaseRequirement> reqs = getRequirementsForPhase(currentPhase);
        for (int i = 0; i < reqs.size(); i++) {
            if (delivered[i] < reqs.get(i).count()) return false;
        }
        return true;
    }

    public boolean launchPhase() {
        if (!(level instanceof ServerLevel serverLevel) || !canLaunchCurrentPhase()) return false;

        storedEnergy -= getEffectiveLaunchEnergyCost();
        coolantAmount -= getEffectiveLaunchCoolantCost();

        ItemStack reward = switch (currentPhase) {
            case 1 -> new ItemStack(ModItems.AIO_MK2_OVERCLOCK_MODULE.get());
            case 2 -> new ItemStack(ModItems.AIO_ORBITAL_DROP_BEACON.get(), 4);
            case 3 -> new ItemStack(ModItems.AIO_ORBITAL_SOLAR_RECEIVER_ITEM.get());
            case 4 -> RobotPowerCellItem.createChargedCell(ModItems.AIO_QUANTUM_CRYO_CELL.get());
            case 5 -> new ItemStack(ModItems.AIO_ORBITAL_MATTER_FABRICATOR_ITEM.get());
            default -> ItemStack.EMPTY;
        };

        if (!reward.isEmpty()) {
            serverLevel.addFreshEntity(new ItemEntity(
                    serverLevel,
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 1.2,
                    worldPosition.getZ() + 0.5,
                    reward
            ));
        }

        for (int i = 0; i < 4; i++) delivered[i] = 0;
        currentPhase = Math.min(6, currentPhase + 1);
        launchAnimTicks = LAUNCH_ANIM_TICKS;

        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, corePos.getX() + 0.5, corePos.getY() + 9.5, corePos.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0);
        serverLevel.sendParticles(ParticleTypes.CLOUD, corePos.getX() + 0.5, corePos.getY() + 9.2, corePos.getZ() + 0.5, 40, 1.5, 0.4, 1.5, 0.1);
        serverLevel.playSound(null, corePos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 1.4F, 0.9F);

        syncState();
        return true;
    }

    public boolean launchMission(int missionId) {
        if (!(level instanceof ServerLevel serverLevel) || !formed || activeMission != 0) return false;
        int reqPhase = switch (missionId) {
            case 2 -> 2;
            case 3 -> 3;
            default -> 1;
        };
        if (currentPhase < reqPhase) return false;

        int feCost = switch (missionId) {
            case 2 -> 1_500_000;
            case 3 -> 3_000_000;
            default -> 500_000;
        };
        int hwCost = switch (missionId) {
            case 2 -> 1_000;
            case 3 -> 1_500;
            default -> 500;
        };
        if (storedEnergy < feCost || coolantAmount < hwCost) return false;

        storedEnergy -= feCost;
        coolantAmount -= hwCost;
        if (missionId == 3 && !inputSlot.getItem(0).isEmpty()) {
            inputSlot.removeItem(0, 1);
        }
        activeMission = missionId;
        missionTicks = Math.max(10, (int) Math.round(100 * com.cosmicchew.terminalmod.config.ServerConfig.getOrbitalMissionDurationMultiplier()));
        launchAnimTicks = 100;

        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, corePos.getX() + 0.5, corePos.getY() + 9.5, corePos.getZ() + 0.5, 1, 0.1, 0.1, 0.1, 0);
        serverLevel.playSound(null, corePos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 1.1F, 1.1F);
        syncState();
        return true;
    }

    private void completeMission(ServerLevel serverLevel) {
        List<ItemStack> rewards = switch (activeMission) {
            case 2 -> List.of(
                    new ItemStack(ModItems.AIO_IRIDIUM_INGOT.get(), 4),
                    new ItemStack(ModItems.AIO_OSMIUM_INGOT.get(), 4),
                    new ItemStack(ModItems.AIO_PLATINUM_DUST.get(), 6),
                    new ItemStack(ModItems.AIO_PALLADIUM_DUST.get(), 6),
                    new ItemStack(ModItems.AIO_METEORIC_NICKEL_IRON_INGOT.get(), 8)
            );
            case 3 -> List.of(
                    new ItemStack(ModItems.AIO_ZBLAN_OPTICAL_FIBER.get(), 4),
                    new ItemStack(ModItems.AIO_ZERO_G_SUPERALLOY_INGOT.get(), 4),
                    new ItemStack(ModItems.AIO_MONOCRYSTALLINE_SILICON_BOULE.get(), 2),
                    new ItemStack(ModItems.AIO_AEROGEL_FOAM_INSULATION.get(), 6)
            );
            default -> List.of(
                    new ItemStack(ModItems.AIO_LUNAR_ILMENITE_REGOLITH.get(), 16),
                    new ItemStack(ModItems.AIO_HELIUM_3_CANISTER.get(), 4),
                    new ItemStack(ModItems.AIO_DEUTERIUM_CRYO_ICE.get(), 8)
            );
        };

        AioElevatorOutputPortBlockEntity outPort = null;
        for (BlockPos op : outputPorts) {
            if (serverLevel.getBlockEntity(op) instanceof AioElevatorOutputPortBlockEntity p) {
                outPort = p;
                break;
            }
        }
        double yieldMult = com.cosmicchew.terminalmod.config.ServerConfig.getOrbitalMissionYieldMultiplier();
        for (ItemStack r : rewards) {
            ItemStack scaled = r.copy();
            scaled.setCount(Math.max(1, (int) Math.round(r.getCount() * yieldMult)));
            if (outPort != null) {
                outPort.receiveMissionItem(scaled);
            } else {
                serverLevel.addFreshEntity(new ItemEntity(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, scaled));
            }
        }
        if (outPort != null && activeMission == 1) {
            int he3 = Math.max(100, (int) Math.round(2000 * yieldMult));
            outPort.receiveMissionFluid(ModFluids.SOURCES.get(FluidType.AIO_HELIUM_3).get(), he3);
        }
        serverLevel.playSound(null, corePos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.9F, 1.2F);
        activeMission = 0;
        syncState();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AioSpaceElevatorControllerBlockEntity be) {
        if (level.isClientSide()) return;
        if (level.getGameTime() % 40 == 0) {
            be.revalidate();
        }
        if (be.launchAnimTicks > 0) {
            be.launchAnimTicks--;
            if (be.launchAnimTicks % 10 == 0) {
                be.syncState();
            }
        }
        if (be.missionTicks > 0) {
            be.missionTicks--;
            if (be.missionTicks == 0 && level instanceof ServerLevel sl) {
                be.completeMission(sl);
            }
        }
    }

    private void syncState() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override public Component getDisplayName() { return Component.translatable("block.aioterminalmod.aio_orbital_space_elevator_controller"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new AioSpaceElevatorMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("Coolant", coolantAmount);
        output.putInt("Phase", currentPhase);
        for (int i = 0; i < 4; i++) output.putInt("Deliv" + i, delivered[i]);
        output.putBoolean("Formed", formed);
        output.putInt("LaunchTicks", launchAnimTicks);
        output.putLong("CorePos", corePos.asLong());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storedEnergy = input.getIntOr("StoredEnergy", 0);
        coolantAmount = input.getIntOr("Coolant", 0);
        currentPhase = Math.clamp(input.getIntOr("Phase", 1), 1, 6);
        for (int i = 0; i < 4; i++) delivered[i] = input.getIntOr("Deliv" + i, 0);
        formed = input.getBooleanOr("Formed", false);
        launchAnimTicks = input.getIntOr("LaunchTicks", 0);
        corePos = BlockPos.of(input.getLongOr("CorePos", worldPosition.asLong()));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Formed", formed);
        tag.putInt("Phase", currentPhase);
        tag.putInt("LaunchTicks", launchAnimTicks);
        tag.putLong("CorePos", corePos.asLong());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        formed = input.getBooleanOr("Formed", false);
        currentPhase = Math.clamp(input.getIntOr("Phase", 1), 1, 6);
        launchAnimTicks = input.getIntOr("LaunchTicks", 0);
        corePos = BlockPos.of(input.getLongOr("CorePos", worldPosition.asLong()));
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
