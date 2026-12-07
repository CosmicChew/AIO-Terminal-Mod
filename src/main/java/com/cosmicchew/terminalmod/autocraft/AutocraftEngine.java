package com.cosmicchew.terminalmod.autocraft;

import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.util.context.ContextMap;

import java.util.*;

public class AutocraftEngine {

    public record InputOption(List<Item> candidates, int count) {}

    public record CraftingRecipeInfo(
            Item outputItem,
            int outputCount,
            ItemStack outputPrototype,
            List<InputOption> inputs,
            boolean isSmelting
    ) {
        public CraftingRecipeInfo(Item outputItem, int outputCount, ItemStack outputPrototype, List<InputOption> inputs) {
            this(outputItem, outputCount, outputPrototype, inputs, false);
        }
    }

    public record CraftingStep(
            ItemStack outputPrototype,
            int craftCount,
            int outputCount,
            Map<Item, Integer> inputsToConsume,
            String description,
            boolean isSmelting
    ) {
        public CraftingStep(ItemStack outputPrototype, int craftCount, int outputCount, Map<Item, Integer> inputsToConsume, String description) {
            this(outputPrototype, craftCount, outputCount, inputsToConsume, description, false);
        }
    }

    public record SubCraftRule(
            Item targetItem,
            Item sourceItem,
            int sourceCount,
            int targetYield
    ) {}

    public static class AutocraftJob {
        public final ItemStack targetPrototype;
        public final int totalTargetCount;
        public final List<CraftingStep> steps;
        public int currentStepIndex = 0;
        public int progressTicks = 0;
        public static final int TICKS_PER_STEP = 5; // Fast & smooth 4 crafts/sec
        public final Map<Item, Integer> jobBuffer = new HashMap<>();

        public AutocraftJob(ItemStack targetPrototype, int totalTargetCount, List<CraftingStep> steps) {
            this.targetPrototype = targetPrototype.copy();
            this.totalTargetCount = totalTargetCount;
            this.steps = new ArrayList<>(steps);
            this.currentStepIndex = 0;
            this.progressTicks = 0;
        }

        public boolean isComplete() {
            return currentStepIndex >= steps.size();
        }

        public CraftingStep getCurrentStep() {
            if (isComplete()) return null;
            return steps.get(currentStepIndex);
        }

        public String getStatusText() {
            if (isComplete()) return "Complete";
            CraftingStep step = getCurrentStep();
            String name = step != null ? step.outputPrototype().getHoverName().getString() : targetPrototype.getHoverName().getString();
            String action = (step != null && step.isSmelting()) ? "Smelting " : "Crafting ";
            return action + name + " (" + (currentStepIndex + 1) + "/" + steps.size() + ")";
        }

