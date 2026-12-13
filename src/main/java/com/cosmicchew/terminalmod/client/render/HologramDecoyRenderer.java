package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.entity.HologramDecoyEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Client-only renderer ({@code Dist.CLIENT}) for {@link HologramDecoyEntity} ("Hard-Light Decoy").
 * Renders a fullbright, translucent glowing cyan holographic player silhouette (mimicking the
 * deploying player's skin & arm model when available, or falling back cleanly to
 * {@code textures/entity/hologram_decoy.png}), wrapped in an animated hard-light scanline shimmer
 * shell and projection emitter ring. Also supports Decoy Turret mode directly on the entity.
 */
public class HologramDecoyRenderer extends LivingEntityRenderer<HologramDecoyEntity, HologramDecoyRenderer.DecoyRenderState, PlayerModel> {
    private static final Identifier FALLBACK_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/hologram_decoy.png");
    private static final Identifier SCANLINE_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/hologram_scanlines.png");

    private final PlayerModel wideModel;
    private final PlayerModel slimModel;

    public static class DecoyRenderState extends AvatarRenderState {
        public Identifier resolvedTexture = FALLBACK_TEXTURE;
        public boolean slimArms = false;
        public int decoyMode = HolographicProjectorPylonBlockEntity.MODE_PLAYER;
        public int hitFlashTicks = 0;
        public boolean holoActive = true;
    }

