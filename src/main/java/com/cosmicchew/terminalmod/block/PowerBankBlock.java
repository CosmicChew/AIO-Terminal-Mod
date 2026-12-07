package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.TinSnippersItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class PowerBankBlock extends Block implements EntityBlock, com.cosmicchew.terminalmod.block.multiblock.IMultiblockPreviewProvider {
    private final PowerBankTier tier;

    @Override
    public int getBlueprintStructureType() {
        return com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK;
    }

    @Override
    public boolean isPreviewFormed(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PowerBankBlockEntity bank && bank.isFormed();
    }

    public PowerBankBlock(Properties properties, PowerBankTier tier) {
        super(properties);
        this.tier = tier;
    }

    public PowerBankTier getTier() { return tier; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            PowerBankMultiblock.notifyNearbyPowerBanks(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        PowerBankMultiblock.notifyNearbyPowerBanks(level, pos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerBankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ModBlockEntities.POWER_BANK_BLOCK_ENTITY.get()
                ? (lvl, pos, st, be) -> ((PowerBankBlockEntity) be).serverTick(lvl, pos, st)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!level.isClientSide() && stack.getItem() instanceof TinSnippersItem && level.getBlockEntity(pos) instanceof PowerBankBlockEntity bank) {
            var mb = bank.revalidateMultiblock();
            String msg = mb.message() + " | "
                    + String.format(Locale.US, "%,d / %,d FE (%,d FE/t)",
                    bank.getStoredEnergyLong(), bank.getEffectiveCapacity(), bank.getEffectiveTransferRate());
            player.sendSystemMessage(Component.literal(msg).withStyle(mb.valid() ? ChatFormatting.AQUA : ChatFormatting.YELLOW));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof PowerBankBlockEntity bank) {
            if (!level.isClientSide()) {
                if (player.isShiftKeyDown()) {
                    bank.runDiagnosticScan(player);
                } else {
                    var mb = bank.revalidateMultiblock();
                    player.sendSystemMessage(Component.literal(tier.getDisplayName() + ": "
                            + String.format(Locale.US, "%,d / %,d FE", bank.getStoredEnergyLong(), bank.getEffectiveCapacity())
                            + String.format(Locale.US, " | Rate: %,d FE/t", bank.getEffectiveTransferRate())
                            + (mb.valid() ? " [" + mb.sizeX() + "x" + mb.sizeY() + "x" + mb.sizeZ() + "]" : " [1x1x1]"))
                            .withStyle(tier.getChatColor()));
                }
            } else if (player.isShiftKeyDown() || !bank.isFormed()) {
                boolean shown = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.toggleForController(
                        level, pos, state, hitResult.getDirection());
                if (shown) {
                    int s = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.getSelectedSize();
                    player.sendOverlayMessage(Component.translatable("aioterminalmod.message.power_bank.port_silhouette", s, s, s)
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendOverlayMessage(Component.translatable("aioterminalmod.message.power_bank.silhouette_hidden")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}