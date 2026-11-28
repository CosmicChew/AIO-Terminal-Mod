package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.FluidGeneratorBlock;
import com.cosmicchew.terminalmod.block.FluidPipeBlock;
import com.cosmicchew.terminalmod.block.FluidTankBlock;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.PowerCableBlock;
import com.cosmicchew.terminalmod.block.SolidGeneratorBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.FluidTankMultiblock;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    public static Direction getTargetDirection(BlockPos pos, Vec3 hitLocation, Direction clickedFace) {
        double rx = hitLocation.x - pos.getX();
        double ry = hitLocation.y - pos.getY();
        double rz = hitLocation.z - pos.getZ();

        if (rx > 11.0 / 16.0) return Direction.EAST;
        if (rx < 5.0 / 16.0) return Direction.WEST;
        if (ry > 11.0 / 16.0) return Direction.UP;
        if (ry < 5.0 / 16.0) return Direction.DOWN;
        if (rz > 11.0 / 16.0) return Direction.SOUTH;
        if (rz < 5.0 / 16.0) return Direction.NORTH;

        return clickedFace;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        // 1. Sneaking (Shift + Right-Click): Instant Dismantle
        if (player != null && player.isShiftKeyDown()) {
            if (!NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Only the Owner can dismantle this block.").withStyle(ChatFormatting.RED));
                }
                return InteractionResult.FAIL;
            }

            ItemStack dropStack = ItemStack.EMPTY;
            BlockEntity be = level.getBlockEntity(pos);

            if (block instanceof TerminalBlock && be instanceof TerminalBlockEntity terminalBe) {
                dropStack = terminalBe.createItemWithData(block);
            } else if (block instanceof com.cosmicchew.terminalmod.block.DriveBayBlock && be instanceof com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity) {
                dropStack = new ItemStack(block);
            } else if (block instanceof com.cosmicchew.terminalmod.block.CreativeEnergyCellBlock) {
                dropStack = new ItemStack(block);
            } else if (block instanceof com.cosmicchew.terminalmod.block.DiskWorkbenchBlock) {
                dropStack = new ItemStack(block);
            } else if ((block instanceof FluidTankBlock || block instanceof com.cosmicchew.terminalmod.block.TankValveBlock) && be instanceof FluidTankBlockEntity tankBe) {
                if (level.isClientSide()) {
                    return InteractionResult.SUCCESS;
                }
                dropStack = FluidTankMultiblock.dismantleWithWrench(level, pos, player);
                if (!dropStack.isEmpty()) {
                    if (!player.getInventory().add(dropStack)) {
                        player.drop(dropStack, false);
                    }
                    level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                    return InteractionResult.SUCCESS;
                }
            } else if (block instanceof FluidPipeBlock && be instanceof FluidPipeBlockEntity pipeBe) {
                dropStack = pipeBe.createItemWithData(block);
            } else if (block instanceof ItemPipeBlock && be instanceof ItemPipeBlockEntity pipeBe) {
                dropStack = pipeBe.createItemWithData(block);
            } else if (block instanceof PowerCableBlock && be instanceof PowerCableBlockEntity cableBe) {
                dropStack = cableBe.createItemWithData(block);
            } else if (block instanceof UniversalCableBlock && be instanceof UniversalCableBlockEntity cableBe) {
                dropStack = cableBe.createItemWithData(block);
            } else if (block instanceof com.cosmicchew.terminalmod.block.EnergyCellBlock && be instanceof com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity cellBe) {
                dropStack = cellBe.createItemWithData(block);
            } else if (block instanceof SolidGeneratorBlock || block instanceof FluidGeneratorBlock) {
                dropStack = new ItemStack(block);
            }

            if (!dropStack.isEmpty()) {
                if (!level.isClientSide()) {
                    if (be instanceof ItemPipeBlockEntity pBe) {
                        net.minecraft.world.Containers.dropContents(level, pos, pBe.getUpgradeContainer());
                    } else if (be instanceof FluidPipeBlockEntity fBe) {
                        net.minecraft.world.Containers.dropContents(level, pos, fBe.getUpgradeContainer());
                    } else if (be instanceof UniversalCableBlockEntity uBe) {
                        net.minecraft.world.Containers.dropContents(level, pos, uBe.getUpgradeContainer());
                    } else if (be instanceof net.minecraft.world.Container container) {
                        net.minecraft.world.Containers.dropContents(level, pos, container);
                    }
                    level.removeBlock(pos, false);
                    if (!player.getInventory().add(dropStack)) {
                        player.drop(dropStack, false);
                    }
                    level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
                return InteractionResult.SUCCESS;
            }
        }

        // 2. Regular Right-Click (without sneaking)
        if (player != null && !player.isShiftKeyDown()) {
            // A) Conduit Arm Connection Mode Cycling
            boolean isConduit = (block instanceof ItemPipeBlock
                    || block instanceof FluidPipeBlock
                    || block instanceof UniversalCableBlock
                    || block instanceof PowerCableBlock);

            boolean isRotatable = (block instanceof TerminalBlock
                    || block instanceof com.cosmicchew.terminalmod.block.DriveBayBlock
                    || block instanceof SolidGeneratorBlock
                    || block instanceof FluidGeneratorBlock
                    || block instanceof com.cosmicchew.terminalmod.block.EnergyCellBlock
                    || block instanceof com.cosmicchew.terminalmod.block.TankValveBlock);

            if (isConduit || isRotatable) {
                if (!NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                    if (!level.isClientSide()) {
                        player.sendOverlayMessage(Component.literal("Access Denied: Only the Owner can rotate this block.").withStyle(ChatFormatting.RED));
                    }
                    return InteractionResult.FAIL;
                }
            }

            if (isConduit) {
                Direction targetDir = getTargetDirection(pos, context.getClickLocation(), context.getClickedFace());
                CableSideMode newMode = null;
                BlockEntity be = level.getBlockEntity(pos);

                if (block instanceof UniversalCableBlock && be instanceof UniversalCableBlockEntity cableBe) {
                    newMode = cableBe.cycleSideMode(targetDir, null);
                } else if (block instanceof PowerCableBlock && be instanceof PowerCableBlockEntity cableBe) {
                    newMode = cableBe.cycleSideMode(targetDir, null);
                } else if (block instanceof ItemPipeBlock && be instanceof ItemPipeBlockEntity pipeBe) {
                    newMode = pipeBe.cycleSideMode(targetDir);
                } else if (block instanceof FluidPipeBlock && be instanceof FluidPipeBlockEntity pipeBe) {
                    newMode = pipeBe.cycleSideMode(targetDir);
                }

                if (newMode != null) {
                    if (!level.isClientSide()) {
                        level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                        // Adjacent block query for action-bar feedback
                        BlockPos adjPos = pos.relative(targetDir);
                        BlockState adjState = level.getBlockState(adjPos);
                        boolean hasAdj = !adjState.isAir();
                        Component adjName = hasAdj ? adjState.getBlock().getName() : null;

                        String dirName = targetDir.getName().substring(0, 1).toUpperCase() + targetDir.getName().substring(1);
                        String modeText = switch (newMode) {
                            case NORMAL -> "Normal";
                            case EXTRACT -> "Extract";
                            case INSERT -> (block instanceof ItemPipeBlock) ? "Request" : "Insert";
                            case DISABLED -> "Disconnected";
                        };
                        ChatFormatting modeColor = switch (newMode) {
                            case NORMAL -> ChatFormatting.GREEN;
                            case EXTRACT -> ChatFormatting.GOLD;
                            case INSERT -> ChatFormatting.AQUA;
                            case DISABLED -> ChatFormatting.RED;
                        };

                        MutableComponent msg = Component.literal(dirName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
                        if (hasAdj && adjName != null) {
                            msg.append(Component.literal(" [").withStyle(ChatFormatting.GRAY))
                               .append(adjName.copy().withStyle(ChatFormatting.WHITE))
                               .append(Component.literal("]").withStyle(ChatFormatting.GRAY));
                        }
                        msg.append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                           .append(Component.literal(modeText).withStyle(modeColor, ChatFormatting.BOLD));

                        player.sendOverlayMessage(msg);
                    }
                    return InteractionResult.SUCCESS;
                }
            }

            // B) Terminal Block & Generator Rotation (Clockwise around Y-axis)
            if (block instanceof TerminalBlock) {
                Direction currentFacing = state.getValue(TerminalBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(TerminalBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            } else if (block instanceof com.cosmicchew.terminalmod.block.DriveBayBlock) {
                Direction currentFacing = state.getValue(com.cosmicchew.terminalmod.block.DriveBayBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(com.cosmicchew.terminalmod.block.DriveBayBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            } else if (block instanceof SolidGeneratorBlock) {
                Direction currentFacing = state.getValue(SolidGeneratorBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(SolidGeneratorBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            } else if (block instanceof FluidGeneratorBlock) {
                Direction currentFacing = state.getValue(FluidGeneratorBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(FluidGeneratorBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            } else if (block instanceof com.cosmicchew.terminalmod.block.EnergyCellBlock) {
                Direction currentFacing = state.getValue(com.cosmicchew.terminalmod.block.EnergyCellBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(com.cosmicchew.terminalmod.block.EnergyCellBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            } else if (block instanceof com.cosmicchew.terminalmod.block.TankValveBlock) {
                Direction currentFacing = state.getValue(com.cosmicchew.terminalmod.block.TankValveBlock.FACING);
                Direction nextFacing = currentFacing.getClockWise();
                BlockState newState = state.setValue(com.cosmicchew.terminalmod.block.TankValveBlock.FACING, nextFacing);
                if (!level.isClientSide()) {
                    level.setBlock(pos, newState, 3);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be != null) be.setChanged();
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);

                    String facingName = nextFacing.getName().substring(0, 1).toUpperCase() + nextFacing.getName().substring(1);
                    player.sendOverlayMessage(
                            Component.literal("Facing: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(facingName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    );
                }
                return InteractionResult.SUCCESS;
            }
        }

        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Terminal Mod Engineer's Wrench")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Shift + Right-Click to instantly dismantle:")
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("  - Terminal Blocks (all contents & cards preserved)")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("  - Fluid Tanks (all stored fluids preserved)")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("  - Item Pipes, Fluid Pipes & Universal Cables")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("  - Power Cables & Generators")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("• Right-Click pipe arms to cycle connection modes")
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Right-Click Terminal or Generator to rotate facing")
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Dismantled blocks are placed directly into inventory")
                .withStyle(ChatFormatting.AQUA));
    }
}