        public boolean tick(TerminalMenu menu, Player player) {
            if (isComplete()) return true;

            progressTicks++;
            if (progressTicks < TICKS_PER_STEP) {
                return false;
            }
            progressTicks = 0;

            CraftingStep step = steps.get(currentStepIndex);
            synchronized (menu.getSyncLock()) {
                if (step.isSmelting()) {
                    menu.engageSmelterForAutocraft(step.craftCount());
                }

                // 1. Consume inputs for this step (from jobBuffer first, then activeEntries)
                for (Map.Entry<Item, Integer> req : step.inputsToConsume().entrySet()) {
                    Item neededItem = req.getKey();
                    int neededAmount = req.getValue();

                    // Take from jobBuffer
                    int fromBuffer = Math.min(neededAmount, jobBuffer.getOrDefault(neededItem, 0));
                    if (fromBuffer > 0) {
                        jobBuffer.put(neededItem, jobBuffer.get(neededItem) - fromBuffer);
                        neededAmount -= fromBuffer;
                    }

                    // If still needed, take from unified storage (attached inventories first, then drives)
                    if (neededAmount > 0) {
                        ItemStack targetStack = new ItemStack(neededItem);
                        long pulled = menu.extractItemFromStorage(targetStack, neededAmount);
                        neededAmount -= (int) pulled;
                    }
                }

                // 2. Deposit output
                boolean isFinalStep = (currentStepIndex == steps.size() - 1);
                if (isFinalStep) {
                    // Final product goes into storage drives (or player if full)
                    ItemStack outStack = step.outputPrototype().copyWithCount(step.outputCount());
                    boolean deposited = menu.depositItemFromExternal(outStack);
                    if (!deposited || !outStack.isEmpty()) {
                        if (!player.getInventory().add(outStack)) {
                            player.drop(outStack, false);
                        }
                    }
                    if (step.isSmelting()) {
                        player.level().playSound(null, player.blockPosition(), SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, 0.7F, 1.0F);
                    } else {
                        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
                    }
                } else {
                    // Intermediate sub-component goes into jobBuffer
                    Item outItem = step.outputPrototype().getItem();
                    jobBuffer.put(outItem, jobBuffer.getOrDefault(outItem, 0) + step.outputCount());
                }
            }

            currentStepIndex++;

            if (isComplete()) {
                // Flush any unused leftover items in jobBuffer back to storage
                synchronized (menu.getSyncLock()) {
                    for (Map.Entry<Item, Integer> leftover : jobBuffer.entrySet()) {
                        if (leftover.getValue() > 0) {
                            ItemStack leftoverStack = new ItemStack(leftover.getKey(), leftover.getValue());
                            if (!menu.depositItemFromExternal(leftoverStack)) {
                                if (!player.getInventory().add(leftoverStack)) {
                                    player.drop(leftoverStack, false);
                                }
                            }
                        }
                    }
                    jobBuffer.clear();
                }
                return true;
            }

            return false;
        }
    }

    public static class PlanResult {
        public final boolean canCraft;
        public final Map<Item, Integer> needed = new LinkedHashMap<>();
        public final Map<Item, Integer> available = new LinkedHashMap<>();
        public final Map<Item, Integer> craftable = new LinkedHashMap<>();
        public final List<CraftingStep> steps = new ArrayList<>();
        public final List<SubCraftRule> subRules = new ArrayList<>();
        public boolean requiresSmelter = false;
        public boolean missingFuel = false;

        public PlanResult(boolean canCraft) {
            this.canCraft = canCraft;
        }

        public boolean hasSubCrafts() {
            return !subRules.isEmpty() || steps.size() > 1;
        }

        public boolean hasSmelting() {
            return requiresSmelter || steps.stream().anyMatch(CraftingStep::isSmelting);
        }
    }

    private static Map<Item, List<CraftingRecipeInfo>> CRAFTING_RECIPE_INDEX = null;
    private static Map<Item, List<CraftingRecipeInfo>> SMELTING_RECIPE_INDEX = null;

    public static void invalidateRecipeIndex() {
        CRAFTING_RECIPE_INDEX = null;
        SMELTING_RECIPE_INDEX = null;
    }

    public static List<Item> extractCandidates(Ingredient ing) {
        if (ing == null || ing.isEmpty()) return Collections.emptyList();
        Set<Item> set = new LinkedHashSet<>();
        try {
            ing.items().forEach(h -> {
                if (h != null && h.value() != null) set.add(h.value());
            });
        } catch (Exception ignored) {}

        if (set.isEmpty()) {
            try {
                var tagOpt = ing.getValues().unwrapKey();
                if (tagOpt.isPresent()) {
                    for (var h : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tagOpt.get())) {
                        if (h != null && h.value() != null) set.add(h.value());
                    }
                }
            } catch (Exception ignored) {}
        }

