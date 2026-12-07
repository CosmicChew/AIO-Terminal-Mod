package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AioOrbitalSolarReceiverBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class AioOrbitalSolarReceiverBlock extends BaseEntityBlock {
    public static final MapCodec<AioOrbitalSolarReceiverBlock> CODEC = simpleCodec(AioOrbitalSolarReceiverBlock::new);

    public AioOrbitalSolarReceiverBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AioOrbitalSolarReceiverBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ModBlockEntities.AIO_ORBITAL_SOLAR_RECEIVER_BE.get(),
                AioOrbitalSolarReceiverBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AioOrbitalSolarReceiverBlockEntity be) {
            player.sendOverlayMessage(Component.literal(String.format(Locale.US,
                    "Orbital Solar Receiver: %,d / %,d FE (+50,000 FE/t orbital beam)",
                    be.getStoredEnergy(), AioOrbitalSolarReceiverBlockEntity.MAX_ENERGY)).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }
}
