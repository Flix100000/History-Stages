package net.bananemdnsa.historystages.compat.jei;

import com.mojang.logging.LogUtils;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.bananemdnsa.historystages.Config;
import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.compat.ScrollVariants;
import net.bananemdnsa.historystages.compat.StageDisplayPath;
import net.bananemdnsa.historystages.data.StageMode;
import net.bananemdnsa.historystages.init.ModBlocks;
import net.bananemdnsa.historystages.init.ModItems;
import net.bananemdnsa.historystages.research.BoosterUtil;
import net.bananemdnsa.historystages.research.ResearchBoosterRegistry;
import net.bananemdnsa.historystages.util.CurrentRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@JeiPlugin
public class JEIPlugin implements IModPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();

    // --- Issue #64: hide-locked state ---
    private static volatile LockedJeiRefresher REFRESHER;
    private static volatile IJeiRuntime RUNTIME;
    /** Item IDs whose hidden-display name was active last pass — used to detect name changes. */
    private static volatile Set<String> prevNameAffectedIds = Set.of();
    /** Tracks which recipes WE hid last pass, so we can unhide them on next refresh. */
    private static final Map<IRecipeType<?>, List<Object>> currentlyHiddenRecipes = new HashMap<>();

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(HistoryStages.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // Tell JEI that scrolls with different StageResearch values are different items
        // null = no subtype.
        ISubtypeInterpreter<ItemStack> interpreter = (stack, context) -> ScrollVariants.readStageResearch(stack);
        registration.registerSubtypeInterpreter(ModItems.RESEARCH_SCROLL.get(), interpreter);
        registration.registerSubtypeInterpreter(ModItems.CREATIVE_SCROLL.get(), interpreter);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        // For the exemption picker in the config editor. Hidden categories too: an admin may want
        // to exempt one before another mod shows it again.
        net.bananemdnsa.historystages.compat.ViewerCategoryCatalog.register("jei", () ->
                jeiRuntime.getRecipeManager().createRecipeCategoryLookup().includeHidden().get()
                        .map(category -> new net.bananemdnsa.historystages.compat.ViewerCategoryCatalog.Category(
                                category.getRecipeType().getUid().toString(), category.getTitle()))
                        .toList());

        // Add one scroll variant per stage so they appear in JEI
        List<ItemStack> scrolls = ScrollVariants.buildAllStageScrolls();

        if (!scrolls.isEmpty()) {
            jeiRuntime.getIngredientManager().addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, scrolls);
            LOGGER.info("[HistoryStages] Added {} research scroll variants to JEI.", scrolls.size());
        }

        applyHiddenScrolls(jeiRuntime);

        // --- Issue #64: initial hide pass ---
        RUNTIME = jeiRuntime;
        REFRESHER = new LockedJeiRefresher(new RuntimeOps(jeiRuntime));
        try {
            boolean hideItems = Config.VISUAL.hideLockedItemsInViewers.get();
            boolean hideRecipes = Config.VISUAL.hideLockedRecipesInViewers.get();
            // The count, not just the switches. A pass that reports items=true and then hides
            // nothing looks identical in the log to one that worked, and telling those two apart
            // is the whole question when items come back after a stage unlock.
            java.util.concurrent.atomic.AtomicInteger lockedCount = new java.util.concurrent.atomic.AtomicInteger(-1);
            REFRESHER.applyInitial(hideItems, jeiRuntime.getIngredientManager().getAllItemStacks(), lockPredicate());
            lockedCount.set(REFRESHER.currentlyHiddenItems().size());
            applyRecipeHiding(hideRecipes, jeiRuntime);
            // Seed the name-affected baseline without churn (items were already added with the
            // replaced name in effect).
            prevNameAffectedIds = computeNameAffectedIds(jeiRuntime.getIngredientManager());
            LOGGER.info("[HistoryStages/JEI] Initial hide pass complete (items={}, recipes={}, lockedItems={}).", hideItems, hideRecipes, lockedCount.get());
        } catch (Exception e) {
            LOGGER.warn("[HistoryStages/JEI] Initial hide pass failed", e);
        }
    }

    /**
     * Re-applies the hide-state to match current config + stage cache.
     * Called from network handlers (after stage sync) and from the config editor (after save).
     * Null-safe — no-op if JEI is not yet ready or not installed.
     */
    public static void tryApplyDiff() {
        LockedJeiRefresher r = REFRESHER;
        IJeiRuntime runtime = RUNTIME;
        if (r == null || runtime == null) return;
        applyHiddenScrolls(runtime);

        long startNanos = System.nanoTime();
        try {
            boolean hideItems = Config.VISUAL.hideLockedItemsInViewers.get();
            boolean hideRecipes = Config.VISUAL.hideLockedRecipesInViewers.get();
            r.applyDiff(hideItems, runtime.getIngredientManager().getAllItemStacks(), lockPredicate());
            applyRecipeHiding(hideRecipes, runtime);
            // Re-read items whose hidden-display name just changed (e.g. a stage unlocked),
            // so JEI's cached names + search index reflect the new name.
            refreshNameChangedItems(runtime);
            // Kept from the debugging round: says outright how much is hidden after a stage
            // change, which is the number nobody had when JEI last misbehaved here.
            LOGGER.info("[HistoryStages/JEI] Stage change applied (items={}, stillHidden={}) in {} ms.",
                    hideItems, r.currentlyHiddenItems().size(), (System.nanoTime() - startNanos) / 1_000_000);
        } catch (Exception e) {
            LOGGER.warn("[HistoryStages/JEI] applyDiff failed", e);
        }
    }

    /** Stage ids whose scrolls are currently taken out of JEI because the stage is hidden. */
    private static Set<String> hiddenScrollIds = Set.of();

    /**
     * Takes the scrolls of hidden stages out of the item list and puts them back once the stage
     * shows. Always on, unlike the locked-item hiding: a listed scroll would name a secret stage.
     * Diffed by stage id, since a scroll stack built afresh is never the same object twice.
     */
    private static synchronized void applyHiddenScrolls(IJeiRuntime runtime) {
        try {
            Set<String> listed = new java.util.HashSet<>();
            for (ItemStack scroll : ScrollVariants.buildAllStageScrolls()) {
                String id = ScrollVariants.readStageResearch(scroll);
                if (id != null) listed.add(id);
            }
            Set<String> now = new java.util.HashSet<>(net.bananemdnsa.historystages.compat.HiddenScrolls.hiddenStageIds());
            now.retainAll(listed);

            List<ItemStack> toShow = new ArrayList<>();
            for (String id : hiddenScrollIds) if (!now.contains(id)) toShow.add(ScrollVariants.createScroll(id));
            List<ItemStack> toHide = new ArrayList<>();
            for (String id : now) if (!hiddenScrollIds.contains(id)) toHide.add(ScrollVariants.createScroll(id));

            if (!toShow.isEmpty()) runtime.getIngredientManager().addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toShow);
            if (!toHide.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toHide);
            hiddenScrollIds = Set.copyOf(now);
        } catch (Exception e) {
            LOGGER.warn("[HistoryStages/JEI] hidden scroll pass failed", e);
        }
    }

    /** Item IDs of currently-visible ingredients whose hidden-display name is active. */
    private static Set<String> computeNameAffectedIds(IIngredientManager mgr) {
        Set<String> ids = new HashSet<>();
        for (ItemStack stack : mgr.getAllItemStacks()) {
            if (stack.isEmpty()) continue;
            if (net.bananemdnsa.historystages.client.display.HiddenDisplayResolver.resolve(stack).changesName()) {
                Identifier rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (rl != null) ids.add(rl.toString());
            }
        }
        return ids;
    }

    /**
     * Forces JEI to re-read the names/search index of items whose hidden-display name changed
     * since the last pass (entered or left the name-affected set). Only touches currently-visible
     * ingredients — hidden items are managed by {@link #tryApplyDiff}'s hide diff.
     */
    private static void refreshNameChangedItems(IJeiRuntime runtime) {
        IIngredientManager mgr = runtime.getIngredientManager();
        Set<String> nowIds = computeNameAffectedIds(mgr);

        Set<String> changed = new HashSet<>();
        for (String id : nowIds) if (!prevNameAffectedIds.contains(id)) changed.add(id);
        for (String id : prevNameAffectedIds) if (!nowIds.contains(id)) changed.add(id);
        prevNameAffectedIds = nowIds;
        if (changed.isEmpty()) return;

        Set<ItemStack> refresh = new HashSet<>();
        for (ItemStack stack : mgr.getAllItemStacks()) {
            Identifier rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (rl != null && changed.contains(rl.toString())) refresh.add(stack);
        }
        if (refresh.isEmpty()) return;
        try {
            mgr.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, refresh);
            mgr.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, refresh);
        } catch (Exception e) {
            LOGGER.warn("[HistoryStages/JEI] name refresh failed", e);
        }
    }

    private static java.util.function.Predicate<ItemStack> lockPredicate() {
        return LockedJeiVisibility.lockPredicate(Config.VISUAL.lockedItemMultiStagePolicy.get());
    }

    private static Set<ItemStack> computeLockedItems(IIngredientManager mgr) {
        List<ItemStack> all = new ArrayList<>(mgr.getAllItemStacks());
        return LockedJeiVisibility.computeLockedItems(all, Config.VISUAL.lockedItemMultiStagePolicy.get());
    }

    /**
     * Hides/un-hides recipes whose OUTPUT is a locked item.
     * Only recipes whose recipe object is a {@link RecipeHolder} (vanilla pattern: crafting,
     * smelting, blasting, smoking, campfire, stonecutting, smithing) or a JEI brewing recipe
     * are matched. Modded
     * categories with custom recipe types fall through to the lock-overlay decorator.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void applyRecipeHiding(boolean enabled, IJeiRuntime runtime) {
        IRecipeManager rm = runtime.getRecipeManager();

        // First: unhide everything we hid last pass.
        synchronized (currentlyHiddenRecipes) {
            for (Map.Entry<IRecipeType<?>, List<Object>> entry : currentlyHiddenRecipes.entrySet()) {
                try {
                    rm.unhideRecipes((IRecipeType) entry.getKey(), (List) entry.getValue());
                } catch (Exception e) {
                    LOGGER.warn("[HistoryStages/JEI] unhideRecipes failed for {}: {}", entry.getKey(), e.toString());
                }
            }
            currentlyHiddenRecipes.clear();
        }

        if (!enabled || REFRESHER == null) return;
        Set<ItemStack> lockedItems = REFRESHER.currentlyHiddenItems();
        if (lockedItems.isEmpty()) {
            // If items-hide is off but recipes-hide is on, we still need locked items.
            lockedItems = computeLockedItems(runtime.getIngredientManager());
            if (lockedItems.isEmpty()) return;
        }

        final Set<ItemStack> lockedFinal = lockedItems;
        // The world's own registries, not an empty set. A modded recipe asked for its result
        // against nothing either throws — and was then silently left visible — or answers with a
        // result it built out of an empty world.
        HolderLookup.Provider registryAccess = CurrentRegistries.orEmpty();

        runtime.getJeiHelpers().getAllRecipeTypes().forEach(type -> {
            // Pages the pack exempted keep every recipe, same as they keep them unshaded.
            if (ExemptCategories.isExempt(type.getUid().toString())) return;
            hideForType(rm, (IRecipeType) type, lockedFinal, registryAccess);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <R> void hideForType(IRecipeManager rm, IRecipeType<R> type,
                                         Set<ItemStack> lockedItems,
                                         HolderLookup.Provider registryAccess) {
        try {
            List<R> all = rm.createRecipeLookup(type).includeHidden().get().toList();
            List<R> toHide = LockedJeiVisibility.filterRecipesWithLockedOutput(
                    all,
                    recipe -> extractOutputs(recipe, registryAccess),
                    lockedItems,
                    lockPredicate());
            if (toHide.isEmpty()) return;
            rm.hideRecipes(type, toHide);
            synchronized (currentlyHiddenRecipes) {
                currentlyHiddenRecipes.put(type, (List) new ArrayList<>(toHide));
            }
        } catch (Exception e) {
            LOGGER.warn("[HistoryStages/JEI] hideForType {} failed: {}", type, e.toString());
        }
    }

    /**
     * Best-effort output extraction. Covers vanilla {@link RecipeHolder} pattern
     * (crafting, smelting, blasting, smoking, campfire, stonecutting, smithing).
     * Modded recipe types with custom recipe objects return empty — the lock
     * overlay decorator still works for them. Brewing recipes are no RecipeHolder,
     * so they get their own branch.
     */
    private static List<ItemStack> extractOutputs(Object recipe, HolderLookup.Provider registryAccess) {
        if (recipe instanceof IJeiBrewingRecipe brewing) {
            ItemStack out = brewing.getPotionOutput();
            return out == null || out.isEmpty() ? List.of() : List.of(out);
        }
        if (recipe instanceof RecipeHolder<?> holder) {
            try {
                ItemStack out = net.bananemdnsa.historystages.util.RecipeOutputs.resultOf(holder.value(), registryAccess);
                if (out != null && !out.isEmpty()) return List.of(out);
            } catch (Exception ignored) {
                // A recipe that will not say what it makes cannot be matched against a locked
                // item; it keeps its overlay from the decorator either way.
            }
        }
        return List.of();
    }

    /** Adapter from {@link LockedJeiRefresher.JeiOps} to the JEI runtime. */
    private record RuntimeOps(IJeiRuntime runtime) implements LockedJeiRefresher.JeiOps {
        @Override
        public void removeItems(Set<ItemStack> items) {
            if (items.isEmpty()) return;
            try {
                runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, items);
            } catch (Exception e) {
                LOGGER.warn("[HistoryStages/JEI] removeIngredientsAtRuntime failed", e);
            }
        }
        @Override
        public void addItems(Set<ItemStack> items) {
            if (items.isEmpty()) return;
            try {
                runtime.getIngredientManager().addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, items);
            } catch (Exception e) {
                LOGGER.warn("[HistoryStages/JEI] addIngredientsAtRuntime failed", e);
            }
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new BoosterRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<BoosterRecipe> recipes = new ArrayList<>();
        ResearchBoosterRegistry.forEachStack((stack, booster) -> recipes.add(new BoosterRecipe(
                stack,
                BoosterUtil.percent(booster.speedReduction()),
                BoosterUtil.percent(booster.costReduction()))));
        registration.addRecipes(BoosterRecipeCategory.TYPE, recipes);

        // The resealing recipe is a special recipe with no declared ingredients, so JEI cannot
        // derive it from the recipe manager — one shapeless stand-in per stage is added by hand.
        // These are display only; the real matching still happens in ResealScrollRecipe.
        if (net.bananemdnsa.historystages.Config.GAMEPLAY.enableScrollResealing.get()) {
            List<RecipeHolder<CraftingRecipe>> reseal = new ArrayList<>();
            var factory = registration.getVanillaRecipeFactory();
            for (String stageId : ScrollVariants.scrollableStageIds()) {
                // Ingredients cannot carry components, so the stage scrolls go in as slot
                // displays; the builder is shaped, the grid shows them side by side.
                ItemStack open = ScrollVariants.createOpenScroll(stageId);
                CraftingRecipe recipe = factory.createShapedRecipeBuilder(CraftingBookCategory.MISC,
                                new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(
                                        ScrollVariants.createScroll(stageId))))
                        .define('S', Ingredient.of(open.getItem()),
                                new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(open)))
                        .define('P', Ingredient.of(Items.PAPER))
                        .pattern("SP")
                        .build();
                reseal.add(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE,
                        Identifier.fromNamespaceAndPath(HistoryStages.MOD_ID,
                                "reseal_scroll/" + StageDisplayPath.of(stageId))), recipe));
            }
            registration.addRecipes(RecipeTypes.CRAFTING, reseal);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        // Catalyst on the pedestal itself + each booster block so right-click opens this category.
        registration.addRecipeCatalyst(
                new ItemStack(ModBlocks.RESEARCH_PEDESTAL.get()), BoosterRecipeCategory.TYPE);
        ResearchBoosterRegistry.forEachStack((stack, booster) ->
                registration.addRecipeCatalyst(stack, BoosterRecipeCategory.TYPE));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.getJeiHelpers().getAllRecipeTypes().forEach(recipeType -> {
            registration.addRecipeCategoryDecorator((IRecipeType) recipeType, new LockedRecipeDecorator<>());
        });
        LOGGER.info("[HistoryStages] Registered locked recipe decorators for all JEI recipe types.");
    }
}
