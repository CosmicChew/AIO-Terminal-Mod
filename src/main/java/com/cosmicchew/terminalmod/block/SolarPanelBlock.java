package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Low-profile 3D photovoltaic solar panel block scaled across all 4 {@link MachineTier}s.
 */
public class SolarPanelBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);

    private final MachineTier tier;

    public SolarPanelBlock(Properties properties, MachineTier tier) {
        super(properties);
        this.tier = tier;
    }

    public MachineTier getTier() {
        return tier;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SolarPanelBlockEntity solar) {
            player.sendOverlayMessage(Component.literal(tier.getDisplayName() + " Solar Panel: ")
                    .withStyle(tier.getChatColor(), ChatFormatting.BOLD)
                    .append(Component.literal(String.format(Locale.US, "+%,d FE/t", solar.getCurrentGeneration()))
                            .withStyle(solar.getCurrentGeneration() > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY))
                    .append(Component.literal(String.format(Locale.US, " | %,d / %,d FE", solar.getStoredEnergy(), solar.getMaxEnergy()))
                            .withStyle(ChatFormatting.YELLOW)));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ModBlockEntities.SOLAR_PANEL_BLOCK_ENTITY.get()
                ? (lvl, pos, st, be) -> ((SolarPanelBlockEntity) be).tick(lvl, pos, st)
                : null;
    }
}
