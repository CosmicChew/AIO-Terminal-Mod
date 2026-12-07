package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.RobotBlueprintHelper;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * C2S payload for managing {@link AioConstructorRobotEntity} Task List, Start/Pause/Recall,
 * and requesting live Item List manifest sync.
 */
public record ConstructorRobotActionPayload(
        int entityId,
        int action,
        int arg0,
        int arg1,
        BlockPos pos,
        Direction facing
) implements CustomPacketPayload {

    public static final int ACTION_SYNC = 0;
    public static final int ACTION_ADD_TASK = 1;
    public static final int ACTION_REMOVE_TASK = 2;
    public static final int ACTION_MOVE_UP = 3;
    public static final int ACTION_MOVE_DOWN = 4;
    public static final int ACTION_START = 5;
    public static final int ACTION_PAUSE = 6;
    public static final int ACTION_RECALL = 7;
    public static final int ACTION_TOGGLE_AUTO_HOLO = 8;
    public static final int ACTION_RESTOCK_NOW = 9;
    public static final int ACTION_RETURN_TO_CHARGE_PAD = 10;
    public static final int ACTION_CLEAR_TASKS = 11;
    public static final int ACTION_SET_TARGET_POS = 12;
    public static final int ACTION_CRAFT_MISSING = 13;

    public static final Type<ConstructorRobotActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "constructor_robot_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConstructorRobotActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ConstructorRobotActionPayload::entityId,
            ByteBufCodecs.VAR_INT, ConstructorRobotActionPayload::action,
            ByteBufCodecs.VAR_INT, ConstructorRobotActionPayload::arg0,
            ByteBufCodecs.VAR_INT, ConstructorRobotActionPayload::arg1,
            BlockPos.STREAM_CODEC, ConstructorRobotActionPayload::pos,
            Direction.STREAM_CODEC, ConstructorRobotActionPayload::facing,
            ConstructorRobotActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConstructorRobotActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel serverLevel)) return;
            if (!(sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.ConstructorRobotMenu menu)
                    || menu.getEntityId() != payload.entityId()) {
                return;
            }
            Entity ent = serverLevel.getEntity(payload.entityId());
            if (!(ent instanceof AioConstructorRobotEntity robot)) return;
            if (robot.distanceToSqr(sp) > 64.0) return;
            if (robot.getOwnerUUID() != null && !robot.getOwnerUUID().equals(sp.getUUID()) && !sp.getAbilities().instabuild) {
                return;
            }

            var tasks = robot.getTasks();
            switch (payload.action()) {
                case ACTION_ADD_TASK -> {
                    int type = Math.clamp(payload.arg0(), 0, 4);
                    if (type == 2) {
                        ItemStack bpItem = robot.getInstalledBlueprint();
                        var bp = !bpItem.isEmpty()
                                ? bpItem.get(com.cosmicchew.terminalmod.init.ModDataComponents.STRUCTURE_BLUEPRINT.get())
                                : null;
                        if (bp == null) {
                            ItemStack handItem = com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(sp.getMainHandItem())
                                    ? sp.getMainHandItem()
                                    : sp.getOffhandItem();
                            bp = handItem.get(com.cosmicchew.terminalmod.init.ModDataComponents.STRUCTURE_BLUEPRINT.get());
                        }
                        if (bp != null) {
                            int maxDim = Math.max(bp.dimensions().getX(), Math.max(bp.dimensions().getY(), bp.dimensions().getZ()));
                            tasks.add(new ConstructorRobotData.RobotBuildTask(2, maxDim, payload.pos(), payload.facing(), true, Optional.of(bp)));
                        } else {
                            ItemStack sbpStack = (bpItem.getItem() instanceof com.cosmicchew.terminalmod.item.StructureBlueprintItem)
                                    ? bpItem
                                    : (sp.getMainHandItem().getItem() instanceof com.cosmicchew.terminalmod.item.StructureBlueprintItem
                                    ? sp.getMainHandItem() : sp.getOffhandItem());
                            if (sbpStack.getItem() instanceof com.cosmicchew.terminalmod.item.StructureBlueprintItem sbp) {
                                int stType = sbp.getStructureType();
                                int minS = (stType == com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE) ? 5 : 3;
                                int sz = Math.clamp(payload.arg1() > 0 ? payload.arg1() : sbp.getDefaultSize(), minS, 18);
                                tasks.add(new ConstructorRobotData.RobotBuildTask(stType, sz, payload.pos(), payload.facing(), true));
                            }
                        }
                    } else if (type == 3) {
                        tasks.add(new ConstructorRobotData.RobotBuildTask(3, 11, payload.pos(), payload.facing(), true));
                    } else {
                        int minSize = (type == com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE) ? 5 : 3;
                        int size = Math.clamp(payload.arg1(), minSize, 18);
                        tasks.add(new ConstructorRobotData.RobotBuildTask(type, size, payload.pos(), payload.facing(), true));
                    }
                }
                case ACTION_REMOVE_TASK -> {
                    int idx = payload.arg0();
                    if (idx >= 0 && idx < tasks.size()) tasks.remove(idx);
                }
                case ACTION_MOVE_UP -> {
                    int idx = payload.arg0();
                    if (idx > 0 && idx < tasks.size()) Collections.swap(tasks, idx, idx - 1);
                }
                case ACTION_MOVE_DOWN -> {
                    int idx = payload.arg0();
                    if (idx >= 0 && idx < tasks.size() - 1) Collections.swap(tasks, idx, idx + 1);
                }
                case ACTION_START -> robot.setRunning(true);
                case ACTION_PAUSE -> robot.setRunning(false);
                case ACTION_RECALL -> {
                    robot.recallToPlayer(sp);
                    return;
                }
                case ACTION_TOGGLE_AUTO_HOLO -> robot.setAutoDetectHolograms(!robot.isAutoDetectHolograms());
                case ACTION_RESTOCK_NOW -> {
                    int pulled = robot.restockNow(serverLevel);
                    if (pulled < 0) {
                        sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.restock_no_terminal")
                                .withStyle(net.minecraft.ChatFormatting.RED));
                    } else if (pulled > 0) {
                        sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.restocked", pulled)
                                .withStyle(net.minecraft.ChatFormatting.GREEN));
                    } else {
                        sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.restock_none")
                                .withStyle(net.minecraft.ChatFormatting.YELLOW));
                    }
                }
                case ACTION_RETURN_TO_CHARGE_PAD -> robot.returnToChargePad(serverLevel);
                case ACTION_CLEAR_TASKS -> robot.clearAllTasks();
                case ACTION_SET_TARGET_POS -> {
                    if (!tasks.isEmpty()) {
                        tasks.set(0, tasks.get(0).withOrigin(payload.pos()));
                        robot.resetTaskProgressForRelocation();
                    }
                }
                case ACTION_CRAFT_MISSING -> handleCraftMissing(sp, serverLevel, robot);
                default -> {}
            }

            for (ServerPlayer watcher : serverLevel.players()) {
                if (watcher.containerMenu instanceof com.cosmicchew.terminalmod.menu.ConstructorRobotMenu m
                        && m.getEntityId() == robot.getId()) {
                    sendSync(watcher, serverLevel, robot);
                }
            }
        });
    }

    private static void handleCraftMissing(ServerPlayer sp, ServerLevel level, AioConstructorRobotEntity robot) {
        if (robot.getTasks().isEmpty()) return;
        BlockPos termPos = robot.getLinkedTerminalPos();
        if (termPos == null || !robot.isSameDimension(level) || !level.isLoaded(termPos)
                || !(level.getBlockEntity(termPos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity terminal)) {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.craft_no_terminal")
                    .withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        if (!terminal.hasPower() || !terminal.hasUpgrade(com.cosmicchew.terminalmod.item.UpgradeType.AUTOCRAFTING)) {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.craft_no_upgrade")
                    .withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        var plan = RobotBlueprintHelper.buildPlan(robot.getTasks().get(0));
        Map<Item, Integer> req = new java.util.LinkedHashMap<>();
        for (var step : plan) {
            if (!level.isLoaded(step.pos())) continue;
            if (level.getBlockState(step.pos()).is(step.state().getBlock())) continue;
            Item it = step.state().getBlock().asItem();
            if (it != net.minecraft.world.item.Items.AIR) {
                req.merge(it, 1, Integer::sum);
            }
        }
        int jobsDone = 0;
        int totalCrafted = 0;
        int missingTypes = 0;
        int noPatternTypes = 0;
        for (var entry : req.entrySet()) {
            Item item = entry.getKey();
            int missing = entry.getValue() - (robot.countCargoItem(item) + robot.countInLinkedTerminal(level, item));
            if (missing <= 0) continue;
            missingTypes++;
            int crafted = com.cosmicchew.terminalmod.autocraft.AutocraftEngine.executeBatchCraftForRobot(
                    level, terminal, robot, item, missing);
            if (crafted > 0) {
                jobsDone++;
                totalCrafted += crafted;
            } else if (crafted < 0) {
                noPatternTypes++;
            }
        }
        if (totalCrafted > 0) {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                            "aioterminalmod.message.robot.crafted_missing", totalCrafted, jobsDone)
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
        } else if (missingTypes == 0) {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.craft_none_missing")
                    .withStyle(net.minecraft.ChatFormatting.AQUA));
        } else if (noPatternTypes >= missingTypes) {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.craft_no_patterns")
                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
        } else {
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("aioterminalmod.message.robot.craft_missing_ingredients")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    public static void sendSync(ServerPlayer sp, ServerLevel level, AioConstructorRobotEntity robot) {
        BlockPos termPos = robot.getLinkedTerminalPos();
        boolean autocraftReady = false;
        boolean hasSmelter = false;
        if (termPos != null && robot.isSameDimension(level) && level.isLoaded(termPos)
                && level.getBlockEntity(termPos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity terminal) {
            autocraftReady = terminal.hasPower()
                    && terminal.hasUpgrade(com.cosmicchew.terminalmod.item.UpgradeType.AUTOCRAFTING);
            hasSmelter = terminal.hasUpgrade(com.cosmicchew.terminalmod.item.UpgradeType.SMELTER);
        }
        List<ConstructorRobotSyncPayload.ManifestEntry> manifest = new ArrayList<>();
        if (!robot.getTasks().isEmpty()) {
            var plan = RobotBlueprintHelper.buildPlan(robot.getTasks().get(0));
            Map<Item, Integer> req = new java.util.LinkedHashMap<>();
            for (var step : plan) {
                if (!level.isLoaded(step.pos())) continue;
                var existing = level.getBlockState(step.pos());
                if (existing.is(step.state().getBlock())) continue;
                Item it = step.state().getBlock().asItem();
                if (it != net.minecraft.world.item.Items.AIR) {
                    req.merge(it, 1, Integer::sum);
                }
            }
            var recipeManager = level.getServer().getRecipeManager();
            for (var entry : req.entrySet()) {
                Item item = entry.getKey();
                int required = entry.getValue();
                int inCargo = robot.countCargoItem(item);
                int inTerm = robot.countInLinkedTerminal(level, item);
                boolean craftable = autocraftReady && com.cosmicchew.terminalmod.autocraft.AutocraftEngine
                        .hasAutocraftRecipe(recipeManager, item, hasSmelter);
                manifest.add(new ConstructorRobotSyncPayload.ManifestEntry(
                        new ItemStack(item), required, inCargo, inTerm, craftable));
            }
        }
        PacketDistributor.sendToPlayer(sp, new ConstructorRobotSyncPayload(
                robot.getId(),
                robot.getEnergy(),
                robot.getMaxEnergy(),
                robot.getCellTierIndex(),
                robot.getStatus(),
                robot.isRunning(),
                robot.getTaskProgressIndex(),
                robot.getTaskTotalSteps(),
                Optional.ofNullable(robot.getLinkedTerminalPos()),
                autocraftReady,
                robot.getMissingItemName(),
                List.copyOf(robot.getTasks()),
                manifest
        ));
    }
}
