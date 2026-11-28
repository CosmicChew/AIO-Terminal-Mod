package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.DiskWorkbenchBlockEntity;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.menu.DiskWorkbenchMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DiskWorkbenchActionPayload(int action, int extraInt, String extraString, ItemStack extraStack) implements CustomPacketPayload {
    public static final Type<DiskWorkbenchActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "disk_workbench_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DiskWorkbenchActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DiskWorkbenchActionPayload::action,
            ByteBufCodecs.VAR_INT, DiskWorkbenchActionPayload::extraInt,
            ByteBufCodecs.STRING_UTF8, DiskWorkbenchActionPayload::extraString,
            ItemStack.OPTIONAL_STREAM_CODEC, DiskWorkbenchActionPayload::extraStack,
            DiskWorkbenchActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DiskWorkbenchActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof DiskWorkbenchMenu menu) {
                DiskWorkbenchBlockEntity be = menu.getBlockEntity();
                if (be != null && player instanceof ServerPlayer serverPlayer) {
                    switch (payload.action()) {
                        case 0 -> be.transferAll(serverPlayer);
                        case 1 -> be.setFilterMode(ItemDiskDriveItem.FilterMode.values()[Mth.clamp(payload.extraInt(), 0, ItemDiskDriveItem.FilterMode.values().length - 1)]);
                        case 2 -> {
                            if (ItemDiskDriveItem.isValidRule(payload.extraString(), serverPlayer.level().registryAccess())) {
                                be.addRule(payload.extraString());
                            }
                        }
                        case 3 -> be.removeRule(payload.extraString());
                        case 4 -> be.toggleBlockUnstackableNbt();
                        case 5 -> be.copyFromDiskContents();
                        case 6 -> be.purgeSelected(payload.extraStack());
                        case 7 -> be.ejectSelected(serverPlayer, payload.extraStack());
                        case 8 -> be.purgeNonMatching(serverPlayer);
                        case 9 -> menu.setActiveTab(payload.extraInt());
                    }
                    menu.broadcastChanges();
                }
            }
        });
    }
}
