package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class PowerBankPortBlock extends Block implements EntityBlock {
    public PowerBankPortBlock(Properties properties) {
        super(properties);
    }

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
        return new PowerBankPortBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (player.isShiftKeyDown() && (stack.isEmpty()
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TerminalItem
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TinSnippersItem)) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PowerBankPortBlockEntity port) {
                PowerBankBlockEntity ctrl = port.getController();
                if (ctrl != null) {
                    ctrl.runDiagnosticScan(player);
                } else {
                    var diag = PowerBankMultiblock.validateWithDiagnostics(level, pos);
                    PowerBankBlockEntity.sendDiagnosticToPlayer(level, player, diag);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof PowerBankPortBlockEntity port) {
            PowerBankBlockEntity ctrl = port.getController();
            if (!level.isClientSide()) {
                if (ctrl == null) {
                    BlockPos ctrlPos = com.cosmicchew.terminalmod.block.multiblock.MultiblockHelper.findConnectedController(
                            level, pos, PowerBankMultiblock.MAX_SIZE, PowerBankMultiblock::isShellBlock,
                            st -> st.getBlock() instanceof PowerBankBlock);
                    if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof PowerBankBlockEntity foundCtrl) {
                        foundCtrl.revalidateMultiblock();
                        ctrl = foundCtrl;
                    }
                }
                if (ctrl != null) {
                    if (player.isShiftKeyDown()) {
                        ctrl.runDiagnosticScan(player);
                    } else {
                        var mb = ctrl.revalidateMultiblock();
                        if (mb.valid()) {
                            player.sendSystemMessage(Component.literal("Substation Port -> " + ctrl.getTier().getDisplayName() + ": "
                                    + String.format(Locale.US, "%,d / %,d FE (%,d FE/t)",
                                    ctrl.getStoredEnergyLong(), ctrl.getEffectiveCapacity(), ctrl.getEffectiveTransferRate()))
                                    .withStyle(ChatFormatting.AQUA));
                        } else {
                            ctrl.runDiagnosticScan(player);
                        }
                    }
                } else {
                    var diag = PowerBankMultiblock.validateWithDiagnostics(level, pos);
                    PowerBankBlockEntity.sendDiagnosticToPlayer(level, player, diag);
                }
            } else if (ctrl == null || player.isShiftKeyDown()) {
                boolean shown = com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.toggleAutoGuideAt(
                        level, pos, hitResult.getDirection(),
                        com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.BlueprintType.POWER_BANK);
                if (shown) {
                    int s = com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.getSelectedSize();
                    player.sendSystemMessage(Component.translatable("aioterminalmod.message.power_bank.port_silhouette", s, s, s)
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.translatable("aioterminalmod.message.power_bank.silhouette_hidden")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}