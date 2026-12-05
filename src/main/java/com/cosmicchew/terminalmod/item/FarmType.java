package com.cosmicchew.terminalmod.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.CarrotBlock;
import net.minecraft.world.level.block.PotatoBlock;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.TorchflowerCropBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

public enum FarmType {
    // 5 Classic Crops
    WHEAT("Wheat Farm Chip", Category.FARM, () -> Items.WHEAT_SEEDS, () -> Items.WHEAT,
            () -> Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 7, true, Substrate.FARMLAND),
    CARROT("Carrot Farm Chip", Category.FARM, () -> Items.CARROT, () -> Items.CARROT,
            () -> Blocks.CARROTS.defaultBlockState().setValue(CarrotBlock.AGE, 7), 7, true, Substrate.FARMLAND),
    POTATO("Potato Farm Chip", Category.FARM, () -> Items.POTATO, () -> Items.POTATO,
            () -> Blocks.POTATOES.defaultBlockState().setValue(PotatoBlock.AGE, 7), 7, true, Substrate.FARMLAND),
    PUMPKIN("Pumpkin Farm Chip", Category.FARM, () -> Items.PUMPKIN_SEEDS, () -> Items.PUMPKIN,
            () -> Blocks.PUMPKIN.defaultBlockState(), 1, true, Substrate.FARMLAND),
    WATERMELON("Watermelon Farm Chip", Category.FARM, () -> Items.MELON_SEEDS, () -> Items.MELON,
            () -> Blocks.MELON.defaultBlockState(), 1, true, Substrate.FARMLAND),

