package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * C2S payload for refreshing or remotely commanding Constructor Robots linked to an AIO Terminal.
 */
public record TerminalRobotActionPayload(
        int containerId,
        int robotEntityId,
        int action
) implements CustomPacketPayload {

    public static final int ACTION_REFRESH = 0;
    public static final int ACTION_RETURN_TO_CHARGE_PAD = 1;
    public static final int ACTION_RECALL_TO_TERMINAL = 2;

    public static final Type<TerminalRobotActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_robot_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalRobotActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalRobotActionPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalRobotActionPayload::robotEntityId,
            ByteBufCodecs.VAR_INT, TerminalRobotActionPayload::action,
            TerminalRobotActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalRobotActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!(sp.containerMenu instanceof TerminalMenu menu) || menu.containerId != payload.containerId()) {
                return;
            }
            TerminalBlockEntity be = menu.getBlockEntity();
            if (be == null || !(be.getLevel() instanceof ServerLevel termLevel)) {
                PacketDistributor.sendToPlayer(sp, new TerminalLinkedRobotsSyncPayload(menu.containerId, List.of()));
                return;
            }

            BlockPos termPos = be.getBlockPos();
            String termDim = termLevel.dimension().identifier().toString();

            if (payload.robotEntityId() >= 0 && payload.action() != ACTION_REFRESH) {
                Entity ent = termLevel.getEntity(payload.robotEntityId());
                if (ent instanceof AioConstructorRobotEntity robot
                        && termPos.equals(robot.getLinkedTerminalPos())
                        && (robot.getLinkedTerminalDim() == null || termDim.equals(robot.getLinkedTerminalDim()))
                        && (robot.getOwnerUUID() == null || robot.getOwnerUUID().equals(sp.getUUID()) || sp.getAbilities().instabuild)) {
                    if (payload.action() == ACTION_RETURN_TO_CHARGE_PAD) {
                        robot.returnToChargePad(termLevel);
                    } else if (payload.action() == ACTION_RECALL_TO_TERMINAL) {
                        robot.recallToTerminal();
                    }
                }
            }

            sendSync(sp, menu.containerId, be);
        });
    }

    public static void sendSync(ServerPlayer sp, int containerId, TerminalBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel termLevel)) {
            PacketDistributor.sendToPlayer(sp, new TerminalLinkedRobotsSyncPayload(containerId, List.of()));
            return;
        }
        BlockPos termPos = be.getBlockPos();
        String termDim = termLevel.dimension().identifier().toString();

        List<TerminalLinkedRobotsSyncPayload.RobotEntry> entries = new ArrayList<>();
        for (Entity ent : termLevel.getAllEntities()) {
            if (ent instanceof AioConstructorRobotEntity robot
                    && termPos.equals(robot.getLinkedTerminalPos())
                    && (robot.getLinkedTerminalDim() == null || termDim.equals(robot.getLinkedTerminalDim()))) {
                List<ItemStack> cargoCopy = new ArrayList<>(ConstructorRobotData.CARGO_SLOTS);
                for (int i = 0; i < ConstructorRobotData.CARGO_SLOTS; i++) {
                    cargoCopy.add(robot.getCargo().getItem(i).copy());
                }
                entries.add(new TerminalLinkedRobotsSyncPayload.RobotEntry(
                        robot.getId(),
                        robot.getDisplayName().getString(),
                        robot.getStatus(),
                        robot.getEnergy(),
                        robot.getMaxEnergy(),
                        robot.blockPosition(),
                        cargoCopy
                ));
            }
        }
        PacketDistributor.sendToPlayer(sp, new TerminalLinkedRobotsSyncPayload(containerId, entries));
    }
}
