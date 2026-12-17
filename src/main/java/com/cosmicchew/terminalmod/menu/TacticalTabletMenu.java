package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.DeployedUnitTracker;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.entity.MekSquadManager;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.BodycamServerManager;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.item.SquadFormation;
import com.cosmicchew.terminalmod.item.TacticalTabletItem;
import com.cosmicchew.terminalmod.network.PipBandwidthGovernor;
import com.cosmicchew.terminalmod.network.TacticalTabletActionPayload;
import com.cosmicchew.terminalmod.network.TacticalTabletSyncPayload;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative container menu for the AIO Tactical Command Tablet ({@code aioterminalmod:tactical_tablet}).
 * Handles batched passive FE drain while open (zero drain when closed or in Creative), live unit discovery,
 * 2x2 quad camera slot assignments, single/mass recall, 4 fleet orders, squad formations, and rolling telemetry log.
 */
public class TacticalTabletMenu extends AbstractContainerMenu {
    private static final int DRAIN_AND_SYNC_INTERVAL_TICKS = 10;
    private static final int MAX_LOG_LINES = 6;

    @Nullable
    private final ServerPlayer serverPlayer;
    private final int preferredHandOrdinal;

    private final UUID[] camSlots = new UUID[4];
    private final Deque<String> telemetryLog = new ArrayDeque<>(MAX_LOG_LINES);
    private final Set<UUID> knownLinkedUnits = new HashSet<>();

    private int tickCounter = 0;
    private int remoteSampleCursor = 0;
    private boolean lowPowerWarned = false;
    private boolean noPowerWarned = false;
    private boolean initialSyncSent = false;

    public TacticalTabletMenu(int containerId, Inventory playerInv, CompoundTag data) {
        this(containerId, playerInv, data != null ? data.getIntOr("Hand", 0) : 0);
    }

