package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.DecontaminationScrubberBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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

/**
 * Decontamination Scrubber: consumes Water + FE to accelerate chunk radiation recovery by 15x in a 3x3 chunk area.
 */
public class DecontaminationScrubberBlock extends Block implements EntityBlock {
    public DecontaminationScrubberBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DecontaminationScrubberBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ModBlockEntities.DECONTAMINATION_SCRUBBER_BLOCK_ENTITY.get()
                ? (lvl, p, st, be) -> ((DecontaminationScrubberBlockEntity) be).serverTick(lvl, p)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DecontaminationScrubberBlockEntity scrubber) {
            if (scrubber.tryFillWaterBucket(player, hand, stack)) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DecontaminationScrubberBlockEntity scrubber) {
            player.sendSystemMessage(Component.literal(String.format(Locale.US,
                            "Decontamination Scrubber -> FE: %,d / %,d | Water: %,d / %,d mB | 15x 3x3 Chunk Scrubbing",
                            scrubber.getStoredEnergy(), DecontaminationScrubberBlockEntity.MAX_ENERGY,
                            scrubber.getWaterAmount(), DecontaminationScrubberBlockEntity.WATER_CAPACITY))
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }
}
