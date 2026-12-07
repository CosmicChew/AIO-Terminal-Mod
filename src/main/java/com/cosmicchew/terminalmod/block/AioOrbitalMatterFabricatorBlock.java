package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AioOrbitalMatterFabricatorBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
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

public class AioOrbitalMatterFabricatorBlock extends BaseEntityBlock {
    public static final MapCodec<AioOrbitalMatterFabricatorBlock> CODEC = simpleCodec(AioOrbitalMatterFabricatorBlock::new);

    public AioOrbitalMatterFabricatorBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AioOrbitalMatterFabricatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ModBlockEntities.AIO_ORBITAL_MATTER_FABRICATOR_BE.get(),
                AioOrbitalMatterFabricatorBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AioOrbitalMatterFabricatorBlockEntity be) {
            player.sendOverlayMessage(Component.literal(String.format(Locale.US,
                    "Orbital Matter Fabricator: %,d / %,d FE (Synthesizes rare ores -> adjacent chests)",
                    be.getStoredEnergy(), AioOrbitalMatterFabricatorBlockEntity.MAX_ENERGY)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof AioOrbitalMatterFabricatorBlockEntity be) {
            Containers.dropContents(level, pos, be);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