    public TacticalTabletMenu(int containerId, Inventory playerInv, int handOrdinal) {
        super(ModMenuTypes.TACTICAL_TABLET_MENU.get(), containerId);
        this.serverPlayer = playerInv.player instanceof ServerPlayer sp ? sp : null;
        this.preferredHandOrdinal = handOrdinal == 1 ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            this.camSlots[i] = TacticalTabletSyncPayload.ZERO_UUID;
        }
    }

    /**
     * Resolves the live {@link TacticalTabletItem} stack directly from the player's inventory/hands
     * without caching or replacing the slot.
     */
    @Nullable
    private ItemStack findLiveTabletStack(ServerPlayer sp) {
        InteractionHand preferred = preferredHandOrdinal == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack prefStack = sp.getItemInHand(preferred);
        if (prefStack.getItem() instanceof TacticalTabletItem) {
            return prefStack;
        }
        InteractionHand other = preferred == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack otherStack = sp.getItemInHand(other);
        if (otherStack.getItem() instanceof TacticalTabletItem) {
            return otherStack;
        }
        Inventory inv = sp.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof TacticalTabletItem) {
                return s;
            }
        }
        return null;
    }

    private boolean isPowered(ServerPlayer sp, @Nullable ItemStack liveStack) {
        if (sp.getAbilities().instabuild) return true;
        return liveStack != null && TacticalTabletItem.getStoredEnergy(liveStack) > 0;
    }

    private void appendLog(ServerLevel level, String msg) {
        if (msg == null || msg.isBlank()) return;
        long totalSec = (level.getGameTime() / 20L);
        long mm = (totalSec / 60L) % 60L;
        long ss = totalSec % 60L;
        String entry = String.format(Locale.US, "[%02d:%02d] %s", mm, ss, msg);
        while (telemetryLog.size() >= MAX_LOG_LINES) {
            telemetryLog.pollFirst();
        }
        telemetryLog.addLast(entry);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (serverPlayer == null || !serverPlayer.isAlive()
                || !(serverPlayer.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (!initialSyncSent) {
            initialSyncSent = true;
            sendSync(serverPlayer, serverLevel, false, List.of(), true);
        }

        tickCounter++;
        if (tickCounter % DRAIN_AND_SYNC_INTERVAL_TICKS != 0) {
            return;
        }

        ItemStack liveStack = findLiveTabletStack(serverPlayer);

        // Batched passive FE drain while open (10-tick batches; skipped in Creative or while carrying cursor stack)
        boolean allowEnergyMutation = !serverPlayer.getAbilities().instabuild
                && serverPlayer.containerMenu.getCarried().isEmpty();
        if (allowEnergyMutation && liveStack != null) {
            int storedBefore = TacticalTabletItem.getStoredEnergy(liveStack);
            if (storedBefore > 0) {
                int batchDrain = TacticalTabletItem.STREAM_DRAIN_PER_TICK * DRAIN_AND_SYNC_INTERVAL_TICKS;
                TacticalTabletItem.consumeEnergy(liveStack, batchDrain);
                int storedAfter = TacticalTabletItem.getStoredEnergy(liveStack);
                float pctAfter = (storedAfter * 100.0F) / TacticalTabletItem.MAX_ENERGY;
                if (storedAfter <= 0 && !noPowerWarned) {
                    noPowerWarned = true;
                    lowPowerWarned = true;
                    appendLog(serverLevel, "[NO POWER: Feeds offline]");
                } else if (pctAfter <= 15.0F && !lowPowerWarned) {
                    lowPowerWarned = true;
                    appendLog(serverLevel, "[Low FE warning]");
                }
            } else if (!noPowerWarned) {
                noPowerWarned = true;
                appendLog(serverLevel, "[NO POWER: Charge required]");
            }
        }
        if (liveStack != null && TacticalTabletItem.getStoredEnergy(liveStack) > TacticalTabletItem.MAX_ENERGY * 0.20F) {
            lowPowerWarned = false;
            noPowerWarned = false;
        }

        sendSync(serverPlayer, serverLevel, false, List.of(), false);
    }

    public void handleServerAction(ServerPlayer sp, ServerLevel level, TacticalTabletActionPayload payload) {
        ItemStack liveStack = findLiveTabletStack(sp);
        boolean powered = isPowered(sp, liveStack);

        if (payload.action() == TacticalTabletActionPayload.ACTION_REFRESH) {
            sendSync(sp, level, false, List.of(), true);
            return;
        }

        if (!powered) {
            appendLog(level, "[NO POWER: Command blocked]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.no_power")
                    .withStyle(ChatFormatting.RED));
            sendSync(sp, level, false, List.of(), false);
            return;
        }

        switch (payload.action()) {
            case TacticalTabletActionPayload.ACTION_RECALL_UNIT -> handleRecallSingle(sp, level, payload.targetUuid());
            case TacticalTabletActionPayload.ACTION_RECALL_ALL -> handleRecallAll(sp, level);
            case TacticalTabletActionPayload.ACTION_ORDER_RALLY -> handleOrderRally(sp, level);
            case TacticalTabletActionPayload.ACTION_ORDER_HOLD -> handleOrderHold(sp, level);
            case TacticalTabletActionPayload.ACTION_ORDER_GUARD -> handleOrderGuard(sp, level);
            case TacticalTabletActionPayload.ACTION_ORDER_CHARGE -> handleOrderCharge(sp, level);
            case TacticalTabletActionPayload.ACTION_SET_FORMATION -> handleSetFormation(sp, level, payload.paramA());
            case TacticalTabletActionPayload.ACTION_CYCLE_CAM_SLOT -> handleCycleCamSlot(sp, level, payload.paramA(), payload.paramB());
            case TacticalTabletActionPayload.ACTION_PIN_UNIT_TO_CAM -> handlePinUnitToCam(sp, level, payload.targetUuid(), payload.paramA());
            default -> sendSync(sp, level, false, List.of(), false);
        }
    }

    private void handleRecallSingle(ServerPlayer sp, ServerLevel level, UUID targetUuid) {
        if (isZero(targetUuid)) {
            sendSync(sp, level, false, List.of(), false);
            return;
        }
        List<DiscoveredUnit> units = discoverOwnedUnits(sp, level);
        DiscoveredUnit match = null;
        for (DiscoveredUnit du : units) {
            if (targetUuid.equals(du.entity.getUUID())) {
                match = du;
                break;
            }
        }
        if (match == null) {
            appendLog(level, "[Unit offline or unauthorized]");
            sendSync(sp, level, false, List.of(), false);
            return;
        }
        String callsign = match.callsign;
        if (DeployedUnitTracker.recallSingleUnit(sp, match.entity)) {
            for (int i = 0; i < 4; i++) {
                if (targetUuid.equals(camSlots[i])) {
                    camSlots[i] = TacticalTabletSyncPayload.ZERO_UUID;
                }
            }
            knownLinkedUnits.remove(targetUuid);
            appendLog(level, "[" + callsign + " recalled]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.unit_recalled", callsign)
                    .withStyle(ChatFormatting.GREEN));
        }
        sendSync(sp, level, false, List.of(), true);
    }

    private void handleRecallAll(ServerPlayer sp, ServerLevel level) {
        int recalled = DeployedUnitTracker.recallUnits(sp, true, true, true);
        for (int i = 0; i < 4; i++) {
            camSlots[i] = TacticalTabletSyncPayload.ZERO_UUID;
        }
        knownLinkedUnits.clear();
        if (recalled > 0) {
            appendLog(level, "[Recalled ALL: " + recalled + " unit(s)]");
        } else {
            appendLog(level, "[No deployed units to recall]");
        }
        sendSync(sp, level, false, List.of(), true);
    }

    private void handleOrderRally(ServerPlayer sp, ServerLevel level) {
        MekSquadManager.SquadData squad = MekSquadManager.getSquadData(sp);
        List<MekFollowerEntity> ownedMeks = MekSquadManager.getOwnedFollowers(level, sp.getUUID());
        int applied = 0;
        int skippedUnchipped = 0;

        for (MekFollowerEntity f : ownedMeks) {
            if (!f.hasCompletedMindChip()) {
                skippedUnchipped++;
                continue;
            }
            f.setTarget(null);
            f.setCommandMode(MekFollowerCommandMode.FOLLOW);
            Vec3 dst = MekSquadManager.computeFormationTarget(level, sp, f, ownedMeks, squad);
            if (f.distanceToSqr(dst) > 16.0) {
                f.teleportTo(dst.x, dst.y, dst.z);
            } else {
                f.getNavigation().moveTo(dst.x, dst.y, dst.z, 1.25);
            }
            applied++;
        }

        UUID ownerUuid = sp.getUUID();
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof AioSecurityDroneEntity d && isOwnedDrone(d, sp, ownerUuid)) {
                d.setTarget(null);
                d.setHomeAnchor(sp.blockPosition());
                d.setFlightMode(AioSecurityDroneEntity.FLIGHT_FOLLOW);
                applied++;
            } else if (e instanceof AioConstructorRobotEntity r && isOwnedRobot(r, sp, ownerUuid)) {
                r.setRunning(false);
                r.getNavigation().moveTo(sp, 1.2);
                applied++;
            }
        }

        if (skippedUnchipped > 0 && applied == 0) {
            appendLog(level, "[RALLY blocked: Mind Chip <100%]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek.mind_chip_required")
                    .withStyle(ChatFormatting.RED));
        } else if (applied > 0) {
            appendLog(level, "[Order: RALLY (" + applied + " units)]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.order_rally", applied)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            appendLog(level, "[RALLY: No units in dimension]");
        }
        sendSync(sp, level, false, List.of(), false);
    }

    private void handleOrderHold(ServerPlayer sp, ServerLevel level) {
        UUID ownerUuid = sp.getUUID();
        int applied = 0;
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f && isOwnedMek(f, sp, ownerUuid)) {
                f.setGuardAnchor(f.blockPosition());
                f.setCommandMode(MekFollowerCommandMode.HOLD);
                f.getNavigation().stop();
                f.setTarget(null);
                applied++;
            } else if (e instanceof AioSecurityDroneEntity d && isOwnedDrone(d, sp, ownerUuid)) {
                d.setTarget(null);
                d.getNavigation().stop();
                d.setFlightMode(AioSecurityDroneEntity.FLIGHT_HOVER);
                applied++;
            } else if (e instanceof AioConstructorRobotEntity r && isOwnedRobot(r, sp, ownerUuid)) {
                r.setRunning(false);
                r.getNavigation().stop();
                applied++;
            }
        }
        if (applied > 0) {
            appendLog(level, "[Order: HOLD (" + applied + " units)]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.order_hold", applied)
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            appendLog(level, "[HOLD: No units in dimension]");
        }
        sendSync(sp, level, false, List.of(), false);
    }

    private void handleOrderGuard(ServerPlayer sp, ServerLevel level) {
        UUID ownerUuid = sp.getUUID();
        BlockPos anchor = sp.blockPosition();
        int applied = 0;
        int skippedUnchipped = 0;
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f && isOwnedMek(f, sp, ownerUuid)) {
                if (!f.hasCompletedMindChip()) {
                    skippedUnchipped++;
                    continue;
                }
                f.setGuardAnchor(anchor);
                f.setCommandMode(MekFollowerCommandMode.GUARD);
                applied++;
            } else if (e instanceof AioSecurityDroneEntity d && isOwnedDrone(d, sp, ownerUuid)) {
                d.setHomeAnchor(anchor);
                d.setFlightMode(AioSecurityDroneEntity.FLIGHT_PATROL);
                applied++;
            } else if (e instanceof AioConstructorRobotEntity r && isOwnedRobot(r, sp, ownerUuid)) {
                r.setRunning(true);
                applied++;
            }
        }
        if (skippedUnchipped > 0 && applied == 0) {
            appendLog(level, "[GUARD blocked: Mind Chip <100%]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek.mind_chip_required")
                    .withStyle(ChatFormatting.RED));
        } else if (applied > 0) {
            appendLog(level, "[Order: GUARD AREA (" + applied + ")]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.order_guard", applied)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            appendLog(level, "[GUARD: No units in dimension]");
        }
        sendSync(sp, level, false, List.of(), false);
    }

    private void handleOrderCharge(ServerPlayer sp, ServerLevel level) {
        UUID ownerUuid = sp.getUUID();
        int applied = 0;
        int noPad = 0;
        int skippedUnchipped = 0;

        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f && isOwnedMek(f, sp, ownerUuid)) {
                if (!f.hasCompletedMindChip()) {
                    skippedUnchipped++;
                    continue;
                }
                if (f.tryReturnToChargePad(level)) {
                    applied++;
                } else {
                    noPad++;
                }
            } else if (e instanceof AioSecurityDroneEntity d && isOwnedDrone(d, sp, ownerUuid)) {
                if (d.returnToChargePadCommand(level)) {
                    applied++;
                } else {
                    noPad++;
                }
            } else if (e instanceof AioConstructorRobotEntity r && isOwnedRobot(r, sp, ownerUuid)) {
                if (r.tryReturnToChargePad(level)) {
                    applied++;
                } else {
                    noPad++;
                }
            }
        }

        if (applied > 0) {
            appendLog(level, "[Order: CHARGE PAD (" + applied + ")]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.order_charge", applied)
                    .withStyle(ChatFormatting.GREEN));
            if (noPad > 0) {
                appendLog(level, "[" + noPad + " unit(s): No pad in range]");
            }
        } else if (noPad > 0) {
            appendLog(level, "[No Charge Pad in range]");
            sp.sendSystemMessage(Component.translatable("message.aioterminalmod.tactical_tablet.no_charge_pad")
                    .withStyle(ChatFormatting.RED));
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.tactical_tablet.no_charge_pad")
                    .withStyle(ChatFormatting.RED));
        } else if (skippedUnchipped > 0) {
            appendLog(level, "[CHARGE blocked: Mind Chip <100%]");
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek.mind_chip_required")
                    .withStyle(ChatFormatting.RED));
        } else {
            appendLog(level, "[CHARGE: No units in dimension]");
        }
        sendSync(sp, level, false, List.of(), false);
    }

    private void handleSetFormation(ServerPlayer sp, ServerLevel level, int formationIndex) {
        SquadFormation next = SquadFormation.byIndex(formationIndex);
        MekSquadManager.SquadData squad = MekSquadManager.getSquadData(sp).withFormation(next);
        MekSquadManager.setSquadData(sp, squad);

        List<MekFollowerEntity> owned = MekSquadManager.getOwnedFollowers(level, sp.getUUID());
        List<BlockPos> previews = new ArrayList<>();
        for (Vec3 v : MekSquadManager.previewFormationPositions(level, sp, squad, Math.max(4, owned.size()))) {
            previews.add(BlockPos.containing(v.x, v.y, v.z));
        }
        appendLog(level, "[Formation: " + next.getShortLabel() + "]");
        sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.squad.formation_cycled",
                next.getDisplayName()).withStyle(ChatFormatting.AQUA));
        sendSync(sp, level, true, previews, false);
    }

    private void handleCycleCamSlot(ServerPlayer sp, ServerLevel level, int slotIdx, int dir) {
        int slot = Mth.clamp(slotIdx, 0, 3);
        List<DiscoveredUnit> units = discoverOwnedUnits(sp, level);
        if (units.isEmpty()) {
            camSlots[slot] = TacticalTabletSyncPayload.ZERO_UUID;
            sendSync(sp, level, false, List.of(), false);
            return;
        }
        int step = dir < 0 ? -1 : 1;
        int curIdx = -1;
        for (int i = 0; i < units.size(); i++) {
            if (units.get(i).entity.getUUID().equals(camSlots[slot])) {
                curIdx = i;
                break;
            }
        }
        int nextIdx = curIdx < 0 ? 0 : Math.floorMod(curIdx + step, units.size());
        DiscoveredUnit chosen = units.get(nextIdx);
        camSlots[slot] = chosen.entity.getUUID();
        appendLog(level, "[CAM-0" + (slot + 1) + " -> " + chosen.callsign + "]");
        sendSync(sp, level, false, List.of(), true);
    }

    private void handlePinUnitToCam(ServerPlayer sp, ServerLevel level, UUID targetUuid, int preferredSlot) {
        if (isZero(targetUuid)) {
            sendSync(sp, level, false, List.of(), false);
            return;
        }
        List<DiscoveredUnit> units = discoverOwnedUnits(sp, level);
        DiscoveredUnit match = null;
        for (DiscoveredUnit du : units) {
            if (targetUuid.equals(du.entity.getUUID())) {
                match = du;
                break;
            }
        }
        if (match == null) {
            sendSync(sp, level, false, List.of(), false);
            return;
        }
        // If already assigned to a slot, keep it; otherwise place into preferredSlot (or first empty / slot 0)
        for (int i = 0; i < 4; i++) {
            if (targetUuid.equals(camSlots[i])) {
                sendSync(sp, level, false, List.of(), true);
                return;
            }
        }
        int dest = (preferredSlot >= 0 && preferredSlot < 4) ? preferredSlot : -1;
        if (dest < 0) {
            for (int i = 0; i < 4; i++) {
                if (isZero(camSlots[i])) {
                    dest = i;
                    break;
                }
            }
        }
        if (dest < 0) dest = 0;
        camSlots[dest] = targetUuid;
        appendLog(level, "[CAM-0" + (dest + 1) + " locked: " + match.callsign + "]");
        sendSync(sp, level, false, List.of(), true);
    }

    private void sendSync(ServerPlayer sp, ServerLevel playerLevel, boolean showPreview,
                          List<BlockPos> previewSlots, boolean forceRemote) {
        ItemStack liveStack = findLiveTabletStack(sp);
        boolean creative = sp.getAbilities().instabuild;
        int storedFe = liveStack != null ? TacticalTabletItem.getStoredEnergy(liveStack) : 0;
        boolean hasPower = creative || storedFe > 0;

        List<DiscoveredUnit> discovered = discoverOwnedUnits(sp, playerLevel);
        Map<UUID, DiscoveredUnit> byUuid = new HashMap<>(discovered.size());
        for (DiscoveredUnit du : discovered) {
            byUuid.put(du.entity.getUUID(), du);
            if (knownLinkedUnits.add(du.entity.getUUID())) {
                appendLog(playerLevel, "[" + du.callsign + " linked]");
            }
        }
        knownLinkedUnits.retainAll(byUuid.keySet());

        // Reconcile the 4 camera slots: clear offline units, auto-fill empty slots with unassigned active units
        Set<UUID> assigned = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            if (!isZero(camSlots[i]) && byUuid.containsKey(camSlots[i]) && assigned.add(camSlots[i])) {
                continue;
            }
            camSlots[i] = TacticalTabletSyncPayload.ZERO_UUID;
        }
        for (int i = 0; i < 4; i++) {
            if (isZero(camSlots[i])) {
                for (DiscoveredUnit du : discovered) {
                    if (assigned.add(du.entity.getUUID())) {
                        camSlots[i] = du.entity.getUUID();
                        break;
                    }
                }
            }
        }

        MinecraftServer server = playerLevel.getServer();
        int clientViewBlocks = Math.max(48, server.getPlayerList().getViewDistance() * 14);
        long gameTick = playerLevel.getGameTime();
        boolean remoteBudget = hasPower && (forceRemote || PipBandwidthGovernor.allowRemoteFrameSample(sp.getUUID(), gameTick));
        int remoteTargetSlot = Math.floorMod(remoteSampleCursor, 4);
        boolean sampledRemoteThisSync = false;

        // Build telemetry entries (with server-sampled remote pixels for off-chunk/cross-dim cam units)
        List<TacticalTabletSyncPayload.UnitTelemetry> unitPayloads = new ArrayList<>(discovered.size());
        int sumSignal = 0;
        int activeCount = 0;

        for (DiscoveredUnit du : discovered) {
            LivingEntity entity = du.entity;
            boolean sameDim = entity.level() == playerLevel;
            float dist = sameDim ? (float) entity.position().distanceTo(sp.position()) : 9999.0F;
            int sig = computeSignalStrength(hasPower, sameDim, dist);
            sumSignal += sig;
            activeCount++;

            int camSlotIdx = -1;
            for (int s = 0; s < 4; s++) {
                if (entity.getUUID().equals(camSlots[s])) {
                    camSlotIdx = s;
                    break;
                }
            }

            int rw = 0;
            int rh = 0;
            int[] rpix = new int[0];
            if (hasPower && camSlotIdx >= 0 && (!sameDim || dist > clientViewBlocks)
                    && remoteBudget && (forceRemote || (!sampledRemoteThisSync && camSlotIdx >= remoteTargetSlot))
                    && entity.level() instanceof ServerLevel targetSl) {
                rw = BodycamServerManager.REMOTE_FRAME_W;
                rh = BodycamServerManager.REMOTE_FRAME_H;
                rpix = BodycamServerManager.sampleRemoteServerFrame(targetSl, entity, BodycamVisionMode.STANDARD, 1);
                sampledRemoteThisSync = true;
                remoteSampleCursor = (camSlotIdx + 1) % 4;
            }

            unitPayloads.add(new TacticalTabletSyncPayload.UnitTelemetry(
                    du.kind,
                    du.callsign,
                    sameDim ? entity.getId() : -1,
                    entity.getUUID(),
                    entity.getDisplayName().getString(),
                    entity.level().dimension().identifier().getPath(),
                    sameDim,
                    entity.getX(), entity.getY(), entity.getZ(),
                    entity.getYHeadRot(), entity.getXRot(), entity.getEyeHeight(),
                    entity.getHealth(), entity.getMaxHealth(),
                    du.energy, du.maxEnergy,
                    du.statusLabel,
                    du.mindChipState,
                    dist,
                    sig,
                    rw, rh, rpix
            ));
        }

        if (remoteBudget && !sampledRemoteThisSync) {
            remoteSampleCursor = 0;
        }

        int overallSignal = !hasPower ? 0 : (activeCount > 0 ? Math.round((float) sumSignal / activeCount) : 100);
        boolean signalLinked = hasPower && activeCount > 0;
        int formationIdx = MekSquadManager.getSquadData(sp).formationIndex();
        String ownerName = sp.getName().getString();

        List<UUID> camList = List.of(camSlots[0], camSlots[1], camSlots[2], camSlots[3]);
        List<String> logCopy = new ArrayList<>(telemetryLog);

        PacketDistributor.sendToPlayer(sp, new TacticalTabletSyncPayload(
                creative ? TacticalTabletItem.MAX_ENERGY : storedFe,
                TacticalTabletItem.MAX_ENERGY,
                creative,
                overallSignal,
                signalLinked,
                ownerName,
                sp.blockPosition(),
                formationIdx,
                showPreview,
                previewSlots,
                camList,
                unitPayloads,
                logCopy
        ));
    }

    private record DiscoveredUnit(
            int kind,
            String callsign,
            LivingEntity entity,
            int energy,
            int maxEnergy,
            String statusLabel,
            int mindChipState,
            boolean sameDimension
    ) {}

    private List<DiscoveredUnit> discoverOwnedUnits(ServerPlayer sp, ServerLevel playerLevel) {
        UUID ownerUuid = sp.getUUID();
        MinecraftServer server = playerLevel.getServer();

        List<LivingEntity> raw = new ArrayList<>();
        for (ServerLevel sl : server.getAllLevels()) {
            for (Entity e : sl.getAllEntities()) {
                if (!e.isAlive()) continue;
                if (e instanceof AioSecurityDroneEntity d && isOwnedDrone(d, sp, ownerUuid)) {
                    raw.add(d);
                } else if (e instanceof AioConstructorRobotEntity r && isOwnedRobot(r, sp, ownerUuid)) {
                    raw.add(r);
                } else if (e instanceof MekFollowerEntity f && isOwnedMek(f, sp, ownerUuid)) {
                    raw.add(f);
                }
            }
        }

        // Deterministic ordering: same dimension first, then unit kind (SEC -> SCT -> REP -> RBT -> MEK), then UUID
        raw.sort(Comparator
                .comparing((LivingEntity e) -> e.level() != playerLevel)
                .thenComparingInt(TacticalTabletMenu::classifyKind)
                .thenComparing(Entity::getUUID));

        int[] counters = new int[5];
        List<DiscoveredUnit> result = new ArrayList<>(raw.size());
        for (LivingEntity e : raw) {
            int kind = classifyKind(e);
            counters[kind]++;
            String prefix = switch (kind) {
                case TacticalTabletSyncPayload.KIND_SCOUT_DRONE -> "SCT";
                case TacticalTabletSyncPayload.KIND_REPAIR_DRONE -> "REP";
                case TacticalTabletSyncPayload.KIND_CONSTRUCTOR_ROBOT -> "RBT";
                case TacticalTabletSyncPayload.KIND_MEK_FOLLOWER -> "MEK";
                default -> "SEC";
            };
            String callsign = String.format(Locale.US, "%s_%02d", prefix, counters[kind]);

            int energy = 0;
            int maxEnergy = 1;
            String statusLabel = "READY";
            int chipState = TacticalTabletSyncPayload.CHIP_NA;

            if (e instanceof AioSecurityDroneEntity d) {
                energy = d.getEnergy();
                maxEnergy = Math.max(1, d.getMaxEnergy());
                statusLabel = resolveDroneStatus(d);
            } else if (e instanceof AioConstructorRobotEntity r) {
                energy = r.getEnergy();
                maxEnergy = Math.max(1, r.getMaxEnergy());
                statusLabel = resolveRobotStatus(r);
            } else if (e instanceof MekFollowerEntity f) {
                energy = f.getEnergy();
                maxEnergy = Math.max(1, f.getMaxEnergy());
                chipState = f.hasCompletedMindChip()
                        ? TacticalTabletSyncPayload.CHIP_ONLINE
                        : TacticalTabletSyncPayload.CHIP_MISSING;
                statusLabel = resolveMekStatus(f);
            }

            result.add(new DiscoveredUnit(
                    kind, callsign, e, energy, maxEnergy, statusLabel, chipState, e.level() == playerLevel
            ));
        }
        return result;
    }

    private static int classifyKind(LivingEntity e) {
        if (e instanceof MekFollowerEntity) {
            return TacticalTabletSyncPayload.KIND_MEK_FOLLOWER;
        }
        if (e instanceof AioConstructorRobotEntity) {
            return TacticalTabletSyncPayload.KIND_CONSTRUCTOR_ROBOT;
        }
        if (e instanceof AioSecurityDroneEntity d) {
            if (d.getMode() == AioSecurityDroneEntity.MODE_REPAIR_ONLY
                    || (d.getMode() == AioSecurityDroneEntity.MODE_SENTRY_AND_REPAIR
                    && d.getStatus() == AioSecurityDroneEntity.STATUS_REPAIRING)) {
                return TacticalTabletSyncPayload.KIND_REPAIR_DRONE;
            }
            if (d.getMode() == AioSecurityDroneEntity.MODE_SENTRY_AND_REPAIR
                    && (d.getCustomPatrolMode() != AioSecurityDroneEntity.PATROL_ROUTE_NONE
                    || d.getFlightMode() == AioSecurityDroneEntity.FLIGHT_HOVER)) {
                return TacticalTabletSyncPayload.KIND_SCOUT_DRONE;
            }
            return TacticalTabletSyncPayload.KIND_SECURITY_DRONE;
        }
        return TacticalTabletSyncPayload.KIND_SECURITY_DRONE;
    }

    private static String resolveDroneStatus(AioSecurityDroneEntity d) {
        return switch (d.getStatus()) {
            case AioSecurityDroneEntity.STATUS_COMBAT -> "COMBAT";
            case AioSecurityDroneEntity.STATUS_REPAIRING -> "REPAIRING";
            case AioSecurityDroneEntity.STATUS_CHARGING -> "CHARGING";
            case AioSecurityDroneEntity.STATUS_LOW_BATTERY -> "RETURN PAD";
            case AioSecurityDroneEntity.STATUS_DEPLETED -> "DEPLETED";
            case AioSecurityDroneEntity.STATUS_NO_POWER_CELL -> "NO CELL";
            default -> switch (d.getFlightMode()) {
                case AioSecurityDroneEntity.FLIGHT_HOVER -> "HOVERING";
                case AioSecurityDroneEntity.FLIGHT_FOLLOW -> "FOLLOWING";
                case AioSecurityDroneEntity.FLIGHT_RETURN -> "RETURN PAD";
                default -> d.getMode() == AioSecurityDroneEntity.MODE_REPAIR_ONLY ? "REPAIR / READY" : "PATROL";
            };
        };
    }

    private static String resolveRobotStatus(AioConstructorRobotEntity r) {
        return switch (r.getStatus()) {
            case AioConstructorRobotEntity.STATUS_BUILDING -> "BUILDING";
            case AioConstructorRobotEntity.STATUS_RESTOCKING -> "RESTOCKING";
            case AioConstructorRobotEntity.STATUS_MISSING_ITEMS -> "NEEDS MATS";
            case AioConstructorRobotEntity.STATUS_CHARGING -> "CHARGING";
            case AioConstructorRobotEntity.STATUS_LOW_BATTERY, AioConstructorRobotEntity.STATUS_RETURNING -> "RETURN PAD";
            case AioConstructorRobotEntity.STATUS_DEPLETED -> "DEPLETED";
            case AioConstructorRobotEntity.STATUS_NO_POWER_CELL -> "NO CELL";
            default -> r.getCommandModeIndex() == 1 ? "ACTIVE" : "STANDBY";
        };
    }

    private static String resolveMekStatus(MekFollowerEntity f) {
        if (!f.hasCompletedMindChip()) {
            return "CHIP MISSING";
        }
        return switch (f.getCommandMode()) {
            case HOLD -> "HOLDING";
            case GUARD -> "GUARDING";
            case CHARGE -> f.getStatus() == MekFollowerEntity.STATUS_CHARGING ? "CHARGING" : "RETURN PAD";
            default -> "FOLLOWING";
        };
    }

    private static int computeSignalStrength(boolean hasPower, boolean sameDim, float dist) {
        if (!hasPower) return 0;
        if (!sameDim) return 72;
        if (dist <= 64.0F) return 100;
        if (dist <= 160.0F) return Math.round(100.0F - ((dist - 64.0F) / 96.0F) * 20.0F);
        if (dist <= 512.0F) return Math.round(80.0F - ((dist - 160.0F) / 352.0F) * 25.0F);
        return 55;
    }

    private static boolean isOwnedMek(MekFollowerEntity f, ServerPlayer sp, UUID ownerUuid) {
        return NetworkSecurityHelper.isOp(sp) || ownerUuid.equals(f.getOwnerUUID());
    }

    private static boolean isOwnedDrone(AioSecurityDroneEntity d, ServerPlayer sp, UUID ownerUuid) {
        return NetworkSecurityHelper.isOp(sp) || ownerUuid.equals(d.getOwnerUUID()) || d.canAccess(sp);
    }

    private static boolean isOwnedRobot(AioConstructorRobotEntity r, ServerPlayer sp, UUID ownerUuid) {
        return NetworkSecurityHelper.isOp(sp) || ownerUuid.equals(r.getOwnerUUID());
    }

    private static boolean isZero(@Nullable UUID u) {
        return u == null || (u.getMostSignificantBits() == 0L && u.getLeastSignificantBits() == 0L);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player instanceof ServerPlayer sp) {
            return findLiveTabletStack(sp) != null;
        }
        return true;
    }
}
