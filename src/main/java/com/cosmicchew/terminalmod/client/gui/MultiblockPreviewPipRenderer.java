package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.ReactorPortBlock;
import com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders an interactive, rotatable, layer-sliceable 3D Nuclear Reactor multiblock
 * using real registered {@link BlockStateModel} geometry inside the AIO Guide.
 */
public class MultiblockPreviewPipRenderer extends PictureInPictureRenderer<MultiblockPreviewRenderState> {

    public MultiblockPreviewPipRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<MultiblockPreviewRenderState> getRenderStateClass() {
        return MultiblockPreviewRenderState.class;
    }

    @Override
    protected String getTextureLabel() {
        return "terminalmod_multiblock_preview";
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return (float) height / (2.0F * guiScale);
    }

    @Override
    protected void renderToTexture(MultiblockPreviewRenderState state, PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        var modelSet = mc.getModelManager().getBlockStateModelSet();

        int size = Math.max(3, state.size());
        int layerFilter = state.layerFilter();
        int mid = size / 2;
        boolean isPowerBank = (state.mode() == 1);
        boolean isElevator = (state.mode() == 2);
        boolean isSteamTurbine = (state.mode() == 3);

        int viewW = Math.max(1, state.x1() - state.x0());
        int viewH = Math.max(1, state.y1() - state.y0());
        float baseScale = (Math.min(viewW, viewH) * 0.56F / size) * state.zoom();

        poseStack.pushPose();
        poseStack.scale(baseScale, -baseScale, baseScale);
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch()));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw()));

        float centerOffset = (size - 1) * 0.5F + 0.5F;
        poseStack.translate(-centerOffset, -centerOffset, -centerOffset);

        BlockState casingState = (isSteamTurbine ? ModBlocks.TURBINE_CASING.get()
                : (isElevator ? ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get()
                : (isPowerBank ? ModBlocks.TRANSFORMER_CASING.get() : ModBlocks.REACTOR_CASING.get()))).defaultBlockState();
        BlockState glassState = (isSteamTurbine ? ModBlocks.TURBINE_GLASS.get() : ModBlocks.REACTOR_GLASS.get()).defaultBlockState();
        BlockState portState = (isSteamTurbine ? ModBlocks.STEAM_TURBINE_PORT.get()
                : (isElevator ? ModBlocks.AIO_ELEVATOR_INPUT_PORT.get()
                : (isPowerBank ? ModBlocks.POWER_BANK_PORT.get() : ModBlocks.REACTOR_PORT.get()))).defaultBlockState();
        if (isSteamTurbine) {
            portState = portState.setValue(com.cosmicchew.terminalmod.block.SteamTurbinePortBlock.FACING, Direction.SOUTH);
        } else if (!isPowerBank && !isElevator) {
            portState = portState.setValue(ReactorPortBlock.FACING, Direction.SOUTH);
        }
        BlockState controllerState = isSteamTurbine
                ? ModBlocks.STEAM_TURBINE_CONTROLLER.get().defaultBlockState()
                        .setValue(com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock.FACING, Direction.SOUTH)
                : (isElevator
                ? ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER.get().defaultBlockState()
                : (isPowerBank
                ? ModBlocks.LEAD_ACID_POWER_BANK.get().defaultBlockState()
                : ModBlocks.NUCLEAR_REACTORS.get(MachineTier.BASIC).get().defaultBlockState()
                        .setValue(NuclearReactorBlock.FACING, Direction.SOUTH)));
        BlockState fuelRodState = (isSteamTurbine ? ModBlocks.TURBINE_ROTOR_BLADE.get()
                : (isElevator ? ModBlocks.AIO_SUPERCONDUCTING_TETHER_CORE.get() : ModBlocks.REACTOR_FUEL_ROD.get())).defaultBlockState();
        BlockState graphiteState = (isSteamTurbine ? ModBlocks.TURBINE_COPPER_COIL.get()
                : (isElevator ? ModBlocks.AIO_CARBON_TETHER_CABLE_BLOCK.get()
                : (isPowerBank ? ModBlocks.TRANSFORMER_CORE.get() : ModBlocks.GRAPHITE_MODERATOR.get()))).defaultBlockState();
        BlockState controlRodState = (isElevator ? ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD.get()
                : (isPowerBank ? ModBlocks.TRANSFORMER_BUSHING.get() : ModBlocks.REACTOR_CONTROL_ROD.get())).defaultBlockState();
        BlockState busbarState = ModBlocks.REACTOR_COPPER_BUSBAR.get().defaultBlockState();

        BlockStateModel casingModel = modelSet.get(casingState);
        BlockStateModel glassModel = modelSet.get(glassState);
        BlockStateModel portModel = modelSet.get(portState);
        BlockStateModel controllerModel = modelSet.get(controllerState);
        BlockStateModel fuelModel = modelSet.get(fuelRodState);
        BlockStateModel graphiteModel = modelSet.get(graphiteState);
        BlockStateModel controlModel = modelSet.get(controlRodState);
        BlockStateModel busbarModel = modelSet.get(busbarState);

        RandomSource rand = RandomSource.create(109L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        // Pass 1: Opaque / cutout blocks
        VertexConsumer cutoutVc = this.bufferSource.getBuffer(Sheets.cutoutBlockSheet());
        // Collect glass positions for Pass 2 (translucent)
        List<int[]> glassPositions = new ArrayList<>();

        for (int y = 0; y < size; y++) {
            if (layerFilter > 0 && (y + 1) != layerFilter) continue;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    BlockRole role = classifyBlock(state.mode(), x, y, z, size, mid);
                    if (role == BlockRole.AIR) continue;
                    if (role == BlockRole.GLASS) {
                        glassPositions.add(new int[]{x, y, z});
                        continue;
                    }
                    BlockStateModel model = switch (role) {
                        case CASING -> casingModel;
                        case CONTROLLER -> controllerModel;
                        case PORT -> portModel;
                        case FUEL_ROD -> fuelModel;
                        case GRAPHITE -> graphiteModel;
                        case CONTROL_ROD -> controlModel;
                        case BUSBAR -> busbarModel;
                        default -> null;
                    };
                    if (model != null) {
                        drawModelAt(poseStack, cutoutVc, model, x, y, z, parts, rand, qi, 255);
                    }
                }
            }
        }
        this.bufferSource.endBatch(Sheets.cutoutBlockSheet());

        // Pass 2: Leaded Reactor Glass
        if (!glassPositions.isEmpty()) {
            VertexConsumer transVc = this.bufferSource.getBuffer(Sheets.translucentBlockSheet());
            for (int[] gp : glassPositions) {
                drawModelAt(poseStack, transVc, glassModel, gp[0], gp[1], gp[2], parts, rand, qi, 190);
            }
            this.bufferSource.endBatch(Sheets.translucentBlockSheet());
        }

        poseStack.popPose();
    }

    private static void drawModelAt(
            PoseStack poseStack,
            VertexConsumer vc,
            BlockStateModel model,
            int x,
            int y,
            int z,
            List<BlockStateModelPart> parts,
            RandomSource rand,
            QuadInstance qi,
            int alpha
    ) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        PoseStack.Pose pose = poseStack.last();
        parts.clear();
        rand.setSeed((long) x * 3129871L ^ (long) z * 116129781L ^ (long) y);
        model.collectParts(rand, parts);
        for (BlockStateModelPart part : parts) {
            for (Direction d : Direction.values()) {
                int shade = shadeForDirection(d, alpha);
                qi.setColor(shade);
                for (BakedQuad quad : part.getQuads(d)) {
                    vc.putBakedQuad(pose, quad, qi);
                }
            }
            qi.setColor(ARGB.color(alpha, 235, 235, 235));
            for (BakedQuad quad : part.getQuads(null)) {
                vc.putBakedQuad(pose, quad, qi);
            }
        }
        poseStack.popPose();
    }

    private static int shadeForDirection(Direction d, int alpha) {
        int rgb = switch (d) {
            case UP -> 255;
            case DOWN -> 155;
            case NORTH, SOUTH -> 220;
            case EAST, WEST -> 185;
        };
        return ARGB.color(alpha, rgb, rgb, rgb);
    }

    public enum BlockRole {
        AIR, CASING, GLASS, CONTROLLER, PORT, FUEL_ROD, GRAPHITE, CONTROL_ROD, BUSBAR
    }

    public static BlockRole classifyBlock(int x, int y, int z, int size, int mid) {
        return classifyBlock(0, x, y, z, size, mid);
    }

    public static BlockRole classifyBlock(int mode, int x, int y, int z, int size, int mid) {
        int structureType = switch (mode) {
            case 1 -> MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK;
            case 2 -> MultiblockBlueprintRegistry.STRUCTURE_SPACE_ELEVATOR;
            case 3 -> MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE;
            default -> MultiblockBlueprintRegistry.STRUCTURE_REACTOR;
        };
        return switch (MultiblockBlueprintRegistry.classifyRole(structureType, x, y, z, size)) {
            case CASING -> BlockRole.CASING;
            case GLASS -> BlockRole.GLASS;
            case CONTROLLER -> BlockRole.CONTROLLER;
            case PORT -> BlockRole.PORT;
            case FUEL_ROD -> BlockRole.FUEL_ROD;
            case GRAPHITE -> BlockRole.GRAPHITE;
            case CONTROL_ROD -> BlockRole.CONTROL_ROD;
            case BUSBAR -> BlockRole.BUSBAR;
            default -> BlockRole.AIR;
        };
    }
}
