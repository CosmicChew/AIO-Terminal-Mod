package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.AioBlueprintTableBlockEntity;
import com.cosmicchew.terminalmod.entity.RobotBlueprintHelper;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record AioBlueprintTableActionPayload(
        BlockPos pos,
        int action,
        int arg0,
        int arg1,
        String text
) implements CustomPacketPayload {

    public static final int ACTION_IMPRINT_BUILTIN = 0;
    public static final int ACTION_COPY_BLUEPRINT = 1;
    public static final int ACTION_RENAME_BLUEPRINT = 2;

    public static final Type<AioBlueprintTableActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_blueprint_table_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AioBlueprintTableActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AioBlueprintTableActionPayload::pos,
            ByteBufCodecs.VAR_INT, AioBlueprintTableActionPayload::action,
            ByteBufCodecs.VAR_INT, AioBlueprintTableActionPayload::arg0,
            ByteBufCodecs.VAR_INT, AioBlueprintTableActionPayload::arg1,
            ByteBufCodecs.STRING_UTF8, AioBlueprintTableActionPayload::text,
            AioBlueprintTableActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AioBlueprintTableActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (!level.isLoaded(payload.pos())) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) return;
            if (!NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) return;
            if (!(level.getBlockEntity(payload.pos()) instanceof AioBlueprintTableBlockEntity be)) return;

            String rawText = payload.text() == null ? "" : payload.text().trim();
            String safeText = rawText.length() > 64 ? rawText.substring(0, 64) : rawText;

            switch (payload.action()) {
                case ACTION_IMPRINT_BUILTIN -> {
                    int type = payload.arg0();
                    int minSize = (type == com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE) ? 5 : 3;
                    int size = Math.clamp(payload.arg1(), minSize, 9);
                    StructureBlueprintData bp = RobotBlueprintHelper.buildBuiltinBlueprint(type, size);
                    if (!safeText.isBlank()) {
                        bp = bp.withName(safeText);
                    }
                    if (be.imprintOntoTarget(sp, bp)) {
                        sp.sendOverlayMessage(Component.literal("Imprinted: " + bp.name())
                                .withStyle(ChatFormatting.AQUA));
                    } else {
                        sp.sendOverlayMessage(Component.literal("Place an AIO Blueprint in the Target slot.")
                                .withStyle(ChatFormatting.YELLOW));
                    }
                }
                case ACTION_COPY_BLUEPRINT -> {
                    StructureBlueprintData master = be.getMasterBlueprint();
                    if (master == null) {
                        sp.sendOverlayMessage(Component.literal("Place a filled AIO Blueprint or Scanner in the Master slot.")
                                .withStyle(ChatFormatting.YELLOW));
                        return;
                    }
                    if (!safeText.isBlank()) {
                        master = master.withName(safeText);
                    }
                    if (be.imprintOntoTarget(sp, master)) {
                        sp.sendOverlayMessage(Component.literal("Copied blueprint: " + master.name())
                                .withStyle(ChatFormatting.AQUA));
                    } else {
                        sp.sendOverlayMessage(Component.literal("Place an AIO Blueprint in the Target slot.")
                                .withStyle(ChatFormatting.YELLOW));
                    }
                }
                case ACTION_RENAME_BLUEPRINT -> {
                    if (be.renameBlueprint(safeText)) {
                        sp.sendOverlayMessage(Component.literal("Renamed blueprint to: " + safeText)
                                .withStyle(ChatFormatting.GREEN));
                    }
                }
                default -> {}
            }
        });
    }
}