    public HologramDecoyRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.0F);
        this.wideModel = this.model;
        this.slimModel = new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HologramScanlineLayer(this));
    }

    @Override
    public DecoyRenderState createRenderState() {
        return new DecoyRenderState();
    }

    @Override
    public void extractRenderState(HologramDecoyEntity entity, DecoyRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.holoActive = entity.isHoloActive();
        state.decoyMode = entity.getDecoyMode();
        state.hitFlashTicks = entity.getHitFlashTicks();
        state.isInvisible = false;
        state.isInvisibleToPlayer = false;
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;

        // Enable all player outer-skin layers so jackets, helmets/hats, sleeves & pants project cleanly
        state.showHat = true;
        state.showJacket = true;
        state.showLeftPants = true;
        state.showRightPants = true;
        state.showLeftSleeve = true;
        state.showRightSleeve = true;
        state.showCape = false;

        // Resolve deploying player's live skin when connected, with safe holographic fallback
        UUID ownerUuid = entity.getOwnerUuid();
        PlayerSkin resolvedSkin = null;
        if (ownerUuid != null) {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection != null) {
                PlayerInfo info = connection.getPlayerInfo(ownerUuid);
                if (info != null) {
                    resolvedSkin = info.getSkin();
                }
            }
        }
        if (resolvedSkin != null) {
            state.skin = resolvedSkin;
            state.resolvedTexture = resolvedSkin.body().texturePath();
            state.slimArms = resolvedSkin.model() == PlayerModelType.SLIM;
        } else {
            PlayerSkin fallbackSkin = ownerUuid != null
                    ? DefaultPlayerSkin.get(ownerUuid)
                    : DefaultPlayerSkin.getDefaultSkin();
            state.skin = fallbackSkin;
            state.resolvedTexture = FALLBACK_TEXTURE;
            state.slimArms = fallbackSkin.model() == PlayerModelType.SLIM;
        }
    }

    @Override
    public Identifier getTextureLocation(DecoyRenderState state) {
        return state.resolvedTexture != null ? state.resolvedTexture : FALLBACK_TEXTURE;
    }

    @Override
    protected boolean isBodyVisible(DecoyRenderState state) {
        return state.holoActive;
    }

    @Override
    protected float getShadowRadius(DecoyRenderState state) {
        return 0.0F;
    }

    @Override
    protected boolean shouldShowName(HologramDecoyEntity entity, double distToCameraSq) {
        return entity.hasCustomName() && super.shouldShowName(entity, distToCameraSq);
    }

    @Override
    protected int getBlockLightLevel(HologramDecoyEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected int getSkyLightLevel(HologramDecoyEntity entity, BlockPos pos) {
        return 15;
    }

    @Nullable
    @Override
    protected RenderType getRenderType(DecoyRenderState state, boolean isBodyVisible, boolean translucent, boolean glowing) {
        if (!isBodyVisible) return null;
        return RenderTypes.entityTranslucentEmissive(getTextureLocation(state));
    }

    @Override
    protected int getModelTint(DecoyRenderState state) {
        float pulse = 0.5F + 0.5F * Mth.sin(state.ageInTicks * 0.22F);
        if (state.hitFlashTicks > 0) {
            // Hard-light shield impact surge
            int alpha = 210 + Math.min(40, state.hitFlashTicks * 5);
            return ARGB.color(alpha, 185, 252, 255);
        }
        int alpha = 152 + Math.round(30.0F * pulse); // ~60-71% alpha translucent cyan hologram
        int r = 45 + Math.round(20.0F * pulse);
        int g = 232 + Math.round(20.0F * pulse);
        return ARGB.color(alpha, r, g, 255);
    }

    @Override
    public void submit(DecoyRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.holoActive) return;

        // Subtle glowing hard-light emitter ring under the hologram's feet
        submitEmitterRing(poseStack, collector, state.ageInTicks, state.hitFlashTicks > 0);

        float bob = Mth.sin(state.ageInTicks * 0.14F) * 0.055F;
        float jitterX = state.hitFlashTicks > 0 ? Mth.sin(state.ageInTicks * 3.1F) * 0.035F : 0.0F;

        if (state.decoyMode == HolographicProjectorPylonBlockEntity.MODE_TURRET) {
            poseStack.pushPose();
            poseStack.translate(jitterX, 0.25F + bob, 0.0F);
            submitTurretHologram(state, poseStack, collector);
            poseStack.popPose();
            return;
        }

        // Swap wide/slim PlayerModel to match the mimicked player's arm geometry
        this.model = state.slimArms ? this.slimModel : this.wideModel;

        poseStack.pushPose();
        poseStack.translate(jitterX, bob, 0.0F);
        super.submit(state, poseStack, collector, camera);
        poseStack.popPose();
    }

    private void submitTurretHologram(DecoyRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());
        int holoCol = getModelTint(state);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot + (state.ageInTicks * 2.5F)));
        submitTurretBox(poseStack, collector, model, 0.0F, 0.0F, 0.0F, 0.56F, 0.56F, 0.56F, holoCol);
        submitTurretBox(poseStack, collector, model, 0.0F, 0.56F, 0.0F, 0.36F, 0.22F, 0.36F, holoCol);
        submitTurretBox(poseStack, collector, model, -0.18F, 0.44F, 0.32F, 0.12F, 0.12F, 0.72F, holoCol);
        submitTurretBox(poseStack, collector, model, 0.18F, 0.44F, 0.32F, 0.12F, 0.12F, 0.72F, holoCol);
        poseStack.popPose();
    }

    private static void submitTurretBox(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                        float cx, float y0, float cz, float sx, float sy, float sz, int tint) {
        poseStack.pushPose();
        poseStack.translate(cx, y0, cz);
        poseStack.scale(sx, sy, sz);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        RandomSource rand = RandomSource.create(47L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(rand, parts);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(tint);
        collector.submitCustomGeometry(poseStack, Sheets.translucentItemSheet(), (pose, vc) -> {
            for (BlockStateModelPart part : parts) {
                for (Direction dir : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(dir)) vc.putBakedQuad(pose, quad, qi);
                }
                for (BakedQuad quad : part.getQuads(null)) vc.putBakedQuad(pose, quad, qi);
            }
        });
        poseStack.popPose();
    }

    private static void submitEmitterRing(PoseStack poseStack, SubmitNodeCollector collector, float ageInTicks, boolean impact) {
        float radius = 0.52F + 0.04F * Mth.sin(ageInTicks * 0.20F);
        int col = impact ? ARGB.color(195, 190, 250, 255) : ARGB.color(130, 0, 229, 255);
        int segments = 16;

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.03F, 0.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SCANLINE_TEXTURE), (pose, vc) -> {
            float inner = radius - 0.09F;
            for (int i = 0; i < segments; i++) {
                double a0 = (Math.PI * 2.0 * i) / segments;
                double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                emitDoubleSidedQuad(pose, vc,
                        c0 * inner, 0.0F, s0 * inner, 0.0F, 0.0F,
                        c0 * radius, 0.0F, s0 * radius, 1.0F, 0.0F,
                        c1 * radius, 0.0F, s1 * radius, 1.0F, 1.0F,
                        c1 * inner, 0.0F, s1 * inner, 0.0F, 1.0F,
                        col);
            }
        });
        poseStack.popPose();
    }

    private static void emitDoubleSidedQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int col
    ) {
        int fullBright = LightCoordsUtil.FULL_BRIGHT;
        vc.addVertex(pose, x0, y0, z0).setColor(col).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(col).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(col).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(col).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, 1.0F, 0.0F);

        vc.addVertex(pose, x3, y3, z3).setColor(col).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(col).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(col).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x0, y0, z0).setColor(col).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, 0.0F, -1.0F, 0.0F);
    }

    /**
     * Secondary holographic scanline shimmer shell scrolling smoothly over the player silhouette.
     */
    private static class HologramScanlineLayer extends RenderLayer<DecoyRenderState, PlayerModel> {
        HologramScanlineLayer(HologramDecoyRenderer parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
                           DecoyRenderState state, float yRot, float xRot) {
            if (!state.holoActive) return;
            float scrollV = (state.ageInTicks * 0.025F) % 1.0F;
            int alpha = state.hitFlashTicks > 0 ? 155 : 92;
            int tint = ARGB.color(alpha, 85, 244, 255);

            poseStack.pushPose();
            poseStack.scale(1.03F, 1.015F, 1.03F);
            collector.submitModel(
                    getParentModel(),
                    state,
                    poseStack,
                    RenderTypes.energySwirl(SCANLINE_TEXTURE, 0.0F, scrollV),
                    LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    tint,
                    null,
                    0,
                    null
            );
            poseStack.popPose();
        }
    }
}
