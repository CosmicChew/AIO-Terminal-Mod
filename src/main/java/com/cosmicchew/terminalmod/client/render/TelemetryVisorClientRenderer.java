package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.ReactorPortBlock;
import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ReactorPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ReactorSteamPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbinePortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.TelemetryTargetMode;
import com.cosmicchew.terminalmod.network.RequestBlockTelemetryPayload;
import com.cosmicchew.terminalmod.network.SyncBlockTelemetryPayload;
import com.cosmicchew.terminalmod.network.TelemetryEntityRequestPayload;
import com.cosmicchew.terminalmod.network.TelemetryEntitySyncPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client-side X-ray diagnostic, animated flow pulse, floating warning label, and crosshair HUD inspector
 * for the Telemetry Visor Chip installed in the AIO Mek Suit Helmet.
 * - Cyan: Healthy FE/fluid/item throughput (corner brackets + animated flow pulses on cables/pipes)
 * - Amber: Output buffer full / back-pressured ("BUFFER FULL")
 * - Red + audio ping: Starved of FE/Coolant/inputs or incomplete multiblock
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class TelemetryVisorClientRenderer {

    private static final int SCAN_RADIUS = 32;
    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final int PING_INTERVAL_TICKS = 40;
    private static final double GAZE_REACH = 32.0;

    private enum StatusColor {
        CYAN(0, 229, 255, "ONLINE", 0xFF00E5FF),
        AMBER(245, 158, 11, "STALLED / FULL", 0xFFF59E0B),
        RED(239, 68, 68, "FAULT", 0xFFEF4444);

        final int r, g, b;
        final String badge;
        final int argb;

        StatusColor(int r, int g, int b, String badge, int argb) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.badge = badge;
            this.argb = argb;
        }
    }

    private record TelemetryTarget(
            BlockPos pos,
            StatusColor color,
            String name,
            @Nullable String warningTag,
            String diagnosticLine,
            long storedFe,
            long maxFe,
            int netFePerTick,
            String fluidLabel,
            boolean isPipeOrCable
    ) {}

    private record InspectedEntity(
            String name,
            StatusColor color,
            String diagnosticLine,
            long storedFe,
            long maxFe
    ) {}

    private record LivingTargetSnapshot(
            int entityId,
            String name,
            boolean isPlayer,
            boolean isAgeable,
            float health,
            float maxHealth,
            int armorValue
    ) {}

    private static final List<TelemetryTarget> TARGETS = new ArrayList<>();
    private static final Set<BlockPos> PIPE_CABLE_POSITIONS = new HashSet<>();
    private static final Map<BlockPos, Long> PREV_FE_MAP = new HashMap<>();
    private static final Map<BlockPos, CachedBlockTelemetry> SERVER_BLOCK_CACHE = new HashMap<>();

    private record CachedBlockTelemetry(boolean hasEnergy, long storedFe, long maxFe, String fluidLabel, long receivedMs) {}

    @Nullable
    private static BlockPos lastProbedPos = null;
    private static int probeCooldown = 0;

    @Nullable
    private static TelemetryTarget hoveredTarget = null;
    @Nullable
    private static InspectedEntity hoveredEntity = null;
    @Nullable
    private static LivingTargetSnapshot hoveredLiving = null;
    @Nullable
    private static TelemetryEntitySyncPayload syncedLiving = null;
    private static int scanCooldown = 0;
    private static int pingCooldown = 0;

    private TelemetryVisorClientRenderer() {}

    public static void onEntityTelemetrySync(TelemetryEntitySyncPayload payload) {
        if (hoveredLiving != null && hoveredLiving.entityId() == payload.entityId()) {
            syncedLiving = payload;
        }
    }

    public static void onBlockTelemetrySync(SyncBlockTelemetryPayload payload) {
        if (payload == null) return;
        BlockPos key = payload.pos().immutable();
        SERVER_BLOCK_CACHE.put(key, new CachedBlockTelemetry(
                payload.hasEnergy(), payload.storedFe(), payload.maxFe(), payload.fluidLabel(), System.currentTimeMillis()
        ));
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null && mc.level.isLoaded(key)) {
            BlockEntity be = mc.level.getBlockEntity(key);
            if (be != null) {
                var blockId = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
                TelemetryTarget updated = classifyBlockEntity(mc.level, key, be, blockId.getPath(), new HashMap<>(PREV_FE_MAP));
                for (int i = 0; i < TARGETS.size(); i++) {
                    if (TARGETS.get(i).pos().equals(key)) {
                        TARGETS.set(i, updated);
                        break;
                    }
                }
                if (hoveredTarget != null && hoveredTarget.pos().equals(key)) {
                    hoveredTarget = updated;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        net.minecraft.world.item.ItemStack st = event.getItemStack();
        if (st.isEmpty()) return;
        if (st.is(com.cosmicchew.terminalmod.init.ModItems.NUCLEAR_WASTE.get())) {
            event.getToolTip().add(Component.literal("Radiation: 4.0 mSv/s [Shielded in Lead Cask]")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        } else if (st.is(com.cosmicchew.terminalmod.init.ModItems.PLUTONIUM_PELLET.get())) {
            event.getToolTip().add(Component.literal("Radiation: 3.0 mSv/s [Shielded in Lead Cask]")
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        } else if (st.is(com.cosmicchew.terminalmod.init.ModItems.DEPLETED_URANIUM_ROD.get())) {
            event.getToolTip().add(Component.literal("Radiation: 2.0 mSv/s [Shielded in Lead Cask]")
                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
        } else if (st.is(com.cosmicchew.terminalmod.init.ModItems.MOX_FUEL_ROD.get())) {
            event.getToolTip().add(Component.literal("MOX Fission Fuel (+50% Steam & Heat Output)")
                    .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        } else if (st.is(com.cosmicchew.terminalmod.init.ModItems.REPROCESSED_URANIUM_ROD.get())) {
            event.getToolTip().add(Component.literal("Reprocessed Nuclear Fuel Rod")
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
        } else if (st.is(com.cosmicchew.terminalmod.init.ModItems.VITRIFIED_WASTE_CANISTER_ITEM.get())
                || st.is(com.cosmicchew.terminalmod.init.ModItems.SPENT_FUEL_CASK_ITEM.get())) {
            event.getToolTip().add(Component.literal("Radiation: 0.0 mSv/s [100% Lead Shielded]")
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TARGETS.clear();
        PIPE_CABLE_POSITIONS.clear();
        PREV_FE_MAP.clear();
        SERVER_BLOCK_CACHE.clear();
        lastProbedPos = null;
        probeCooldown = 0;
        hoveredTarget = null;
        hoveredEntity = null;
        hoveredLiving = null;
        syncedLiving = null;
        scanCooldown = 0;
        pingCooldown = 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) {
            TARGETS.clear();
            PIPE_CABLE_POSITIONS.clear();
            hoveredTarget = null;
            hoveredEntity = null;
            hoveredLiving = null;
            syncedLiving = null;
            return;
        }

        if (!isVisorActive(player)) {
            TARGETS.clear();
            PIPE_CABLE_POSITIONS.clear();
            SERVER_BLOCK_CACHE.clear();
            lastProbedPos = null;
            probeCooldown = 0;
            hoveredTarget = null;
            hoveredEntity = null;
            hoveredLiving = null;
            syncedLiving = null;
            scanCooldown = 0;
            return;
        }

        if (++scanCooldown >= SCAN_INTERVAL_TICKS) {
            scanCooldown = 0;
            rescanNearby(level, player.blockPosition());
        }

        if (player.tickCount % 5 == 0) {
            updateCrosshairTarget(player, level);
        }

        if (++pingCooldown >= PING_INTERVAL_TICKS) {
            pingCooldown = 0;
            boolean hasBottleneck = false;
            for (TelemetryTarget t : TARGETS) {
                if (t.color() == StatusColor.RED) {
                    hasBottleneck = true;
                    break;
                }
            }
            if (hasBottleneck) {
                level.playLocalSound(
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.NOTE_BLOCK_BELL.value(),
                        SoundSource.PLAYERS,
                        0.15F, 0.55F, false
                );
            }
        }
    }

    private static boolean isVisorActive(Player player) {
        if (!AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.TELEMETRY_VISOR)) {
            return false;
        }
        return player.getAbilities().instabuild || AioMekArmorItem.getTotalSuitEnergy(player) > 0;
    }

    private static void rescanNearby(Level level, BlockPos center) {
        TARGETS.clear();
        PIPE_CABLE_POSITIONS.clear();
        Map<BlockPos, Long> nextFeMap = new HashMap<>();

        int minChunkX = (center.getX() - SCAN_RADIUS) >> 4;
        int maxChunkX = (center.getX() + SCAN_RADIUS) >> 4;
        int minChunkZ = (center.getZ() - SCAN_RADIUS) >> 4;
        int maxChunkZ = (center.getZ() + SCAN_RADIUS) >> 4;
        int maxDistSq = SCAN_RADIUS * SCAN_RADIUS;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (pos.distSqr(center) > maxDistSq) continue;
                    var blockId = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
                    if (!TerminalMod.MODID.equals(blockId.getNamespace())) continue;

                    TelemetryTarget target = classifyBlockEntity(level, pos, be, blockId.getPath(), nextFeMap);
                    TARGETS.add(target);
                    if (target.isPipeOrCable()) {
                        PIPE_CABLE_POSITIONS.add(target.pos());
                    }
                }
            }
        }
        PREV_FE_MAP.clear();
        PREV_FE_MAP.putAll(nextFeMap);
    }

    private static TelemetryTarget classifyBlockEntity(
            Level level, BlockPos pos, BlockEntity be, String path, Map<BlockPos, Long> nextFeMap) {
        String name = be.getBlockState().getBlock().getName().getString();
        boolean isPipeOrCable = path.contains("cable") || path.contains("pipe");

        long storedFe = 0L;
        long maxFe = 0L;
        String fluidLabel = "";

        if (be instanceof NuclearReactorBlockEntity reactor) {
            int steam = reactor.getSteamAmount();
            int maxSteam = reactor.getMaxSteamCapacity();
            int coolant = reactor.getCoolantAmount();
            fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB", steam, maxSteam, coolant);
            boolean isFormed = (be.getBlockState().hasProperty(NuclearReactorBlock.FORMED)
                    && be.getBlockState().getValue(NuclearReactorBlock.FORMED))
                    || reactor.isMultiblockFormed();
            if (!isFormed) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "INCOMPLETE MULTIBLOCK", "Incomplete Multiblock",
                        0L, 0L, 0, fluidLabel, false);
            }
            int sx = reactor.getMbMaxX() - reactor.getMbMinX() + 1;
            int sy = reactor.getMbMaxY() - reactor.getMbMinY() + 1;
            int sz = reactor.getMbMaxZ() - reactor.getMbMinZ() + 1;
            String dimStr = (sx >= 3 && sy >= 3 && sz >= 3)
                    ? (sx + "x" + sy + "x" + sz + " Multiblock Online")
                    : "Multiblock Online";
            if (coolant <= 0) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "LOW COOLANT", "Waiting for Heavy Water | " + dimStr,
                        0L, 0L, 0, fluidLabel, false);
            }
            if (maxSteam > 0 && steam >= maxSteam) {
                return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                        "STEAM BUFFER FULL", "Steam buffer full | " + dimStr,
                        0L, 0L, 0, fluidLabel, false);
            }
            String diag = reactor.getActiveSteamGeneration() > 0
                    ? String.format(Locale.US, "+%,d mB/t Steam | %s", reactor.getActiveSteamGeneration(), dimStr)
                    : dimStr;
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, diag,
                    0L, 0L, 0, fluidLabel, false);
        }

        if (be instanceof ReactorPortBlockEntity port) {
            boolean stateFormed = be.getBlockState().hasProperty(ReactorPortBlock.FORMED)
                    && be.getBlockState().getValue(ReactorPortBlock.FORMED);
            NuclearReactorBlockEntity ctrl = port.getController();
            if (ctrl != null && (stateFormed || ctrl.isMultiblockFormed())) {
                int steam = ctrl.getSteamAmount();
                int maxSteam = ctrl.getMaxSteamCapacity();
                int coolant = ctrl.getCoolantAmount();
                fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB", steam, maxSteam, coolant);
                int sx = ctrl.getMbMaxX() - ctrl.getMbMinX() + 1;
                int sy = ctrl.getMbMaxY() - ctrl.getMbMinY() + 1;
                int sz = ctrl.getMbMaxZ() - ctrl.getMbMinZ() + 1;
                String dimStr = (sx >= 3 && sy >= 3 && sz >= 3)
                        ? (sx + "x" + sy + "x" + sz + " Multiblock Online")
                        : "Reactor I/O Port Online";
                if (coolant <= 0) {
                    return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                            "LOW COOLANT", "Waiting for Heavy Water | " + dimStr,
                            0L, 0L, 0, fluidLabel, false);
                }
                if (maxSteam > 0 && steam >= maxSteam) {
                    return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                            "STEAM BUFFER FULL", "Steam buffer full | " + dimStr,
                            0L, 0L, 0, fluidLabel, false);
                }
                String diag = ctrl.getActiveSteamGeneration() > 0
                        ? String.format(Locale.US, "+%,d mB/t Steam | %s", ctrl.getActiveSteamGeneration(), dimStr)
                        : dimStr;
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, diag,
                        0L, 0L, 0, fluidLabel, false);
            }
            if (stateFormed) {
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, "Reactor I/O Port Online",
                        0, 0, 0, "", false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                    "INCOMPLETE MULTIBLOCK", "Incomplete Multiblock",
                    0, 0, 0, "", false);
        }

        if (be instanceof PowerBankBlockEntity bank) {
            storedFe = bank.getStoredEnergyLong();
            maxFe = bank.getEffectiveCapacity();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            if (!bank.isFormed()) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "INCOMPLETE MULTIBLOCK", "Incomplete Multiblock",
                        storedFe, maxFe, net, "", false);
            }
            String dimStr = (bank.getMbSizeX() >= 3 && bank.getMbSizeY() >= 3 && bank.getMbSizeZ() >= 3)
                    ? (bank.getMbSizeX() + "x" + bank.getMbSizeY() + "x" + bank.getMbSizeZ() + " Substation Online")
                    : "Substation Online";
            if (maxFe > 0 && storedFe >= maxFe) {
                return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                        "BUFFER FULL", "Grid 100% | " + dimStr,
                        storedFe, maxFe, net, "", false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, dimStr + String.format(Locale.US, " (%,d FE/t)", bank.getEffectiveTransferRate()),
                    storedFe, maxFe, net, "", false);
        }

        if (be instanceof PowerBankPortBlockEntity port) {
            PowerBankBlockEntity ctrl = port.getController();
            if (ctrl != null && ctrl.isFormed()) {
                storedFe = ctrl.getStoredEnergyLong();
                maxFe = ctrl.getEffectiveCapacity();
                int net = computeNetFe(pos, storedFe, nextFeMap);
                String dimStr = (ctrl.getMbSizeX() >= 3 && ctrl.getMbSizeY() >= 3 && ctrl.getMbSizeZ() >= 3)
                        ? (ctrl.getMbSizeX() + "x" + ctrl.getMbSizeY() + "x" + ctrl.getMbSizeZ() + " Substation Online")
                        : "Substation Port Online";
                if (maxFe > 0 && storedFe >= maxFe) {
                    return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                            "BUFFER FULL", "Grid 100% | " + dimStr,
                            storedFe, maxFe, net, "", false);
                }
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, dimStr + String.format(Locale.US, " (%,d FE/t)", ctrl.getEffectiveTransferRate()),
                        storedFe, maxFe, net, "", false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                    "INCOMPLETE MULTIBLOCK", "Incomplete Multiblock",
                    0, 0, 0, "", false);
        }

        if (be instanceof AioSpaceElevatorControllerBlockEntity elev) {
            var eh = elev.getEnergyHandler(null);
            storedFe = eh.getAmountAsLong();
            maxFe = eh.getCapacityAsLong();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            if (!elev.isFormed()) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "INCOMPLETE MULTIBLOCK", "11x11x9 Ground Anchor or sky access invalid",
                        storedFe, maxFe, net, "", false);
            }
            if (storedFe <= 0) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "NO POWER (0 FE)", "Requires FE via Elevator Input Ports",
                        storedFe, maxFe, net, "", false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, "Space Elevator Phase " + elev.getCurrentPhase() + " online",
                    storedFe, maxFe, net, "", false);
        }

        if (be instanceof ChargeStationPlateBlockEntity plate) {
            storedFe = plate.getStoredEnergy();
            maxFe = plate.getEnergyHandler(null).getCapacityAsLong();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            if (storedFe <= 0) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "NO POWER (0 FE)", "Charge Plate has 0 FE for docked drones",
                        storedFe, maxFe, net, "", false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, "Ready to recharge robots & drones",
                    storedFe, maxFe, net, "", false);
        }

        if (be instanceof HolographicProjectorPylonBlockEntity pylon) {
            var eh = pylon.getEnergyHandler(null);
            storedFe = eh.getAmountAsLong();
            maxFe = eh.getCapacityAsLong();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            if (storedFe < HolographicProjectorPylonBlockEntity.CONTINUOUS_DRAIN) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "NO POWER (0 FE)", "Needs 150 FE/t to project hologram",
                        storedFe, maxFe, net, "", false);
            }
            String modeDesc = pylon.getDecoyMode() == HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT
                    ? "Projecting 1:1 Blueprint Hologram"
                    : "Taunting hostiles within 24m";
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, modeDesc, storedFe, maxFe, net, "", false);
        }

        if (be instanceof SteamTurbineControllerBlockEntity turbine) {
            storedFe = turbine.getStoredEnergyLong();
            maxFe = turbine.getEnergyCapacity();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            fluidLabel = String.format(Locale.US, "Steam: %,d mB | RPM: %,d", turbine.getSteamAmount(), turbine.getRpm());
            if (!turbine.isFormed()) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "INCOMPLETE MULTIBLOCK", "Incomplete Turbine Multiblock",
                        storedFe, maxFe, net, fluidLabel, false);
            }
            String dimStr = (turbine.getMbSizeX() >= 3)
                    ? (turbine.getMbSizeX() + "x" + turbine.getMbSizeY() + "x" + turbine.getMbSizeZ() + " Turbine Online")
                    : "Turbine Online";
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, dimStr, storedFe, maxFe, net, fluidLabel, false);
        }

        if (be instanceof SteamTurbinePortBlockEntity tPort) {
            SteamTurbineControllerBlockEntity ctrl = tPort.getController();
            if (ctrl != null && ctrl.isFormed()) {
                storedFe = ctrl.getStoredEnergyLong();
                maxFe = ctrl.getEnergyCapacity();
                int net = computeNetFe(pos, storedFe, nextFeMap);
                fluidLabel = String.format(Locale.US, "Steam: %,d mB | RPM: %,d", ctrl.getSteamAmount(), ctrl.getRpm());
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, "Turbine Port Online", storedFe, maxFe, net, fluidLabel, false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                    "INCOMPLETE MULTIBLOCK", "Incomplete Turbine Multiblock",
                    0, 0, 0, "", false);
        }

        if (be instanceof ReactorSteamPortBlockEntity sPort) {
            NuclearReactorBlockEntity ctrl = sPort.getController();
            if (ctrl != null && ctrl.isMultiblockFormed()) {
                fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB",
                        ctrl.getSteamAmount(), ctrl.getMaxSteamCapacity(), ctrl.getCoolantAmount());
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, "Reactor Steam Port Online", 0L, 0L, 0, fluidLabel, false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                    "INCOMPLETE MULTIBLOCK", "Incomplete Multiblock",
                    0, 0, 0, "", false);
        }

        if (be instanceof TerminalBlockEntity) {
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, "AIO Storage Network Core online",
                    0, 0, 0, "", false);
        }

        // Generic capability-based inspection for machines, generators, cables, pipes
        // Prefer authoritative server-synced telemetry when available
        CachedBlockTelemetry serverCached = SERVER_BLOCK_CACHE.get(pos);
        boolean useServerCache = serverCached != null && (System.currentTimeMillis() - serverCached.receivedMs()) < 5000L;

        if (useServerCache && !serverCached.fluidLabel().isEmpty()) {
            fluidLabel = serverCached.fluidLabel();
        } else {
            var fh = queryFluidHandlerClient(level, pos, null);
            if (fh != null && fh.size() > 0) {
                long fAmt = fh.getAmountAsLong(0);
                long fCap = fh.getCapacityAsLong(0, fh.getResource(0));
                if (fCap > 0) {
                    fluidLabel = String.format(Locale.US, "Fluid: %,d / %,d mB", fAmt, fCap);
                }
            }
        }

        EnergyHandler energy = queryEnergyHandlerClient(level, pos, null);
        if ((useServerCache && serverCached.hasEnergy()) || energy != null) {
            storedFe = (useServerCache && serverCached.hasEnergy()) ? serverCached.storedFe() : energy.getAmountAsInt();
            maxFe = (useServerCache && serverCached.hasEnergy()) ? serverCached.maxFe() : energy.getCapacityAsInt();
            int net = computeNetFe(pos, storedFe, nextFeMap);
            if (path.contains("generator") || path.contains("solar")) {
                if (maxFe > 0 && storedFe >= maxFe) {
                    return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                            "BUFFER FULL", "Generator buffer 100% full",
                            storedFe, maxFe, net, fluidLabel, false);
                }
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, "Generating FE", storedFe, maxFe, net, fluidLabel, false);
            }
            if (isPipeOrCable) {
                if (storedFe <= 0 && path.contains("cable")) {
                    return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                            "NO FLOW", "Cable idle (0 FE stored)",
                            storedFe, maxFe, net, fluidLabel, true);
                }
                return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                        null, "Transferring network throughput",
                        storedFe, maxFe, net, fluidLabel, true);
            }
            if (maxFe > 0 && storedFe <= 0) {
                return new TelemetryTarget(pos.immutable(), StatusColor.RED, name,
                        "NO POWER (0 FE)", Component.translatable("status.aioterminalmod.visor.starved_fe").getString(),
                        storedFe, maxFe, net, fluidLabel, false);
            }
            if (maxFe > 0 && storedFe >= maxFe) {
                return new TelemetryTarget(pos.immutable(), StatusColor.AMBER, name,
                        "BUFFER FULL", Component.translatable("status.aioterminalmod.visor.buffer_full").getString(),
                        storedFe, maxFe, net, fluidLabel, false);
            }
            return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                    null, Component.translatable("status.aioterminalmod.visor.nominal").getString(),
                    storedFe, maxFe, net, fluidLabel, false);
        }

        return new TelemetryTarget(pos.immutable(), StatusColor.CYAN, name,
                null, isPipeOrCable ? "Fluid conduit nominal" : "AIO component online",
                0, 0, 0, fluidLabel, isPipeOrCable);
    }

    private static int computeNetFe(BlockPos pos, long storedFe, Map<BlockPos, Long> nextFeMap) {
        BlockPos key = pos.immutable();
        nextFeMap.put(key, storedFe);
        Long prev = PREV_FE_MAP.get(key);
        if (prev == null) return 0;
        long delta = storedFe - prev;
        return (int) Mth.clamp(Math.round(delta / (float) SCAN_INTERVAL_TICKS), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    private static void updateCrosshairTarget(Player player, Level level) {
        TelemetryTargetMode targetMode = AioMekArmorItem.getTelemetryTargetMode(player);
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle().normalize();
        Vec3 reachEnd = eye.add(look.scale(GAZE_REACH));

        double bestDistSq = GAZE_REACH * GAZE_REACH + 1.0;
        TelemetryTarget bestBlock = null;
        InspectedEntity bestEnt = null;
        LivingTargetSnapshot bestLiving = null;

        AABB entBox = player.getBoundingBox().inflate(GAZE_REACH);

        if (targetMode.includesMobs() || targetMode.includesPlayers()) {
            HitResult blockHit = level.clip(new ClipContext(eye, reachEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double livingReachSq = bestDistSq;
            if (blockHit.getType() != HitResult.Type.MISS) {
                livingReachSq = Math.min(livingReachSq, eye.distanceToSqr(blockHit.getLocation()));
            }
            EntityHitResult livingHit = ProjectileUtil.getEntityHitResult(
                    player, eye, reachEnd, entBox,
                    e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator()
                            && e != player && matchesTargetMode(e, targetMode),
                    livingReachSq
            );
            if (livingHit != null && livingHit.getEntity() instanceof LivingEntity living) {
                bestLiving = new LivingTargetSnapshot(
                        living.getId(),
                        living.getDisplayName().getString(),
                        living instanceof Player,
                        living instanceof AgeableMob,
                        living.getHealth(),
                        living.getMaxHealth(),
                        living.getArmorValue()
                );
            }
        }

        if (bestLiving == null && targetMode.includesBlocks()) {
            for (TelemetryTarget t : TARGETS) {
                var hitOpt = new AABB(t.pos()).clip(eye, reachEnd);
                if (hitOpt.isPresent()) {
                    double dSq = eye.distanceToSqr(hitOpt.get());
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestBlock = t;
                    }
                }
            }

            for (AioConstructorRobotEntity bot : level.getEntitiesOfClass(AioConstructorRobotEntity.class, entBox)) {
                var hitOpt = bot.getBoundingBox().inflate(0.25).clip(eye, reachEnd);
                if (hitOpt.isPresent()) {
                    double dSq = eye.distanceToSqr(hitOpt.get());
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestBlock = null;
                        int st = bot.getStatus();
                        StatusColor c = (st == AioConstructorRobotEntity.STATUS_DEPLETED
                                || st == AioConstructorRobotEntity.STATUS_NO_POWER_CELL
                                || st == AioConstructorRobotEntity.STATUS_MISSING_ITEMS)
                                ? StatusColor.RED
                                : (st == AioConstructorRobotEntity.STATUS_LOW_BATTERY ? StatusColor.AMBER : StatusColor.CYAN);
                        bestEnt = new InspectedEntity(
                                bot.getName().getString(),
                                c,
                                "Robot Status: " + statusNameRobot(st),
                                bot.getEnergy(),
                                bot.getMaxEnergy()
                        );
                    }
                }
            }

            for (AioSecurityDroneEntity drone : level.getEntitiesOfClass(AioSecurityDroneEntity.class, entBox)) {
                var hitOpt = drone.getBoundingBox().inflate(0.25).clip(eye, reachEnd);
                if (hitOpt.isPresent()) {
                    double dSq = eye.distanceToSqr(hitOpt.get());
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestBlock = null;
                        bestEnt = new InspectedEntity(
                                drone.getName().getString(),
                                drone.getEnergy() <= 0 ? StatusColor.RED : StatusColor.CYAN,
                                "Autonomous Sentry & Repair Drone",
                                drone.getEnergy(),
                                drone.getMaxEnergy()
                        );
                    }
                }
            }
        }

        hoveredTarget = bestBlock;
        hoveredEntity = bestEnt;
        hoveredLiving = bestLiving;
        if (bestLiving != null) {
            if (syncedLiving != null && syncedLiving.entityId() != bestLiving.entityId()) {
                syncedLiving = null;
            }
            lastProbedPos = null;
            ClientPacketDistributor.sendToServer(new TelemetryEntityRequestPayload(bestLiving.entityId()));
        } else {
            syncedLiving = null;
            BlockPos probePos = bestBlock != null ? bestBlock.pos() : null;
            Direction probeFace = Direction.UP;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bhr
                    && bhr.getType() == HitResult.Type.BLOCK) {
                if (probePos == null || probePos.equals(bhr.getBlockPos())) {
                    probePos = bhr.getBlockPos();
                    probeFace = bhr.getDirection();
                }
            }
            if (probePos != null && level.getBlockEntity(probePos) != null) {
                if (!probePos.equals(lastProbedPos) || ++probeCooldown >= 2) {
                    lastProbedPos = probePos.immutable();
                    probeCooldown = 0;
                    ClientPacketDistributor.sendToServer(new RequestBlockTelemetryPayload(probePos, probeFace));
                }
            } else {
                lastProbedPos = null;
                probeCooldown = 0;
            }
        }
    }

    @Nullable
    private static EnergyHandler queryEnergyHandlerClient(Level level, BlockPos pos, @Nullable Direction hitFace) {
        if (hitFace != null) {
            EnergyHandler eh = level.getCapability(Capabilities.Energy.BLOCK, pos, hitFace);
            if (eh != null) return eh;
        }
        EnergyHandler internal = level.getCapability(Capabilities.Energy.BLOCK, pos, null);
        if (internal != null) return internal;
        for (Direction dir : Direction.values()) {
            EnergyHandler eh = level.getCapability(Capabilities.Energy.BLOCK, pos, dir);
            if (eh != null) return eh;
        }
        return null;
    }

    @Nullable
    private static net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> queryFluidHandlerClient(
            Level level, BlockPos pos, @Nullable Direction hitFace
    ) {
        if (hitFace != null) {
            var fh = level.getCapability(Capabilities.Fluid.BLOCK, pos, hitFace);
            if (fh != null) return fh;
        }
        var internal = level.getCapability(Capabilities.Fluid.BLOCK, pos, null);
        if (internal != null) return internal;
        for (Direction dir : Direction.values()) {
            var fh = level.getCapability(Capabilities.Fluid.BLOCK, pos, dir);
            if (fh != null) return fh;
        }
        return null;
    }

    private static boolean matchesTargetMode(Entity e, TelemetryTargetMode mode) {
        if (mode.includesPlayers() && e instanceof Player) {
            return true;
        }
        if (mode.includesMobs()) {
            if (e instanceof Player || e instanceof Enemy) return false;
            return e instanceof Animal
                    || e instanceof AgeableMob
                    || e instanceof WaterAnimal
                    || e instanceof AmbientCreature
                    || e instanceof AbstractGolem;
        }
        return false;
    }

    private static String statusNameRobot(int st) {
        return switch (st) {
            case AioConstructorRobotEntity.STATUS_BUILDING -> "Building";
            case AioConstructorRobotEntity.STATUS_RESTOCKING -> "Restocking";
            case AioConstructorRobotEntity.STATUS_MISSING_ITEMS -> "Missing Items";
            case AioConstructorRobotEntity.STATUS_LOW_BATTERY -> "Low Battery (<3%)";
            case AioConstructorRobotEntity.STATUS_CHARGING -> "Charging";
            case AioConstructorRobotEntity.STATUS_RETURNING -> "Returning";
            case AioConstructorRobotEntity.STATUS_DEPLETED -> "Battery Depleted";
            case AioConstructorRobotEntity.STATUS_NO_POWER_CELL -> "No Power Cell";
            default -> "Idle";
        };
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (TARGETS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 camPos = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderType lineType = SonarPulseClientRenderer.SONAR_LINES_NO_DEPTH;
        VertexConsumer lineBuf = bufferSource.getBuffer(lineType);

        long now = System.currentTimeMillis();
        float redPulse = 0.45F + 0.55F * Mth.sin(now * 0.012F);
        float flowPhase = (now % 1200L) / 1200.0F;

        for (TelemetryTarget target : TARGETS) {
            StatusColor c = target.color();
            BlockPos p = target.pos();
            boolean isHovered = hoveredTarget != null && hoveredTarget.pos().equals(p);

            if (c == StatusColor.RED || c == StatusColor.AMBER || isHovered) {
                float intensity = (c == StatusColor.RED) ? redPulse : 0.85F;
                int alpha = isHovered ? 250 : Mth.clamp(Math.round(intensity * 230.0F), 80, 255);
                int color = isHovered ? ARGB.color(255, 160, 250, 255) : ARGB.color(alpha, c.r, c.g, c.b);
                double pad = (c == StatusColor.RED) ? 0.03 * intensity : 0.015;
                AABB box = new AABB(
                        p.getX() - pad, p.getY() - pad, p.getZ() - pad,
                        p.getX() + 1.0 + pad, p.getY() + 1.0 + pad, p.getZ() + 1.0 + pad
                );
                drawWireframeBox(poseStack.last(), lineBuf, box, color);
            } else if (target.isPipeOrCable()) {
                // Animated cyan energy/fluid flow pulses along connected cables & pipes
                int baseCol = ARGB.color(70, 0, 229, 255);
                float cx = p.getX() + 0.5F, cy = p.getY() + 0.5F, cz = p.getZ() + 0.5F;
                for (Direction d : Direction.values()) {
                    BlockPos np = p.relative(d);
                    if (!PIPE_CABLE_POSITIONS.contains(np)) continue;
                    float nx = np.getX() + 0.5F, ny = np.getY() + 0.5F, nz = np.getZ() + 0.5F;
                    line(poseStack.last(), lineBuf, cx, cy, cz, (cx + nx) * 0.5F, (cy + ny) * 0.5F, (cz + nz) * 0.5F, baseCol);
                    float t0 = flowPhase;
                    float t1 = Math.min(1.0F, flowPhase + 0.28F);
                    float px0 = Mth.lerp(t0, cx, nx), py0 = Mth.lerp(t0, cy, ny), pz0 = Mth.lerp(t0, cz, nz);
                    float px1 = Mth.lerp(t1, cx, nx), py1 = Mth.lerp(t1, cy, ny), pz1 = Mth.lerp(t1, cz, nz);
                    line(poseStack.last(), lineBuf, px0, py0, pz0, px1, py1, pz1, ARGB.color(230, 125, 245, 255));
                }
            } else {
                // Subtle low-opacity corner brackets for healthy machines
                int subtleCol = ARGB.color(95, c.r, c.g, c.b);
                drawCornerBrackets(poseStack.last(), lineBuf, p, subtleCol);
            }
        }

        bufferSource.endBatch(lineType);

        // Floating world-space status billboard only for the currently crosshaired/targeted block
        // so adjacent machines never overlap floating labels on screen
        if (hoveredTarget != null && hoveredTarget.warningTag() != null
                && hoveredTarget.pos().distSqr(mc.player.blockPosition()) <= 24 * 24) {
            var camRot = mc.gameRenderer.getMainCamera().rotation();
            poseStack.pushPose();
            poseStack.translate(hoveredTarget.pos().getX() + 0.5, hoveredTarget.pos().getY() + 1.38, hoveredTarget.pos().getZ() + 0.5);
            poseStack.mulPose(camRot);
            poseStack.scale(0.022F, -0.022F, 0.022F);
            String label = hoveredTarget.warningTag();
            float tx = -mc.font.width(label) / 2.0F;
            mc.font.drawInBatch(
                    label, tx, 0, hoveredTarget.color().argb, false,
                    poseStack.last().pose(), bufferSource, Font.DisplayMode.SEE_THROUGH, 0x990A0E14, 0x00F000F0
            );
            poseStack.popPose();
        }
        bufferSource.endBatch();

        poseStack.popPose();
    }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;

        int dose = com.cosmicchew.terminalmod.network.RadiationSyncPayload.clientDoseMsv;
        int chunkRate = com.cosmicchew.terminalmod.network.RadiationSyncPayload.clientChunkRateMsvH;
        int cdSec = com.cosmicchew.terminalmod.network.RadiationSyncPayload.clientChunkCooldownSec;
        int shieldPct = com.cosmicchew.terminalmod.network.RadiationSyncPayload.clientShieldingPct;
        boolean hasGeiger = false;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            if (mc.player.getInventory().getItem(i).is(com.cosmicchew.terminalmod.init.ModItems.GEIGER_COUNTER.get())) {
                hasGeiger = true;
                break;
            }
        }
        if (hasGeiger || dose > 0 || chunkRate > 0) {
            String cdStr = cdSec > 0 ? String.format(Locale.US, " (%02d:%02d)", cdSec / 60, cdSec % 60) : "";
            String radText = String.format(Locale.US, "RAD: %d mSv | Chunk: %d mSv/h%s | Shield: %d%%",
                    dose, chunkRate, cdStr, shieldPct);
            int rw = mc.font.width(radText) + 12;
            int rx = mc.getWindow().getGuiScaledWidth() - rw - 8;
            int ry = 8;
            int radColor = dose >= 750 ? 0xFFEF4444 : (dose >= 400 ? 0xFFF97316 : (dose >= 150 || chunkRate > 0 ? 0xFFFBBF24 : 0xFF4ADE80));
            graphics.fill(rx, ry, rx + rw, ry + 15, 0xCC101622);
            drawHudOutline(graphics, rx, ry, rw, 15, radColor);
            graphics.text(mc.font, radText, rx + 6, ry + 4, radColor, false);
        }

        // Mek Follower Tactical Callout Banners (top-right rail)
        var callouts = com.cosmicchew.terminalmod.client.MekCalloutClientStore.getActiveHudBanners();
        if (!callouts.isEmpty()) {
            int sw = mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < callouts.size(); i++) {
                var b = callouts.get(i);
                var p = b.payload();
                String line = "[" + p.followerName() + "] " + p.message();
                if (line.length() > 54) line = line.substring(0, 51) + "...";
                int bw = Math.min(sw / 2, mc.font.width(line) + 14);
                int bx = sw - bw - 8;
                int by = 28 + i * 18;
                int borderCol = p.category().getColor();
                graphics.fill(bx, by, bx + bw, by + 15, 0xD00F1622);
                drawHudOutline(graphics, bx, by, bw, 15, borderCol);
                graphics.text(mc.font, line, bx + 6, by + 4, borderCol, false);
            }
        }

        if (!isVisorActive(mc.player)) return;
        if (hoveredTarget == null && hoveredEntity == null && hoveredLiving == null) return;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        if (hoveredLiving != null) {
            renderLivingTelemetryCard(graphics, mc, screenW, screenH);
            return;
        }

        String name;
        StatusColor color;
        String diag;
        long storedFe;
        long maxFe;
        int netFe = 0;
        String fluid = "";

        if (hoveredTarget != null) {
            name = hoveredTarget.name();
            color = hoveredTarget.color();
            diag = hoveredTarget.diagnosticLine();
            storedFe = hoveredTarget.storedFe();
            maxFe = hoveredTarget.maxFe();
            netFe = hoveredTarget.netFePerTick();
            fluid = hoveredTarget.fluidLabel();
        } else {
            name = hoveredEntity.name();
            color = hoveredEntity.color();
            diag = hoveredEntity.diagnosticLine();
            storedFe = hoveredEntity.storedFe();
            maxFe = hoveredEntity.maxFe();
        }

        int w = 208;
        int h = 40 + (maxFe > 0 ? 18 : 0) + (!fluid.isEmpty() ? 11 : 0);
        int x = Math.min(screenW - w - 116, screenW / 2 + 16);
        int y = Mth.clamp(screenH / 2 - h / 2, 16, screenH - h - 16);

        graphics.fill(x, y, x + w, y + h, 0xCC101622);
        drawHudOutline(graphics, x, y, w, h, color.argb);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 4, color.argb);

        String rightHeader = "[" + AioMekArmorItem.getTelemetryTargetMode(mc.player).getBadge() + "] " + color.badge;
        int rightW = mc.font.width(rightHeader);
        int maxNameW = w - 16 - rightW;
        while (name.length() > 1 && mc.font.width(name) > maxNameW) {
            name = name.substring(0, name.length() - 1);
        }
        graphics.text(mc.font, name, x + 6, y + 7, 0xFFE2E8F0, false);
        graphics.text(mc.font, rightHeader, x + w - 6 - rightW, y + 7, color.argb, false);

        int curY = y + 19;
        if (maxFe > 0) {
            int bx = x + 6, bw = w - 12, bh = 5;
            graphics.fill(bx, curY, bx + bw, curY + bh, 0xFF0A0E14);
            drawHudOutline(graphics, bx - 1, curY - 1, bw + 2, bh + 2, 0xFF2A3548);
            int fill = Math.round(bw * Mth.clamp((float) storedFe / (float) maxFe, 0.0F, 1.0F));
            if (fill > 0) graphics.fill(bx, curY, bx + fill, curY + bh, color.argb);
            String rateStr = netFe != 0 ? String.format(Locale.US, " (%+d FE/t)", netFe) : "";
            String feText = String.format(Locale.US, "%,d / %,d FE%s", storedFe, maxFe, rateStr);
            if (feText.length() > 31) feText = String.format(Locale.US, "%,d/%,d FE", storedFe, maxFe);
            graphics.text(mc.font, feText, x + 6, curY + 7, 0xFF7DD3FC, false);
            curY += 18;
        }

        if (!fluid.isEmpty()) {
            graphics.text(mc.font, fluid, x + 6, curY, 0xFF38BDF8, false);
            curY += 11;
        }

        if (diag.length() > 32) diag = diag.substring(0, 31) + ".";
        graphics.text(mc.font, diag, x + 6, curY + 2, 0xFFCBD5E1, false);
    }

    private static void renderLivingTelemetryCard(GuiGraphicsExtractor graphics, Minecraft mc, int screenW, int screenH) {
        LivingTargetSnapshot snap = hoveredLiving;
        if (snap == null) return;
        TelemetryEntitySyncPayload sync = (syncedLiving != null && syncedLiving.entityId() == snap.entityId()) ? syncedLiving : null;

        boolean isPlayer = sync != null ? sync.isPlayer() : snap.isPlayer();
        boolean isAgeable = sync != null ? sync.isAgeable() : snap.isAgeable();
        String name = sync != null ? sync.entityName() : snap.name();
        float health = sync != null ? sync.health() : snap.health();
        float maxHealth = Math.max(1.0F, sync != null ? sync.maxHealth() : snap.maxHealth());
        int armor = sync != null ? sync.armorValue() : snap.armorValue();
        float toughness = sync != null ? sync.armorToughness() : 0.0F;
        int foodLevel = sync != null ? sync.foodLevel() : 20;
        int ageTicks = sync != null ? sync.ageTicks() : 0;
        boolean inLove = sync != null && sync.inLove();
        boolean hasNeg = sync != null && sync.hasNegativeEffect();
        List<TelemetryEntitySyncPayload.EffectEntry> effects = sync != null ? sync.effects() : List.of();

        String badge;
        int accentArgb;
        if (isPlayer) {
            if (health <= maxHealth * 0.35F) {
                badge = "LOW HP";
                accentArgb = StatusColor.RED.argb;
            } else if (hasNeg) {
                badge = "EFFECTS";
                accentArgb = StatusColor.AMBER.argb;
            } else if (!effects.isEmpty()) {
                badge = "EFFECTS";
                accentArgb = StatusColor.CYAN.argb;
            } else {
                badge = "HEALTHY";
                accentArgb = StatusColor.CYAN.argb;
            }
        } else {
            if (ageTicks < 0) {
                badge = "BABY";
                accentArgb = StatusColor.AMBER.argb;
            } else if (inLove) {
                badge = "IN LOVE";
                accentArgb = StatusColor.CYAN.argb;
            } else if (ageTicks > 0) {
                badge = "COOLDOWN";
                accentArgb = StatusColor.AMBER.argb;
            } else {
                badge = "READY";
                accentArgb = hasNeg ? StatusColor.AMBER.argb : (health <= maxHealth * 0.35F ? StatusColor.RED.argb : StatusColor.CYAN.argb);
            }
        }

        List<String> infoLines = new ArrayList<>();
        infoLines.add(String.format(Locale.US, "Health: %.1f / %.1f HP", health, maxHealth));
        if (isPlayer) {
            String armorLine = "Armor Rating: " + armor;
            if (toughness > 0.05F) {
                armorLine += String.format(Locale.US, " (Tough %.1f)", toughness);
            }
            infoLines.add(armorLine);
            infoLines.add(String.format(Locale.US, "Hunger: %d / 20", Math.max(0, foodLevel)));
        } else {
            String armorLine = "Armor: " + armor;
            if (toughness > 0.05F) {
                armorLine += String.format(Locale.US, " (Tough %.1f)", toughness);
            }
            infoLines.add(armorLine);
            if (!isAgeable) {
                infoLines.add("Hunger / Feed: Nominal");
                infoLines.add("Breeding Cooldown: N/A");
            } else if (ageTicks < 0) {
                infoLines.add("Hunger / Feed: Growing");
                infoLines.add("Growth Time: " + formatMmSs((-ageTicks) / 20));
            } else if (inLove) {
                infoLines.add("Hunger / Feed: In Love");
                infoLines.add("Breeding Cooldown: Ready");
            } else if (ageTicks > 0) {
                infoLines.add("Hunger / Feed: Well-Fed (On Cooldown)");
                infoLines.add("Breeding Cooldown: " + formatMmSs(ageTicks / 20) + " remaining");
            } else {
                infoLines.add("Hunger / Feed: Ready to Breed");
                infoLines.add("Breeding Cooldown: Ready");
            }
        }

        String effectsText = formatEffectsList(effects);
        int w = 208;
        List<FormattedCharSequence> wrappedEffects = mc.font.split(
                Component.literal("Potion Effects: " + effectsText), w - 12);

        int h = 30 + infoLines.size() * 10 + wrappedEffects.size() * 10 + 4;
        int x = Math.min(screenW - w - 116, screenW / 2 + 16);
        int y = Mth.clamp(screenH / 2 - h / 2, 16, screenH - h - 16);

        graphics.fill(x, y, x + w, y + h, 0xCC101622);
        drawHudOutline(graphics, x, y, w, h, accentArgb);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 4, accentArgb);

        String modeTag = "[" + AioMekArmorItem.getTelemetryTargetMode(mc.player).getBadge() + "] ";
        String rightHeader = modeTag + badge;
        int badgeW = mc.font.width(rightHeader);
        int maxNameW = w - 16 - badgeW;
        String displayName = name;
        if (mc.font.width(displayName) > maxNameW) {
            while (displayName.length() > 1 && mc.font.width(displayName + ".") > maxNameW) {
                displayName = displayName.substring(0, displayName.length() - 1);
            }
            displayName = displayName + ".";
        }
        graphics.text(mc.font, displayName, x + 6, y + 7, 0xFFE2E8F0, false);
        graphics.text(mc.font, rightHeader, x + w - 6 - badgeW, y + 7, accentArgb, false);

        int curY = y + 19;
        int bx = x + 6, bw = w - 12, bh = 5;
        graphics.fill(bx, curY, bx + bw, curY + bh, 0xFF0A0E14);
        drawHudOutline(graphics, bx - 1, curY - 1, bw + 2, bh + 2, 0xFF2A3548);
        int fill = Math.round(bw * Mth.clamp(health / maxHealth, 0.0F, 1.0F));
        if (fill > 0) graphics.fill(bx, curY, bx + fill, curY + bh, accentArgb);
        curY += 9;

        for (int i = 0; i < infoLines.size(); i++) {
            int rowCol = (i <= 1) ? 0xFF7DD3FC : (i == 2 ? 0xFF38BDF8 : 0xFFCBD5E1);
            graphics.text(mc.font, infoLines.get(i), x + 6, curY, rowCol, false);
            curY += 10;
        }
        int effCol = effects.isEmpty() ? 0xFFCBD5E1 : (hasNeg ? 0xFFFBBF24 : 0xFF55FFFF);
        for (FormattedCharSequence line : wrappedEffects) {
            graphics.text(mc.font, line, x + 6, curY, effCol, false);
            curY += 10;
        }
    }

    private static String formatEffectsList(List<TelemetryEntitySyncPayload.EffectEntry> effects) {
        if (effects == null || effects.isEmpty()) return "None";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < effects.size(); i++) {
            if (i > 0) sb.append(", ");
            var e = effects.get(i);
            sb.append(e.name());
            String roman = toRoman(e.amplifier() + 1);
            if (!roman.isEmpty()) {
                sb.append(' ').append(roman);
            }
            sb.append(" (");
            sb.append(e.infinite() ? "Perm" : formatMmSs(Math.max(0, e.durationTicks() / 20)));
            sb.append(')');
        }
        return sb.toString();
    }

    private static String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> level > 10 ? String.valueOf(level) : "";
        };
    }

    private static String formatMmSs(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private static void drawHudOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    private static void drawCornerBrackets(PoseStack.Pose pose, VertexConsumer vc, BlockPos p, int color) {
        float x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        float x1 = x0 + 1.0F, y1 = y0 + 1.0F, z1 = z0 + 1.0F;
        float d = 0.22F;

        for (int sx = 0; sx <= 1; sx++) {
            float x = sx == 0 ? x0 : x1;
            float dx = sx == 0 ? d : -d;
            for (int sy = 0; sy <= 1; sy++) {
                float y = sy == 0 ? y0 : y1;
                float dy = sy == 0 ? d : -d;
                for (int sz = 0; sz <= 1; sz++) {
                    float z = sz == 0 ? z0 : z1;
                    float dz = sz == 0 ? d : -d;
                    line(pose, vc, x, y, z, x + dx, y, z, color);
                    line(pose, vc, x, y, z, x, y + dy, z, color);
                    line(pose, vc, x, y, z, x, y, z + dz, color);
                }
            }
        }
    }

    private static void drawWireframeBox(PoseStack.Pose pose, VertexConsumer vc, AABB box, int color) {
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        line(pose, vc, x0, y0, z0, x1, y0, z0, color);
        line(pose, vc, x1, y0, z0, x1, y0, z1, color);
        line(pose, vc, x1, y0, z1, x0, y0, z1, color);
        line(pose, vc, x0, y0, z1, x0, y0, z0, color);

        line(pose, vc, x0, y1, z0, x1, y1, z0, color);
        line(pose, vc, x1, y1, z0, x1, y1, z1, color);
        line(pose, vc, x1, y1, z1, x0, y1, z1, color);
        line(pose, vc, x0, y1, z1, x0, y1, z0, color);

        line(pose, vc, x0, y0, z0, x0, y1, z0, color);
        line(pose, vc, x1, y0, z0, x1, y1, z0, color);
        line(pose, vc, x1, y0, z1, x1, y1, z1, color);
        line(pose, vc, x0, y0, z1, x0, y1, z1, color);
    }

    private static void line(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-4F ? dx / len : 0.0F;
        float ny = len > 1e-4F ? dy / len : 1.0F;
        float nz = len > 1e-4F ? dz / len : 0.0F;
        vc.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
    }
}