        if (set.isEmpty() && ing.isCustom()) {
            try {
                ing.getCustomIngredient().items().forEach(h -> {
                    if (h != null && h.value() != null) set.add(h.value());
                });
            } catch (Exception ignored) {}
        }
        return new ArrayList<>(set);
    }

    public static ItemStack extractResult(Recipe<?> recipe) {
        if (recipe == null) return ItemStack.EMPTY;

        // 1. Try NormalCraftingRecipe with empty input (standard Shaped/Shapeless)
        if (recipe instanceof NormalCraftingRecipe normal) {
            try {
                ItemStack s = normal.assemble(CraftingInput.EMPTY);
                if (!s.isEmpty()) return s;
            } catch (Throwable ignored) {}
        }

        // 2. Try SingleItemRecipe (Stonecutter, etc.)
        if (recipe instanceof SingleItemRecipe single) {
            try {
                ItemStack s = single.assemble(new SingleRecipeInput(ItemStack.EMPTY));
                if (!s.isEmpty()) return s;
            } catch (Throwable ignored) {}
        }

        // 3. Try AbstractCookingRecipe (Smelting, Blasting, Smoking)
        if (recipe instanceof AbstractCookingRecipe cooking) {
            try {
                PlacementInfo pInfo = cooking.placementInfo();
                if (pInfo != null) {
                    var ing = pInfo.ingredients();
                    if (ing != null && !ing.isEmpty() && !ing.get(0).isEmpty()) {
                        var cands = extractCandidates(ing.get(0));
                        if (!cands.isEmpty()) {
                            ItemStack s = cooking.assemble(new SingleRecipeInput(new ItemStack(cands.get(0))));
                            if (!s.isEmpty()) return s;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 4. Try resolving display result
        try {
            for (var disp : recipe.display()) {
                ItemStack first = disp.result().resolveForFirstStack(ContextMap.EMPTY);
                if (!first.isEmpty()) return first;
            }
        } catch (Throwable ignored) {}

        // 5. Try assembling CraftingRecipe using mock candidate items
        if (recipe instanceof CraftingRecipe craftingRecipe) {
            try {
                PlacementInfo info = craftingRecipe.placementInfo();
                if (info != null) {
                    List<Ingredient> ingredients = info.ingredients();
                    if (ingredients != null && !ingredients.isEmpty()) {
                        var slots = info.slotsToIngredientIndex();
                        List<ItemStack> testItems = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
                        if (slots != null && !slots.isEmpty()) {
                            for (int i = 0; i < Math.min(9, slots.size()); i++) {
                                int idx = slots.getInt(i);
                                if (idx >= 0 && idx < ingredients.size()) {
                                    Ingredient ing = ingredients.get(idx);
                                    if (ing != null && !ing.isEmpty()) {
                                        List<Item> cands = extractCandidates(ing);
                                        if (!cands.isEmpty()) {
                                            testItems.set(i, new ItemStack(cands.get(0)));
                                        }
                                    }
                                }
                            }
                        } else {
                            for (int i = 0; i < Math.min(9, ingredients.size()); i++) {
                                Ingredient ing = ingredients.get(i);
                                if (ing != null && !ing.isEmpty()) {
                                    List<Item> cands = extractCandidates(ing);
                                    if (!cands.isEmpty()) {
                                        testItems.set(i, new ItemStack(cands.get(0)));
                                    }
                                }
                            }
                        }
                        CraftingInput testInput = CraftingInput.of(3, 3, testItems);
                        ItemStack assembled = craftingRecipe.assemble(testInput);
                        if (!assembled.isEmpty()) return assembled;

                        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, testItems);
                        assembled = craftingRecipe.assemble(positioned.input());
                        if (!assembled.isEmpty()) return assembled;
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 6. Reflection fallback for custom recipe result fields/methods (Sophisticated Backpacks, Storage, Core)
        try {
            Class<?> clazz = recipe.getClass();
            while (clazz != null && clazz != Object.class) {
                for (java.lang.reflect.Field field : clazz.getDeclaredFields()) {
                    String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                    if (name.contains("result") || name.contains("output")) {
                        field.setAccessible(true);
                        Object val = field.get(recipe);
                        if (val instanceof ItemStack is && !is.isEmpty()) {
                            return is.copy();
                        }
                    }
                }
                for (java.lang.reflect.Method method : clazz.getDeclaredMethods()) {
                    String name = method.getName().toLowerCase(java.util.Locale.ROOT);
                    if ((name.startsWith("getresult") || name.equals("result")) && method.getParameterCount() == 0) {
                        method.setAccessible(true);
                        Object val = method.invoke(recipe);
                        if (val instanceof ItemStack is && !is.isEmpty()) {
                            return is.copy();
                        }
                    }
                }
                clazz = clazz.getSuperclass();
            }
        } catch (Throwable ignored) {}

        return ItemStack.EMPTY;
    }

    public static void ensureRecipeIndex(RecipeManager recipeManager) {
        if (recipeManager == null) return;
        if (CRAFTING_RECIPE_INDEX != null && SMELTING_RECIPE_INDEX != null) return;
        CRAFTING_RECIPE_INDEX = new HashMap<>();
        SMELTING_RECIPE_INDEX = new HashMap<>();

        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            if (holder == null || holder.value() == null) continue;
            try {
                Recipe<?> r = holder.value();
                if (r instanceof CraftingRecipe recipe) {
                    ItemStack res = extractResult(recipe);
                    if (res.isEmpty()) continue;

                    PlacementInfo info;
                    try {
                        info = recipe.placementInfo();
                    } catch (Throwable t) {
                        // Custom / dynamic recipes that do not implement placementInfo()
                        continue;
                    }
                    if (info == null) continue;

                    List<Ingredient> ingredients;
                    try {
                        ingredients = info.ingredients();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (ingredients == null || ingredients.isEmpty()) continue;

                    Map<Ingredient, Integer> ingCounts = new LinkedHashMap<>();
                    var slots = info.slotsToIngredientIndex();
                    if (slots != null && !slots.isEmpty()) {
                        for (int i = 0; i < slots.size(); i++) {
                            int idx = slots.getInt(i);
                            if (idx >= 0 && idx < ingredients.size()) {
                                Ingredient ing = ingredients.get(idx);
                                if (ing != null && !ing.isEmpty()) {
                                    ingCounts.put(ing, ingCounts.getOrDefault(ing, 0) + 1);
                                }
                            }
                        }
                    } else {
                        for (Ingredient ing : ingredients) {
                            if (ing != null && !ing.isEmpty()) {
                                ingCounts.put(ing, ingCounts.getOrDefault(ing, 0) + 1);
                            }
                        }
                    }

                    List<InputOption> inputOptions = new ArrayList<>();
                    for (Map.Entry<Ingredient, Integer> entry : ingCounts.entrySet()) {
                        List<Item> candidates = extractCandidates(entry.getKey());
                        if (!candidates.isEmpty()) {
                            inputOptions.add(new InputOption(candidates, entry.getValue()));
                        }
                    }

                    if (!inputOptions.isEmpty()) {
                        CraftingRecipeInfo infoObj = new CraftingRecipeInfo(res.getItem(), res.getCount(), res, inputOptions, false);
                        CRAFTING_RECIPE_INDEX.computeIfAbsent(res.getItem(), k -> new ArrayList<>()).add(infoObj);
                    }
                } else if (r instanceof AbstractCookingRecipe recipe && recipe.getType() == RecipeType.SMELTING) {
                    PlacementInfo info;
                    try {
                        info = recipe.placementInfo();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (info == null) continue;

                    List<Ingredient> ingredients;
                    try {
                        ingredients = info.ingredients();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (ingredients == null || ingredients.isEmpty()) continue;

                    Ingredient ing = ingredients.get(0);
                    if (ing == null || ing.isEmpty()) continue;

                    List<Item> candidates = extractCandidates(ing);
                    if (candidates.isEmpty()) continue;

                    ItemStack res = extractResult(recipe);
                    if (res.isEmpty()) {
                        try {
                            res = recipe.assemble(new SingleRecipeInput(new ItemStack(candidates.get(0))));
                        } catch (Throwable ignored) {}
                    }
                    if (res.isEmpty()) continue;

                    List<InputOption> inputOptions = List.of(new InputOption(candidates, 1));
                    CraftingRecipeInfo infoObj = new CraftingRecipeInfo(res.getItem(), res.getCount(), res, inputOptions, true);
                    SMELTING_RECIPE_INDEX.computeIfAbsent(res.getItem(), k -> new ArrayList<>()).add(infoObj);
                }
            } catch (Throwable t) {
                // Ignore any recipe that fails indexing without disrupting other mod recipes
            }
        }
    }

    public static PlanResult calculatePlan(ItemStack target, int count, List<TerminalMenu.StoredEntry> activeEntries, RecipeManager recipeManager, List<TerminalMenu.IngredientRequirement> presetIngredients, int presetOutputPerCraft) {
        return calculatePlan(target, count, activeEntries, recipeManager, presetIngredients, presetOutputPerCraft, false, false);
    }

    public static PlanResult calculatePlan(ItemStack target, int count, List<TerminalMenu.StoredEntry> activeEntries, RecipeManager recipeManager, List<TerminalMenu.IngredientRequirement> presetIngredients, int presetOutputPerCraft, boolean hasSmelter, boolean hasFuel) {
        if (target.isEmpty() || count <= 0) {
            return new PlanResult(false);
        }

        ensureRecipeIndex(recipeManager);

        PlanResult result = new PlanResult(false);
        Map<Item, Long> workingStock = new HashMap<>();
        for (TerminalMenu.StoredEntry entry : activeEntries) {
            if (!entry.isFluid && !entry.itemPrototype.isEmpty()) {
                Item it = entry.itemPrototype.getItem();
                workingStock.put(it, workingStock.getOrDefault(it, 0L) + entry.count);
                result.available.put(it, (int) Math.min(Integer.MAX_VALUE, workingStock.get(it)));
            }
        }

        // 1. Determine primary recipe for target
        List<InputOption> primaryInputs = new ArrayList<>();
        int outputPerCraft = 1;
        boolean targetIsSmelting = false;

        if (presetIngredients != null && !presetIngredients.isEmpty()) {
            outputPerCraft = Math.max(1, presetOutputPerCraft);
            for (TerminalMenu.IngredientRequirement req : presetIngredients) {
                primaryInputs.add(new InputOption(List.of(req.item().getItem()), req.count()));
            }
        } else {
            List<CraftingRecipeInfo> candidates = CRAFTING_RECIPE_INDEX.get(target.getItem());
            if (candidates != null && !candidates.isEmpty()) {
                CraftingRecipeInfo best = candidates.get(0);
                outputPerCraft = best.outputCount();
                primaryInputs.addAll(best.inputs());
            } else {
                List<CraftingRecipeInfo> smeltCandidates = SMELTING_RECIPE_INDEX.get(target.getItem());
                if (smeltCandidates != null && !smeltCandidates.isEmpty()) {
                    CraftingRecipeInfo best = smeltCandidates.get(0);
                    outputPerCraft = best.outputCount();
                    primaryInputs.addAll(best.inputs());
                    targetIsSmelting = true;
                    result.requiresSmelter = true;
                }
            }
        }

        if (primaryInputs.isEmpty()) {
            return new PlanResult(false);
        }

        int craftsNeeded = (count + outputPerCraft - 1) / outputPerCraft;
        int totalTargetOutput = craftsNeeded * outputPerCraft;

        // Record direct needed
        for (InputOption opt : primaryInputs) {
            Item representative = opt.candidates().get(0);
            result.needed.put(representative, result.needed.getOrDefault(representative, 0) + opt.count() * craftsNeeded);
        }

        if (targetIsSmelting && !hasSmelter) {
            result.requiresSmelter = true;
            return result; // canCraft = false
        }

        if (targetIsSmelting && !hasFuel) {
            result.requiresSmelter = true;
            result.missingFuel = true;
            return result; // canCraft = false
        }

        // 2. Recursively resolve ingredients
        Set<Item> callStack = new HashSet<>();
        callStack.add(target.getItem());

        Map<Item, Integer> finalStepInputs = new HashMap<>();
        boolean success = true;

        for (InputOption opt : primaryInputs) {
            int neededAmount = opt.count() * craftsNeeded;

            List<Item> sortedCands = new ArrayList<>(opt.candidates());
            sortedCands.sort((c1, c2) -> Long.compare(workingStock.getOrDefault(c2, 0L), workingStock.getOrDefault(c1, 0L)));

            boolean inputResolved = false;
            Item chosenCandidate = sortedCands.get(0);

            for (Item cand : sortedCands) {
                Map<Item, Long> subStock = new HashMap<>(workingStock);
                List<CraftingStep> subSteps = new ArrayList<>(result.steps);
                if (resolveItem(cand, neededAmount, workingStock, result, callStack, 0, hasSmelter, hasFuel)) {
                    chosenCandidate = cand;
                    inputResolved = true;
                    break;
                } else {
                    workingStock.clear();
                    workingStock.putAll(subStock);
                    result.steps.clear();
                    result.steps.addAll(subSteps);
                }
            }

            finalStepInputs.put(chosenCandidate, finalStepInputs.getOrDefault(chosenCandidate, 0) + neededAmount);

            if (!inputResolved) {
                success = false;
                break;
            }
        }

        callStack.remove(target.getItem());

        if (success) {
            // Final step: craft or smelt the target
            String desc = (targetIsSmelting ? "Smelt " : "Craft ") + totalTargetOutput + "x " + target.getHoverName().getString();
            result.steps.add(new CraftingStep(target, craftsNeeded, totalTargetOutput, finalStepInputs, desc, targetIsSmelting));
            return new PlanResultWrapper(true, result);
        }

        return result;
    }

    private static class PlanResultWrapper extends PlanResult {
        public PlanResultWrapper(boolean canCraft, PlanResult base) {
            super(canCraft);
            this.needed.putAll(base.needed);
            this.available.putAll(base.available);
            this.craftable.putAll(base.craftable);
            this.steps.addAll(base.steps);
            this.subRules.addAll(base.subRules);
            this.requiresSmelter = base.requiresSmelter;
            this.missingFuel = base.missingFuel;
        }
    }

    private static boolean resolveItem(Item itemToGet, int countToGet, Map<Item, Long> workingStock, PlanResult plan, Set<Item> callStack, int depth, boolean hasSmelter, boolean hasFuel) {
        long inStock = workingStock.getOrDefault(itemToGet, 0L);
        if (inStock >= countToGet) {
            workingStock.put(itemToGet, inStock - countToGet);
            return true;
        }

        // Need to craft countToGet of itemToGet
        if (callStack.contains(itemToGet) || depth > 8) {
            return false;
        }

        Map<Item, Long> entryStock = new HashMap<>(workingStock);
        List<CraftingStep> entrySteps = new ArrayList<>(plan.steps);
        List<SubCraftRule> entryRules = new ArrayList<>(plan.subRules);

        if (inStock > 0) {
            workingStock.put(itemToGet, 0L);
            countToGet -= (int) inStock;
        }

        callStack.add(itemToGet);

        List<CraftingRecipeInfo> candidates = new ArrayList<>();
        List<CraftingRecipeInfo> craftCandidates = CRAFTING_RECIPE_INDEX.get(itemToGet);
        if (craftCandidates != null) {
            candidates.addAll(craftCandidates);
        }
        if (hasSmelter && hasFuel) {
            List<CraftingRecipeInfo> smeltCandidates = SMELTING_RECIPE_INDEX.get(itemToGet);
            if (smeltCandidates != null) {
                candidates.addAll(smeltCandidates);
            }
        }

        if (candidates.isEmpty()) {
            workingStock.clear();
            workingStock.putAll(entryStock);
            plan.steps.clear();
            plan.steps.addAll(entrySteps);
            plan.subRules.clear();
            plan.subRules.addAll(entryRules);
            callStack.remove(itemToGet);
            return false;
        }

        // Sort candidates: prioritize recipes whose inputs are in workingStock, and prefer crafting over smelting
        List<CraftingRecipeInfo> sortedCandidates = new ArrayList<>(candidates);
        sortedCandidates.sort((r1, r2) -> {
            boolean r1HasStock = r1.inputs().stream().anyMatch(in -> in.candidates().stream().anyMatch(c -> workingStock.getOrDefault(c, 0L) > 0));
            boolean r2HasStock = r2.inputs().stream().anyMatch(in -> in.candidates().stream().anyMatch(c -> workingStock.getOrDefault(c, 0L) > 0));
            if (r1HasStock != r2HasStock) {
                return Boolean.compare(!r1HasStock, !r2HasStock);
            }
            return Boolean.compare(r1.isSmelting(), r2.isSmelting());
        });

        for (CraftingRecipeInfo recipe : sortedCandidates) {
            int outputPerCraft = Math.max(1, recipe.outputCount());
            int crafts = (countToGet + outputPerCraft - 1) / outputPerCraft;
            int totalProduced = crafts * outputPerCraft;

            // Checkpoint workingStock and plan.steps
            Map<Item, Long> stockCheckpoint = new HashMap<>(workingStock);
            List<CraftingStep> stepsCheckpoint = new ArrayList<>(plan.steps);
            List<SubCraftRule> rulesCheckpoint = new ArrayList<>(plan.subRules);

            boolean allInputsResolved = true;
            Map<Item, Integer> inputsForThisStep = new HashMap<>();

            for (InputOption input : recipe.inputs()) {
                int totalInputNeeded = input.count() * crafts;

                List<Item> sortedCands = new ArrayList<>(input.candidates());
                sortedCands.sort((c1, c2) -> Long.compare(workingStock.getOrDefault(c2, 0L), workingStock.getOrDefault(c1, 0L)));

                boolean inputResolved = false;
                Item chosenItem = sortedCands.get(0);

                for (Item cand : sortedCands) {
                    Map<Item, Long> subStock = new HashMap<>(workingStock);
                    List<CraftingStep> subSteps = new ArrayList<>(plan.steps);
                    if (resolveItem(cand, totalInputNeeded, workingStock, plan, callStack, depth + 1, hasSmelter, hasFuel)) {
                        chosenItem = cand;
                        inputResolved = true;
                        break;
                    } else {
                        workingStock.clear();
                        workingStock.putAll(subStock);
                        plan.steps.clear();
                        plan.steps.addAll(subSteps);
                    }
                }

                inputsForThisStep.put(chosenItem, inputsForThisStep.getOrDefault(chosenItem, 0) + totalInputNeeded);

                if (!inputResolved) {
                    allInputsResolved = false;
                    break;
                }
            }

            if (allInputsResolved) {
                // Surplus back into workingStock
                int surplus = totalProduced - countToGet;
                if (surplus > 0) {
                    workingStock.put(itemToGet, workingStock.getOrDefault(itemToGet, 0L) + surplus);
                }

                // Add step to plan
                String desc = (recipe.isSmelting() ? "Smelt " : "Craft ") + totalProduced + "x " + recipe.outputPrototype().getHoverName().getString();
                plan.steps.add(new CraftingStep(recipe.outputPrototype(), crafts, totalProduced, inputsForThisStep, desc, recipe.isSmelting()));
                if (recipe.isSmelting()) {
                    plan.requiresSmelter = true;
                }

                // Add sub-rule if single primary input (like Block of Iron -> 9 Iron Ingots, or Sand -> Glass)
                if (recipe.inputs().size() == 1) {
                    Item src = recipe.inputs().get(0).candidates().get(0);
                    plan.subRules.add(new SubCraftRule(itemToGet, src, recipe.inputs().get(0).count(), recipe.outputCount()));
                }

                plan.craftable.put(itemToGet, plan.craftable.getOrDefault(itemToGet, 0) + totalProduced);

                callStack.remove(itemToGet);
                return true;
            } else {
                // Rollback
                workingStock.clear();
                workingStock.putAll(stockCheckpoint);
                plan.steps.clear();
                plan.steps.addAll(stepsCheckpoint);
                plan.subRules.clear();
                plan.subRules.addAll(rulesCheckpoint);
            }
        }

        workingStock.clear();
        workingStock.putAll(entryStock);
        plan.steps.clear();
        plan.steps.addAll(entrySteps);
        plan.subRules.clear();
        plan.subRules.addAll(entryRules);
        callStack.remove(itemToGet);
        return false;
    }

    public static boolean hasAutocraftRecipe(RecipeManager recipeManager, Item item, boolean includeSmelting) {
        if (recipeManager == null || item == null) return false;
        ensureRecipeIndex(recipeManager);
        if (CRAFTING_RECIPE_INDEX != null && CRAFTING_RECIPE_INDEX.containsKey(item)) {
            return true;
        }
        return includeSmelting && SMELTING_RECIPE_INDEX != null && SMELTING_RECIPE_INDEX.containsKey(item);
    }

    /**
     * Plans and executes an immediate batch autocrafting job against a linked {@link TerminalBlockEntity},
     * consuming ingredients from its drives/attached storage and depositing the crafted output into
     * the robot's cargo (or back into the Terminal if cargo is full).
     *
     * @return number of target items crafted, 0 if ingredients/smelter/fuel missing, or -1 if no recipe.
     */
    public static int executeBatchCraftForRobot(
            net.minecraft.server.level.ServerLevel level,
            com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity terminal,
            com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity robot,
            Item targetItem,
            int count
    ) {
        if (level == null || terminal == null || robot == null || targetItem == null || count <= 0) return 0;
        RecipeManager recipeManager = level.getServer().getRecipeManager();
        boolean hasSmelter = terminal.hasUpgrade(com.cosmicchew.terminalmod.item.UpgradeType.SMELTER);
        if (!hasAutocraftRecipe(recipeManager, targetItem, hasSmelter)) {
            return -1;
        }

        List<TerminalMenu.StoredEntry> snapshot = new ArrayList<>();
        for (var drive : terminal.getAllItemDrives()) {
            for (var s : com.cosmicchew.terminalmod.item.ItemDiskDriveItem.loadItems(level.registryAccess(), drive.drive())) {
                if (!s.isEmpty() && s.getCount() > 0) {
                    snapshot.add(new TerminalMenu.StoredEntry(s.getPrototype(), s.getCount()));
                }
            }
        }

        boolean hasFuel = terminal.getStoredItemCount(new ItemStack(net.minecraft.world.item.Items.COAL), false) > 0
                || terminal.getStoredItemCount(new ItemStack(net.minecraft.world.item.Items.CHARCOAL), false) > 0;

        PlanResult plan = calculatePlan(
                new ItemStack(targetItem),
                count,
                snapshot,
                recipeManager,
                null,
                0,
                hasSmelter,
                hasFuel
        );
        if (!plan.canCraft || plan.steps.isEmpty()) {
            return 0;
        }

        Map<Item, Integer> jobBuffer = new HashMap<>();
        int craftedTotal = 0;
        for (int i = 0; i < plan.steps.size(); i++) {
            CraftingStep step = plan.steps.get(i);
            for (Map.Entry<Item, Integer> req : step.inputsToConsume().entrySet()) {
                Item neededItem = req.getKey();
                int neededAmount = req.getValue();
                int fromBuf = Math.min(neededAmount, jobBuffer.getOrDefault(neededItem, 0));
                if (fromBuf > 0) {
                    jobBuffer.put(neededItem, jobBuffer.get(neededItem) - fromBuf);
                    neededAmount -= fromBuf;
                }
                if (neededAmount > 0) {
                    terminal.extractItemFromDrives(new ItemStack(neededItem), neededAmount, false);
                }
            }
            boolean isFinal = (i == plan.steps.size() - 1);
            if (isFinal) {
                ItemStack out = step.outputPrototype().copyWithCount(step.outputCount());
                craftedTotal += out.getCount();
                ItemStack overflow = robot.insertIntoCargo(out);
                if (!overflow.isEmpty()) {
                    int accepted = terminal.insertItemInternal(overflow, false, true, null);
                    if (accepted < overflow.getCount()) {
                        ItemStack drop = overflow.copyWithCount(overflow.getCount() - accepted);
                        robot.spawnAtLocation(level, drop);
                    }
                }
            } else {
                Item outItem = step.outputPrototype().getItem();
                jobBuffer.put(outItem, jobBuffer.getOrDefault(outItem, 0) + step.outputCount());
            }
        }

        for (Map.Entry<Item, Integer> leftover : jobBuffer.entrySet()) {
            if (leftover.getValue() > 0) {
                terminal.insertItemInternal(new ItemStack(leftover.getKey(), leftover.getValue()), false, true, null);
            }
        }
        terminal.consumeEnergy(100);
        return craftedTotal;
    }
}
