package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * S2C laser firing visual effect payload for {@link com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity}.
 * {@code fireMode}: 0 = left barrel (cyan), 1 = right barrel (crimson), 2 = twin burst.
 */
public record SecurityDroneFirePayload(
        int entityId,
        Vec3 leftMuzzle,
        Vec3 rightMuzzle,
        Vec3 targetPos,
        int fireMode
) implements CustomPacketPayload {
    public static final Type<SecurityDroneFirePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "security_drone_fire"));

    public static Consumer<SecurityDroneFirePayload> clientHandler = p -> {};

    public static final StreamCodec<FriendlyByteBuf, SecurityDroneFirePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SecurityDroneFirePayload decode(FriendlyByteBuf buf) {
            int entityId = ByteBufCodecs.VAR_INT.decode(buf);
            Vec3 left = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3 right = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3 target = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            int mode = ByteBufCodecs.VAR_INT.decode(buf);
            return new SecurityDroneFirePayload(entityId, left, right, target, mode);
        }

        @Override
        public void encode(FriendlyByteBuf buf, SecurityDroneFirePayload v) {
            ByteBufCodecs.VAR_INT.encode(buf, v.entityId());
            buf.writeDouble(v.leftMuzzle().x);
            buf.writeDouble(v.leftMuzzle().y);
            buf.writeDouble(v.leftMuzzle().z);
            buf.writeDouble(v.rightMuzzle().x);
            buf.writeDouble(v.rightMuzzle().y);
            buf.writeDouble(v.rightMuzzle().z);
            buf.writeDouble(v.targetPos().x);
            buf.writeDouble(v.targetPos().y);
            buf.writeDouble(v.targetPos().z);
            ByteBufCodecs.VAR_INT.encode(buf, v.fireMode());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SecurityDroneFirePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