    // 15 Expansion Crops, Fungi & Flora
    BEETROOT("Beetroot Farm Chip", Category.FARM, () -> Items.BEETROOT_SEEDS, () -> Items.BEETROOT,
            () -> Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, 3), 3, true, Substrate.FARMLAND),
    SUGAR_CANE("Sugar Cane Farm Chip", Category.FARM, () -> Items.SUGAR_CANE, () -> Items.SUGAR_CANE,
            () -> Blocks.SUGAR_CANE.defaultBlockState(), 3, true, Substrate.SAND_OR_DIRT),
    CACTUS("Cactus Farm Chip", Category.FARM, () -> Items.CACTUS, () -> Items.CACTUS,
            () -> Blocks.CACTUS.defaultBlockState(), 3, false, Substrate.SAND),
    BAMBOO("Bamboo Farm Chip", Category.FARM, () -> Items.BAMBOO, () -> Items.BAMBOO,
            () -> Blocks.BAMBOO.defaultBlockState(), 3, false, Substrate.DIRT_OR_GRASS),
    SWEET_BERRY("Sweet Berry Farm Chip", Category.FARM, () -> Items.SWEET_BERRIES, () -> Items.SWEET_BERRIES,
            () -> Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3), 3, false, Substrate.GRASS),
    COCOA("Cocoa Bean Farm Chip", Category.FARM, () -> Items.COCOA_BEANS, () -> Items.COCOA_BEANS,
            () -> Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.AGE, 2), 2, false, Substrate.JUNGLE_WOOD),
    KELP("Kelp Farm Chip", Category.FARM, () -> Items.KELP, () -> Items.KELP,
            () -> Blocks.KELP.defaultBlockState(), 5, true, Substrate.WATER),
    GLOW_BERRY("Glow Berry Farm Chip", Category.FARM, () -> Items.GLOW_BERRIES, () -> Items.GLOW_BERRIES,
            () -> Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true), 2, false, Substrate.CAVE_STONE),
    TORCHFLOWER("Torchflower Farm Chip", Category.FARM, () -> Items.TORCHFLOWER_SEEDS, () -> Items.TORCHFLOWER,
            () -> Blocks.TORCHFLOWER_CROP.defaultBlockState().setValue(TorchflowerCropBlock.AGE, 1), 1, true, Substrate.FARMLAND),
    NETHER_WART("Nether Wart Farm Chip", Category.FARM, () -> Items.NETHER_WART, () -> Items.NETHER_WART,
            () -> Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3), 3, false, Substrate.SOUL_SAND),
    RED_MUSHROOM("Red Mushroom Farm Chip", Category.FARM, () -> Items.RED_MUSHROOM, () -> Items.RED_MUSHROOM,
            () -> Blocks.RED_MUSHROOM.defaultBlockState(), 2, false, Substrate.MYCELIUM),
    BROWN_MUSHROOM("Brown Mushroom Farm Chip", Category.FARM, () -> Items.BROWN_MUSHROOM, () -> Items.BROWN_MUSHROOM,
            () -> Blocks.BROWN_MUSHROOM.defaultBlockState(), 2, false, Substrate.MYCELIUM),
    CRIMSON_FUNGUS("Crimson Fungus Farm Chip", Category.FARM, () -> Items.CRIMSON_FUNGUS, () -> Items.CRIMSON_FUNGUS,
            () -> Blocks.CRIMSON_FUNGUS.defaultBlockState(), 2, false, Substrate.CRIMSON_NYLIUM),
    WARPED_FUNGUS("Warped Fungus Farm Chip", Category.FARM, () -> Items.WARPED_FUNGUS, () -> Items.WARPED_FUNGUS,
            () -> Blocks.WARPED_FUNGUS.defaultBlockState(), 2, false, Substrate.WARPED_NYLIUM),

    // 8 Forest Trees
    OAK("Oak Forest Chip", Category.FOREST, () -> Items.OAK_SAPLING, () -> Items.OAK_LOG,
            () -> Blocks.OAK_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    BIRCH("Birch Forest Chip", Category.FOREST, () -> Items.BIRCH_SAPLING, () -> Items.BIRCH_LOG,
            () -> Blocks.BIRCH_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    SPRUCE("Spruce Forest Chip", Category.FOREST, () -> Items.SPRUCE_SAPLING, () -> Items.SPRUCE_LOG,
            () -> Blocks.SPRUCE_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    JUNGLE("Jungle Forest Chip", Category.FOREST, () -> Items.JUNGLE_SAPLING, () -> Items.JUNGLE_LOG,
            () -> Blocks.JUNGLE_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    ACACIA("Acacia Forest Chip", Category.FOREST, () -> Items.ACACIA_SAPLING, () -> Items.ACACIA_LOG,
            () -> Blocks.ACACIA_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    DARK_OAK("Dark Oak Forest Chip", Category.FOREST, () -> Items.DARK_OAK_SAPLING, () -> Items.DARK_OAK_LOG,
            () -> Blocks.DARK_OAK_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    CHERRY("Cherry Forest Chip", Category.FOREST, () -> Items.CHERRY_SAPLING, () -> Items.CHERRY_LOG,
            () -> Blocks.CHERRY_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    MANGROVE("Mangrove Forest Chip", Category.FOREST, () -> Items.MANGROVE_PROPAGULE, () -> Items.MANGROVE_LOG,
            () -> Blocks.MANGROVE_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),
    PALE_OAK("Pale Oak Forest Chip", Category.FOREST, () -> Items.PALE_OAK_SAPLING, () -> Items.PALE_OAK_LOG,
            () -> Blocks.PALE_OAK_LOG.defaultBlockState(), 2, false, Substrate.DIRT_OR_GRASS),

    // Industrial Crops (appended after existing ordinals to preserve saved worlds & slot indices)
    INDUSTRIAL_HEMP("Industrial Hemp Farm Chip", Category.FARM,
            () -> com.cosmicchew.terminalmod.init.ModItems.INDUSTRIAL_HEMP_SEEDS.get(),
            () -> com.cosmicchew.terminalmod.init.ModItems.HEMP_FIBER.get(),
            () -> com.cosmicchew.terminalmod.init.ModBlocks.INDUSTRIAL_HEMP_CROP.get().defaultBlockState().setValue(CropBlock.AGE, 7),
            7, true, Substrate.FARMLAND),
    MULBERRY("Mulberry Farm Chip", Category.FARM,
            () -> com.cosmicchew.terminalmod.init.ModItems.MULBERRY_SEEDS.get(),
            () -> com.cosmicchew.terminalmod.init.ModItems.MULBERRY_LEAF.get(),
            () -> com.cosmicchew.terminalmod.init.ModBlocks.MULBERRY_CROP.get().defaultBlockState().setValue(CropBlock.AGE, 7),
            7, true, Substrate.FARMLAND);

    public enum Category {
        FARM,
        FOREST
    }

    public enum Substrate {
        FARMLAND("Hydrated Farmland", 0xFF8B5A2B),
        SAND("Sand", 0xFFEDC9AF),
        SAND_OR_DIRT("Sand / Dirt", 0xFFD2B48C),
        DIRT_OR_GRASS("Dirt / Grass", 0xFF557A46),
        GRASS("Grass Block", 0xFF4CAF50),
        JUNGLE_WOOD("Jungle Wood", 0xFF8D6E63),
        WATER("Water Basin", 0xFF29B6F6),
        CAVE_STONE("Cave Stone", 0xFF78909C),
        SOUL_SAND("Soul Sand", 0xFF5D4037),
        MYCELIUM("Mycelium", 0xFF7E57C2),
        CRIMSON_NYLIUM("Crimson Nylium", 0xFFB71C1C),
        WARPED_NYLIUM("Warped Nylium", 0xFF00897B);

        private final String displayName;
        private final int color;

        Substrate(String displayName, int color) {
            this.displayName = displayName;
            this.color = color;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getColor() {
            return color;
        }
    }

    public static final FarmType[] STATIONS = new FarmType[]{
            WHEAT, CARROT, POTATO, PUMPKIN, WATERMELON,
            BEETROOT, SUGAR_CANE, CACTUS, BAMBOO, SWEET_BERRY,
            COCOA, KELP, GLOW_BERRY, TORCHFLOWER,
            NETHER_WART, RED_MUSHROOM, BROWN_MUSHROOM, CRIMSON_FUNGUS, WARPED_FUNGUS,
            OAK, BIRCH, SPRUCE, JUNGLE, ACACIA, DARK_OAK, CHERRY, MANGROVE, PALE_OAK,
            INDUSTRIAL_HEMP, MULBERRY
    };

    private final String displayName;
    private final Category category;
    private final Supplier<Item> seedSupplier;
    private final Supplier<Item> primaryDropSupplier;
    private final Supplier<BlockState> matureBlockStateSupplier;
    private final int maxAge;
    private final boolean requiresWater;
    private final Substrate substrate;

    FarmType(String displayName, Category category, Supplier<Item> seedSupplier, Supplier<Item> primaryDropSupplier,
             Supplier<BlockState> matureBlockStateSupplier, int maxAge, boolean requiresWater, Substrate substrate) {
        this.displayName = displayName;
        this.category = category;
        this.seedSupplier = seedSupplier;
        this.primaryDropSupplier = primaryDropSupplier;
        this.matureBlockStateSupplier = matureBlockStateSupplier;
        this.maxAge = maxAge;
        this.requiresWater = requiresWater;
        this.substrate = substrate;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Category getCategory() {
        return category;
    }

    public Substrate getSubstrate() {
        return substrate;
    }

    public boolean isCrop() {
        return category == Category.FARM;
    }

    public boolean isForest() {
        return category == Category.FOREST;
    }

    public boolean isTree() {
        return isForest();
    }

    public boolean requiresHydration() {
        return requiresWater;
    }

    public boolean isValidPlant(ItemStack stack) {
        return !stack.isEmpty() && isAcceptedPlant(stack.getItem());
    }

    public boolean isValidPlant(Item item) {
        return isAcceptedPlant(item);
    }

    public Item getSeedItem() {
        return seedSupplier.get();
    }

    public Item getPrimaryDrop() {
        return primaryDropSupplier.get();
    }

    public BlockState getMatureBlockState() {
        if (matureBlockStateSupplier != null) {
            try {
                BlockState state = matureBlockStateSupplier.get();
                if (state != null) {
                    return state;
                }
            } catch (Throwable t) {
                // Safe fallback to default block state
            }
        }
        return Blocks.WHEAT.defaultBlockState();
    }

    public int getMaxAge() {
        return maxAge;
    }

    public boolean requiresWater() {
        return requiresWater;
    }

    public boolean isAcceptedPlant(Item item) {
        if (item == getSeedItem()) return true;
        if (this == WHEAT && item == Items.WHEAT_SEEDS) return true;
        if (this == CARROT && item == Items.CARROT) return true;
        if (this == POTATO && (item == Items.POTATO || item == Items.POISONOUS_POTATO)) return true;
        if (this == PUMPKIN && (item == Items.PUMPKIN_SEEDS || item == Items.PUMPKIN)) return true;
        if (this == WATERMELON && (item == Items.MELON_SEEDS || item == Items.MELON_SLICE || item == Items.MELON)) return true;
        if (this == BEETROOT && item == Items.BEETROOT_SEEDS) return true;
        if (this == SUGAR_CANE && item == Items.SUGAR_CANE) return true;
        if (this == CACTUS && item == Items.CACTUS) return true;
        if (this == BAMBOO && item == Items.BAMBOO) return true;
        if (this == SWEET_BERRY && item == Items.SWEET_BERRIES) return true;
        if (this == COCOA && item == Items.COCOA_BEANS) return true;
        if (this == KELP && item == Items.KELP) return true;
        if (this == GLOW_BERRY && item == Items.GLOW_BERRIES) return true;
        if (this == TORCHFLOWER && item == Items.TORCHFLOWER_SEEDS) return true;
        if (this == NETHER_WART && item == Items.NETHER_WART) return true;
        if (this == RED_MUSHROOM && item == Items.RED_MUSHROOM) return true;
        if (this == BROWN_MUSHROOM && item == Items.BROWN_MUSHROOM) return true;
        if (this == CRIMSON_FUNGUS && item == Items.CRIMSON_FUNGUS) return true;
        if (this == WARPED_FUNGUS && item == Items.WARPED_FUNGUS) return true;
        return false;
    }

    public Block getLeavesBlock() {
        return switch (this) {
            case OAK -> Blocks.OAK_LEAVES;
            case BIRCH -> Blocks.BIRCH_LEAVES;
            case SPRUCE -> Blocks.SPRUCE_LEAVES;
            case JUNGLE -> Blocks.JUNGLE_LEAVES;
            case ACACIA -> Blocks.ACACIA_LEAVES;
            case DARK_OAK -> Blocks.DARK_OAK_LEAVES;
            case CHERRY -> Blocks.CHERRY_LEAVES;
            case MANGROVE -> Blocks.MANGROVE_LEAVES;
            case PALE_OAK -> Blocks.PALE_OAK_LEAVES;
            default -> null;
        };
    }
}
