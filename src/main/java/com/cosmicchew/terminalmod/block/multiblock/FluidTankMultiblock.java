package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.FluidTankBlock;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class FluidTankMultiblock {
    public static final int MAX_WIDTH = 3;
    public static final int MAX_DEPTH = 3;
    public static final int MAX_HEIGHT = 32;
    public static final int MAX_FOOTPRINT = 3;
    public static final long BASE_CAPACITY_MB = 20_000L;

    public static int getMaxWidth() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getTankMaxWidth();
    }

    public static int getMaxDepth() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getTankMaxWidth();
    }

    public static int getMaxHeight() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getTankMaxHeight();
    }

    public static long getBaseCapacity() {
        return (long) com.cosmicchew.terminalmod.config.ServerConfig.getTankCapacityPerBlock();
    }

    public static final Comparator<BlockPos> BLOCK_POS_COMPARATOR = (a, b) -> {
        int c = Integer.compare(a.getY(), b.getY());
        if (c != 0) return c;
        c = Integer.compare(a.getZ(), b.getZ());
        if (c != 0) return c;
        return Integer.compare(a.getX(), b.getX());
    };

    public record Cuboid(BlockPos minPos, BlockPos maxPos) {
        public Cuboid {
            int minX = Math.min(minPos.getX(), maxPos.getX());
            int minY = Math.min(minPos.getY(), maxPos.getY());
            int minZ = Math.min(minPos.getZ(), maxPos.getZ());
            int maxX = Math.max(minPos.getX(), maxPos.getX());
            int maxY = Math.max(minPos.getY(), maxPos.getY());
            int maxZ = Math.max(minPos.getZ(), maxPos.getZ());
            maxX = Math.min(maxX, minX + getMaxWidth() - 1);
            maxY = Math.min(maxY, minY + getMaxHeight() - 1);
            maxZ = Math.min(maxZ, minZ + getMaxDepth() - 1);
            minPos = new BlockPos(minX, minY, minZ);
            maxPos = new BlockPos(maxX, maxY, maxZ);
        }

        public int width() {
            return maxPos.getX() - minPos.getX() + 1;
        }

        public int height() {
            return maxPos.getY() - minPos.getY() + 1;
        }

        public int depth() {
            return maxPos.getZ() - minPos.getZ() + 1;
        }

        public int volume() {
            return width() * height() * depth();
        }

        public boolean contains(BlockPos pos) {
            return pos.getX() >= minPos.getX() && pos.getX() <= maxPos.getX()
                    && pos.getY() >= minPos.getY() && pos.getY() <= maxPos.getY()
                    && pos.getZ() >= minPos.getZ() && pos.getZ() <= maxPos.getZ();
        }

        public List<BlockPos> allPositions() {
            List<BlockPos> list = new ArrayList<>(volume());
            for (int y = minPos.getY(); y <= maxPos.getY(); y++) {
                for (int z = minPos.getZ(); z <= maxPos.getZ(); z++) {
                    for (int x = minPos.getX(); x <= maxPos.getX(); x++) {
                        list.add(new BlockPos(x, y, z));
                    }
                }
            }
            return list;
        }
    }

    /**
     * Checks if two fluid states are compatible to be merged.
     */
    public static boolean isFluidCompatible(Fluid f1, long amount1, Fluid f2, long amount2) {
        if (f1 == Fluids.EMPTY || amount1 <= 0) return true;
        if (f2 == Fluids.EMPTY || amount2 <= 0) return true;
        return f1 == f2;
    }

    @Nullable
    public static com.cosmicchew.terminalmod.block.TankTier getTankTier(Level level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof FluidTankBlock tankBlock) {
            return tankBlock.getTier();
        }
        return null;
    }

    /**
     * Finds the largest valid rectangular cuboid containing `pos` that satisfies:
     * - width <= 3, depth <= 3, height <= 32
     * - every position contains a loaded FluidTankBlockEntity
     * - all tank blocks share the exact same TankTier (TankValves may participate in a single-tier cuboid)
     * - all tanks are fluid-compatible (same fluid or empty)
     */
    @Nullable
    public static Cuboid findBestCuboid(Level level, BlockPos pos, Set<BlockPos> candidatePool) {
        if (!(level.getBlockEntity(pos) instanceof FluidTankBlockEntity targetBe)) {
            return null;
        }

        Cuboid bestCuboid = new Cuboid(pos, pos);
        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();

        // Test all possible horizontal footprints (W <= maxWidth, D <= maxDepth) that contain pos
        int maxWidth = getMaxWidth();
        int maxDepth = getMaxDepth();
        int maxHeight = getMaxHeight();
        for (int w = 1; w <= maxWidth; w++) {
            for (int d = 1; d <= maxDepth; d++) {
                for (int ox = 0; ox < w; ox++) {
                    int minX = px - ox;
                    int maxX = minX + w - 1;

                    for (int oz = 0; oz < d; oz++) {
                        int minZ = pz - oz;
                        int maxZ = minZ + d - 1;

                        // Check if layer at py is valid
                        Fluid commonFluid = Fluids.EMPTY;
                        com.cosmicchew.terminalmod.block.TankTier commonTier = null;
                        boolean footprintValid = true;

                        for (int x = minX; x <= maxX; x++) {
                            for (int z = minZ; z <= maxZ; z++) {
                                BlockPos checkPos = new BlockPos(x, py, z);
                                if (!candidatePool.contains(checkPos) || !(level.getBlockEntity(checkPos) instanceof FluidTankBlockEntity be)) {
                                    footprintValid = false;
                                    break;
                                }
                                com.cosmicchew.terminalmod.block.TankTier bt = getTankTier(level, checkPos);
                                if (bt != null) {
                                    if (commonTier == null) {
                                        commonTier = bt;
                                    } else if (commonTier != bt) {
                                        footprintValid = false;
                                        break;
                                    }
                                }
                                Fluid bf = be.getEffectiveFluid();
                                long ba = be.getEffectiveAmount();
                                if (bf != Fluids.EMPTY && ba > 0) {
                                    if (commonFluid == Fluids.EMPTY) {
                                        commonFluid = bf;
                                    } else if (commonFluid != bf) {
                                        footprintValid = false;
                                        break;
                                    }
                                }
                            }
                            if (!footprintValid) break;
                        }

                        if (!footprintValid) continue;

                        // Expand downwards
                        int minY = py;
                        while (py - minY + 1 < maxHeight) {
                            int nextY = minY - 1;
                            boolean layerOk = true;
                            com.cosmicchew.terminalmod.block.TankTier layerTier = commonTier;
                            Fluid layerFluid = commonFluid;
                            for (int x = minX; x <= maxX; x++) {
                                for (int z = minZ; z <= maxZ; z++) {
                                    BlockPos checkPos = new BlockPos(x, nextY, z);
                                    if (!candidatePool.contains(checkPos) || !(level.getBlockEntity(checkPos) instanceof FluidTankBlockEntity be)) {
                                        layerOk = false;
                                        break;
                                    }
                                    com.cosmicchew.terminalmod.block.TankTier bt = getTankTier(level, checkPos);
                                    if (bt != null) {
                                        if (layerTier == null) {
                                            layerTier = bt;
                                        } else if (layerTier != bt) {
                                            layerOk = false;
                                            break;
                                        }
                                    }
                                    Fluid bf = be.getEffectiveFluid();
                                    long ba = be.getEffectiveAmount();
                                    if (bf != Fluids.EMPTY && ba > 0) {
                                        if (layerFluid == Fluids.EMPTY) {
                                            layerFluid = bf;
                                        } else if (layerFluid != bf) {
                                            layerOk = false;
                                            break;
                                        }
                                    }
                                }
                                if (!layerOk) break;
                            }
                            if (layerOk) {
                                minY = nextY;
                                commonTier = layerTier;
                                commonFluid = layerFluid;
                            } else {
                                break;
                            }
                        }

                        // Expand upwards
                        int maxY = py;
                        while (maxY - minY + 1 < maxHeight) {
                            int nextY = maxY + 1;
                            boolean layerOk = true;
                            com.cosmicchew.terminalmod.block.TankTier layerTier = commonTier;
                            Fluid layerFluid = commonFluid;
                            for (int x = minX; x <= maxX; x++) {
                                for (int z = minZ; z <= maxZ; z++) {
                                    BlockPos checkPos = new BlockPos(x, nextY, z);
                                    if (!candidatePool.contains(checkPos) || !(level.getBlockEntity(checkPos) instanceof FluidTankBlockEntity be)) {
                                        layerOk = false;
                                        break;
                                    }
                                    com.cosmicchew.terminalmod.block.TankTier bt = getTankTier(level, checkPos);
                                    if (bt != null) {
                                        if (layerTier == null) {
                                            layerTier = bt;
                                        } else if (layerTier != bt) {
                                            layerOk = false;
                                            break;
                                        }
                                    }
                                    Fluid bf = be.getEffectiveFluid();
                                    long ba = be.getEffectiveAmount();
                                    if (bf != Fluids.EMPTY && ba > 0) {
                                        if (layerFluid == Fluids.EMPTY) {
                                            layerFluid = bf;
                                        } else if (layerFluid != bf) {
                                            layerOk = false;
                                            break;
                                        }
                                    }
                                }
                                if (!layerOk) break;
                            }
                            if (layerOk) {
                                maxY = nextY;
                                commonTier = layerTier;
                                commonFluid = layerFluid;
                            } else {
                                break;
                            }
                        }

                        Cuboid candidate = new Cuboid(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
                        if (candidate.volume() > bestCuboid.volume()) {
                            bestCuboid = candidate;
                        }
                    }
                }
            }
        }

        return bestCuboid;
    }

    /**
     * Gathers all contiguous fluid tank block positions connected to `startPos` matching `startPos`'s tier.
     */
    public static Set<BlockPos> gatherContiguousCluster(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        com.cosmicchew.terminalmod.block.TankTier startTier = getTankTier(level, startPos);
        queue.add(startPos);
        visited.add(startPos);

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.relative(dir);
                if (!visited.contains(neighbor)) {
                    if (level.getBlockEntity(neighbor) instanceof FluidTankBlockEntity) {
                        com.cosmicchew.terminalmod.block.TankTier neighborTier = getTankTier(level, neighbor);
                        if (startTier == null || neighborTier == null || startTier == neighborTier) {
                            visited.add(neighbor);
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }
        return visited;
    }

    /**
     * Called when a tank block is placed in the world.
     */
    public static void onTankPlaced(Level level, BlockPos pos) {
        if (level.isClientSide()) return;

        Set<BlockPos> cluster = gatherContiguousCluster(level, pos);
        revalidateCluster(level, cluster);
    }

    /**
     * Revalidates a cluster of tank positions into maximal valid rectangular cuboids.
     */
    public static void revalidateCluster(Level level, Set<BlockPos> pool) {
        if (level.isClientSide() || pool.isEmpty()) return;

        Set<BlockPos> remaining = new HashSet<>(pool);

        // Deterministic processing order: bottom to top, north to south, west to east
        List<BlockPos> sorted = new ArrayList<>(pool);
        sorted.sort(BLOCK_POS_COMPARATOR);

        while (!remaining.isEmpty()) {
            BlockPos seed = null;
            for (BlockPos p : sorted) {
                if (remaining.contains(p)) {
                    seed = p;
                    break;
                }
            }
            if (seed == null) break;

            Cuboid best = findBestCuboid(level, seed, remaining);
            if (best == null) {
                best = new Cuboid(seed, seed);
            }

            formMultiblock(level, best);
            for (BlockPos p : best.allPositions()) {
                remaining.remove(p);
            }
        }
    }

    /**
     * Forms a multiblock for the given cuboid.
     * The bottom-north-west block (minPos) is designated as the controller.
     */
    public static void formMultiblock(Level level, Cuboid cuboid) {
        BlockPos controllerPos = cuboid.minPos();
        BlockEntity cbe = level.getBlockEntity(controllerPos);
        if (!(cbe instanceof FluidTankBlockEntity controller)) return;

        List<BlockPos> positions = cuboid.allPositions();
        long totalCapacity = 0L;
        for (BlockPos p : positions) {
            if (level.getBlockEntity(p) instanceof FluidTankBlockEntity be) {
                totalCapacity += be.getPerBlockCapacity();
            } else {
                totalCapacity += getBaseCapacity();
            }
        }

        // Collect existing fluids
        Fluid commonFluid = Fluids.EMPTY;
        long totalFluid = 0L;

        // Check if there is an existing controller in this cuboid with stored fluids
        Set<BlockPos> seenControllers = new HashSet<>();
        for (BlockPos p : positions) {
            if (level.getBlockEntity(p) instanceof FluidTankBlockEntity be) {
                BlockPos prevCtrl = be.getControllerPos();
                if (prevCtrl != null && !seenControllers.contains(prevCtrl)) {
                    seenControllers.add(prevCtrl);
                    if (level.getBlockEntity(prevCtrl) instanceof FluidTankBlockEntity ctrlBe) {
                        Fluid f = ctrlBe.getLockedFluid();
                        long a = ctrlBe.getStoredAmount();
                        if (f != Fluids.EMPTY && a > 0) {
                            if (commonFluid == Fluids.EMPTY || commonFluid == f) {
                                commonFluid = f;
                                totalFluid += a;
                            }
                        }
                    }
                }
                // Also check if this block entity had standalone storage
                Fluid localFluid = be.getRawLockedFluid();
                long localAmt = be.getRawStoredAmount();
                if (localFluid != Fluids.EMPTY && localAmt > 0 && !seenControllers.contains(p)) {
                    if (commonFluid == Fluids.EMPTY || commonFluid == localFluid) {
                        commonFluid = localFluid;
                        totalFluid += localAmt;
                    }
                }
            }
        }

        // Clamp total fluid to the multiblock capacity
        totalFluid = Math.min(totalFluid, totalCapacity);

        // Configure controller
        controller.setupAsController(cuboid.minPos(), cuboid.maxPos(), commonFluid, totalFluid, totalCapacity);

        // Configure member blocks
        for (BlockPos p : positions) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof FluidTankBlockEntity tankBe) {
                if (!p.equals(controllerPos)) {
                    tankBe.setupAsMember(controllerPos, cuboid.minPos(), cuboid.maxPos());
                }
                updateConnectionFlags(level, p, controllerPos, cuboid);
            }
        }
    }

    /**
     * Updates the BlockState connection flags (UP, DOWN, NORTH, SOUTH, EAST, WEST)
     * based on whether adjacent blocks belong to the same multiblock cuboid.
     */
    public static void updateConnectionFlags(Level level, BlockPos pos, BlockPos controllerPos, Cuboid cuboid) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof FluidTankBlock)) return;

        BlockState newState = state;
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            boolean connected = cuboid.contains(neighborPos);
            newState = newState.setValue(FluidTankBlock.getPropertyForDirection(dir), connected);
        }

        if (newState != state) {
            level.setBlock(pos, newState, 3);
        } else {
            level.sendBlockUpdated(pos, state, newState, 3);
        }
    }

    /**
     * Dismantles a tank block using the Engineer's Wrench:
     * - Calculates proportional fluid: fluidPerBlock = totalFluid / oldBlockCount, remainder = totalFluid % oldBlockCount
     * - Distributes fluidPerBlock (+1 for remainder) evenly across all blocks
     * - Converts the dismantled block into an item preserving its exact share
     * - Re-validates the remaining blocks into clean sub-cuboids with their exact proportional shares.
     */
    public static ItemStack dismantleWithWrench(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return ItemStack.EMPTY;

        BlockEntity targetBe = level.getBlockEntity(pos);
        if (!(targetBe instanceof FluidTankBlockEntity tankBe)) return ItemStack.EMPTY;

        FluidTankBlockEntity controller = tankBe.getController();
        if (controller == null) controller = tankBe;

        BlockPos min = controller.getMinPos();
        BlockPos max = controller.getMaxPos();
        Cuboid oldCuboid = new Cuboid(min, max);

        List<BlockPos> allBlocks = oldCuboid.allPositions();
        if (!allBlocks.contains(pos)) {
            allBlocks = new ArrayList<>(allBlocks);
            allBlocks.add(pos);
        }
        int oldBlockCount = allBlocks.size();
        long totalFluid = controller.getStoredAmount();
        Fluid fluid = controller.getLockedFluid();

        // Sort positions deterministically
        allBlocks.sort(BLOCK_POS_COMPARATOR);

        long fluidPerBlock = oldBlockCount > 0 ? totalFluid / oldBlockCount : 0L;
        long remainder = oldBlockCount > 0 ? totalFluid % oldBlockCount : 0L;

        ItemStack dropItem = ItemStack.EMPTY;

        // Distribute proportional fluid to each block
        for (int i = 0; i < allBlocks.size(); i++) {
            BlockPos p = allBlocks.get(i);
            long share = fluidPerBlock + (i < remainder ? 1L : 0L);

            if (p.equals(pos)) {
                dropItem = tankBe.createItemWithSpecificFluid(level.getBlockState(pos).getBlock(), fluid, share);
            } else {
                BlockEntity be = level.getBlockEntity(p);
                if (be instanceof FluidTankBlockEntity member) {
                    member.setStandaloneStorage(fluid, share);
                }
            }
        }

        if (dropItem.isEmpty()) {
            dropItem = tankBe.createItemWithSpecificFluid(level.getBlockState(pos).getBlock(), fluid, fluidPerBlock + (remainder > 0 ? 1L : 0L));
            if (dropItem.isEmpty()) {
                dropItem = new ItemStack(level.getBlockState(pos).getBlock());
            }
        }

        // Remove dismantled block
        level.removeBlock(pos, false);

        // Revalidate remaining blocks
        Set<BlockPos> remaining = new HashSet<>(allBlocks);
        remaining.remove(pos);
        revalidateCluster(level, remaining);

        return dropItem;
    }

    /**
     * Handles normal block break (e.g. pickaxe mining, explosion):
     * - Preserves remaining fluid in surviving tank(s) up to their new max capacity
     * - Drops/voids any excess only if remaining tanks cannot hold it
     * - Re-validates surviving blocks into clean sub-cuboids.
     */
    public static void onTankDestroyed(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        BlockEntity be = level.getBlockEntity(pos);
        FluidTankBlockEntity tankBe = be instanceof FluidTankBlockEntity t ? t : null;

        FluidTankBlockEntity controller = tankBe != null ? tankBe.getController() : null;
        if (controller == null && tankBe != null) controller = tankBe;

        if (controller != null) {
            BlockPos min = controller.getMinPos();
            BlockPos max = controller.getMaxPos();
            Cuboid oldCuboid = new Cuboid(min, max);

            List<BlockPos> surviving = new ArrayList<>(oldCuboid.allPositions());
            surviving.remove(pos);
            int survivingCount = surviving.size();

            if (survivingCount > 0) {
                long totalFluid = controller.getStoredAmount();
                Fluid fluid = controller.getLockedFluid();
                long survivingCapacity = 0L;
                for (BlockPos sp : surviving) {
                    if (level.getBlockEntity(sp) instanceof FluidTankBlockEntity survivor) {
                        survivingCapacity += survivor.getPerBlockCapacity();
                    } else {
                        survivingCapacity += getBaseCapacity();
                    }
                }
                long preservedFluid = Math.min(totalFluid, survivingCapacity);

                long fluidPerSurviving = preservedFluid / survivingCount;
                long remainder = preservedFluid % survivingCount;

                surviving.sort(BLOCK_POS_COMPARATOR);

                for (int i = 0; i < surviving.size(); i++) {
                    BlockPos sp = surviving.get(i);
                    BlockEntity sbe = level.getBlockEntity(sp);
                    if (sbe instanceof FluidTankBlockEntity survivor) {
                        long share = fluidPerSurviving + (i < remainder ? 1L : 0L);
                        survivor.setStandaloneStorage(fluid, share);
                    }
                }

                // Re-validate surviving blocks
                revalidateCluster(level, new HashSet<>(surviving));
            }
        }
    }
}
