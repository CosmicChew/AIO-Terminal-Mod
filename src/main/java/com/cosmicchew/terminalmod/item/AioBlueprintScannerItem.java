package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * AIO Blueprint Scanner:
 * - Right-click Corner 1 and Corner 2 in-world to define a 3D bounding box (up to 32x32x32).
 * - Shift-Right-Click to capture the structure into {@link StructureBlueprintData}.
 * - Shift-Right-Click air to clear corners.
 * - Holding a scanned blueprint projects a rotatable 90-degree ghost preview (Shift+Scroll).
 */
public class AioBlueprintScannerItem extends Item {
    public static final int MODE_BOX_SELECT = 0;
    public static final int MODE_STRUCTURE_SCAN = 1;

    public AioBlueprintScannerItem(Properties properties) {
        super(properties);
    }

    public static int getScannerMode(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.SCANNER_MODE.get(), MODE_BOX_SELECT);
    }

    @Nullable
    public static String getMatchedSpec(ItemStack stack) {
        return stack.get(ModDataComponents.SCANNER_MATCHED_SPEC.get());
    }

    @Nullable
    public static StructureBlueprintData getBlueprint(ItemStack stack) {
        return stack.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
    }

    @Nullable
    public static BlockPos getCorner1(ItemStack stack) {
        return stack.get(ModDataComponents.SCANNER_CORNER_1.get());
    }

    @Nullable
    public static BlockPos getCorner2(ItemStack stack) {
        return stack.get(ModDataComponents.SCANNER_CORNER_2.get());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getBlueprint(stack) != null || super.isFoil(stack);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            BlockPos c1 = getCorner1(stack);
            BlockPos c2 = getCorner2(stack);
            if (c1 != null && c2 != null) {
                return tryCapture(level, player, stack, c1, c2);
            }
            if (c1 != null || c2 != null) {
                if (!level.isClientSide()) {
                    stack.remove(ModDataComponents.SCANNER_CORNER_1.get());
                    stack.remove(ModDataComponents.SCANNER_CORNER_2.get());
                    player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.cleared")
                            .withStyle(ChatFormatting.YELLOW));
                }
                return InteractionResult.SUCCESS;
            }
            if (!level.isClientSide()) {
                int nextMode = getScannerMode(stack) == MODE_BOX_SELECT ? MODE_STRUCTURE_SCAN : MODE_BOX_SELECT;
                stack.set(ModDataComponents.SCANNER_MODE.get(), nextMode);
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7F, 1.35F);
                player.sendOverlayMessage(Component.translatable(
                        nextMode == MODE_STRUCTURE_SCAN
                                ? "aioterminalmod.message.scanner.mode_spec"
                                : "aioterminalmod.message.scanner.mode_box"
                ).withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos();

        if (player.isShiftKeyDown()) {
            BlockPos c1 = getCorner1(stack);
            BlockPos c2 = getCorner2(stack);
            if (c1 != null && c2 != null) {
                return tryCapture(level, player, stack, c1, c2);
            }
            if (c1 != null || c2 != null) {
                if (!level.isClientSide()) {
                    stack.remove(ModDataComponents.SCANNER_CORNER_1.get());
                    stack.remove(ModDataComponents.SCANNER_CORNER_2.get());
                    player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.cleared")
                            .withStyle(ChatFormatting.YELLOW));
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        if (getScannerMode(stack) == MODE_STRUCTURE_SCAN) {
            return tryStructureSpecScan(level, player, stack, pos);
        }

        if (!level.isClientSide()) {
            BlockPos c1 = getCorner1(stack);
            BlockPos c2 = getCorner2(stack);
            if (c1 == null || c2 != null) {
                stack.set(ModDataComponents.SCANNER_CORNER_1.get(), pos.immutable());
                stack.remove(ModDataComponents.SCANNER_CORNER_2.get());
                player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.corner1",
                        pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA));
            } else {
                stack.set(ModDataComponents.SCANNER_CORNER_2.get(), pos.immutable());
                player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.corner2",
                        pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GREEN));
            }
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 1.3F);
        }
        return InteractionResult.SUCCESS;
    }

    private InteractionResult tryStructureSpecScan(Level level, Player player, ItemStack stack, BlockPos seedPos) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        Map<BlockPos, BlockState> scanned = com.cosmicchew.terminalmod.compat.multiblock.ExternalMultiblockAdapter.floodFillStructure(level, seedPos);
        if (scanned.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.empty")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        BlockPos min = new BlockPos(
                scanned.keySet().stream().mapToInt(BlockPos::getX).min().orElse(seedPos.getX()),
                scanned.keySet().stream().mapToInt(BlockPos::getY).min().orElse(seedPos.getY()),
                scanned.keySet().stream().mapToInt(BlockPos::getZ).min().orElse(seedPos.getZ())
        );
        BlockPos max = new BlockPos(
                scanned.keySet().stream().mapToInt(BlockPos::getX).max().orElse(seedPos.getX()),
                scanned.keySet().stream().mapToInt(BlockPos::getY).max().orElse(seedPos.getY()),
                scanned.keySet().stream().mapToInt(BlockPos::getZ).max().orElse(seedPos.getZ())
        );

        if (!FtbSecurityCompat.canAutomateAt(level, min, max)) {
            player.sendOverlayMessage(Component.literal("Access Denied: Protected by FTB Chunks/Security.")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        var match = com.cosmicchew.terminalmod.compat.multiblock.ExternalMultiblockAdapter.matchAndComplete(
                level, seedPos, scanned, player.getDirection());
        stack.remove(ModDataComponents.SCANNER_CORNER_1.get());
        stack.remove(ModDataComponents.SCANNER_CORNER_2.get());

        if (match != null) {
            stack.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), match.blueprintData());
            String specLabel = match.specName() + " (" + match.alignedFacing().getName().toUpperCase() + ")";
            stack.set(ModDataComponents.SCANNER_MATCHED_SPEC.get(), specLabel);
            level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.35F);
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.matched_spec",
                    match.specName(), match.alignedFacing().getName().toUpperCase(), match.blueprintData().blocks().size())
                    .withStyle(ChatFormatting.GREEN));
        } else {
            String dirName = player.getDirection().getName().toUpperCase();
            StructureBlueprintData data = StructureBlueprintData.capture(
                    "Scanned Structure (" + dirName + ")",
                    min, max,
                    pos -> scanned.getOrDefault(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()),
                    true
            );
            stack.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), data);
            stack.remove(ModDataComponents.SCANNER_MATCHED_SPEC.get());
            level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.25F);
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.captured",
                    data.blocks().size(), data.dimensions().getX(), data.dimensions().getY(), data.dimensions().getZ())
                    .withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    private InteractionResult tryCapture(Level level, Player player, ItemStack stack, BlockPos c1, BlockPos c2) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        BlockPos min = new BlockPos(Math.min(c1.getX(), c2.getX()), Math.min(c1.getY(), c2.getY()), Math.min(c1.getZ(), c2.getZ()));
        BlockPos max = new BlockPos(Math.max(c1.getX(), c2.getX()), Math.max(c1.getY(), c2.getY()), Math.max(c1.getZ(), c2.getZ()));
        int sx = max.getX() - min.getX() + 1;
        int sy = max.getY() - min.getY() + 1;
        int sz = max.getZ() - min.getZ() + 1;

        if (sx > StructureBlueprintData.MAX_AXIS_SIZE || sy > StructureBlueprintData.MAX_AXIS_SIZE || sz > StructureBlueprintData.MAX_AXIS_SIZE) {
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.too_large",
                    StructureBlueprintData.MAX_AXIS_SIZE).withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        if (!FtbSecurityCompat.canAutomateAt(level, min, max)) {
            player.sendOverlayMessage(Component.literal("Access Denied: Protected by FTB Chunks/Security.")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }

        StructureBlueprintData data = StructureBlueprintData.capture("Scanned Structure", min, max, level::getBlockState);
        if (data.blocks().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.empty")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        stack.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), data);
        stack.remove(ModDataComponents.SCANNER_CORNER_1.get());
        stack.remove(ModDataComponents.SCANNER_CORNER_2.get());
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.25F);
        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.captured",
                data.blocks().size(), sx, sy, sz).withStyle(ChatFormatting.GREEN));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int mode = getScannerMode(stack);
        tooltipAdder.accept(Component.translatable(
                mode == MODE_STRUCTURE_SCAN
                        ? "tooltip.aioterminalmod.aio_blueprint_scanner.mode_spec"
                        : "tooltip.aioterminalmod.aio_blueprint_scanner.mode_box"
        ).withStyle(ChatFormatting.AQUA));
        String spec = getMatchedSpec(stack);
        if (spec != null && !spec.isBlank()) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.aio_blueprint_scanner.matched_spec", spec)
                    .withStyle(ChatFormatting.GOLD));
        }
        StructureBlueprintData bp = getBlueprint(stack);
        if (bp == null) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.aio_blueprint_scanner.empty")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        BlockPos dim = bp.dimensions();
        tooltipAdder.accept(Component.literal(bp.name()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal(String.format("Size: %dx%dx%d | Blocks: %d",
                dim.getX(), dim.getY(), dim.getZ(), bp.blocks().size())).withStyle(ChatFormatting.GREEN));

        Map<Block, Integer> counts = new LinkedHashMap<>();
        for (var entry : bp.blocks()) {
            if (entry.paletteIndex() >= 0 && entry.paletteIndex() < bp.palette().size()) {
                BlockState st = bp.palette().get(entry.paletteIndex());
                counts.merge(st.getBlock(), 1, Integer::sum);
            }
        }
        counts.entrySet().stream()
                .sorted(Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3)
                .forEach(e -> tooltipAdder.accept(Component.literal("• " + e.getValue() + "x ")
                        .append(e.getKey().getName()).withStyle(ChatFormatting.GRAY)));
    }
}
