package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Reusable Structure Blueprint item for Nuclear Reactor, Industrial Steam Turbine,
 * and Battery Bank multiblocks. Projects an in-world build silhouette and can be
 * loaded into an AIO Construction Robot's Blueprint slot.
 */
public class StructureBlueprintItem extends Item {
    public interface ClientPreviewHandler {
        void onUseOnBlock(StructureBlueprintItem item, Level level, BlockPos clickedPos, Direction face, Player player, boolean shift);
        void onUseInAir(StructureBlueprintItem item, Level level, Player player, boolean shift);
    }

    public static ClientPreviewHandler clientHandler = null;

    private final int structureType;
    private final int defaultSize;

    public StructureBlueprintItem(int structureType, int defaultSize, Properties properties) {
        super(properties);
        this.structureType = structureType;
        this.defaultSize = defaultSize;
    }

    public int getStructureType() {
        return structureType;
    }

    public int getDefaultSize() {
        return defaultSize;
    }

    public static StructureBlueprintData buildBlueprintData(int structureType, int size) {
        return com.cosmicchew.terminalmod.entity.RobotBlueprintHelper.buildBuiltinBlueprint(structureType, size);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide() && player != null && clientHandler != null) {
            clientHandler.onUseOnBlock(this, level, context.getClickedPos(), context.getClickedFace(), player, player.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() && clientHandler != null) {
            clientHandler.onUseInAir(this, level, player, player.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        String typeNameKey = switch (structureType) {
            case MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE -> "multiblock.aioterminalmod.steam_turbine";
            case MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK -> "multiblock.aioterminalmod.power_bank";
            default -> "multiblock.aioterminalmod.nuclear_reactor";
        };
        tooltipAdder.accept(Component.translatable(typeNameKey).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.structure_blueprint.use")
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.structure_blueprint.shift")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.structure_blueprint.robot")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.structure_blueprint.duplicate")
                .withStyle(ChatFormatting.DARK_GREEN));
    }
}
