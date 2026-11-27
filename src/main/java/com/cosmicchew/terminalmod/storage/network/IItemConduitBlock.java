package com.cosmicchew.terminalmod.storage.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;

/**
 * Common conduit interface for blocks that act as item-carrying network nodes
 * for the Storage Grid (e.g., ItemPipeBlock and UniversalCableBlock).
 */
public interface IItemConduitBlock {
    boolean canConduitConnect(LevelReader level, BlockPos pos, Direction direction);
}
