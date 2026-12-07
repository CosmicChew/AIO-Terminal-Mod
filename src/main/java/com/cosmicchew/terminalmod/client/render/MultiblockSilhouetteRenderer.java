package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.multiblock.IMultiblockPreviewProvider;
import com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry;
import com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified client-side 3D placement silhouette & diagnostic renderer for all
 * {@link IMultiblockPreviewProvider} multiblock controllers (Nuclear Reactor,
 * Industrial Steam Turbine, Power Bank, and AIO Orbital Space Elevator).
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class MultiblockSilhouetteRenderer {
    public enum BlueprintType { NUCLEAR_REACTOR, POWER_BANK, SPACE_ELEVATOR, STEAM_TURBINE }

    private static final int[] SIZE_STEPS = {3, 5, 7, 9, 11, 13, 15, 17, 18};
    private static int sizeStepIndex = 1; // Default 5x5x5

    private static BlueprintType pinnedType = BlueprintType.NUCLEAR_REACTOR;
    private static BlockPos pinnedPortPos = null;
    private static Direction pinnedFace = Direction.NORTH;
    private static Direction pinnedFacing = Direction.SOUTH;
    private static BlockPos pinnedAnchorMin = null;
    private static BlockPos lastFreeAnchorClickPos = null;
    private static long pinnedUntilGameTime = 0L;

    private record DiagnosticHighlight(BlockPos pos, boolean invalidInterior) {}
    private static final List<DiagnosticHighlight> diagnosticHighlights = new ArrayList<>();
    private static long diagnosticUntilGameTime = 0L;

    private MultiblockSilhouetteRenderer() {}

    public static BlueprintType blueprintTypeFromStructureId(int structureType) {
        return switch (structureType) {
            case MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK -> BlueprintType.POWER_BANK;
            case MultiblockBlueprintRegistry.STRUCTURE_SPACE_ELEVATOR -> BlueprintType.SPACE_ELEVATOR;
            case MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE -> BlueprintType.STEAM_TURBINE;
            default -> BlueprintType.NUCLEAR_REACTOR;
        };
    }

    /**
     * Unified controller toggle entry point driven by {@link IMultiblockPreviewProvider}.
     */
    public static boolean toggleForController(Level level, BlockPos pos, BlockState state, Direction fallbackFace) {
        if (level == null || pos == null || state == null) return false;
        if (state.getBlock() instanceof IMultiblockPreviewProvider provider) {
            if (provider.isPreviewFormed(state, level, pos)) {
                clearPinned();
                return false;
            }
            BlueprintType type = blueprintTypeFromStructureId(provider.getBlueprintStructureType());
            Direction facing = provider.getPreviewFacing(state);
            Direction effectiveFace = (facing != null && facing.getAxis().isHorizontal()) ? facing : fallbackFace;
            if (type == BlueprintType.SPACE_ELEVATOR) {
                if (pinnedPortPos != null && pinnedPortPos.equals(pos) && pinnedType == BlueprintType.SPACE_ELEVATOR) {
                    clearPinned();
                    return false;
                }
                showSpaceElevatorGuideAt(level, pos, effectiveFace);
                return true;
            }
            return toggleAutoGuideAt(level, pos, effectiveFace, type);
        }
        return false;
    }

    public static int getSelectedSize() {
        return SIZE_STEPS[sizeStepIndex];
    }

    public static void showGuideAt(Level level, BlockPos portPos) {
        showGuideAt(level, portPos, Direction.NORTH);
    }

    public static void showGuideAt(Level level, BlockPos portPos, Direction clickedFace) {
        showGuideAt(level, portPos, clickedFace, BlueprintType.NUCLEAR_REACTOR);
    }

    public static void showGuideAt(Level level, BlockPos portPos, Direction clickedFace, BlueprintType type) {
        if (level == null || portPos == null) return;
        if (type == BlueprintType.STEAM_TURBINE && sizeStepIndex < 1) {
            sizeStepIndex = 1;
        }
        pinnedType = type;
        pinnedPortPos = portPos.immutable();
        pinnedFace = (clickedFace != null) ? clickedFace : Direction.NORTH;
        pinnedFacing = (clickedFace != null && clickedFace.getAxis().isHorizontal()) ? clickedFace : Direction.SOUTH;
        pinnedAnchorMin = computePinnedAnchorMin(level, pinnedPortPos, pinnedFace, getSelectedSize());
        pinnedUntilGameTime = level.getGameTime() + 600L; // 30 seconds
    }

    public static void showSnappedGuideAt(
            Level level,
            BlockPos anchorMin,
            int detectedSize,
            BlockPos controllerOrPortPos,
            Direction facing,
            BlueprintType type
    ) {
        if (level == null || anchorMin == null || controllerOrPortPos == null) return;
        int bestIdx = SIZE_STEPS.length - 1;
        for (int i = 0; i < SIZE_STEPS.length; i++) {
            if (SIZE_STEPS[i] >= detectedSize) {
                bestIdx = i;
                break;
            }
        }
        if (type == BlueprintType.STEAM_TURBINE && bestIdx < 1) {
            bestIdx = 1;
        }
        sizeStepIndex = bestIdx;
        pinnedType = type;
        pinnedPortPos = controllerOrPortPos.immutable();
        pinnedFace = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        pinnedFacing = pinnedFace;
        pinnedAnchorMin = anchorMin.immutable();
        pinnedUntilGameTime = level.getGameTime() + 600L; // 30 seconds
    }

    public static boolean toggleGuideAt(Level level, BlockPos portPos, Direction clickedFace, BlueprintType type) {
        if (level == null || portPos == null) return false;
        if (pinnedPortPos != null && pinnedPortPos.equals(portPos) && pinnedType == type) {
            clearPinned();
            return false;
        }
        showGuideAt(level, portPos, clickedFace, type);
        return true;
    }

    /**
     * Scans the connected shell around {@code clickedPos} using 3D BFS. If a connected
     * partial/complete shell (>= 3 blocks) is found, snaps the silhouette directly onto its
     * detected {@code minPos} and size; otherwise anchors centered on the connected Controller
     * (or {@code clickedPos} if standalone).
     */
    public static boolean toggleAutoGuideAt(Level level, BlockPos clickedPos, Direction clickedFace, BlueprintType type) {
        if (level == null || clickedPos == null) return false;
        if (type == BlueprintType.SPACE_ELEVATOR) {
            return toggleGuideAt(level, clickedPos, clickedFace, type);
        }
        boolean isPowerBank = (type == BlueprintType.POWER_BANK);
        boolean isTurbine = (type == BlueprintType.STEAM_TURBINE);
        int maxOuter = isPowerBank
                ? com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock.MAX_SIZE
                : (isTurbine ? com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock.MAX_SIZE : NuclearReactorMultiblock.MAX_SIZE);
        java.util.function.Predicate<BlockState> shellPred = isPowerBank
                ? com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock::isShellBlock
                : (isTurbine ? com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock::isShellBlock : NuclearReactorMultiblock::isShellBlock);
        java.util.function.Predicate<BlockState> ctrlPred = isPowerBank
                ? st -> st.getBlock() instanceof com.cosmicchew.terminalmod.block.PowerBankBlock
                : (isTurbine ? st -> st.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock
                : st -> st.getBlock() instanceof com.cosmicchew.terminalmod.block.NuclearReactorBlock);

        BlockPos controllerPos = com.cosmicchew.terminalmod.block.multiblock.MultiblockHelper
                .findConnectedController(level, clickedPos, maxOuter, shellPred, ctrlPred);
        BlockPos anchorRef = (controllerPos != null) ? controllerPos : clickedPos;

        if (pinnedPortPos != null && (pinnedPortPos.equals(clickedPos) || pinnedPortPos.equals(anchorRef)) && pinnedType == type) {
            clearPinned();
            return false;
        }

        var bounds = com.cosmicchew.terminalmod.block.multiblock.MultiblockHelper
                .scanConnectedShell(level, clickedPos, maxOuter, shellPred);
        if (bounds.maxSpan() >= 3) {
            showSnappedGuideAt(level, bounds.minPos(), bounds.maxSpan(), anchorRef, clickedFace, type);
        } else {
            showGuideAt(level, anchorRef, clickedFace, type);
        }
        return true;
    }

    public static void showSpaceElevatorGuideAt(Level level, BlockPos controllerPos, Direction facing) {
        if (level == null || controllerPos == null) return;
        if (pinnedPortPos != null && pinnedPortPos.equals(controllerPos) && pinnedType == BlueprintType.SPACE_ELEVATOR) {
            clearPinned();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.sendOverlayMessage(Component.literal("Space Elevator build silhouette hidden.")
                        .withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        pinnedType = BlueprintType.SPACE_ELEVATOR;
        pinnedPortPos = controllerPos.immutable();
        pinnedFacing = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        pinnedAnchorMin = pinnedPortPos;
        pinnedUntilGameTime = level.getGameTime() + 2400L; // 120 seconds or until formed/toggled
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.literal("Space Elevator 11x11x9 silhouette projected (" + pinnedFacing.getName() + ").")
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    public static void clearPinned() {
        pinnedPortPos = null;
        pinnedAnchorMin = null;
        lastFreeAnchorClickPos = null;
        pinnedFacing = Direction.SOUTH;
        pinnedUntilGameTime = 0L;
    }

    @org.jetbrains.annotations.Nullable
    private static BlueprintType getHeldStructureBlueprintType(Player player) {
        if (player == null) return null;
        for (ItemStack hand : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (hand.getItem() instanceof com.cosmicchew.terminalmod.item.StructureBlueprintItem sbp) {
                return blueprintTypeFromStructureId(sbp.getStructureType());
            }
        }
        return null;
    }

    private static BlockPos computeAnchoredMinFromClick(BlockPos hitPos, Direction face, Direction playerDir, int size) {
        int half = size / 2;
        BlockPos start = hitPos.relative(face);
        if (face == Direction.UP) {
            return new BlockPos(start.getX() - half + playerDir.getStepX() * half, start.getY(), start.getZ() - half + playerDir.getStepZ() * half);
        }
        if (face == Direction.DOWN) {
            return new BlockPos(start.getX() - half + playerDir.getStepX() * half, start.getY() - (size - 1), start.getZ() - half + playerDir.getStepZ() * half);
        }
        int minX = (face.getAxis() == Direction.Axis.X)
                ? (face.getStepX() > 0 ? start.getX() : start.getX() - (size - 1))
                : start.getX() - half;
        int minZ = (face.getAxis() == Direction.Axis.Z)
                ? (face.getStepZ() > 0 ? start.getZ() : start.getZ() - (size - 1))
                : start.getZ() - half;
        return new BlockPos(minX, start.getY(), minZ);
    }

    private static void cycleBlueprintSize(Player player, BlueprintType type) {
        int minIdx = (type == BlueprintType.STEAM_TURBINE) ? 1 : 0;
        sizeStepIndex = (sizeStepIndex + 1 >= SIZE_STEPS.length) ? minIdx : Math.max(minIdx, sizeStepIndex + 1);
        int size = getSelectedSize();
        if (pinnedAnchorMin != null && pinnedPortPos == null && lastFreeAnchorClickPos != null && pinnedType == type) {
            pinnedAnchorMin = computeAnchoredMinFromClick(lastFreeAnchorClickPos, pinnedFace, player.getDirection(), size);
        }
        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.reactor.silhouette_size", size, size, size)
                .withStyle(ChatFormatting.AQUA));
    }

    public static void handleStructureBlueprintUseOnBlock(
            com.cosmicchew.terminalmod.item.StructureBlueprintItem item,
            Level level, BlockPos clickedPos, Direction face, Player player, boolean shift) {
        if (level == null || clickedPos == null || player == null) return;
        BlueprintType type = blueprintTypeFromStructureId(item.getStructureType());
        if (shift) {
            cycleBlueprintSize(player, type);
            return;
        }
        if (pinnedPortPos == null && pinnedAnchorMin != null && pinnedType == type && clickedPos.equals(lastFreeAnchorClickPos)) {
            clearPinned();
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.structure_blueprint.cleared")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (type == BlueprintType.STEAM_TURBINE && sizeStepIndex < 1) {
            sizeStepIndex = 1;
        }
        int size = getSelectedSize();
        pinnedType = type;
        pinnedPortPos = null;
        pinnedFace = (face != null) ? face : Direction.UP;
        pinnedFacing = player.getDirection().getOpposite();
        pinnedAnchorMin = computeAnchoredMinFromClick(clickedPos, pinnedFace, player.getDirection(), size);
        lastFreeAnchorClickPos = clickedPos.immutable();
        pinnedUntilGameTime = level.getGameTime() + 1200L; // 60 seconds
        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.structure_blueprint.projected", size, size, size)
                .withStyle(ChatFormatting.AQUA));
    }

    public static void handleStructureBlueprintUseInAir(
            com.cosmicchew.terminalmod.item.StructureBlueprintItem item,
            Level level, Player player, boolean shift) {
        if (level == null || player == null || !shift) return;
        BlueprintType type = blueprintTypeFromStructureId(item.getStructureType());
        if (pinnedAnchorMin != null) {
            clearPinned();
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.structure_blueprint.cleared")
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            cycleBlueprintSize(player, type);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearPinned();
            diagnosticHighlights.clear();
            diagnosticUntilGameTime = 0L;
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        clearPinned();
        diagnosticHighlights.clear();
        diagnosticUntilGameTime = 0L;
    }

    public static void onDiagnosticResult(ReactorDiagnosticPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        diagnosticHighlights.clear();
        List<BlockPos> positions = payload.positions();
        List<Boolean> flags = payload.invalidInteriorFlags();
        for (int i = 0; i < positions.size(); i++) {
            boolean interior = i < flags.size() && flags.get(i);
            diagnosticHighlights.add(new DiagnosticHighlight(positions.get(i), interior));
        }
        diagnosticUntilGameTime = mc.level.getGameTime() + 200L; // 10 seconds
    }

    private static BlockPos computePinnedAnchorMin(Level level, BlockPos portPos, Direction clickedFace, int size) {
        int half = size / 2;
        if (clickedFace == Direction.UP) {
            return portPos.offset(-half, -(size - 1), -half);
        }
        if (clickedFace == Direction.DOWN) {
            return portPos.offset(-half, 0, -half);
        }
        boolean isPort = false;
        if (level != null) {
            BlockState state = level.getBlockState(portPos);
            isPort = state.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorPortBlock
                    || state.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorSteamPortBlock
                    || state.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbinePortBlock
                    || state.is(ModBlocks.POWER_BANK_PORT.get());
        }
        // For size >= 5, the blueprint places the port at (mid - 1) rather than (mid),
        // so shift by -(mid - 1) along the port's lateral axis when clicking a Port block.
        int lateralOffset = (isPort && size >= 5) ? (half - 1) : half;
        // Extend inward opposite the clicked horizontal face
        Direction inward = clickedFace.getOpposite();
        int minX = switch (inward.getAxis()) {
            case X -> inward.getStepX() > 0 ? portPos.getX() : portPos.getX() - (size - 1);
            default -> portPos.getX() - lateralOffset;
        };
        int minZ = switch (inward.getAxis()) {
            case Z -> inward.getStepZ() > 0 ? portPos.getZ() : portPos.getZ() - (size - 1);
            default -> portPos.getZ() - lateralOffset;
        };
        return new BlockPos(minX, portPos.getY() - 1, minZ);
    }

    private static boolean isHoldingReactorPort(Player player) {
        if (player == null) return false;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.REACTOR_PORT_ITEM.get()) || off.is(ModItems.REACTOR_PORT_ITEM.get())
                || main.is(ModItems.REACTOR_STEAM_PORT_ITEM.get()) || off.is(ModItems.REACTOR_STEAM_PORT_ITEM.get());
    }

    private static boolean isHoldingSteamTurbinePort(Player player) {
        if (player == null) return false;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.STEAM_TURBINE_PORT_ITEM.get()) || off.is(ModItems.STEAM_TURBINE_PORT_ITEM.get())
                || main.is(ModItems.STEAM_TURBINE_CONTROLLER_ITEM.get()) || off.is(ModItems.STEAM_TURBINE_CONTROLLER_ITEM.get());
    }

    private static boolean isHoldingPowerBankPort(Player player) {
        if (player == null) return false;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.POWER_BANK_PORT_ITEM.get()) || off.is(ModItems.POWER_BANK_PORT_ITEM.get());
    }

    private static boolean isHoldingSpaceElevator(Player player) {
        if (player == null) return false;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(ModItems.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER_ITEM.get())
                || off.is(ModItems.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER_ITEM.get())
                || main.is(ModItems.AIO_ELEVATOR_INPUT_PORT_ITEM.get())
                || off.is(ModItems.AIO_ELEVATOR_INPUT_PORT_ITEM.get());
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null || !player.isShiftKeyDown()) return;
        BlueprintType heldBpType = getHeldStructureBlueprintType(player);
        if (!isHoldingReactorPort(player) && !isHoldingPowerBankPort(player) && !isHoldingSteamTurbinePort(player) && !isHoldingSpaceElevator(player) && heldBpType == null && pinnedAnchorMin == null) return;
        if (pinnedType == BlueprintType.SPACE_ELEVATOR && pinnedPortPos != null) return;

        double delta = event.getScrollDeltaY();
        if (delta == 0.0) return;

        int minStepIdx = ((pinnedAnchorMin != null && pinnedType == BlueprintType.STEAM_TURBINE)
                || (pinnedAnchorMin == null && (isHoldingSteamTurbinePort(player) || heldBpType == BlueprintType.STEAM_TURBINE))) ? 1 : 0;
        int nextIdx = sizeStepIndex + (delta > 0 ? 1 : -1);
        sizeStepIndex = Mth.clamp(nextIdx, minStepIdx, SIZE_STEPS.length - 1);
        int size = getSelectedSize();

        if (pinnedPortPos != null && mc.level != null) {
            pinnedAnchorMin = computePinnedAnchorMin(mc.level, pinnedPortPos, pinnedFace, size);
            pinnedUntilGameTime = mc.level.getGameTime() + 600L;
        }

        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.reactor.silhouette_size", size, size, size)
                .withStyle(ChatFormatting.AQUA));
        event.setCanceled(true);
    }

    private static BlockPos resolvePreviewAnchorMin(Player player, Level level, float partialTick, int size) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getLookAngle().normalize();
        Vec3 reachEnd = eye.add(look.scale(6.0));
        BlockHitResult hit = level.clip(new ClipContext(
                eye,
                reachEnd,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));

        int half = size / 2;
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            Direction face = hit.getDirection();
            BlockPos start = hitPos.relative(face);

            if (face == Direction.UP) {
                Direction playerDir = player.getDirection();
                int shiftX = playerDir.getStepX() * half;
                int shiftZ = playerDir.getStepZ() * half;
                return new BlockPos(start.getX() - half + shiftX, start.getY(), start.getZ() - half + shiftZ);
            }
            if (face == Direction.DOWN) {
                Direction playerDir = player.getDirection();
                int shiftX = playerDir.getStepX() * half;
                int shiftZ = playerDir.getStepZ() * half;
                return new BlockPos(start.getX() - half + shiftX, start.getY() - (size - 1), start.getZ() - half + shiftZ);
            }

            // Horizontal clicked face: extend outward along the clicked face
            int minX = switch (face.getAxis()) {
                case X -> face.getStepX() > 0 ? start.getX() : start.getX() - (size - 1);
                default -> start.getX() - half;
            };
            int minZ = switch (face.getAxis()) {
                case Z -> face.getStepZ() > 0 ? start.getZ() : start.getZ() - (size - 1);
                default -> start.getZ() - half;
            };
            return new BlockPos(minX, start.getY(), minZ);
        }

        BlockPos baseFloor = BlockPos.containing(reachEnd);
        return baseFloor.offset(-half, 0, -half);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        long gameTime = level.getGameTime();
        boolean hasDiagnostics = !diagnosticHighlights.isEmpty() && gameTime <= diagnosticUntilGameTime;
        if (!hasDiagnostics && !diagnosticHighlights.isEmpty()) {
            diagnosticHighlights.clear();
        }

        BlockPos anchorMin = null;
        if (pinnedAnchorMin != null) {
            if (pinnedPortPos != null && !level.isLoaded(pinnedPortPos)) {
                clearPinned();
            } else if (pinnedType == BlueprintType.SPACE_ELEVATOR && pinnedPortPos != null) {
                BlockState ctrlState = level.getBlockState(pinnedPortPos);
                if (!ctrlState.is(ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER.get())
                        || (ctrlState.hasProperty(com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock.FORMED)
                        && ctrlState.getValue(com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock.FORMED))) {
                    clearPinned();
                } else {
                    if (ctrlState.hasProperty(com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock.FACING)) {
                        pinnedFacing = ctrlState.getValue(com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock.FACING);
                    }
                    anchorMin = pinnedPortPos;
                }
            } else if (pinnedType == BlueprintType.POWER_BANK && pinnedPortPos != null) {
                BlockState portState = level.getBlockState(pinnedPortPos);
                if (!portState.is(ModBlocks.POWER_BANK_PORT.get())
                        && !(portState.getBlock() instanceof com.cosmicchew.terminalmod.block.PowerBankBlock)) {
                    clearPinned();
                } else if ((gameTime % 10L == 0L)
                        && com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock.validate(level, pinnedPortPos).valid()) {
                    clearPinned();
                    diagnosticHighlights.clear();
                } else if (gameTime <= pinnedUntilGameTime) {
                    anchorMin = pinnedAnchorMin;
                } else {
                    clearPinned();
                }
            } else if (pinnedType == BlueprintType.STEAM_TURBINE && pinnedPortPos != null) {
                BlockState portState = level.getBlockState(pinnedPortPos);
                if (!(portState.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbinePortBlock)
                        && !(portState.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock)) {
                    clearPinned();
                } else if ((gameTime % 10L == 0L)
                        && com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock.validate(level, pinnedPortPos).valid()) {
                    clearPinned();
                    diagnosticHighlights.clear();
                } else if (gameTime <= pinnedUntilGameTime) {
                    anchorMin = pinnedAnchorMin;
                } else {
                    clearPinned();
                }
            } else if (pinnedType == BlueprintType.NUCLEAR_REACTOR && pinnedPortPos != null) {
                BlockState portState = level.getBlockState(pinnedPortPos);
                if (!portState.is(ModBlocks.REACTOR_PORT.get())
                        && !(portState.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorSteamPortBlock)
                        && !(portState.getBlock() instanceof com.cosmicchew.terminalmod.block.NuclearReactorBlock)) {
                    clearPinned();
                } else if ((gameTime % 10L == 0L)
                        && NuclearReactorMultiblock.validate(level, pinnedPortPos).valid()) {
                    clearPinned();
                    diagnosticHighlights.clear();
                } else if (gameTime <= pinnedUntilGameTime) {
                    anchorMin = pinnedAnchorMin;
                } else {
                    clearPinned();
                }
            } else if (gameTime <= pinnedUntilGameTime) {
                anchorMin = pinnedAnchorMin;
            } else {
                clearPinned();
            }
        }

        BlueprintType activeType = pinnedType;
        int size = getSelectedSize();
        boolean fromHand = false;
        BlueprintType heldBpType = getHeldStructureBlueprintType(player);
        if (anchorMin == null && (isHoldingReactorPort(player) || isHoldingPowerBankPort(player) || isHoldingSteamTurbinePort(player) || isHoldingSpaceElevator(player) || heldBpType != null)) {
            activeType = isHoldingSpaceElevator(player)
                    ? BlueprintType.SPACE_ELEVATOR
                    : (isHoldingPowerBankPort(player) ? BlueprintType.POWER_BANK
                    : (isHoldingSteamTurbinePort(player) ? BlueprintType.STEAM_TURBINE
                    : (heldBpType != null ? heldBpType : BlueprintType.NUCLEAR_REACTOR)));
            if (activeType == BlueprintType.STEAM_TURBINE && size < 5) {
                size = 5;
            }
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            anchorMin = resolvePreviewAnchorMin(player, level, partialTick, activeType == BlueprintType.SPACE_ELEVATOR ? 11 : size);
            fromHand = true;
        } else if (activeType == BlueprintType.STEAM_TURBINE && size < 5) {
            size = 5;
        }
        Direction renderFacing = fromHand
                ? player.getDirection().getOpposite()
                : (pinnedFacing.getAxis().isHorizontal() ? pinnedFacing : Direction.SOUTH);

        if (anchorMin == null && !hasDiagnostics) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        if (anchorMin != null) {
            double halfS = (activeType == BlueprintType.SPACE_ELEVATOR ? 5.5 : size * 0.5);
            if (cam.distanceToSqr(anchorMin.getX() + halfS, anchorMin.getY() + halfS, anchorMin.getZ() + halfS) <= 64.0 * 64.0) {
                renderGhostStructure(mc, level, poseStack, bufferSource, anchorMin, size, activeType, renderFacing);
            }
        }

        if (hasDiagnostics) {
            PoseStack.Pose pose = poseStack.last();
            VertexConsumer lineBuf = bufferSource.getBuffer(RenderTypes.linesTranslucent());
            for (DiagnosticHighlight dh : diagnosticHighlights) {
                int color = dh.invalidInterior()
                        ? ARGB.color(240, 255, 176, 32)
                        : ARGB.color(245, 255, 42, 42);
                drawBoxOutline(lineBuf, pose, dh.pos(), 0.015F, color, 2.6F);
            }
            bufferSource.endBatch(RenderTypes.linesTranslucent());
        }

        poseStack.popPose();
    }

    private static void renderGhostStructure(
            Minecraft mc,
            Level level,
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            BlockPos anchorMin,
            int size,
            BlueprintType type,
            Direction renderFacing
    ) {
        if (type == BlueprintType.SPACE_ELEVATOR) {
            var modelSet = mc.getModelManager().getBlockStateModelSet();
            RandomSource rand = RandomSource.create(42L);
            List<BlockStateModelPart> parts = new ArrayList<>();
            QuadInstance qi = new QuadInstance();
            qi.setLightCoords(0x00F000F0);
            qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            VertexConsumer blockVc = bufferSource.getBuffer(Sheets.translucentBlockSheet());
            boolean anchoredToController = (pinnedType == BlueprintType.SPACE_ELEVATOR && pinnedPortPos != null && anchorMin.equals(pinnedPortPos));
            Direction elevFacing = anchoredToController ? pinnedFacing : Direction.SOUTH;
            var bpBlocks = com.cosmicchew.terminalmod.block.multiblock.SpaceElevatorMultiblock.getBlueprintBlocks(elevFacing);
            java.util.Set<BlockPos> unplacedSet = new java.util.HashSet<>(bpBlocks.size());
            record ElevGhost(BlockPos pos, BlockState state, BlockState existing) {}
            List<ElevGhost> toDraw = new ArrayList<>(bpBlocks.size());
            for (var lb : bpBlocks) {
                BlockPos pos = anchoredToController
                        ? com.cosmicchew.terminalmod.block.multiblock.SpaceElevatorMultiblock.localToWorld(pinnedPortPos, lb.x(), lb.y(), lb.z(), elevFacing)
                        : anchorMin.offset(lb.x(), lb.y(), lb.z());
                BlockState existing = level.getBlockState(pos);
                if (existing.getBlock() == lb.state().getBlock()) continue;
                unplacedSet.add(pos);
                toDraw.add(new ElevGhost(pos, lb.state(), existing));
            }
            for (var g : toDraw) {
                BlockStateModel modelToDraw = modelSet.get(g.state());
                boolean blocked = !g.existing().isAir() && !g.existing().canBeReplaced();
                int tint = blocked ? ARGB.color(160, 255, 70, 70) : ARGB.color(120, 0, 229, 255);
                poseStack.pushPose();
                poseStack.translate(g.pos().getX(), g.pos().getY(), g.pos().getZ());
                parts.clear();
                modelToDraw.collectParts(rand, parts);
                qi.setColor(tint);
                for (BlockStateModelPart part : parts) {
                    for (Direction dir : Direction.values()) {
                        if (!unplacedSet.contains(g.pos().relative(dir))) {
                            for (BakedQuad quad : part.getQuads(dir)) blockVc.putBakedQuad(poseStack.last(), quad, qi);
                        }
                    }
                    for (BakedQuad quad : part.getQuads(null)) blockVc.putBakedQuad(poseStack.last(), quad, qi);
                }
                poseStack.popPose();
            }
            bufferSource.endBatch(Sheets.translucentBlockSheet());
            return;
        }

        int maxX = anchorMin.getX() + size - 1;
        int maxY = anchorMin.getY() + size - 1;
        int maxZ = anchorMin.getZ() + size - 1;

        int structureType = (type == BlueprintType.POWER_BANK)
                ? MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK
                : (type == BlueprintType.STEAM_TURBINE
                ? MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE
                : MultiblockBlueprintRegistry.STRUCTURE_REACTOR);
        var modelSet = mc.getModelManager().getBlockStateModelSet();

        RandomSource rand = RandomSource.create(42L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        VertexConsumer blockVc = bufferSource.getBuffer(Sheets.translucentBlockSheet());
        List<BlockPos> obstructedPositions = new ArrayList<>();
        List<BlockPos> frameEdgePositions = new ArrayList<>();

        for (int lx = 0; lx < size; lx++) {
            for (int ly = 0; ly < size; ly++) {
                for (int lz = 0; lz < size; lz++) {
                    BlockPos pos = MultiblockBlueprintRegistry.rotateLocal(anchorMin, lx, ly, lz, size, renderFacing);
                    int x = pos.getX();
                    int y = pos.getY();
                    int z = pos.getZ();
                    boolean onX = (lx == 0 || lx == size - 1);
                    boolean onY = (ly == 0 || ly == size - 1);
                    boolean onZ = (lz == 0 || lz == size - 1);
                    int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    BlockState expectedState = MultiblockBlueprintRegistry.getExpectedState(
                            structureType, lx, ly, lz, size, renderFacing);
                    if (expectedState == null) continue;

                    if (edgeCount >= 2) {
                        frameEdgePositions.add(pos);
                    }
                    BlockStateModel modelToDraw = modelSet.get(expectedState);
                    MultiblockBlueprintRegistry.Role role = MultiblockBlueprintRegistry.roleFromState(expectedState);
                    int tint = switch (role) {
                        case CASING -> ARGB.color(115, 190, 240, 255);
                        case GLASS -> ARGB.color(85, 150, 215, 255);
                        case FUEL_ROD -> ARGB.color(165, 130, 255, 130);
                        case CONTROL_ROD, BUSBAR -> ARGB.color(165, 255, 210, 90);
                        case GRAPHITE -> ARGB.color(145, 120, 140, 165);
                        case CONTROLLER, PORT -> ARGB.color(165, 90, 225, 255);
                        default -> ARGB.color(115, 190, 240, 255);
                    };

                    boolean isPowerBank = (type == BlueprintType.POWER_BANK);
                    boolean isTurbine = (type == BlueprintType.STEAM_TURBINE);
                    BlockState existing = level.getBlockState(pos);
                    boolean alreadyShell = isPowerBank
                            ? com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock.isShellBlock(existing)
                            : (isTurbine
                            ? com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock.isShellBlock(existing)
                            : NuclearReactorMultiblock.isShellBlock(existing));
                    boolean blocked = !existing.isAir() && !existing.canBeReplaced()
                            && !alreadyShell
                            && !(existing.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorFuelRodBlock)
                            && !(existing.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorControlRodBlock)
                            && !existing.is(ModBlocks.TURBINE_ROTOR_BLADE.get())
                            && !existing.is(ModBlocks.TURBINE_COPPER_COIL.get());

                    if (blocked) {
                        tint = ARGB.color(160, 255, 70, 70);
                        obstructedPositions.add(pos);
                    }

                    // Skip rendering ghost over already-placed matching block
                    if (alreadyShell && edgeCount >= 1) {
                        continue;
                    }

                    poseStack.pushPose();
                    poseStack.translate(x, y, z);
                    PoseStack.Pose blockPose = poseStack.last();
                    qi.setColor(tint);
                    parts.clear();
                    rand.setSeed(pos.asLong());
                    modelToDraw.collectParts(rand, parts);
                    for (BlockStateModelPart part : parts) {
                        for (Direction d : Direction.values()) {
                            if (edgeCount >= 1) {
                                int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
                                boolean inBounds = nx >= anchorMin.getX() && nx <= maxX && ny >= anchorMin.getY() && ny <= maxY && nz >= anchorMin.getZ() && nz <= maxZ;
                                if (inBounds && (nx == anchorMin.getX() || nx == maxX || ny == anchorMin.getY() || ny == maxY || nz == anchorMin.getZ() || nz == maxZ)) {
                                    continue;
                                }
                            }
                            for (BakedQuad quad : part.getQuads(d)) {
                                blockVc.putBakedQuad(blockPose, quad, qi);
                            }
                        }
                        for (BakedQuad quad : part.getQuads(null)) {
                            blockVc.putBakedQuad(blockPose, quad, qi);
                        }
                    }
                    poseStack.popPose();
                }
            }
        }
        bufferSource.endBatch(Sheets.translucentBlockSheet());

        PoseStack.Pose linePose = poseStack.last();
        VertexConsumer lineVc = bufferSource.getBuffer(RenderTypes.linesTranslucent());
        for (BlockPos ep : frameEdgePositions) {
            drawBoxOutline(lineVc, linePose, ep, 0.015F, ARGB.color(180, 0, 229, 255), 1.6F);
        }
        for (BlockPos op : obstructedPositions) {
            drawBoxOutline(lineVc, linePose, op, 0.01F, ARGB.color(235, 255, 50, 50), 2.5F);
        }
        bufferSource.endBatch(RenderTypes.linesTranslucent());
    }

    public static void drawBoxOutline(VertexConsumer vc, PoseStack.Pose pose, BlockPos pos, float pad, int color, float lineWidth) {
        float x0 = pos.getX() + pad;
        float y0 = pos.getY() + pad;
        float z0 = pos.getZ() + pad;
        float x1 = pos.getX() + 1.0F - pad;
        float y1 = pos.getY() + 1.0F - pad;
        float z1 = pos.getZ() + 1.0F - pad;

        line(vc, pose, x0, y0, z0, x1, y0, z0, color, lineWidth);
        line(vc, pose, x1, y0, z0, x1, y0, z1, color, lineWidth);
        line(vc, pose, x1, y0, z1, x0, y0, z1, color, lineWidth);
        line(vc, pose, x0, y0, z1, x0, y0, z0, color, lineWidth);

        line(vc, pose, x0, y1, z0, x1, y1, z0, color, lineWidth);
        line(vc, pose, x1, y1, z0, x1, y1, z1, color, lineWidth);
        line(vc, pose, x1, y1, z1, x0, y1, z1, color, lineWidth);
        line(vc, pose, x0, y1, z1, x0, y1, z0, color, lineWidth);

        line(vc, pose, x0, y0, z0, x0, y1, z0, color, lineWidth);
        line(vc, pose, x1, y0, z0, x1, y1, z0, color, lineWidth);
        line(vc, pose, x1, y0, z1, x1, y1, z1, color, lineWidth);
        line(vc, pose, x0, y0, z1, x0, y1, z1, color, lineWidth);
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, float lineWidth) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5F ? dx / len : 0.0F;
        float ny = len > 1e-5F ? dy / len : 1.0F;
        float nz = len > 1e-5F ? dz / len : 0.0F;
        vc.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
    }
}
