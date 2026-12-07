package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.IonosphericLightningSpireBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class IonosphericLightningSpireBlock extends BaseEntityBlock {
    public static final MapCodec<IonosphericLightningSpireBlock> CODEC = simpleCodec(IonosphericLightningSpireBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public IonosphericLightningSpireBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IonosphericLightningSpireBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ModBlockEntities.IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY.get(),
                IonosphericLightningSpireBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IonosphericLightningSpireBlockEntity be) {
            String weather = level.isThundering() ? "Thunderstorm (800 FE/t + 30 mB/t + Lightning)"
                    : (level.isRaining() ? "Rain (250 FE/t + 15 mB/t)" : "Clear (25 FE/t trickle)");
            player.sendOverlayMessage(Component.literal(String.format(Locale.US,
                    "Spire: %,d / %,d FE | Heavy Water: %,d / %,d mB | %s",
                    be.getStoredEnergy(), IonosphericLightningSpireBlockEntity.MAX_ENERGY,
                    be.getHeavyWaterAmount(), IonosphericLightningSpireBlockEntity.MAX_FLUID,
                    weather)).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }
}
