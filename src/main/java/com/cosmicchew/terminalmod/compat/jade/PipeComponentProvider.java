package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum PipeComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "pipe");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockEntity be = accessor.getBlockEntity();
        Direction side = accessor.getSide();

        if (be instanceof UniversalCableBlockEntity universal) {
            boolean item = universal.isItemChannelEnabled(side);
            boolean fluid = universal.isFluidChannelEnabled(side);
            boolean power = universal.isEnergyChannelEnabled(side);

            tooltip.add(Component.literal("Channels: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Items ").withStyle(item ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
                    .append(Component.literal("| Fluids ").withStyle(fluid ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY))
                    .append(Component.literal("| Power").withStyle(power ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY)));

            CableSideMode mode = universal.getSideMode(side);
            tooltip.add(Component.literal("Side (" + side.getName().toUpperCase() + "): ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(mode.getDisplayName()).withStyle(getModeColor(mode))));

            int speed = universal.getSpeedUpgradeCount(side);
            int stack = universal.getStackUpgradeCount(side);
            if (speed > 0 || stack > 0) {
                tooltip.add(Component.literal("Upgrades: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(speed + " Speed").withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(stack + " Stack").withStyle(ChatFormatting.GREEN)));
            }
        } else if (be instanceof ItemPipeBlockEntity itemPipe) {
            tooltip.add(Component.literal("Channel: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Items").withStyle(ChatFormatting.GREEN)));

            var mode = itemPipe.getMode(side);
            String modeLabel = mode == com.cosmicchew.terminalmod.block.entity.PipeMode.PASSIVE ? "Normal" : mode.getLabel();
            ChatFormatting modeColor = switch (mode) {
                case EXTRACT -> ChatFormatting.GREEN;
                case REQUEST -> ChatFormatting.GOLD;
                case PASSIVE -> ChatFormatting.WHITE;
            };
            tooltip.add(Component.literal("Side (" + side.getName().toUpperCase() + "): ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(modeLabel).withStyle(modeColor)));

            int speed = itemPipe.getSpeedUpgradeCount(side);
            int stack = itemPipe.getStackUpgradeCount(side);
            if (speed > 0 || stack > 0) {
                tooltip.add(Component.literal("Upgrades: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(speed + " Speed").withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(stack + " Stack").withStyle(ChatFormatting.GREEN)));
            }
            if (itemPipe.isRoundRobin(side)) {
                tooltip.add(Component.literal("Routing: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Round-Robin").withStyle(ChatFormatting.LIGHT_PURPLE)));
            }
        } else if (be instanceof FluidPipeBlockEntity fluidPipe) {
            tooltip.add(Component.literal("Channel: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Fluids").withStyle(ChatFormatting.AQUA)));

            var mode = fluidPipe.getMode(side);
            String modeLabel = mode == com.cosmicchew.terminalmod.block.entity.PipeMode.PASSIVE ? "Normal" : mode.getLabel();
            ChatFormatting modeColor = switch (mode) {
                case EXTRACT -> ChatFormatting.GREEN;
                case REQUEST -> ChatFormatting.AQUA;
                case PASSIVE -> ChatFormatting.WHITE;
            };
            tooltip.add(Component.literal("Side (" + side.getName().toUpperCase() + "): ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(modeLabel).withStyle(modeColor)));

            if (mode != com.cosmicchew.terminalmod.block.entity.PipeMode.PASSIVE) {
                tooltip.add(Component.literal("Rate: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(fluidPipe.getEffectiveTransferAmount(side) + " mB").withStyle(ChatFormatting.AQUA)));
            }

            int speed = fluidPipe.getSpeedUpgradeCount(side);
            int stack = fluidPipe.getStackUpgradeCount(side);
            if (speed > 0 || stack > 0) {
                tooltip.add(Component.literal("Upgrades: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(speed + " Speed").withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(stack + " Stack").withStyle(ChatFormatting.GREEN)));
            }
            if (fluidPipe.isRoundRobin(side)) {
                tooltip.add(Component.literal("Routing: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Round-Robin").withStyle(ChatFormatting.GOLD)));
            }
        } else if (be instanceof PowerCableBlockEntity powerCable) {
            tooltip.add(Component.literal("Channel: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Power (FE)").withStyle(ChatFormatting.GOLD)));

            CableSideMode mode = powerCable.getSideMode(side);
            tooltip.add(Component.literal("Side (" + side.getName().toUpperCase() + "): ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(mode.getDisplayName()).withStyle(getModeColor(mode))));
        }
    }

    private static ChatFormatting getModeColor(CableSideMode mode) {
        return switch (mode) {
            case NORMAL -> ChatFormatting.WHITE;
            case EXTRACT -> ChatFormatting.GOLD;
            case INSERT -> ChatFormatting.GREEN;
            case DISABLED -> ChatFormatting.RED;
        };
    }
}
