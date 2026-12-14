package net.bananemdnsa.historystages.client.editor;
import net.bananemdnsa.historystages.platform.Services;
import net.bananemdnsa.historystages.util.TextColors;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.MouseButtonEvent;
import net.bananemdnsa.historystages.client.editor.toast.EditorToast;
import net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler;

import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.client.editor.widget.popup.ModEntitySelectionPopup;
import net.bananemdnsa.historystages.client.editor.widget.popup.ModEntrySelectionPopup;
import net.bananemdnsa.historystages.client.editor.widget.popup.IngredientUsagePopup;
import net.bananemdnsa.historystages.client.editor.widget.popup.GenerationLimitPopup;
import net.bananemdnsa.historystages.client.editor.widget.popup.spawn.SpawnControlPopup;
import net.bananemdnsa.historystages.client.editor.widget.popup.TradeLevelsPopup;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableEntityList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableItemList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableDimensionList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableBiomeList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableCropList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableFluidList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableModList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableProfessionList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTradeList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableRecipeList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableStructureList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTagList;
import net.bananemdnsa.historystages.data.DependencyGroup;
import net.bananemdnsa.historystages.data.lock.EntityLocks;
import net.bananemdnsa.historystages.data.lock.EntitySpawnLockEntry;
import net.bananemdnsa.historystages.data.lock.spawn.FixedSpawnRule;
import net.bananemdnsa.historystages.data.lock.GenerationPhase;
import net.bananemdnsa.historystages.data.lock.StructureGenerationRule;
import net.bananemdnsa.historystages.api.stage.StageScope;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.api.editor.widget.PickerOverlay;
import net.bananemdnsa.historystages.api.editor.CategoryEditor;
import net.bananemdnsa.historystages.api.editor.RecipeTypeMeta;
import net.bananemdnsa.historystages.client.editor.recipe.RecipeCardRenderer;
import net.bananemdnsa.historystages.client.editor.recipe.RecipeFluids;
import net.bananemdnsa.historystages.client.editor.recipe.RecipeShape;
import net.bananemdnsa.historystages.client.editor.widget.FluidIcon;
import net.bananemdnsa.historystages.client.ClientFluidRecipeIndex;
import net.bananemdnsa.historystages.data.lock.FluidRecipeIndex;
import net.bananemdnsa.historystages.client.ClientTradeGoods;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.serverbound.RequestTradeGoodsPacket;
import net.bananemdnsa.historystages.data.lock.FluidRecipeScanner;
import net.bananemdnsa.historystages.client.editor.recipe.RecipeTypeMetas;
import net.bananemdnsa.historystages.client.editor.tab.CategoryEditors;
import net.bananemdnsa.historystages.api.editor.CompositeCategoryTab;
import net.bananemdnsa.historystages.data.prune.RegistryUnknownIdCheck;
import net.bananemdnsa.historystages.client.editor.paste.PasteIdListScreen;
import net.bananemdnsa.historystages.client.editor.paste.PastedIdSorter;
import net.bananemdnsa.historystages.data.prune.UnknownIdCheck;
import net.bananemdnsa.historystages.api.editor.widget.CountInputScreen;
import net.bananemdnsa.historystages.client.editor.tab.LevelledEntryCategoryTab;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableEffectList;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableEnchantmentList;
import net.bananemdnsa.historystages.api.editor.CategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.EntityCategoryTab;
import net.bananemdnsa.historystages.api.editor.EditorTab;
import net.bananemdnsa.historystages.api.editor.EntryAction;
import net.bananemdnsa.historystages.api.editor.EntryActionContext;
import net.bananemdnsa.historystages.client.editor.tab.EntityTabsState;
import net.bananemdnsa.historystages.client.editor.tab.ModLinkedCategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.ZoneCategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.RichEntryCategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.StructureCategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.TradeOfferCategoryTab;
import net.bananemdnsa.historystages.client.editor.tab.TradeLevelTab;
import net.bananemdnsa.historystages.client.editor.tab.TradeProfessionCategoryTab;
import net.bananemdnsa.historystages.api.editor.StringListCategoryTab;
import net.bananemdnsa.historystages.api.editor.TabInputContext;
import net.bananemdnsa.historystages.api.editor.TabRenderContext;
import net.bananemdnsa.historystages.api.editor.widget.Badge;
import net.bananemdnsa.historystages.api.editor.widget.EditorRowList;
import net.bananemdnsa.historystages.client.editor.widget.EntityPreviewRenderer;
import net.bananemdnsa.historystages.data.lock.category.LockCategories;
import net.bananemdnsa.historystages.api.lock.LockCategory;
import net.bananemdnsa.historystages.api.settings.SettingsValues;
import net.bananemdnsa.historystages.api.settings.StageSettingsGroup;
import net.bananemdnsa.historystages.data.settings.StageSettingsGroups;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableStageList;
import net.bananemdnsa.historystages.data.lock.engine.CategoryLockIndexes;
import net.bananemdnsa.historystages.data.StageMode;
import net.bananemdnsa.historystages.data.auto.AutoTrigger;
import net.bananemdnsa.historystages.Config;
import net.bananemdnsa.historystages.client.cache.ClientStageCache;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.bananemdnsa.historystages.api.editor.widget.SegmentBar;
import org.jetbrains.annotations.Nullable;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.client.editor.widget.MoreActionsButton;
import net.bananemdnsa.historystages.client.editor.check.StageConflicts;
import net.minecraft.client.gui.components.EditBox;
import net.bananemdnsa.historystages.api.editor.widget.SearchBar;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import org.joml.Quaternionf;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class StageDetailScreen extends Screen {
    private final Screen parent;
    private final String originalStageId;
    /**
     * The stage exactly as it was opened, or null for a new one. Kept so a save can start
     * from it instead of from a blank stage — see {@link #buildEntrySnapshot()}.
     */
    private final StageEntry originalEntry;
    private final boolean isNewStage;

    // Editable data
    private String editStageId;
    private String editDisplayName;
    private int editResearchTime;
    private int editMinPedestalTier;
    private net.bananemdnsa.historystages.research.TierMode editPedestalTierMode;
    private StageMode editMode;
    private AutoTrigger editAutoTrigger;
    /** Copied like the auto trigger; kept across mode switches, the server ignores it where it does not apply. */
    private net.bananemdnsa.historystages.data.relock.LockTrigger editLockTrigger;
    /** Null = mode default (on, off for conditional stages). */
    private Boolean editNotify;
    private net.bananemdnsa.historystages.data.temporary.TemporaryConfig editTemporary;
    private String editIcon;
    /** Empty means "follow the config default", the same convention {@link #editIcon} uses. */
    private String editScrollCompletion = "";
    private net.bananemdnsa.historystages.data.display.HiddenDisplayConfig editHiddenDisplay;
    private boolean editLoseOnDeath;
    private boolean editShareWithTeam;
    private boolean editInterchangeable;
    /** Actions fixed for every item/tag/mod and every fluid (true = locked); null = none. */
    private Map<String, Boolean> editFixedItemLockActions;
    private Map<String, Boolean> editFixedFluidLockActions;
    private Map<String, Boolean> editFixedInteractionLockActions;
    private Map<String, Boolean> editFixedEnchantmentLockActions;
    private Map<String, Boolean> editFixedEffectLockActions;
    /** SpawnControl rows fixed for every mob of this stage; null = none. Immutable. */
    private net.bananemdnsa.historystages.data.lock.spawn.FixedSpawnRule editFixedSpawnRule;
    /** Logic blocks as the raw array; the logic screen edits it, unknown blocks pass through. */
    private com.google.gson.JsonArray editLogic;
    /** Addon settings for this stage, keyed by group id. Only ever holds installed groups. */
    private Map<String, SettingsValues> editAddonSettings = new LinkedHashMap<>();
    // Per-entry REPLACE text overrides (entry index → text); absent = follow stage default.
    /**
     * Tabs already driven by their lock category, keyed by tab index. Anything absent here is
     * still handled by the hardcoded branches below; migrating a tab means adding it here and
     * deleting its old field, picker and branches, one category at a time.
     */
    private final java.util.LinkedHashMap<Integer, CategoryTab> categoryTabs = new java.util.LinkedHashMap<>();
    /** Typed handle on the biomes tab; the mod-lock chain needs its mod-linked satellite. */
    private final ModLinkedCategoryTab biomeTab;
    private final ModLinkedCategoryTab cropTab;
    /** Typed handle on the structures tab; it owns the per-entry generation rules. */
    private final StructureCategoryTab structureTab;
    /** Typed handle on the tags tab; its per-entry extras are read from several places. */
    private final RichEntryCategoryTab<net.bananemdnsa.historystages.data.lock.NamedLockEntry> tagTab;
    /** Typed handle on the mods tab; the exception picker filters by whatever it holds. */
    private final RichEntryCategoryTab<net.bananemdnsa.historystages.data.lock.NamedLockEntry> modTab;
    /** Typed handle on the mod-exceptions tab; its NBT extras are edited from the context menu. */
    private final RichEntryCategoryTab<net.bananemdnsa.historystages.data.ItemEntry> modExceptionTab;
    /**
     * Typed handle on the items tab; its extras drive badges, the NBT editor and overrides.
     * Not final: the picker factory reads it, and Java will not let a lambda in the constructor
     * touch a blank final even though the lambda only runs long after assignment.
     */
    private RichEntryCategoryTab<net.bananemdnsa.historystages.data.ItemEntry> itemTab;
    /**
     * Typed handle on the offer section of the trades tab; its picker writes into it and its
     * criteria are edited from the context menu. Not final, for the same reason {@link #itemTab}
     * is not.
     */
    private TradeOfferCategoryTab tradeOfferTab;
    /**
     * Typed handle on the profession section of the trades tab; its per-profession level
     * narrowing is edited from the context menu. Not final, for the same reason
     * {@link #itemTab} is not.
     */
    private TradeProfessionCategoryTab tradeProfessionTab;
    /**
     * Attack, spawn and interaction locks share one EntityLocks object, so they share one
     * state holder. The fields below are names for its lists rather than lists of their own.
     */
    private final EntityTabsState entityState = new EntityTabsState();
    private final List<String> editAttacklock = entityState.attacklock();
    private final List<String> editInteractionlock = entityState.interactionlock();
    private final Map<String, List<String>> editInteractionlockActions = entityState.interactionActions();
    private final Map<String, List<net.bananemdnsa.historystages.data.ItemEntry>> editInteractionlockItems =
            entityState.interactionItems();
    private final List<String> editSpawnlock = entityState.spawnlock();
    private final Map<String, EntitySpawnLockEntry> editSpawnRules = entityState.spawnRules();
    private final List<String> editModLinked = entityState.modLinked();
    private List<DependencyGroup> editDependencies;

    // UI state
    private double scrollOffset = 0;
    private int maxScroll = 0;
    private boolean hasChanges = false;
    private String saveError = "";

    // Tab state: 0-6, one per section
    private int activeTab = 0;

    // Widgets
    /**
     * The mods picker doubles as a lookup for a mod's display name, which the context menu
     * needs outside any picker interaction — so the tab's factory parks it here as well.
     */
    private SearchableModList modPickerForNames;
    private SearchableItemList iconSearch;
    private IconPickerButton iconPickerBtn;
    private ContextMenu contextMenu;
    private ModEntitySelectionPopup modEntityPopup;
    private ModEntrySelectionPopup modStructurePopup;
    private ModEntrySelectionPopup modBiomePopup;
    private ModEntrySelectionPopup modCropPopup;
    private IngredientUsagePopup ingredientUsagePopup;
    /** Kept so the ingredient-usage popup can add recipes the way the recipe picker does. */
    private StringListCategoryTab recipeTab;
    private GenerationLimitPopup generationLimitPopup;
    private SpawnControlPopup spawnControlPopup;
    private TradeLevelsPopup tradeLevelsPopup;
    private net.bananemdnsa.historystages.client.editor.widget.popup.InteractionActionsPopup interactionActionsPopup;
    private net.bananemdnsa.historystages.client.editor.widget.popup.InteractionItemsPopup interactionItemsPopup;
    private SearchableItemList filterItemSearch;
    private SearchableTagList filterTagSearch;
    /** Entity whose interaction item filter is being edited; survives the NBT sub-screen round trip. */
    private String interactionItemsTarget = null;
    private String pendingModId = null;
    private String pendingModDisplayName = null;
    // When non-null, the entity/structure popups are in "edit mode" for this mod:
    // a Confirm replaces the existing mod-linked entries instead of just appending.
    private String editingModId = null;

    // Tooltip hover tracking
    private String hoveredTooltipKey = null;
    private long tooltipHoverStart = 0;
    private static final long TOOLTIP_DELAY_MS = Timing.TOOLTIP_DELAY_MS;

    // Scrollbar drag state
    private boolean scrollBarDragging = false;

    // Animation state
    private final Map<Integer, EditorRowList> rowLists = new HashMap<>();
    private final Anim tabIndicatorXAnim = new Anim();
    private final Anim tabIndicatorWAnim = new Anim();
    private boolean tabIndicatorInit = false;
    private long tabSwitchTime = 0;
    private final Anim smoothScrollOffset = new Anim();
    /** The overlay a declared entry action put up, or null. Cleared once it hides itself. */
    private PickerOverlay actionOverlay;
    private String currentTooltipKey = null;
    private String currentTooltipText = null;

    // Category search box (inline header, next to icon button)
    private SearchBar categorySearchBox;
    private String categorySearchFilter = "";
    private boolean categoryDropdownVisible = false;
    private List<String> categoryDropdownSuggestions = new ArrayList<>();
    private int categorySearchBoxX;
    private int categorySearchBoxW;
    private static final int DROPDOWN_ENTRY_H = 13;
    private static final int MAX_DROPDOWN_ENTRIES = 8;   // visible rows
    private static final int MAX_DROPDOWN_COLLECT = 50;  // max suggestions collected
    private int categoryDropdownScrollOffset = 0;
    /**
     * Long entry ids are the rule in the suggestion list, not the exception — the dropdown is
     * only as wide as the search box. Same marquee the searchable pickers use, so a hovered
     * suggestion reads the same here as it does there.
     */
    private final MarqueeText categoryDropdownMarquee = new MarqueeText();

    // Marquee state for card entries
    private int hoveredCardIndex = -1;
    private long cardHoverStartTime = 0;
    private static final long CARD_MARQUEE_DELAY_MS = Timing.MARQUEE_DELAY_MS;
    private static final float CARD_MARQUEE_SPEED = Timing.MARQUEE_SPEED;

    private final net.bananemdnsa.historystages.client.editor.widget.popup.LockActionsPopup lockActionsPopup =
            new net.bananemdnsa.historystages.client.editor.widget.popup.LockActionsPopup();

    // Text-override popup state (per-item REPLACE name/tooltip overrides)
    private boolean overridePopupVisible = false;
    private int overridePopupTab = 0;
    private int overridePopupIdx = -1;
    private boolean overrideShowName = false;
    private boolean overrideShowTooltip = false;
    private String overrideNameDefault = "";
    private String overrideTooltipDefault = "";
    private EditBox overrideNameField;
    private EditBox overrideTooltipField;
    private net.bananemdnsa.historystages.client.editor.widget.StyledButton overrideResetBtn;
    private net.bananemdnsa.historystages.client.editor.widget.StyledButton overrideDoneBtn;
    private int cachedOverrideX, cachedOverrideY, cachedOverrideW, cachedOverrideH;

    // All recognized lock actions in display order
    // No constant vocabulary here any more: the list belongs to the category, because a fluid
    // can be neither worn nor mined and an addon may declare actions of its own.
    // See lockActionsForTab.

    // Spawn sources popup state (per-entity source filter for spawnlock entries)
    private static final String[] SPAWN_SOURCE_KEYS = {"natural", "spawner", "structure", "breeding", "summon", "spawn_egg"};

    // Recipe detail popup state
    private boolean recipePopupVisible = false;
    private String recipePopupId = null;
    // Popup layout cache for click detection
    private int cachedPopupX, cachedPopupY, cachedPopupW, cachedPopupH;
    // Popup recipe ID marquee state
    private long popupMarqueeStartTime = 0;
    private String popupMarqueeLastId = null;
    private boolean popupIdHovered = false;

    // Entity preview cache and hover state

    // Recipe info cache: recipeId -> [workstation, result]
    private final Map<String, ItemStack[]> recipeInfoCache = new HashMap<>();
    private boolean recipeInfoBuilt = false;
    private int recipeInfoVersion = -1;

    // Short tab label keys
    /**
     * The tab strip is built from the registered tabs rather than a fixed array, so a category
     * the editor has never heard of takes its place in the strip like any other.
     */
    private int tabCount() {
        return categoryTabs.size();
    }

    private String tabKey(int index) {
        CategoryTab tab = categoryTabs.get(index);
        return tab != null ? tab.tabLangKey() : "";
    }

    private String tabTooltipKey(int index) {
        CategoryTab tab = categoryTabs.get(index);
        return tab != null ? tab.tooltipLangKey() : "";
    }

    // Tab layout (computed in init)
    private int[] tabX;
    private int[] tabW;
    private int tabY;
    private int tabScrollOffset = 0;
    private int maxTabScroll = 0;
    private static final int TAB_ARROW_WIDTH = 12;

    // Layout constants
    private static final int HEADER_HEIGHT = 62;
    private static final int CARD_HEIGHT = 22;
    private static final int CARD_GAP = 3;
    private static final int TAB_HEIGHT = 16;
    /** The section bar plus the air above and below it, when the open tab has one. */
    private static final int SECTION_BAR_HEIGHT = SegmentBar.height() + 7;
    private static final int TAB_PAD = 8;
    private static final float SMALL_SCALE = 0.85f;
    private static final int FIELD_HEIGHT = 18;

    private final boolean isIndividual;
    /**
     * Folder a brand-new stage is written to, {@code ""} for the tree root. Ignored by the
     * server for a stage that already exists — that one keeps the folder it lives in.
     */
    private final String targetFolder;

    // A tab the current stage cannot use. Greyed in the strip rather than hidden, so nobody hunts
    // for a tab they know from global stages. A tab with sections is only greyed whole when none
    // of its sections fits — the others grey one segment instead.
    private boolean isTabDisabled(int tab) {
        CategoryTab categoryTab = categoryTabs.get(tab);
        return categoryTab != null && isIndividual && !categoryTab.availableForIndividualStages();
    }

    /** The "⋮" next to Add: rarer actions that would crowd the bottom row as buttons. */
    private MoreActionsButton moreActions = new MoreActionsButton();
    private boolean pasteOnOpen;

    /** For "stage from list": the new stage opens straight into the paste dialog. */
    public StageDetailScreen openPasteOnOpen() {
        this.pasteOnOpen = true;
        return this;
    }

    public StageDetailScreen(Screen parent, String stageId, StageEntry entry, boolean isIndividual) {
        this(parent, stageId, entry, isIndividual, "");
    }

    public StageDetailScreen(Screen parent, String stageId, StageEntry entry, boolean isIndividual,
                             String targetFolder) {
        this(parent, stageId, entry, isIndividual, targetFolder, "");
    }

    /**
     * @param initialDisplayName display name the creation dialog already collected, {@code ""}
     *                           when none was given. Only consulted for a stage that has no
     *                           entry yet — an existing entry brings its own name.
     */
    public StageDetailScreen(Screen parent, String stageId, StageEntry entry, boolean isIndividual,
                             String targetFolder, String initialDisplayName) {
        super(Component.translatable("editor.historystages.detail_title"));
        this.parent = parent;
        this.originalStageId = stageId;
        this.originalEntry = entry;
        this.isIndividual = isIndividual;
        this.targetFolder = targetFolder == null ? "" : targetFolder;
        this.isNewStage = (stageId == null
                || (!StageManager.getStages().containsKey(stageId)
                    && !StageManager.getIndividualStages().containsKey(stageId)));

        StageEntry e = entry != null ? entry : new StageEntry();
        this.editStageId = stageId != null ? stageId : "";
        this.editDisplayName = (e.getDisplayName().equals("Unknown Stage") && entry == null)
                ? (initialDisplayName == null ? "" : initialDisplayName)
                : e.getDisplayName();
        this.editResearchTime = (entry == null && e.getResearchTime() == 0) ? Config.GAMEPLAY.researchTimeInSeconds.get() : e.getResearchTime();
        this.editMinPedestalTier = e.getMinPedestalTier();
        this.editPedestalTierMode = e.getPedestalTierMode();
        this.editMode = e.getMode();
        this.editAutoTrigger = e.getAutoTrigger() != null ? e.getAutoTrigger().copy() : null;
        this.editLockTrigger = e.getLockTrigger() != null ? e.getLockTrigger().copy() : null;
        this.editNotify = e.getRawNotify();
        this.editTemporary = e.getTemporary() != null ? e.getTemporary().copy() : null;
        this.editHiddenDisplay = e.getHiddenDisplay().copy();
        this.editLoseOnDeath = e.isLoseOnDeath();
        this.editShareWithTeam = e.isShareWithTeam();
        this.editInterchangeable = e.isInterchangeable();
        this.editFixedItemLockActions = copyOrNull(e.getFixedItemLockActions());
        this.editFixedFluidLockActions = copyOrNull(e.getFixedFluidLockActions());
        this.editFixedInteractionLockActions = copyOrNull(e.getFixedInteractionLockActions());
        this.editFixedEnchantmentLockActions = copyOrNull(e.getFixedEnchantmentLockActions());
        this.editFixedEffectLockActions = copyOrNull(e.getFixedEffectLockActions());
        this.editFixedSpawnRule = e.getFixedSpawnRule();
        this.editLogic = e.getLogic() != null ? e.getLogic().deepCopy() : null;
        // Safe cast: the built-in items category stores ItemEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.ItemEntry> itemCategory =
                (LockCategory<net.bananemdnsa.historystages.data.ItemEntry>)
                        LockCategories.byId("historystages:items");
        RichEntryCategoryTab<net.bananemdnsa.historystages.data.ItemEntry> itemTabLocal =
                new RichEntryCategoryTab<>(itemCategory,
                        (onSelect, alreadyAdded) -> {
                            SearchableItemList list = new SearchableItemList(onSelect::accept, alreadyAdded::get);
                            list.setMultiSelect(true);
                            // Ctrl-add dumps the held stack's components as match criteria, and
                            // always appends so the same item can be locked once per NBT variant.
                            list.setOnSelectWithNbt((itemId, nbt) -> {
                                itemTab.addEntryWithNbt(itemId, nbt);
                                hasChanges = true;
                                updateMaxScroll();
                            });
                            return list;
                        },
                        () -> { hasChanges = true; updateMaxScroll(); },
                        ITEM_ENTRY_ADAPTER);
        itemTabLocal.load(e);
        this.itemTab = itemTabLocal;
        this.categoryTabs.put(0, itemTabLocal);
        // Safe cast: the built-in tags category stores NamedLockEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.lock.NamedLockEntry> tagCategory =
                (LockCategory<net.bananemdnsa.historystages.data.lock.NamedLockEntry>)
                        LockCategories.byId("historystages:tags");
        RichEntryCategoryTab<net.bananemdnsa.historystages.data.lock.NamedLockEntry> tagTabLocal =
                new RichEntryCategoryTab<>(tagCategory,
                        (onSelect, alreadyAdded) -> {
                            SearchableTagList list = new SearchableTagList(onSelect, alreadyAdded);
                            list.setMultiSelect(true);
                            return list;
                        },
                        () -> { hasChanges = true; updateMaxScroll(); },
                        NAMED_LOCK_ENTRY_ADAPTER);
        tagTabLocal.load(e);
        this.tagTab = tagTabLocal;
        this.categoryTabs.put(3, tagTabLocal);
        // Safe cast: the built-in mod-exceptions category stores ItemEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.ItemEntry> exceptionCategory =
                (LockCategory<net.bananemdnsa.historystages.data.ItemEntry>)
                        LockCategories.byId("historystages:mod_exceptions");
        RichEntryCategoryTab<net.bananemdnsa.historystages.data.ItemEntry> exceptionTabLocal =
                new RichEntryCategoryTab<>(exceptionCategory,
                        (onSelect, alreadyAdded) -> createModExceptionSearch(onSelect, alreadyAdded),
                        () -> { hasChanges = true; updateMaxScroll(); },
                        ITEM_ENTRY_ADAPTER);
        // Its picker is filtered to the mods that are locked right now, and that changes while
        // the editor is open — so it cannot be cached between opens.
        exceptionTabLocal.setRebuildPickerOnOpen(true);
        exceptionTabLocal.load(e);
        this.modExceptionTab = exceptionTabLocal;
        this.categoryTabs.put(5, exceptionTabLocal);
        // Safe cast: the built-in recipes category stores bare ids.
        @SuppressWarnings("unchecked")
        LockCategory<String> recipeCategory =
                (LockCategory<String>) LockCategories.byId("historystages:recipes");
        // Both scopes: the recipes tab is offered on individual stages too, and its picker then
        // filters to the recipe types a per-player gate can actually reach.
        StringListCategoryTab recipeTabLocal = new StringListCategoryTab(recipeCategory,
                (onSelect, alreadyAdded) -> new SearchableRecipeList(onSelect, alreadyAdded, isIndividual),
                () -> { hasChanges = true; updateMaxScroll(); });
        recipeTabLocal.load(e);
        this.recipeTab = recipeTabLocal;
        this.categoryTabs.put(6, recipeTabLocal);
        // Safe cast: the built-in dimensions category stores bare ids.
        @SuppressWarnings("unchecked")
        LockCategory<String> dimensionCategory =
                (LockCategory<String>) LockCategories.byId("historystages:dimensions");
        CategoryTab dimensionTab = new StringListCategoryTab(dimensionCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableDimensionList list = new SearchableDimensionList(onSelect, alreadyAdded);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); });
        dimensionTab.load(e);
        this.categoryTabs.put(7, dimensionTab);
        // Safe cast: the built-in structures category stores bare ids.
        @SuppressWarnings("unchecked")
        LockCategory<String> structureCategory =
                (LockCategory<String>) LockCategories.byId("historystages:structures");
        StructureCategoryTab structureTabLocal = new StructureCategoryTab(structureCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableStructureList list = new SearchableStructureList(onSelect, alreadyAdded);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); });
        structureTabLocal.load(e);
        this.structureTab = structureTabLocal;
        this.categoryTabs.put(10, structureTabLocal);
        // Safe cast: the built-in biomes category stores bare ids.
        @SuppressWarnings("unchecked")
        LockCategory<String> biomeCategory =
                (LockCategory<String>) LockCategories.byId("historystages:biomes");
        ModLinkedCategoryTab biomeTabLocal = new ModLinkedCategoryTab(biomeCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableBiomeList list = new SearchableBiomeList(onSelect, alreadyAdded, true);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); },
                StageEntry::getBiomeModLinked, StageEntry::setBiomeModLinked);
        biomeTabLocal.load(e);
        this.biomeTab = biomeTabLocal;
        this.categoryTabs.put(11, biomeTabLocal);
        // Safe cast: the built-in crops category stores bare ids and #tags. Global only, so the
        // tab hides itself on individual stages through the category's scopes.
        @SuppressWarnings("unchecked")
        LockCategory<String> cropCategory =
                (LockCategory<String>) LockCategories.byId(CAT_CROPS);
        ModLinkedCategoryTab cropTabLocal = new ModLinkedCategoryTab(cropCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableCropList list = new SearchableCropList(onSelect, alreadyAdded);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); },
                StageEntry::getCropModLinked, StageEntry::setCropModLinked);
        cropTabLocal.load(e);
        this.cropTab = cropTabLocal;
        this.categoryTabs.put(13, cropTabLocal);
        // Beside the biomes, because both answer "where"; the difference is that a zone is drawn
        // rather than named. Its rows open a screen of their own, so the host hands it the way to
        // do that instead of the tab reaching for Minecraft itself.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.lock.ZoneEntry> zoneCategory =
                (LockCategory<net.bananemdnsa.historystages.data.lock.ZoneEntry>)
                        LockCategories.byId(CAT_ZONES);
        ZoneCategoryTab zoneTabLocal = new ZoneCategoryTab(zoneCategory,
                () -> { hasChanges = true; updateMaxScroll(); },
                factory -> this.minecraft.gui.setScreen(factory.apply(this)));
        zoneTabLocal.load(e);
        this.categoryTabs.put(12, zoneTabLocal);
        // Which of the two stage maps this screen is editing. Read by every tab that has sections,
        // because a section whose category does not serve this scope is greyed rather than shown.
        StageScope loadScope = isIndividual ? StageScope.INDIVIDUAL : StageScope.GLOBAL;
        // Last of the built-ins: slots are clicked together on a GUI, like a zone is drawn, so
        // the tab gets the same way to open a screen. It needs the scope because container slots
        // are global-only while the player's own inventory works per player too.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.lock.SlotLockEntry> slotCategory =
                (LockCategory<net.bananemdnsa.historystages.data.lock.SlotLockEntry>)
                        LockCategories.byId(CAT_SLOTS);
        net.bananemdnsa.historystages.client.editor.tab.SlotCategoryTab slotTabLocal =
                new net.bananemdnsa.historystages.client.editor.tab.SlotCategoryTab(slotCategory,
                        () -> { hasChanges = true; updateMaxScroll(); },
                        factory -> this.minecraft.gui.setScreen(factory.apply(this)),
                        loadScope);
        slotTabLocal.load(e);
        this.categoryTabs.put(14, slotTabLocal);
        // Three categories, one tab, sitting where the decision belongs: after the entity locks
        // that gate the merchant itself and before world generation. Structures and biomes moved
        // up a place for it — the index is a position in the strip and nothing reads it as an
        // identity, which is what makes inserting in the middle a rename rather than a rewrite.
        // Safe cast: the built-in trades category stores TradeOfferEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.TradeOfferEntry> tradeOfferCategory =
                (LockCategory<net.bananemdnsa.historystages.data.TradeOfferEntry>)
                        LockCategories.byId("historystages:trades");
        TradeOfferCategoryTab tradeOfferTabLocal = new TradeOfferCategoryTab(tradeOfferCategory,
                (onSelect, alreadyAdded) -> {
                    // Worked out here rather than when the screen opened, because it costs a
                    // moment and almost nobody reaches this tab.
                    ClientTradeGoods.scanLocally(this.minecraft == null ? null : this.minecraft.level);
                    // A picker of trades rather than of items: the lock is written as an item plus
                    // a side, and which half of a trade you point at is what answers both at once.
                    // Its second tab is the full registry, for anything the scan did not find.
                    SearchableTradeList list = new SearchableTradeList(picked -> {
                        net.bananemdnsa.historystages.data.TradeOfferEntry offer =
                                net.bananemdnsa.historystages.data.TradeOfferEntry.decode(picked);
                        if (offer == null) return;
                        tradeOfferTab.addOffer(offer);
                        hasChanges = true;
                        updateMaxScroll();
                    }, () -> tradeOfferTab.addedIdentities());
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); });
        // The server's answer arrives after this screen is already up, so the picker cannot be
        // built once and kept: built at init it would be missing the modded trades for the whole
        // session.
        tradeOfferTabLocal.setRebuildPickerOnOpen(true);
        this.tradeOfferTab = tradeOfferTabLocal;
        // Safe cast: the built-in trade-professions category stores TradeProfessionEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.TradeProfessionEntry> tradeProfessionCategory =
                (LockCategory<net.bananemdnsa.historystages.data.TradeProfessionEntry>)
                        LockCategories.byId("historystages:trade_professions");
        TradeProfessionCategoryTab tradeProfessionTabLocal =
                new TradeProfessionCategoryTab(tradeProfessionCategory,
                        (onSelect, alreadyAdded) -> {
                            SearchableProfessionList list =
                                    new SearchableProfessionList(onSelect, alreadyAdded);
                            list.setMultiSelect(true);
                            return list;
                        },
                        () -> { hasChanges = true; updateMaxScroll(); });
        // Merchants without a profession come from the server's trade scan, which may land after
        // this screen opened — same reason as the offers picker above.
        tradeProfessionTabLocal.setRebuildPickerOnOpen(true);
        this.tradeProfessionTab = tradeProfessionTabLocal;
        // Safe cast: the built-in trade-levels category stores bare ids.
        @SuppressWarnings("unchecked")
        LockCategory<String> tradeLevelCategory =
                (LockCategory<String>) LockCategories.byId("historystages:trade_levels");
        CategoryTab tradeLevelTab = new TradeLevelTab(tradeLevelCategory,
                () -> { hasChanges = true; updateMaxScroll(); });
        CompositeCategoryTab tradesTabLocal = new CompositeCategoryTab(
                tradeOfferCategory.id(), tradeOfferCategory.tabLangKey(),
                tradeOfferCategory.tooltipLangKey(),
                List.of(new CompositeCategoryTab.Section(tradeOfferTabLocal,
                                "editor.historystages.trades.section.offers"),
                        new CompositeCategoryTab.Section(tradeProfessionTabLocal,
                                "editor.historystages.trades.section.professions"),
                        new CompositeCategoryTab.Section(tradeLevelTab,
                                "editor.historystages.trades.section.levels")),
                loadScope);
        tradesTabLocal.load(e);
        this.categoryTabs.put(9, tradesTabLocal);
        // Fluids sit at index 1, beside items, because that is where someone looks for them.
        // The tab index is a position in the strip and nothing treats it as an identity — every
        // behavioural question goes through isTab against the category id — so putting a tab in
        // the middle renumbers its neighbours and costs nothing else. Addon tabs keep landing
        // after all of these, because their first index is categoryTabs.size().
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.FluidEntry> fluidCategory =
                (LockCategory<net.bananemdnsa.historystages.data.FluidEntry>)
                        LockCategories.byId("historystages:fluids");
        RichEntryCategoryTab<net.bananemdnsa.historystages.data.FluidEntry> fluidTabLocal =
                new RichEntryCategoryTab<>(fluidCategory,
                        (onSelect, alreadyAdded) -> {
                            SearchableFluidList list =
                                    new SearchableFluidList(onSelect::accept, alreadyAdded::get);
                            list.setMultiSelect(true);
                            return list;
                        },
                        () -> { hasChanges = true; updateMaxScroll(); },
                        FLUID_ENTRY_ADAPTER);
        fluidTabLocal.load(e);
        this.categoryTabs.put(1, fluidTabLocal);
        // Beside fluids, because all three gate an item by what it carries rather than by what it
        // is. One tab with two sections, like trades: the questions come up together.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.LevelledLockEntry> enchantmentCategory =
                (LockCategory<net.bananemdnsa.historystages.data.LevelledLockEntry>)
                        LockCategories.byId("historystages:enchantments");
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.LevelledLockEntry> effectCategory =
                (LockCategory<net.bananemdnsa.historystages.data.LevelledLockEntry>)
                        LockCategories.byId("historystages:effects");
        LevelledEntryCategoryTab enchantmentTab = new LevelledEntryCategoryTab(enchantmentCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableEnchantmentList list = new SearchableEnchantmentList(onSelect, alreadyAdded);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); },
                "minecraft:enchanted_book", SearchableEnchantmentList::displayName, true);
        LevelledEntryCategoryTab effectTab = new LevelledEntryCategoryTab(effectCategory,
                (onSelect, alreadyAdded) -> {
                    SearchableEffectList list = new SearchableEffectList(onSelect, alreadyAdded);
                    list.setMultiSelect(true);
                    return list;
                },
                () -> { hasChanges = true; updateMaxScroll(); },
                "minecraft:potion", SearchableEffectList::displayName, false);
        CompositeCategoryTab enchantEffectTab = new CompositeCategoryTab(
                enchantmentCategory.id(), "editor.historystages.tab.enchant_effects",
                "editor.historystages.tooltip.enchant_effects",
                List.of(new CompositeCategoryTab.Section(enchantmentTab,
                                "editor.historystages.enchant_effects.section.enchantments"),
                        new CompositeCategoryTab.Section(effectTab,
                                "editor.historystages.enchant_effects.section.effects")),
                loadScope);
        enchantEffectTab.load(e);
        this.categoryTabs.put(2, enchantEffectTab);
        this.editIcon = e.getIcon();
        this.editScrollCompletion = e.getScrollCompletion();
        entityState.load(e);
        @SuppressWarnings("unchecked")
        LockCategory<String> attackCategory =
                (LockCategory<String>) LockCategories.byId("historystages:attacklock");
        CategoryTab attackTab = new EntityCategoryTab(attackCategory,
                (onSelect, alreadyAdded) -> createEntityPicker(onSelect, alreadyAdded),
                () -> { hasChanges = true; updateMaxScroll(); },
                entityState, entityState.attacklock());
        CategoryTab spawnTab = new EntityCategoryTab(
                LockCategories.byId("historystages:spawnlock"),
                (onSelect, alreadyAdded) -> createEntityPicker(onSelect, alreadyAdded),
                () -> { hasChanges = true; updateMaxScroll(); },
                entityState, entityState.spawnlock());
        CategoryTab interactionTab = new EntityCategoryTab(
                LockCategories.byId("historystages:interactionlock"),
                (onSelect, alreadyAdded) -> createEntityPicker(onSelect, alreadyAdded).includeVehicles(),
                () -> { hasChanges = true; updateMaxScroll(); },
                entityState, entityState.interactionlock());
        // One tab, three sections — the same shape as trades, and for the same reason: three
        // questions a pack author answers in one sitting, which three entries in the strip would
        // only spread out. The tab reports the attack category's id; every question about what a
        // row means goes through the visible section, which isTab already resolves.
        //
        // No load(e) here: entityState.load(e) above already filled all three lists, and that is
        // the only thing an entity tab's load does.
        this.categoryTabs.put(8, new CompositeCategoryTab(
                attackCategory.id(), "editor.historystages.tab.entities",
                "editor.historystages.tooltip.entities",
                List.of(new CompositeCategoryTab.Section(attackTab,
                                "editor.historystages.entities.section.attack"),
                        new CompositeCategoryTab.Section(spawnTab,
                                "editor.historystages.entities.section.spawn"),
                        new CompositeCategoryTab.Section(interactionTab,
                                "editor.historystages.entities.section.interaction")),
                loadScope));
        // Built after the entity lists, because adding a mod starts the mod-lock chain and
        // that chain reads them.
        // Safe cast: the built-in mods category stores NamedLockEntry.
        @SuppressWarnings("unchecked")
        LockCategory<net.bananemdnsa.historystages.data.lock.NamedLockEntry> modCategory =
                (LockCategory<net.bananemdnsa.historystages.data.lock.NamedLockEntry>)
                        LockCategories.byId("historystages:mods");
        RichEntryCategoryTab<net.bananemdnsa.historystages.data.lock.NamedLockEntry> modTabLocal =
                new RichEntryCategoryTab<>(modCategory,
                        (onSelect, alreadyAdded) -> {
                            // Adding a mod also starts the mod-lock chain, which is screen
                            // orchestration rather than tab bookkeeping — so it wraps the
                            // tab's own add rather than replacing it.
                            SearchableModList list = new SearchableModList(modId -> {
                                onSelect.accept(modId);
                                pendingModId = modId;
                                pendingModDisplayName = modPickerForNames.getDisplayName(modId);
                                editingModId = null; // normal add — not edit mode
                                if (!modEntityPopup.showForMod(modId, pendingModDisplayName,
                                        this.width / 2, this.height / 2, editSpawnlock,
                                        editAttacklock, editInteractionlock)) {
                                    showModStructurePopup();
                                }
                            }, alreadyAdded);
                            modPickerForNames = list;
                            return list;
                        },
                        () -> { hasChanges = true; updateMaxScroll(); },
                        NAMED_LOCK_ENTRY_ADAPTER);
        modTabLocal.load(e);
        this.modTab = modTabLocal;
        this.categoryTabs.put(4, modTabLocal);

        // Addon categories take their place in the strip after the built-ins, provided they
        // registered an editor. One without an editor still gates and still stores — it simply
        // cannot be edited in game, which is a coherent state rather than an error.
        int nextTabIndex = this.categoryTabs.size();
        for (String addonCategoryId : LockCategories.addonIds()) {
            CategoryEditor editor = CategoryEditors.byCategory(addonCategoryId);
            if (editor == null) continue;
            CategoryTab addonTab = editor.createTab(() -> { hasChanges = true; updateMaxScroll(); }, loadScope);
            addonTab.load(e);
            this.categoryTabs.put(nextTabIndex++, addonTab);
        }
        for (StageSettingsGroup group : StageSettingsGroups.all()) {
            this.editAddonSettings.put(group.id(), group.load(e, loadScope));
        }
        this.editDependencies = e.getDependencies().stream()
                .map(DependencyGroup::copy)
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    protected void init() {
        // The recipe picker cannot reach a fluid-producing recipe without this, and the recipe
        // count beside each fluid row reads zero for everything until an index exists — which is
        // precisely when that number would inform the decision.
        FluidRecipeIndex.requestForEditor();
        // Which items merchants deal in has to be worked out on the server — a merchant refuses
        // to produce its offers on a client. Asked here so the answer is usually already back by
        // the time somebody reaches the trades tab and opens its picker.
        if (ClientTradeGoods.isEmpty()) {
            PacketHandler.sendToServer(new RequestTradeGoodsPacket());
        }
        ClientFluidRecipeIndex.refresh();

        tabY = 44;
        tabX = new int[tabCount()];
        tabW = new int[tabCount()];
        int tabMargin = 20;
        int totalAvail = this.width - tabMargin * 2;
        int gap = 2;

        // Compute natural width for each tab based on its text content (label + count)
        int[] naturalW = new int[tabCount()];
        int totalNaturalW = 0;
        for (int i = 0; i < tabCount(); i++) {
            String label = Component.translatable(tabKey(i)).getString();
            int count = stripEntryCount(i);
            String tabText = label + " (" + count + ")";
            naturalW[i] = (int)(this.font.width(tabText) * SMALL_SCALE) + TAB_PAD * 2;
            totalNaturalW += naturalW[i];
        }
        int totalGaps = (tabCount() - 1) * gap;

        if (totalNaturalW + totalGaps <= totalAvail) {
            // All tabs fit without scrolling - use natural widths
            int x = tabMargin;
            for (int i = 0; i < tabCount(); i++) {
                tabX[i] = x;
                tabW[i] = naturalW[i];
                x += tabW[i] + gap;
            }
            maxTabScroll = 0;
        } else {
            // Tabs need scrolling - use natural widths, offset by arrow width
            int scrollAreaAvail = totalAvail - TAB_ARROW_WIDTH * 2;
            int x = tabMargin + TAB_ARROW_WIDTH;
            for (int i = 0; i < tabCount(); i++) {
                tabX[i] = x;
                tabW[i] = naturalW[i];
                x += naturalW[i] + gap;
            }
            int totalTabsWidth = x - gap - (tabMargin + TAB_ARROW_WIDTH);
            maxTabScroll = Math.max(0, totalTabsWidth - scrollAreaAvail);
            tabScrollOffset = Math.min(tabScrollOffset, maxTabScroll);
        }

        this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.back"),
                btn -> tryClose(), 10, this.height - 25, 50, 18));

        this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.save"),
                btn -> saveStage(), this.width - 60, this.height - 25, 50, 18));

        int addBtnW = 120;
        this.addButton = this.addRenderableWidget(StyledButton.of(
                Component.literal("+ ").append(Component.translatable("editor.historystages.add")),
                btn -> openAddDialog(),
                (this.width - addBtnW) / 2, this.height - 25, addBtnW, 18));
        updateAddButton();

        // Rebuilt on every init, so a resize keeps the entries and drops a half-open state.
        moreActions = new MoreActionsButton()
                .add(Component.translatable("editor.historystages.paste.button"), this::openPasteDialog);
        moreActions.setPosition((this.width + addBtnW) / 2 + 4, this.height - 25, 18);

        selectionMoveBtn = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.selection.move"), btn -> openTransferPicker(false), 0, 0, 10, 18));
        selectionCopyBtn = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.selection.copy"), btn -> openTransferPicker(true), 0, 0, 10, 18));
        selectionIdsBtn = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.selection.copy_ids"), btn -> copySelectedIds(), 0, 0, 10, 18));
        selectionRemoveBtn = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.selection.remove"), btn -> removeSelected(), 0, 0, 10, 18));
        selectionClearBtn = this.addRenderableWidget(StyledButton.of(
                Component.literal("\u2715"), btn -> clearSelection(), 0, 0, 18, 18));
        layoutSelectionBar();

        // Top-left button row (y=22): Settings | Dependencies | Icon
        String settingsLabel = Component.translatable("editor.historystages.stage_settings.button").getString();
        int settingsBtnW = this.font.width(settingsLabel) + 12;
        this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.stage_settings.button"),
                btn -> openStageSettings(), 10, 22, settingsBtnW, FIELD_HEIGHT));

        String depLabel = Component.translatable("editor.historystages.dep.title").getString();
        int depBtnW = this.font.width(depLabel) + 12;
        int depBtnX = 10 + settingsBtnW + 6;
        this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.dep.title"),
                btn -> openDependencyEditor(), depBtnX, 22, depBtnW, FIELD_HEIGHT));

        Component logicLabel = logicButtonLabel();
        int logicBtnW = this.font.width(logicLabel) + 12;
        int logicBtnX = depBtnX + depBtnW + 6;
        this.addRenderableWidget(StyledButton.of(logicLabel, btn -> openLogicEditor(),
                logicBtnX, 22, logicBtnW, FIELD_HEIGHT));

        int iconBtnX = logicBtnX + logicBtnW + 6;
        iconPickerBtn = new IconPickerButton(iconBtnX, 22, FIELD_HEIGHT, FIELD_HEIGHT, () -> {
            iconSearch = createIconSearch();
            iconSearch.show(this.width / 2, this.height / 2, this.width - 60);
        });
        this.addRenderableWidget(iconPickerBtn);
        iconSearch = createIconSearch();

        // Category search box — capped width, inline right of icon button
        categorySearchFilter = "";
        categoryDropdownVisible = false;
        categoryDropdownSuggestions = new ArrayList<>();
        int cSearchX = iconBtnX + FIELD_HEIGHT + 8;
        categorySearchBoxW = Math.max(40, Math.min(140, this.width - cSearchX - 80));
        categorySearchBoxX = cSearchX;
        categorySearchBox = new SearchBar(
                Component.translatable("editor.historystages.category_search").getString())
                .setLightStyle(true)
                .setEscapeReleasesFocus(true)
                .onChange(val -> {
                    categorySearchFilter = val;
                    updateCategoryDropdown();
                    categoryDropdownVisible = !val.isEmpty();
                });
        categorySearchBox.setFocused(false);
        categorySearchBox.setPosition(cSearchX, 22, categorySearchBoxW);

        // Right of the search, left of the stage type badge; only there while it has work.
        pruneButton = this.addRenderableWidget(StyledButton.of(Component.empty(),
                btn -> onPruneButton(), 0, 22, 10, FIELD_HEIGHT));
        refreshPruneButton();

        // --- Text-override popup widgets (children; rendered manually on top of the popup) ---
        overrideNameField = new EditBox(this.font, 0, 0, 10, FIELD_HEIGHT,
                Component.translatable("editor.historystages.text_override.name"));
        overrideNameField.setMaxLength(128);
        overrideNameField.visible = false;
        this.addWidget(overrideNameField);

        overrideTooltipField = new EditBox(this.font, 0, 0, 10, FIELD_HEIGHT,
                Component.translatable("editor.historystages.text_override.tooltip"));
        overrideTooltipField.setMaxLength(256);
        overrideTooltipField.visible = false;
        this.addWidget(overrideTooltipField);

        overrideResetBtn = net.bananemdnsa.historystages.client.editor.widget.StyledButton.of(
                Component.translatable("editor.historystages.text_override.reset"),
                btn -> resetOverride(), 0, 0, 10, 18);
        overrideResetBtn.visible = false;
        this.addWidget(overrideResetBtn);

        overrideDoneBtn = net.bananemdnsa.historystages.client.editor.widget.StyledButton.of(
                Component.translatable("editor.historystages.done"),
                btn -> applyOverrideAndClose(), 0, 0, 10, 18);
        overrideDoneBtn.visible = false;
        this.addWidget(overrideDoneBtn);



        ingredientUsagePopup = new IngredientUsagePopup(
                ids -> { ids.forEach(recipeTab::addIfAbsent); updateMaxScroll(); },
                ids -> { ids.forEach(itemTab::addIfAbsent); updateMaxScroll(); });

        modStructurePopup = new ModEntrySelectionPopup(
                Component.translatable("editor.historystages.popup.kind.structures"),
                net.bananemdnsa.historystages.client.ClientStructureRegistry::get,
                selectedIds -> {
            // The popup only reports the ticks; storing them is ours, when a mod is first added
            // as much as when it is edited. Replacing (rather than adding) also drops rows that
            // were unticked in edit mode.
            if (pendingModId != null && structureTab.replaceModSelection(pendingModId, selectedIds))
                hasChanges = true;
            updateMaxScroll();
            showModBiomePopup();
        }, () -> showModBiomePopup());

        modBiomePopup = new ModEntrySelectionPopup(
                Component.translatable("editor.historystages.popup.kind.biomes"),
                StageDetailScreen::allKnownBiomeIds,
                selectedIds -> {
            if (pendingModId != null && biomeTab.replaceModSelection(pendingModId, selectedIds))
                hasChanges = true;
            updateMaxScroll();
            showModCropPopup();
        }, () -> showModCropPopup());

        modCropPopup = new ModEntrySelectionPopup(
                Component.translatable("editor.historystages.popup.kind.crops"),
                SearchableCropList::allPlantIds,
                selectedIds -> {
            if (pendingModId != null && cropTab.replaceModSelection(pendingModId, selectedIds))
                hasChanges = true;
            editingModId = null;
            updateMaxScroll();
        }, () -> editingModId = null);

        modEntityPopup = new ModEntitySelectionPopup((spawnlockIds, attacklockIds, interactionlockIds) -> {
            // In edit mode, drop the previous mod-linked entity locks for this mod first
            // so unchecked rows are actually removed.
            if (editingModId != null) {
                String prefix = editingModId + ":";
                boolean removedSpawn = editSpawnlock
                        .removeIf(id -> {
                            if (id.startsWith(prefix) && editModLinked.contains(id)) {
                                editSpawnRules.remove(id);
                                return true;
                            }
                            return false;
                        });
                boolean removedAttack = editAttacklock
                        .removeIf(id -> id.startsWith(prefix) && editModLinked.contains(id));
                boolean removedInteract = editInteractionlock
                        .removeIf(id -> {
                            if (id.startsWith(prefix) && editModLinked.contains(id)) {
                                editInteractionlockActions.remove(id);
                                editInteractionlockItems.remove(id);
                                return true;
                            }
                            return false;
                        });
                boolean removedLink = editModLinked.removeIf(id -> id.startsWith(prefix));
                if (removedSpawn || removedAttack || removedInteract || removedLink)
                    hasChanges = true;
            }
            for (String id : spawnlockIds) {
                if (!editSpawnlock.contains(id))
                    editSpawnlock.add(id);
                if (!editModLinked.contains(id))
                    editModLinked.add(id);
            }
            for (String id : attacklockIds) {
                if (!editAttacklock.contains(id))
                    editAttacklock.add(id);
                if (!editModLinked.contains(id))
                    editModLinked.add(id);
            }
            for (String id : interactionlockIds) {
                if (!editInteractionlock.contains(id))
                    editInteractionlock.add(id);
                if (!editModLinked.contains(id))
                    editModLinked.add(id);
            }
            if (!spawnlockIds.isEmpty() || !attacklockIds.isEmpty() || !interactionlockIds.isEmpty())
                hasChanges = true;
            updateMaxScroll();
            showModStructurePopup();
        }, () -> {
            // Skip pressed: leave entity locks untouched, but still chain to structure popup
            showModStructurePopup();
        });

        spawnControlPopup = new SpawnControlPopup((entityId, rule) -> {
            if (rule.equals(new EntitySpawnLockEntry(entityId))) {
                editSpawnRules.remove(entityId);
            } else {
                editSpawnRules.put(entityId, rule);
            }
            hasChanges = true;
        });

        generationLimitPopup = new GenerationLimitPopup(this::applyGenerationRule);

        tradeLevelsPopup = new TradeLevelsPopup((professionId, gatedLevels) -> {
            tradeProfessionTab.setLevelsFor(professionId, gatedLevels);
            hasChanges = true;
            updateMaxScroll();
        });
        interactionActionsPopup = new net.bananemdnsa.historystages.client.editor.widget.popup.InteractionActionsPopup((entityId, blocked) -> {
            // null = every action blocked, which is the default and stored as no filter at all.
            // An empty list is a different answer — the entry blocks nothing — and is kept.
            if (blocked == null) {
                editInteractionlockActions.remove(entityId);
            } else {
                editInteractionlockActions.put(entityId, blocked);
            }
            hasChanges = true;
        });

        interactionItemsPopup = new net.bananemdnsa.historystages.client.editor.widget.popup.InteractionItemsPopup(
                new net.bananemdnsa.historystages.client.editor.widget.popup.InteractionItemsPopup.Handler() {
            @Override
            public List<net.bananemdnsa.historystages.data.ItemEntry> items(String entityId) {
                return editInteractionlockItems.get(entityId);
            }

            @Override
            public void openRowMenu(String entityId, int index, int mouseX, int mouseY) {
                openInteractionItemMenu(entityId, index, mouseX, mouseY);
            }

            @Override
            public void addItem(String entityId) {
                interactionItemsTarget = entityId;
                filterItemSearch.setFilter("");
                filterItemSearch.show(StageDetailScreen.this.width / 2, StageDetailScreen.this.height / 2,
                        StageDetailScreen.this.width);
            }

            @Override
            public void addTag(String entityId) {
                interactionItemsTarget = entityId;
                filterTagSearch.setFilter("");
                filterTagSearch.show(StageDetailScreen.this.width / 2, StageDetailScreen.this.height / 2,
                        StageDetailScreen.this.width);
            }
        });

        filterItemSearch = new SearchableItemList(itemId -> {
            addInteractionFilterEntry(itemId);
        }, () -> interactionFilterIds());
        filterItemSearch.setMultiSelect(true);

        filterTagSearch = new SearchableTagList(tagId -> {
            addInteractionFilterEntry("#" + tagId);
        }, () -> interactionFilterTagIds());
        filterTagSearch.setMultiSelect(true);




        // init() runs again on every resize; the tabs survive, only their pickers are rebuilt.
        for (CategoryTab tab : categoryTabs.values()) tab.rebuildPicker();




        contextMenu = new ContextMenu();
        // Returning from the NBT sub-screen re-runs init(); restore the item filter popup so the
        // round trip doesn't dump the user back on the bare tab.
        if (interactionItemsTarget != null) {
            interactionItemsPopup.show(interactionItemsTarget);
        }
        updateMaxScroll();
    }

    /**
     * Second step of the mod-lock chain (entities → structures → biomes). Skips straight to the
     * biome step when the mod contributes no structures.
     *
     * @return false when neither this step nor the biome step had anything to show
     */
    private boolean showModStructurePopup() {
        if (pendingModId == null) {
            editingModId = null;
            return false;
        }
        if (modStructurePopup.showForMod(pendingModId, pendingModDisplayName,
                this.width / 2, this.height / 2, structureTab.entries())) {
            return true;
        }
        return showModBiomePopup();
    }

    /** Third step of the mod-lock chain. Skips to the plants step when the mod adds no biomes. */
    private boolean showModBiomePopup() {
        if (pendingModId != null && modBiomePopup.showForMod(pendingModId, pendingModDisplayName,
                this.width / 2, this.height / 2, biomeTab.entries())) {
            return true;
        }
        return showModCropPopup();
    }

    /**
     * Final step of the mod-lock chain. Only offered on global stages, the only scope plant locks
     * exist in. Clears the edit marker when there is nothing to show.
     */
    private boolean showModCropPopup() {
        if (pendingModId != null && !isIndividual
                && modCropPopup.showForMod(pendingModId, pendingModDisplayName,
                        this.width / 2, this.height / 2, cropTab.entries())) {
            return true;
        }
        editingModId = null;
        return false;
    }

    /** All biome IDs from the client's (datapack-driven) registry; empty outside a world. */
    private static Collection<String> allKnownBiomeIds() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        List<String> ids = new ArrayList<>();
        for (net.minecraft.resources.Identifier key : mc.level.registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).keySet()) {
            ids.add(key.toString());
        }
        return ids;
    }

    private boolean isAnyOverlayVisible() {
        return contextMenu.isVisible() || isAnyPopupVisible();
    }

    /** Every overlay except the context menu, which draws high enough to cover anything. */
    private boolean isAnyPopupVisible() {
        return (iconSearch != null && iconSearch.isVisible())
                || anyCategoryPickerVisible()
                || lockActionsPopup.isVisible() || spawnControlPopup.isVisible()
                || tradeLevelsPopup.isVisible() || interactionActionsPopup.isVisible()
                || interactionItemsPopup.isVisible() || filterItemSearch.isVisible() || filterTagSearch.isVisible()
                || generationLimitPopup.isVisible()
                || recipePopupVisible
                || modEntityPopup.isVisible() || modStructurePopup.isVisible() || modBiomePopup.isVisible()
                || modCropPopup.isVisible()
                || ingredientUsagePopup.isVisible()
                || actionOverlay() != null;
    }

    /**
     * The overlay a declared action put up, while it is still up.
     *
     * <p>Drops the reference as soon as the popup hides itself. Holding on to a hidden overlay is
     * how an editor stops responding without throwing anything: every click keeps being forwarded
     * to something invisible.
     */
    private PickerOverlay actionOverlay() {
        if (actionOverlay != null && !actionOverlay.isVisible()) actionOverlay = null;
        return actionOverlay;
    }

    /** The generation rule stored for a structure entry, or null while it generates unrestricted. */
    private StructureGenerationRule generationRuleFor(String structureId) {
        return structureTab.generationRuleFor(structureId);
    }

    /** Callback of the generation dialog; a null rule means the entry goes back to unrestricted. */
    private void applyGenerationRule(String structureId, StructureGenerationRule rule) {
        structureTab.applyGenerationRule(structureId, rule);
        hasChanges = true;
    }



    private void updateCategoryDropdown() {
        categoryDropdownSuggestions = new ArrayList<>();
        categoryDropdownScrollOffset = 0;
        if (categorySearchFilter.isEmpty()) return;
        String query = categorySearchFilter.toLowerCase();
        for (String entry : getActiveList()) {
            if (entry.toLowerCase().contains(query)) {
                categoryDropdownSuggestions.add(entry);
                if (categoryDropdownSuggestions.size() >= MAX_DROPDOWN_COLLECT) break;
            }
        }
    }

    private void switchTab(int tab) {
        if (isTabDisabled(tab)) return;
        if (activeTab != tab) {
            activeTab = tab;
            scrollOffset = 0;
            smoothScrollOffset.set(0.0f);
            tabSwitchTime = System.currentTimeMillis();
            rowList(tab).resetSlideIn();
            CategoryTab switched = categoryTabs.get(tab);
            if (switched != null) switched.onShown();
            updateAddButton();
            updateMaxScroll();
            // Reset category search when switching tabs
            categorySearchFilter = "";
            categoryDropdownVisible = false;
            categoryDropdownSuggestions = new ArrayList<>();
            if (categorySearchBox != null) categorySearchBox.setText("");
        }
    }

    /** Closes any open category-driven picker. */
    private void hideCategoryPickers() {
        for (CategoryTab tab : categoryTabs.values()) {
            if (tab.activeOverlay() != null && tab.activeOverlay().isVisible()) tab.activeOverlay().hide();
        }
    }

    /** True when any category-driven picker is open. */
    private boolean anyCategoryPickerVisible() {
        for (CategoryTab tab : categoryTabs.values()) {
            if (tab.activeOverlay() != null && tab.activeOverlay().isVisible()) return true;
        }
        return false;
    }

    /** Forwards one input call to whichever category-driven picker is open. */
    private boolean anyCategoryPicker(java.util.function.Predicate<PickerOverlay> action) {
        for (CategoryTab tab : categoryTabs.values()) {
            if (tab.activeOverlay() != null && tab.activeOverlay().isVisible() && action.test(tab.activeOverlay())) return true;
        }
        return false;
    }

    /**
     * Dual-phase entries for the tab being rendered. Looking at an individual stage, the map holds
     * entry to global stage ids, and the other way round for a global stage — that inversion is
     * deliberate and predates the category registry.
     */
    private Map<String, Set<String>> dualPhaseMapForTab(int tab) {
        CategoryTab categoryTab = sectionAt(tab);
        if (categoryTab == null) return null;
        // Looking at an individual stage the map holds entry to global stage ids, and the other
        // way round for a global stage — that inversion is deliberate and predates the registry.
        return isIndividual
                ? CategoryLockIndexes.dualPhaseGlobal(categoryTab.categoryId())
                : CategoryLockIndexes.dualPhaseIndividual(categoryTab.categoryId());
    }

    /** Splits and rebuilds an ItemEntry, which is how items and mod exceptions store their rows. */
    private static final RichEntryCategoryTab.EntryAdapter<net.bananemdnsa.historystages.data.ItemEntry>
            ITEM_ENTRY_ADAPTER = new RichEntryCategoryTab.EntryAdapter<>() {
        @Override public String id(net.bananemdnsa.historystages.data.ItemEntry e) { return e.getId(); }
        @Override public net.bananemdnsa.historystages.data.NbtFilter nbt(net.bananemdnsa.historystages.data.ItemEntry e) { return e.getNbtFilter(); }
        @Override public List<String> lockActions(net.bananemdnsa.historystages.data.ItemEntry e) { return e.getLockActions(); }
        @Override public String nameText(net.bananemdnsa.historystages.data.ItemEntry e) { return e.getNameTextOverride(); }
        @Override public String tooltipText(net.bananemdnsa.historystages.data.ItemEntry e) { return e.getTooltipTextOverride(); }
        @Override public net.bananemdnsa.historystages.data.ItemEntry build(
                String id, net.bananemdnsa.historystages.data.NbtFilter nbt, List<String> lockActions,
                String nameText, String tooltipText) {
            return net.bananemdnsa.historystages.data.ItemEntry.withFilter(id, nbt, lockActions, nameText, tooltipText);
        }
    };

    /** Splits and rebuilds a FluidEntry. Hands back null for nbt — a fluid entry has none. */
    private static final RichEntryCategoryTab.EntryAdapter<net.bananemdnsa.historystages.data.FluidEntry>
            FLUID_ENTRY_ADAPTER = new RichEntryCategoryTab.EntryAdapter<>() {
        @Override public String id(net.bananemdnsa.historystages.data.FluidEntry e) { return e.getId(); }
        @Override public net.bananemdnsa.historystages.data.NbtFilter nbt(net.bananemdnsa.historystages.data.FluidEntry e) { return null; }
        @Override public List<String> lockActions(net.bananemdnsa.historystages.data.FluidEntry e) { return e.getLockActions(); }
        @Override public String nameText(net.bananemdnsa.historystages.data.FluidEntry e) { return e.getNameTextOverride(); }
        @Override public String tooltipText(net.bananemdnsa.historystages.data.FluidEntry e) { return e.getTooltipTextOverride(); }
        @Override public net.bananemdnsa.historystages.data.FluidEntry build(
                String id, net.bananemdnsa.historystages.data.NbtFilter nbt, List<String> lockActions,
                String nameText, String tooltipText) {
            return new net.bananemdnsa.historystages.data.FluidEntry(id, lockActions, nameText, tooltipText);
        }
    };

    /** Splits and rebuilds a NamedLockEntry, which is how tags and mods store their rows. */

    private static final RichEntryCategoryTab.EntryAdapter<net.bananemdnsa.historystages.data.lock.NamedLockEntry>
            NAMED_LOCK_ENTRY_ADAPTER = new RichEntryCategoryTab.EntryAdapter<>() {
        @Override public String id(net.bananemdnsa.historystages.data.lock.NamedLockEntry e) { return e.getId(); }
        @Override public net.bananemdnsa.historystages.data.NbtFilter nbt(net.bananemdnsa.historystages.data.lock.NamedLockEntry e) { return e.getNbtFilter(); }
        @Override public List<String> lockActions(net.bananemdnsa.historystages.data.lock.NamedLockEntry e) { return e.getLockActions(); }
        @Override public String nameText(net.bananemdnsa.historystages.data.lock.NamedLockEntry e) { return e.getNameTextOverride(); }
        @Override public String tooltipText(net.bananemdnsa.historystages.data.lock.NamedLockEntry e) { return e.getTooltipTextOverride(); }
        @Override public net.bananemdnsa.historystages.data.lock.NamedLockEntry build(
                String id, net.bananemdnsa.historystages.data.NbtFilter nbt, List<String> lockActions,
                String nameText, String tooltipText) {
            return net.bananemdnsa.historystages.data.lock.NamedLockEntry.withFilter(
                    id, lockActions, nameText, tooltipText, nbt);
        }
    };

    /** One entity picker per entity tab, each adding to the list of the tab that opened it. */
    private SearchableEntityList createEntityPicker(
            java.util.function.Consumer<String> onSelect,
            java.util.function.Supplier<java.util.Collection<String>> alreadyAdded) {
        SearchableEntityList picker = new SearchableEntityList(onSelect::accept, alreadyAdded::get);
        picker.setMultiSelect(true);
        return picker;
    }

    /**
     * Appends whatever extra menu entries the category's editor declared.
     *
     * <p>Placed after the category's own built-in entries and before copy and remove, so those two
     * stay where a maintainer expects them and an addon adds to the menu rather than replacing it.
     */
    private void addDeclaredEntryActions(int tabIdx, int entryIdx) {
        CategoryTab tab = sectionAt(tabIdx);
        if (tab == null) return;
        CategoryEditor editor = CategoryEditors.byCategory(tab.categoryId());
        if (editor == null) return;
        for (EntryAction action : editor.entryActions()) {
            contextMenu.addEntry(Component.translatable(action.langKey()).getString(),
                    () -> action.run(new EntryActionContext(entryIdx, () -> hasChanges = true,
                            screen -> this.minecraft.gui.setScreen(screen),
                            overlay -> this.actionOverlay = overlay)));
        }
    }

    private List<String> getActiveList() {


        return getListForSection(activeTab);
    }

    // Category ids, so the screen can ask "is this the items tab?" instead of "is this tab 0?".
    // The tab index is a position in the strip and moves whenever a tab is added or reordered;
    // the category id does not. Every behavioural check below goes through isTab.
    private static final String CAT_ITEMS      = "historystages:items";
    private static final String CAT_FLUIDS     = "historystages:fluids";
    private static final String CAT_TAGS       = "historystages:tags";
    private static final String CAT_MODS       = "historystages:mods";
    private static final String CAT_ATTACK     = "historystages:attacklock";
    private static final String CAT_EXCEPTIONS = "historystages:mod_exceptions";
    private static final String CAT_RECIPES    = "historystages:recipes";
    private static final String CAT_SPAWN      = "historystages:spawnlock";
    private static final String CAT_INTERACT   = "historystages:interactionlock";
    private static final String CAT_STRUCTURES = "historystages:structures";
    private static final String CAT_BIOMES     = "historystages:biomes";
    private static final String CAT_CROPS      = "historystages:crops";
    private static final String CAT_ZONES      = "historystages:zones";
    private static final String CAT_SLOTS      = "historystages:slots";
    /**
     * The item section of the trades tab. Its two sibling sections report ids of their own, which
     * is what lets {@link #isTab} tell an item row from a profession row inside one tab.
     */
    private static final String CAT_TRADES     = "historystages:trades";
    /** The profession section of the trades tab. */
    private static final String CAT_TRADE_PROFESSIONS = "historystages:trade_professions";
    private static final String CAT_ENCHANTMENTS = "historystages:enchantments";
    private static final String CAT_EFFECTS    = "historystages:effects";

    /**
     * The tab at this index, or — when it has sections — the section that is showing.
     *
     * <p>Everything below that asks what a <em>row</em> is goes through this. A tab with sections
     * reports one category id for its label and its tooltip, which is right for a strip that shows
     * one name; it is not enough for a right-click menu, which has to tell an item row from a
     * profession row and would otherwise offer the NBT editor on both.
     */
    private CategoryTab sectionAt(int tab) {
        CategoryTab categoryTab = categoryTabs.get(tab);
        return categoryTab instanceof CompositeCategoryTab composite
                ? composite.activeSection() : categoryTab;
    }

    /** Whether the tab at this index — or its visible section — belongs to that category. */
    private boolean isTab(int tab, String categoryId) {
        CategoryTab categoryTab = sectionAt(tab);
        return categoryTab != null && categoryId.equals(categoryTab.categoryId());
    }

    /** Whether the tab at this index is any of the given categories. */
    private boolean isAnyTab(int tab, String... categoryIds) {
        for (String id : categoryIds) {
            if (isTab(tab, id)) return true;
        }
        return false;
    }

    List<String> getListForSection(int sectionIndex) {
        CategoryTab tab = categoryTabs.get(sectionIndex);
        return tab != null ? tab.entries() : new ArrayList<>();
    }

    /**
     * How many entries the strip puts in brackets after a tab's name.
     *
     * <p>Not {@link #getListForSection}: that one answers about the section on screen, because a
     * row index means nothing else. A tab with sections holding twenty offers must not claim (0)
     * because someone left it on the levels section.
     */
    private int stripEntryCount(int index) {
        CategoryTab tab = categoryTabs.get(index);
        if (tab instanceof CompositeCategoryTab composite) return composite.totalEntryCount();
        return tab != null ? tab.entries().size() : 0;
    }

    /**
     * Top of the scrolling list.
     *
     * <p>Every other measurement in this screen is taken from here — the render and input
     * contexts, the scissor, the scrollbar and the click gate all read it — which is what lets a
     * tab with a section bar above its list reserve the space in one place. Reserving it in three
     * would put the rows, the hit test and the scroll extent one strip apart, and clicks would
     * land on the row above the one under the cursor.
     */
    private int listTop() {
        return HEADER_HEIGHT + (sectionBar() == null ? 0 : SECTION_BAR_HEIGHT);
    }

    /** The tab's section bar, or null when the open tab has no sections. */
    @Nullable
    private CompositeCategoryTab sectionBar() {
        return categoryTabs.get(activeTab) instanceof CompositeCategoryTab composite
                ? composite : null;
    }

    private int listBottom() {
        return this.height - 40;
    }

    private int contentLeft() {
        return 30;
    }

    private int contentRight() {
        return this.width - 30;
    }

    /**
     * The rectangle a tab draws in, scroll already applied.
     *
     * <p>Private to this screen rather than shared with the dependency editor: the two have
     * different content rectangles and different scroll animations, and a common base class for
     * two screens is a bigger commitment than two short methods.
     */
    private TabRenderContext renderContext(GuiGraphicsExtractor g, int mouseX, int mouseY,
            boolean inputBlocked) {
        return new TabRenderContext(g, this.font, contentLeft(),
                listTop() - Math.round(smoothScrollOffset.value()) + CARD_GAP,
                contentRight() - contentLeft(), listTop(), listBottom(), mouseX, mouseY,
                inputBlocked,
                (key, text) -> { currentTooltipKey = key; currentTooltipText = text; });
    }

    private TabInputContext inputContext(double mouseX, double mouseY) {
        return new TabInputContext(contentLeft(),
                listTop() - Math.round(smoothScrollOffset.value()) + CARD_GAP,
                contentRight() - contentLeft(), listTop(), listBottom(), mouseX, mouseY);
    }


    /**
     * One row list per tab, so two tabs cannot share a hover animation and a tab switch does not
     * carry the previous tab's hover into the next.
     */
    private EditorRowList rowList(int tabIndex) {
        return rowLists.computeIfAbsent(tabIndex, k -> new EditorRowList());
    }

    /**
     * What one row of the active tab shows.
     *
     * <p>The built-in categories still decide this here, by tab index, the way they always
     * have; migrating them onto the tabs is internal and invisible to addons. What is new is the
     * tail: a tab's own {@code iconItemId} and {@code badgeText} are honoured after them, which
     * closes the gap Phase 3 left where only the dependency editor read those two.
     *
     * <p>Badges are declared rather than positioned. The old loop measured each one and advanced a
     * running {@code badgeW} by hand, and the mod badge <em>assigned</em> that width instead of
     * adding to it, so it could draw over an earlier badge. Declaring them stacks them correctly.
     */
    /** Per category, every other saved stage's ids; rebuilt every second, stage syncs are rare. */
    private final Map<String, Map<String, List<String>>> otherStageIds = new HashMap<>();
    private long otherStageIdsAt;

    private List<String> alsoLockedIn(String category, String id) {
        return StageConflicts.alsoLockedIn(originalStageId == null ? "" : originalStageId, editInterchangeable,
                id, stageIdsByCategory(category, isIndividual), other -> {
            StageEntry e = (isIndividual ? StageManager.getIndividualStages() : StageManager.getStages()).get(other);
            return e != null && e.isInterchangeable();
        });
    }

    private Map<String, List<String>> stageIdsByCategory(String category, boolean individual) {
        long now = System.currentTimeMillis();
        if (now - otherStageIdsAt > 1000) {
            otherStageIds.clear();
            otherStageIdsAt = now;
        }
        return otherStageIds.computeIfAbsent((individual ? "i:" : "g:") + category, key -> {
            String c = category;
            Map<String, List<String>> out = new HashMap<>();
            Map<String, StageEntry> stages = individual ? StageManager.getIndividualStages() : StageManager.getStages();
            for (var e : stages.entrySet()) {
                StageEntry other = e.getValue();
                out.put(e.getKey(), CAT_ITEMS.equals(c) ? other.getAllItemIds()
                        : CAT_TAGS.equals(c) ? other.getTags() : other.getMods());
            }
            return out;
        });
    }

    private String otherStageName(String id) {
        return stageName(id, isIndividual);
    }

    private static String stageName(String id, boolean individual) {
        StageEntry e = (individual ? StageManager.getIndividualStages() : StageManager.getStages()).get(id);
        return e != null ? e.getDisplayName() : id;
    }

    private void decorateRow(EditorRowList.Row row, int index, String entry) {
        row.selected(selectedRows.contains(index));
        boolean isItemsTab = isTab(activeTab, CAT_ITEMS);
        boolean isTagsTab = isTab(activeTab, CAT_TAGS);
        boolean isExceptionsTab = isTab(activeTab, CAT_EXCEPTIONS);
        boolean isEntityTab = isAnyTab(activeTab, CAT_ATTACK, CAT_SPAWN, CAT_INTERACT);

        // Leading icon
        if (isItemsTab || isExceptionsTab) {
            ItemStack stack = getItemStack(entry);
            if (!stack.isEmpty()) row.leading(14, (g, x, y, w, h) -> renderStackIcon(g, stack, x, y));
        } else if (isTab(activeTab, CAT_RECIPES)) {
            ItemStack[] info = getRecipeInfo(entry);
            if (info != null && info.length > 1 && !info[1].isEmpty()) {
                ItemStack result = info[1];
                row.leading(14, (g, x, y, w, h) -> renderStackIcon(g, result, x, y));
            }
        } else if (isEntityTab) {
            LivingEntity living = EntityPreviewRenderer.getOrCreate(entry);
            if (living != null) {
                row.leading(16, (g, x, y, w, h) -> {
                    try {
                        float angle = (System.currentTimeMillis() % 3600) / 10.0f;
                        int scale = (int) Math.max(3,
                                9.0f / Math.max(living.getBbWidth(), living.getBbHeight()));
                        g.enableScissor(x, y, x + w, y + h);
                        // -1 and +1 keep the model exactly where the old loop drew it.
                        EntityPreviewRenderer.renderSpinning(g, x + w / 2 - 1, y + h + 1, scale, angle, living);
                        g.disableScissor();
                    } catch (Exception ignored) {
                    }
                });
            } else {
                ItemStack icon = EntityPreviewRenderer.iconFor(entry);
                if (!icon.isEmpty()) row.leading(14, (g, x, y, w, h) -> renderStackIcon(g, icon, x, y));
            }
        } else {
            // A tab that paints the zone itself has already accounted for its own icon, so the
            // single-item hook is only asked when nothing claimed the zone.
            EditorTab.LeadingArt art =
                    activeTabObject() == null ? null : activeTabObject().leadingArt(index);
            if (art != null) {
                row.leading(art.width(), art.painter());
            } else {
                String iconId = activeTabObject() == null ? null : activeTabObject().iconItemId(index);
                if (iconId != null) {
                    ItemStack stack = getItemStack(iconId);
                    if (!stack.isEmpty()) row.leading(14, (g, x, y, w, h) -> renderStackIcon(g, stack, x, y));
                }
            }
        }

        // Badges, rightmost first
        if (isItemsTab && itemTab.nbtByIndex().containsKey(index)
                || isTagsTab && tagTab.nbtByIndex().containsKey(index)
                || isExceptionsTab && modExceptionTab.nbtByIndex().containsKey(index)
                || isTab(activeTab, CAT_ATTACK) && entityState.attackNbt().containsKey(entry)
                || isTab(activeTab, CAT_INTERACT) && entityState.interactionNbt().containsKey(entry)) {
            row.badge(Component.translatable("editor.historystages.badge.nbt").getString(), 0xFFCC00);
        }

        Map<Integer, List<String>> tabLockActions = getLockActionsMapForTab(activeTab);
        List<String> entryLockActions = tabLockActions != null ? tabLockActions.get(index) : null;
        // Only what this entry decides itself: fixed actions are the same on every row, so
        // counting them would put a badge on all of them and hide the ones that really differ.
        if (entryLockActions != null) {
            Map<String, Boolean> fixed = fixedLockActionsForTab(activeTab);
            int free = 0, locked = 0;
            for (String action : lockActionsForTab(activeTab)) {
                if (fixed != null && fixed.containsKey(action)) continue;
                free++;
                if (entryLockActions.contains(action)) locked++;
            }
            if (locked < free) {
                String label = Component.translatable("editor.historystages.badge.actions").getString();
                row.badge("[" + label + ": " + locked + "/" + free + "]", 0xCCAA66);
            }
        }

        // How much of the pack this one entry reaches. Gating a common fluid can take out four
        // figures of recipes, and "ingredient" is on by default — so the number belongs on the
        // row, where it is seen before the decision rather than after it.
        if (isTab(activeTab, CAT_FLUIDS)) {
            int recipeCount = net.bananemdnsa.historystages.data.lock.FluidRecipeIndex
                    .recipeCountFor(entry);
            if (recipeCount > 0) {
                String label = Component.translatable("editor.historystages.badge.recipes").getString();
                row.badge("[" + label + ": " + recipeCount + "]", 0xCCAA66);
            }
        }

        // Same id in another stage's list: often a copy left behind, so the row says where.
        if (isItemsTab || isTagsTab || isTab(activeTab, CAT_MODS)) {
            String category = isItemsTab ? CAT_ITEMS : isTagsTab ? CAT_TAGS : CAT_MODS;
            List<String> others = alsoLockedIn(category, entry);
            if (!others.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (String id : others) names.add(otherStageName(id));
                row.badge((others.size() + 1) + "\u00D7", 0xE0A040,
                        "\u00A76" + Component.translatable("editor.historystages.duplicate_lock.title").getString()
                                + "\u00A7r " + String.join(", ", names) + "\n\u00A77"
                                + Component.translatable("editor.historystages.duplicate_lock.hint").getString());
            }
        }

        // The disguise is not the stage's, but it is about this entry, so the row says so.
        if (isItemsTab || isTagsTab) {
            var disguise = net.bananemdnsa.historystages.data.disguise.DisguiseData.get()
                    .get(isTagsTab ? "#" + entry : entry);
            if (disguise != null) {
                row.badge("[" + Component.translatable("editor.historystages.disguise.badge",
                        net.bananemdnsa.historystages.client.editor.dialog.DisguiseDialog.keyName(disguise.as()))
                        .getString() + "]", 0x7FC8D2);
            }
        }

        if (isAnyTab(activeTab, CAT_ITEMS, CAT_FLUIDS, CAT_TAGS, CAT_MODS)) {
            if (overrideNameMap(activeTab).containsKey(index)) {
                row.badge("[" + Component.translatable("editor.historystages.badge.name_override")
                        .getString() + "]", 0xBBBBBB);
            }
            if (overrideTooltipMap(activeTab).containsKey(index)) {
                row.badge("[" + Component.translatable("editor.historystages.badge.tooltip_override")
                        .getString() + "]", 0xBBBBBB);
            }
        }

        if (isTab(activeTab, CAT_SPAWN)) {
            EntitySpawnLockEntry rule = editSpawnRules.get(entry);
            if (rule != null) {
                // Only what this mob decides itself: fixed rows are the same on every row of the
                // list, so badging them would mark all of them and hide the ones that differ.
                var fixedRule = editFixedSpawnRule;
                java.util.function.Predicate<String> own = key -> fixedRule == null || !fixedRule.isFixed(key);
                int freeSources = 0, lockedSources = 0;
                for (String source : SPAWN_SOURCE_KEYS) {
                    if (!own.test(FixedSpawnRule.source(source))) continue;
                    freeSources++;
                    if (rule.blocksSource(source)) lockedSources++;
                }
                if (lockedSources < freeSources) {
                    String label = Component.translatable("editor.historystages.badge.sources").getString();
                    row.badge("[" + label + ": " + lockedSources + "/" + freeSources + "]", 0xCCAA66);
                }
                if (rule.getPhase() == GenerationPhase.AFTER_UNLOCK
                        && own.test(FixedSpawnRule.PHASE)) {
                    row.badge("[" + Component.translatable("editor.historystages.spawn_control.badge.after_unlock")
                            .getString() + "]", 0xCCAA66);
                }
                var c = rule.getConditions();
                int conditions = 0;
                if (c.dimensions() != null && own.test(FixedSpawnRule.DIMENSIONS)) conditions++;
                if (c.biomes() != null && own.test(FixedSpawnRule.BIOMES)) conditions++;
                if (c.sky() != null && own.test(FixedSpawnRule.SKY)) conditions++;
                if (c.height() != null && own.test(FixedSpawnRule.HEIGHT)) conditions++;
                if (c.time() != null && own.test(FixedSpawnRule.TIME)) conditions++;
                if (c.light() != null && own.test(FixedSpawnRule.LIGHT)) conditions++;
                if (c.weather() != null && own.test(FixedSpawnRule.WEATHER)) conditions++;
                if (!c.moonPhases().isEmpty() && own.test(FixedSpawnRule.MOON)) conditions++;
                if (conditions > 0) {
                    row.badge("[" + Component.translatable("editor.historystages.spawn_control.badge.conditions")
                            .getString() + ": " + conditions + "]", 0xCCAA66);
                }
                if (rule.getExtraBiomes() != null) {
                    row.badge("[" + Component.translatable("editor.historystages.spawn_control.badge.extra")
                            .getString() + ": " + rule.getExtraBiomes().ids().size() + "]", 0xCCAA66);
                }
            }
        }

        if (isTab(activeTab, CAT_INTERACT)) {
            List<String> actFilter = editInteractionlockActions.get(entry);
            if (actFilter != null && !actFilter.isEmpty()) {
                // Only the actions this mob decides itself; fixed ones are the same on every row.
                int free = 0, locked = 0;
                for (String action : net.bananemdnsa.historystages.data.lock.EntityInteractionLockEntry.ALL_ACTIONS) {
                    if (editFixedInteractionLockActions != null
                            && editFixedInteractionLockActions.containsKey(action)) continue;
                    free++;
                    if (actFilter.contains(action)) locked++;
                }
                if (locked < free) {
                    String label = Component.translatable("editor.historystages.badge.actions").getString();
                    row.badge("[" + label + ": " + locked + "/" + free + "]", 0xCCAA66);
                }
            }
            List<net.bananemdnsa.historystages.data.ItemEntry> itemFilter =
                    editInteractionlockItems.get(entry);
            if (itemFilter != null && !itemFilter.isEmpty()) {
                String label = Component.translatable("editor.historystages.badge.items").getString();
                row.badge("[" + label + ": " + itemFilter.size() + "]", 0xCCAA66);
            }
        }

        if ((isEntityTab && editModLinked.contains(entry))
                || (isTab(activeTab, CAT_STRUCTURES) && structureTab.modLinkedEntries().contains(entry))
                || (isTab(activeTab, CAT_BIOMES) && biomeTab.modLinkedEntries().contains(entry))
                || (isTab(activeTab, CAT_CROPS) && cropTab.modLinkedEntries().contains(entry))) {
            row.badge(Component.translatable("editor.historystages.badge.mod").getString(), 0x999999);
        }

        if (isTab(activeTab, CAT_STRUCTURES)) {
            StructureGenerationRule genRule = generationRuleFor(entry);
            if (genRule != null) {
                row.badge(genRule.max() == 0
                        ? Component.translatable("editor.historystages.badge.no_gen").getString()
                        : Component.translatable(
                                genRule.phase() == GenerationPhase.WHILE_LOCKED
                                        ? "editor.historystages.badge.gen_limit"
                                        : "editor.historystages.badge.gen_after",
                                genRule.max()).getString(), 0xCC7766);
            }
        }

        String tabBadge = activeTabObject() == null ? null : activeTabObject().badgeText(index);
        if (tabBadge != null) row.badge(tabBadge, 0xFFCC00, activeTabObject().badgeTooltip(index));

        // Dual phase: the same entry is also locked in a stage of the other kind. A badge like
        // the other conflict hints, so its tooltip only shows over the badge, not the whole row.
        Map<String, Set<String>> dualMap = dualPhaseMapForTab(activeTab);
        if (dualMap != null && dualMap.containsKey(entry)) {
            List<String> names = new ArrayList<>();
            for (String id : dualMap.get(entry)) names.add(stageName(id, !isIndividual));
            String tooltipKey = isIndividual
                    ? "editor.historystages.dual_phase_tooltip"
                    : "editor.historystages.dual_phase_tooltip_global";
            row.badge("[" + Component.translatable("editor.historystages.badge.dual").getString() + "]", 0xA0A0E0,
                    Component.translatable(tooltipKey, String.join(", ", names)).getString()
                            + "\n\u00A77" + Component.translatable("editor.historystages.dual_phase_hint").getString());
        }
        // A recipe lock pointing at a recipe that is not loaded gates nothing. Red plus a
        // tooltip rather than removal: the entry is still what the author wrote, and a recipe
        // comes back when its mod or its script does. Script-generated ids land here most often,
        // because KubeJS renumbers them whenever the script is reordered.
        boolean missingRecipe = isTab(activeTab, CAT_RECIPES)
                && net.bananemdnsa.historystages.data.lock.MissingRecipeIds.isMissing(entry);
        // Its mod is not installed: the button at the top removes these in one go.
        boolean unknown = isUnknownRow(sectionAt(activeTab), index, entry, unknownIdCheck());
        if (unknown && row.isHovered()) {
            currentTooltipKey = "unknown-entry:" + entry;
            currentTooltipText = Component.translatable("editor.historystages.unknown_entry.tooltip").getString();
        } else if (missingRecipe && row.isHovered()) {
            currentTooltipKey = "missing-recipe:" + entry;
            currentTooltipText = Component.translatable("editor.historystages.recipes.missing").getString();
        }

        // What is drawn and what is stored part company here. The entry stays what "copy id"
        // copies; a tab may say the row should read as something friendlier.
        String shown = activeTabObject() == null ? null : activeTabObject().displayText(index, entry);
        if (shown == null) shown = entry;
        row.text((missingRecipe || unknown ? "§c" : "") + shown);
    }

    private CategoryTab activeTabObject() {
        return categoryTabs.get(activeTab);
    }

    /**
     * Whether the open tab drew its own content this frame.
     *
     * <p>Recorded rather than asked again: {@code renderContent} is what answers it, and only by
     * running. A tab that drew itself is also the only thing that knows where its rows ended up,
     * so this is what decides whether a right-click asks the tab or walks the host's rows.
     */
    private boolean activeTabDrewItself;

    /** Animations for the section bar. One bar is ever on screen, so one state is enough. */
    private final SegmentBar.State sectionBarState = new SegmentBar.State();

    /**
     * The Add button, kept so it can be hidden.
     *
     * <p>Rebuilt by {@code init()} on every resize, so it is not final and every reader has to
     * cope with it being null before the first one.
     */
    @Nullable
    private StyledButton addButton;

    // Multi-selection on the rows of the tab on screen. Remembered together with the tab section
    // and row count it was made on, so a tab switch or any add or remove drops it instead of
    // leaving it pointing at rows that have moved.
    private final java.util.TreeSet<Integer> selectedRows = new java.util.TreeSet<>();
    private int selectionAnchor = -1;
    @Nullable
    private CategoryTab selectionOwner;
    private int selectionListSize;
    private static final int SELECTION_BAR_H = 24;
    private StyledButton selectionMoveBtn;
    private StyledButton selectionCopyBtn;
    private StyledButton selectionIdsBtn;
    private StyledButton selectionRemoveBtn;
    private StyledButton selectionClearBtn;
    /** "Remove unknown (n)"; hidden while n is 0. */
    private StyledButton pruneButton;
    private int unknownEntryCount;
    private int pruneRefreshTicks;

    /** Hides the Add button for a tab with nothing to add to — the merchant levels are five switches. */
    private void updateAddButton() {
        CategoryTab tab = categoryTabs.get(activeTab);
        if (addButton != null) addButton.visible = tab == null || tab.hasAddButton();
    }

    /**
     * Draws the section bar above the list, for a tab that has sections.
     *
     * <p>Above the scrolling area rather than at the top of it. A switcher that scrolls out of
     * sight once a section fills the screen is a switcher nobody can find their way back to, and
     * putting it in the content would also make every row hit test depend on getting the same
     * offset right in three separate places.
     */
    private void renderSectionBar(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        CompositeCategoryTab composite = sectionBar();
        if (composite == null) return;
        List<String> labels = composite.sectionLabels();
        boolean[] disabled = new boolean[labels.size()];
        for (int i = 0; i < labels.size(); i++) disabled[i] = !composite.sectionEnabled(i);
        int x = contentLeft();
        int y = HEADER_HEIGHT + 3;
        int over = isAnyOverlayVisible() ? -1
                : SegmentBar.segmentAt(this.font, x, y, mouseX, mouseY, labels);
        // A segment nobody can open does not warm up under the cursor — it says why instead.
        int hovered = over >= 0 && disabled[over] ? -1 : over;
        if (over >= 0 && disabled[over]) {
            currentTooltipKey = "section.disabled." + over;
            currentTooltipText = Component
                    .translatable("editor.historystages.section.disabled.global_only").getString();
        }
        sectionBarState.update(composite.activeIndex(), hovered, labels.size());
        SegmentBar.draw(g, this.font, x, y, labels, composite.activeIndex(), sectionBarState,
                disabled);
    }

    /**
     * Handles a click on the section bar.
     *
     * @return true when the click was in the bar's strip, whether or not it hit a segment — the
     *         strip is the tab's, and letting a near miss fall through to the list below would
     *         mean the row nearest the bar reacts to clicks aimed at the bar
     */
    private boolean sectionBarClicked(double mouseX, double mouseY) {
        CompositeCategoryTab composite = sectionBar();
        if (composite == null) return false;
        if (mouseY < HEADER_HEIGHT || mouseY >= HEADER_HEIGHT + SECTION_BAR_HEIGHT) return false;
        int picked = SegmentBar.indexAt(this.font, contentLeft(), mouseX, composite.sectionLabels());
        if (picked >= 0 && composite.setActiveIndex(picked)) {
            scrollOffset = 0;
            smoothScrollOffset.set(0.0f);
            rowList(activeTab).resetSlideIn();
            updateAddButton();
            updateMaxScroll();
            categorySearchFilter = "";
            categoryDropdownVisible = false;
            categoryDropdownSuggestions = new ArrayList<>();
            if (categorySearchBox != null) categorySearchBox.setText("");
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        return true;
    }

    private void renderStackIcon(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.85f, 0.85f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    void updateMaxScroll() {
        // Asked of the tab, so one that draws rows of another height — or content that is not rows
        // at all — sizes the scrollbar correctly without this method knowing what it drew.
        CategoryTab tab = categoryTabs.get(activeTab);
        int contentHeight = (tab != null
                ? tab.contentHeight(contentRight() - contentLeft())
                : EditorRowList.heightFor(getActiveList().size())) + CARD_GAP;
        // Measured from listTop(), so a tab with a section bar loses exactly the strip the bar
        // took. The 50 is the old slack below the last row and stays as it was — this task moved
        // the top of the list, not the bottom of it.
        int visibleHeight = this.height - listTop() - 50
                - (selectedRows.isEmpty() ? 0 : SELECTION_BAR_H);
        maxScroll = Math.max(0, contentHeight - visibleHeight);
        scrollOffset = Math.min(scrollOffset, maxScroll);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    public void renderBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        // No-op — we draw our own background in render() and want to avoid 1.21's menu blur shader
    }

    @Override
    public void tick() {
        super.tick();
        // In tick, not init: init runs inside setScreen, and opening a screen from there would
        // be undone by the call that is still running.
        if (pasteOnOpen) {
            pasteOnOpen = false;
            openPasteDialog();
            return;
        }
        // Every half second rather than per frame: the count walks every tab.
        if (++pruneRefreshTicks % 10 == 0) refreshPruneButton();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        render(graphics, mouseX, mouseY, partialTick);
    }

    public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0xE0101010);

        String titleText = isNewStage
                ? Component.translatable("editor.historystages.new_stage").getString()
                : editDisplayName + " (" + originalStageId + ")";
        guiGraphics.centeredText(this.font, titleText, this.width / 2, 6, 0xFFFFFFFF);

        // Thin separator between title and button row
        guiGraphics.fill(10, 19, this.width - 10, 20, 0x40FFFFFF);

        // Right-side indicators inline with the button row (y=22..40)
        String typeLabel = stageTypeLabel();
        Badge.draw(guiGraphics, this.font, typeLabel,
                this.width - 10 - Badge.width(this.font, typeLabel),
                22 + (FIELD_HEIGHT - Badge.HEIGHT) / 2, 0xBBBBBB);

        guiGraphics.fill(10, tabY - 2, this.width - 10, tabY - 1, 0xFF555555);

        // Track tooltip. Fields rather than locals so a tab drawing its own content can ask for
        // one through TabRenderContext without a handle on this method's frame.
        currentTooltipKey = null;
        currentTooltipText = null;


        // Animated tab indicator - smoothly slide to active tab
        if (!tabIndicatorInit) {
            tabIndicatorXAnim.set(tabX[activeTab] - tabScrollOffset);
            tabIndicatorWAnim.set(tabW[activeTab]);
            tabIndicatorInit = true;
        }
        float targetX = tabX[activeTab] - tabScrollOffset;
        float targetW = tabW[activeTab];
        tabIndicatorXAnim.approach(targetX, Timing.SCROLL_HALF_LIFE_MS);
        tabIndicatorWAnim.approach(targetW, Timing.SCROLL_HALF_LIFE_MS);
        tabIndicatorXAnim.settle(targetX, 0.5f);
        tabIndicatorWAnim.settle(targetW, 0.5f);

        // Suppress hover when overlays are open or mouse is over the category search dropdown
        boolean overlayOpen = isAnyOverlayVisible();
        boolean overDropdown = categoryDropdownVisible && !categoryDropdownSuggestions.isEmpty()
                && mouseX >= categorySearchBoxX && mouseX < categorySearchBoxX + categorySearchBoxW
                && mouseY >= 42 && mouseY < 42 + Math.min(MAX_DROPDOWN_ENTRIES, categoryDropdownSuggestions.size()) * DROPDOWN_ENTRY_H + 4;
        int effectiveMouseX = (overlayOpen || overDropdown) ? -1 : mouseX;
        int effectiveMouseY = (overlayOpen || overDropdown) ? -1 : mouseY;

        // Tab scroll arrows
        int tabAreaLeft = 20;
        int tabAreaRight = this.width - 20;
        boolean hasTabScroll = maxTabScroll > 0;
        if (hasTabScroll) {
            // Left arrow
            if (tabScrollOffset > 0) {
                boolean leftHovered = !overlayOpen && mouseX >= tabAreaLeft && mouseX < tabAreaLeft + TAB_ARROW_WIDTH
                        && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT;
                guiGraphics.fill(tabAreaLeft, tabY, tabAreaLeft + TAB_ARROW_WIDTH, tabY + TAB_HEIGHT,
                        leftHovered ? 0x40FFFFFF : 0x20FFFFFF);
                drawSmallText(guiGraphics, "\u25C0", tabAreaLeft + 2, tabY + 4, leftHovered ? 0xFFFFFF : 0x999999);
            }
            // Right arrow
            if (tabScrollOffset < maxTabScroll) {
                boolean rightHovered = !overlayOpen && mouseX >= tabAreaRight - TAB_ARROW_WIDTH && mouseX < tabAreaRight
                        && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT;
                guiGraphics.fill(tabAreaRight - TAB_ARROW_WIDTH, tabY, tabAreaRight, tabY + TAB_HEIGHT,
                        rightHovered ? 0x40FFFFFF : 0x20FFFFFF);
                drawSmallText(guiGraphics, "\u25B6", tabAreaRight - TAB_ARROW_WIDTH + 2, tabY + 4, rightHovered ? 0xFFFFFF : 0x999999);
            }
        }

        // Clip tab area for scrolling (only when scroll is active)
        int tabClipLeft = hasTabScroll ? tabAreaLeft + TAB_ARROW_WIDTH : 0;
        int tabClipRight = hasTabScroll ? tabAreaRight - TAB_ARROW_WIDTH : this.width;
        if (hasTabScroll) {
            guiGraphics.enableScissor(tabClipLeft, tabY, tabClipRight, tabY + TAB_HEIGHT);
        }

        // Render tabs
        for (int i = 0; i < tabCount(); i++) {
            int scrolledTabX = tabX[i] - tabScrollOffset;
            boolean disabled = isTabDisabled(i);
            boolean active = (i == activeTab);
            boolean hovered = !overlayOpen && !disabled && mouseX >= Math.max(scrolledTabX, tabClipLeft)
                    && mouseX < Math.min(scrolledTabX + tabW[i], tabClipRight)
                    && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT;

            int bg;
            if (disabled) {
                bg = 0x10FFFFFF;
            } else {
                bg = active ? 0x40FFCC00 : (hovered ? 0x25FFFFFF : 0x15FFFFFF);
            }
            guiGraphics.fill(scrolledTabX, tabY, scrolledTabX + tabW[i], tabY + TAB_HEIGHT, bg);

            String label = Component.translatable(tabKey(i)).getString();
            int entryCount = stripEntryCount(i);
            String tabText = label + " (" + entryCount + ")";
            int textColor;
            if (disabled) {
                textColor = 0x555555;
            } else {
                textColor = active ? 0xFFFFFF : (hovered ? 0xDDDDDD : 0x999999);
            }
            drawSmallText(guiGraphics, tabText, scrolledTabX + TAB_PAD, tabY + 4, textColor);

            if (hovered) {
                currentTooltipKey = "tab." + i;
                currentTooltipText = Component.translatable(tabTooltipKey(i)).getString();
            } else if (disabled && !overlayOpen && mouseX >= Math.max(scrolledTabX, tabClipLeft)
                    && mouseX < Math.min(scrolledTabX + tabW[i], tabClipRight)
                    && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT) {
                currentTooltipKey = "tab.disabled." + i;
                currentTooltipText = Component.translatable("editor.historystages.tab.disabled")
                        .getString();
            }
        }

        // Icon picker button tooltip
        if (!overlayOpen && iconPickerBtn != null && iconPickerBtn.isHoveredOrFocused()) {
            currentTooltipKey = "field.icon";
            currentTooltipText = Component.translatable("editor.historystages.icon.tooltip").getString();
        }
        if (!overlayOpen && pruneButton != null && pruneButton.visible && pruneButton.isHovered()) {
            currentTooltipKey = "field.prune";
            currentTooltipText = Component.translatable("editor.historystages.prune.stage_button.tooltip").getString();
        }

        // Sliding gold underline indicator
        guiGraphics.fill(Math.round(tabIndicatorXAnim.value()), tabY + TAB_HEIGHT - 2,
                Math.round(tabIndicatorXAnim.value() + tabIndicatorWAnim.value()), tabY + TAB_HEIGHT, 0xFFFFCC00);

        if (hasTabScroll) {
            guiGraphics.disableScissor();
        }

        guiGraphics.fill(10, HEADER_HEIGHT - 2, this.width - 10, HEADER_HEIGHT - 1, 0xFF555555);

        renderSectionBar(guiGraphics, mouseX, mouseY);

        int listTop = listTop();
        int listBottom = listBottom();
        int contentLeft = contentLeft();
        int contentRight = contentRight();

        guiGraphics.enableScissor(contentLeft - 10, listTop, contentRight + 10, listBottom);

        // Smooth scroll interpolation
        smoothScrollOffset.approach((float) scrollOffset, Timing.SCROLL_HALF_LIFE_MS);
        smoothScrollOffset.settle((float) scrollOffset, 0.5f);

        List<String> list = getActiveList();
        int y = listTop - Math.round(smoothScrollOffset.value()) + CARD_GAP;
        CategoryTab activeTabObject = categoryTabs.get(activeTab);
        TabRenderContext tabCtx = renderContext(guiGraphics, mouseX, mouseY,
                overlayOpen || overDropdown);
        activeTabDrewItself = activeTabObject != null && activeTabObject.renderContent(tabCtx);
        if (!activeTabDrewItself) {
            rowList(activeTab).render(tabCtx, list.size(), (row, i) -> decorateRow(row, i, list.get(i)));
        }

        // Empty state: show a centered hint when the active category has no entries. Not for a tab
        // that drew its own content — its list is not what is on screen, and the levels section
        // would get "empty" printed across five switches.
        if (list.isEmpty() && !activeTabDrewItself) {
            String emptyText = Component.translatable("editor.historystages.empty").getString();
            int centerX = (contentLeft + contentRight) / 2;
            int centerY = (listTop + listBottom) / 2;
            guiGraphics.centeredText(this.font, emptyText, centerX, centerY - 4, 0xFF888888);
        }

        guiGraphics.disableScissor();

        if (maxScroll > 0) {
            int scrollAreaHeight = listBottom - listTop;
            int barHeight = Math.max(20, (int) ((float) scrollAreaHeight / (maxScroll + scrollAreaHeight) * scrollAreaHeight));
            int barY = listTop + (int) ((float) scrollOffset / maxScroll * (scrollAreaHeight - barHeight));
            int barX = contentRight + 2;
            boolean barHovered = mouseX >= barX - 2 && mouseX <= barX + 7
                    && mouseY >= barY && mouseY <= barY + barHeight;
            // Track
            guiGraphics.fill(barX, listTop, barX + 5, listBottom, 0x30FFFFFF);
            // Thumb
            int barColor = (scrollBarDragging || barHovered) ? 0xCCFFFFFF : 0x80FFFFFF;
            guiGraphics.fill(barX, barY, barX + 5, barY + barHeight, barColor);
        }

        validateSelection();
        layoutSelectionBar();
        if (selectionBarVisible()) {
            int top = selectionBarTop();
            int barLeft = contentLeft - 10;
            int barRight = contentRight + 10;
            guiGraphics.fill(barLeft, top, barRight, listBottom, 0xFF333333);
            guiGraphics.fill(barLeft + 1, top + 1, barRight - 1, listBottom - 1, 0xFF1A1A1A);
            guiGraphics.fill(barLeft, top, barRight, top + 1, 0xFFFFCC00);
            guiGraphics.text(this.font,
                    Component.translatable("editor.historystages.selection.count", selectedRows.size()),
                    barLeft + 8, top + (SELECTION_BAR_H - 8) / 2, 0xFFFFCC00, false);
        }

        if (hasChanges) {
            float phase = (System.currentTimeMillis() % (long) Timing.BREATHE_PERIOD_MS)
                    / Timing.BREATHE_PERIOD_MS;
            float pulse = 0.35f + 0.45f * Ease.breathe(phase);
            int dotAlpha = (int) (pulse * 255);
            int dotX = this.width - 60 - 8 - 6;
            String unsavedLabel = Component.translatable("editor.historystages.unsaved").getString();
            int unsavedW = (int) (this.font.width(unsavedLabel) * SMALL_SCALE);
            guiGraphics.fill(dotX - unsavedW - 4, this.height - 18, dotX - unsavedW + 2, this.height - 12,
                    (dotAlpha << 24) | 0xFFCC00);
            drawSmallText(guiGraphics, unsavedLabel, dotX - unsavedW + 5, this.height - 18, 0xFFCC00);
        }

        if (!saveError.isEmpty()) {
            guiGraphics.centeredText(this.font, saveError, this.width / 2, this.height - 38, 0xFFFF5555);
        }

        // SearchBar lifts its text to z=300, while the pickers draw at z=0 — it would show
        // through any of them. They cover this corner anyway, so the bar sits them out.
        if (categorySearchBox != null && !isAnyPopupVisible()) {
            categorySearchBox.render(guiGraphics, this.font, mouseX, mouseY);
        }

        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        // Right after the buttons, so the popups and overlays below can cover and dim it.
        moreActions.render(guiGraphics, this.font, mouseX, mouseY);

        guiGraphics.pose().pushMatrix();
        guiGraphics.nextStratum();

        // Category search dropdown (close if a modal overlay is open)
        if (categoryDropdownVisible && isAnyOverlayVisible()) {
            categoryDropdownVisible = false;
        }
        if (categoryDropdownVisible && !categoryDropdownSuggestions.isEmpty()) {
            int total = categoryDropdownSuggestions.size();
            int maxScroll = Math.max(0, total - MAX_DROPDOWN_ENTRIES);
            categoryDropdownScrollOffset = Math.max(0, Math.min(categoryDropdownScrollOffset, maxScroll));
            int visibleCount = Math.min(MAX_DROPDOWN_ENTRIES, total);
            boolean hasScroll = maxScroll > 0;

            int dropX = categorySearchBoxX;
            int dropY = 42;
            int dropW = categorySearchBoxW;
            int dropH = visibleCount * DROPDOWN_ENTRY_H + 4;
            int scrollBarW = hasScroll ? 4 : 0;
            int textAreaW = dropW - scrollBarW - (hasScroll ? 2 : 0);

            // Border + background
            guiGraphics.fill(dropX - 1, dropY - 1, dropX + dropW + 1, dropY + dropH + 1, 0xFF444444);
            guiGraphics.fill(dropX, dropY, dropX + dropW, dropY + dropH, 0xFF1A1A1A);
            // Gold top accent line
            guiGraphics.fill(dropX, dropY, dropX + dropW, dropY + 1, 0xFFFFCC00);

            for (int i = 0; i < visibleCount; i++) {
                String sug = categoryDropdownSuggestions.get(categoryDropdownScrollOffset + i);
                int sugY = dropY + 2 + i * DROPDOWN_ENTRY_H;
                boolean sugHov = mouseX >= dropX && mouseX < dropX + dropW - scrollBarW
                        && mouseY >= sugY && mouseY < sugY + DROPDOWN_ENTRY_H;
                if (sugHov) guiGraphics.fill(dropX, sugY, dropX + textAreaW, sugY + DROPDOWN_ENTRY_H, 0x30FFCC00);
                int availW = textAreaW - 8;
                // The visible index is not an identity: scrolling the list puts a different
                // suggestion under the same row, and the label would carry on from wherever the
                // previous one had scrolled to. Pairing it with the text restarts the delay.
                String marqueeKey = i + "\0" + sug;
                categoryDropdownMarquee.draw(guiGraphics, this.font, marqueeKey, sug,
                        dropX + 4, sugY + 2, availW, sugY, sugY + DROPDOWN_ENTRY_H,
                        sugHov ? 0xFFFFFF : 0xBBBBBB, sugHov, true);
            }

            // Scrollbar
            if (hasScroll) {
                int barX = dropX + dropW - scrollBarW;
                int trackH = dropH - 2;
                guiGraphics.fill(barX, dropY + 1, barX + scrollBarW, dropY + dropH - 1, 0x30FFFFFF);
                int thumbH = Math.max(8, trackH * MAX_DROPDOWN_ENTRIES / total);
                int thumbY = dropY + 1 + (trackH - thumbH) * categoryDropdownScrollOffset / maxScroll;
                guiGraphics.fill(barX, thumbY, barX + scrollBarW, thumbY + thumbH, 0xAAFFCC00);
            }
        }

        for (CategoryTab tab : categoryTabs.values()) {
            if (tab.activeOverlay() != null) tab.activeOverlay().render(guiGraphics, this.font, mouseX, mouseY);
        }
        if (actionOverlay() != null) actionOverlay().render(guiGraphics, this.font, mouseX, mouseY);
        iconSearch.render(guiGraphics, this.font, mouseX, mouseY);
        // Above the popups it can be opened from, which are drawn after it.
        net.bananemdnsa.historystages.client.editor.widget.DeferredOverlay.add(guiGraphics, net.bananemdnsa.historystages.client.editor.widget.DeferredOverlay.POPUP,
                g -> contextMenu.render(g, this.font, mouseX, mouseY));
        modEntityPopup.render(guiGraphics, this.font, mouseX, mouseY);
        modStructurePopup.render(guiGraphics, this.font, mouseX, mouseY);
        modBiomePopup.render(guiGraphics, this.font, mouseX, mouseY);
        modCropPopup.render(guiGraphics, this.font, mouseX, mouseY);
        ingredientUsagePopup.render(guiGraphics, this.font, mouseX, mouseY);
        if (recipePopupVisible) renderRecipePopup(guiGraphics, mouseX, mouseY);
        lockActionsPopup.render(guiGraphics, this.font, this.width, this.height, mouseX, mouseY);
        tradeLevelsPopup.render(guiGraphics, this.font, mouseX, mouseY);
        interactionActionsPopup.render(guiGraphics, this.font, mouseX, mouseY);
        // Skip the popup while one of its pickers is up: text is batched and flushed after the
        // picker's panel fills, so drawing it underneath makes it bleed through the picker.
        if (!filterItemSearch.isVisible() && !filterTagSearch.isVisible()) {
            interactionItemsPopup.render(guiGraphics, this.font, mouseX, mouseY);
        }
        filterItemSearch.render(guiGraphics, this.font, mouseX, mouseY);
        filterTagSearch.render(guiGraphics, this.font, mouseX, mouseY);
        spawnControlPopup.render(guiGraphics, this.font, mouseX, mouseY);
        generationLimitPopup.render(guiGraphics, this.font, mouseX, mouseY);
        if (overridePopupVisible) renderOverridePopup(guiGraphics, mouseX, mouseY);
        guiGraphics.pose().popMatrix();

        // Tooltip rendering
        if (currentTooltipKey != null && currentTooltipText != null && !currentTooltipText.isEmpty()) {
            if (!currentTooltipKey.equals(hoveredTooltipKey)) {
                hoveredTooltipKey = currentTooltipKey;
                tooltipHoverStart = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - tooltipHoverStart >= TOOLTIP_DELAY_MS) {
                renderTooltip(guiGraphics, currentTooltipText, mouseX, mouseY);
            }
        } else {
            hoveredTooltipKey = null;
        }

    }

    /**
     * The editor's tooltip look. The wrapping and the box were a second copy of
     * {@code EditorTooltip}, down to the same three colours; the delay above is what this screen
     * still owns.
     */
    private void renderTooltip(GuiGraphicsExtractor guiGraphics, String text, int mouseX, int mouseY) {
        EditorTooltip.draw(guiGraphics, this.font, text, mouseX, mouseY, this.width, this.height);
    }

    private static ItemStack getItemStack(String itemId) {
        try {
            Identifier loc = Identifier.parse(itemId);
            Item item = BuiltInRegistries.ITEM.getValue(loc);
            return item != null ? new ItemStack(item) : ItemStack.EMPTY;
        } catch (Exception e) {
            return ItemStack.EMPTY;
        }
    }

    /**
     * Returns [workstation, result] for a recipe ID, cached for performance.
     */
    private ItemStack[] getRecipeInfo(String recipeId) {
        // Rebuilt when the server's list arrives: the screen may open before it does.
        if (!recipeInfoBuilt || recipeInfoVersion != net.bananemdnsa.historystages.client.ClientRecipes.version()) {
            recipeInfoBuilt = true;
            recipeInfoVersion = net.bananemdnsa.historystages.client.ClientRecipes.version();
            recipeInfoCache.clear();
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Collection<RecipeHolder<?>> recipes = net.bananemdnsa.historystages.client.ClientRecipes.all();
                for (RecipeHolder<?> holder : recipes) {
                    try {
                        Recipe<?> recipe = holder.value();
                        String id = holder.id().identifier().toString();
                        ItemStack result = net.bananemdnsa.historystages.util.RecipeOutputs.resultOf(recipe, mc.level.registryAccess());
                        ItemStack workstation = RecipeCardRenderer.resolveWorkstation(
                                RecipeTypeMetas.get(String.valueOf(
                                        BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()))));
                        recipeInfoCache.put(id, new ItemStack[]{workstation, result});
                    } catch (Exception ignored) {}
                }
            }
        }
        return recipeInfoCache.get(recipeId);
    }

    private void closeRecipePopup() {
        recipePopupVisible = false;
        recipePopupId = null;
        popupMarqueeLastId = null;
    }

    private void renderRecipePopup(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (recipePopupId == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Recipe<?> recipe = null;
        Collection<RecipeHolder<?>> allRecipes = net.bananemdnsa.historystages.client.ClientRecipes.all();
        for (RecipeHolder<?> r : allRecipes) {
            if (r.id().identifier().toString().equals(recipePopupId)) { recipe = r.value(); break; }
        }
        if (recipe == null) { recipePopupVisible = false; return; }

        ItemStack result = net.bananemdnsa.historystages.util.RecipeOutputs.resultOf(recipe, mc.level.registryAccess());
        String typeId = String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
        RecipeTypeMeta typeMeta = RecipeTypeMetas.get(typeId);
        ItemStack workstation = RecipeCardRenderer.resolveWorkstation(typeMeta);
        int typeColor = typeMeta.accentColor();
        String typeName = typeMeta.nameLangKey().isEmpty()
                ? typeMeta.displayFallback()
                : Component.translatable(typeMeta.nameLangKey()).getString();

        // The popup shows the very card the detail column draws, only wider. It used to draw a
        // grid of its own, which is how one shaped recipe could come out looking one way here
        // and another way over there.
        Map<String, Set<FluidRecipeScanner.Position>> fluidSides =
                FluidRecipeIndex.fluidsIn(recipePopupId);
        List<RecipeFluids.Ref> fluids = RecipeFluids.ingredientRow(fluidSides);
        List<String> fluidOutputs = RecipeFluids.definiteOutputs(fluidSides);
        String fluidResult = fluidOutputs.isEmpty() ? "" : fluidOutputs.get(0);

        RecipeShape shape = RecipeShape.of(recipe, fluids.size());

        // Layout
        int pad = 14;
        int popupW = Math.max(RecipeCardRenderer.cardWidth(shape.layout()) + pad * 2, 240);
        int headerH = 40;
        int contentH = shape.layout().cardHeight();
        int popupH = headerH + contentH + pad + 6;

        int popupX = this.width / 2 - popupW / 2;
        int popupY = this.height / 2 - popupH / 2;

        cachedPopupX = popupX;
        cachedPopupY = popupY;
        cachedPopupW = popupW;
        cachedPopupH = popupH;

        // Dim background
        guiGraphics.fill(0, 0, this.width, this.height, 0x88000000);

        // Shadow + border + background
        guiGraphics.fill(popupX + 3, popupY + 3, popupX + popupW + 3, popupY + popupH + 3, 0x50000000);
        guiGraphics.fill(popupX - 1, popupY - 1, popupX + popupW + 1, popupY + popupH + 1, 0xFF333333);
        guiGraphics.fill(popupX, popupY, popupX + popupW, popupY + popupH, 0xFF1A1A1A);

        // Recipe type accent bar
        guiGraphics.fill(popupX, popupY, popupX + popupW, popupY + 3, typeColor);

        // Header: workstation icon + type name
        int hdrY = popupY + 8;
        int hdrX = popupX + pad;
        if (!workstation.isEmpty()) {
            guiGraphics.pose().pushMatrix();
            guiGraphics.pose().translate(hdrX, hdrY - 1);
            guiGraphics.pose().scale(0.75f, 0.75f);
            guiGraphics.item(workstation, 0, 0);
            guiGraphics.pose().popMatrix();
            hdrX += 14;
        }
        guiGraphics.text(this.font, typeName, hdrX, hdrY + 1, 0xFFFFFFFF, false);

        // ESC hint
        String escText = "[ESC]";
        guiGraphics.text(this.font, escText, popupX + popupW - pad - this.font.width(escText), hdrY + 1, 0xFF444444, false);

        // Recipe ID (with marquee scroll on hover if too wide)
        int idMaxW = popupW - pad * 2;
        int idTextW = (int)(this.font.width(recipePopupId) * SMALL_SCALE);
        int idX = popupX + pad;
        int idY = hdrY + 15;
        int idH = (int)(this.font.lineHeight * SMALL_SCALE);
        boolean isIdHovered = mouseX >= idX && mouseX < idX + idMaxW && mouseY >= idY && mouseY < idY + idH + 2;
        if (idTextW <= idMaxW) {
            drawSmallText(guiGraphics, recipePopupId, idX, idY, 0x666666);
        } else {
            // Track hover state for marquee
            if (isIdHovered && !popupIdHovered) {
                popupIdHovered = true;
                popupMarqueeStartTime = System.currentTimeMillis();
                popupMarqueeLastId = recipePopupId;
            } else if (!isIdHovered) {
                popupIdHovered = false;
            }
            float scrollOff = 0;
            int overflow = idTextW - idMaxW;
            if (isIdHovered) {
                long elapsed = System.currentTimeMillis() - popupMarqueeStartTime;
                if (elapsed > CARD_MARQUEE_DELAY_MS) {
                    float t = (elapsed - CARD_MARQUEE_DELAY_MS) / 1000.0f;
                    float cycle = overflow / CARD_MARQUEE_SPEED;
                    float phase = t % (cycle * 2);
                    scrollOff = phase <= cycle ? (phase / cycle) * overflow : (2 - phase / cycle) * overflow;
                }
            }
            guiGraphics.enableScissor(idX, idY, idX + idMaxW, idY + idH + 2);
            guiGraphics.pose().pushMatrix();
            guiGraphics.pose().translate(idX - scrollOff, idY);
            guiGraphics.pose().scale(SMALL_SCALE, SMALL_SCALE);
            guiGraphics.text(this.font, recipePopupId, 0, 0, 0xFF666666, false);
            guiGraphics.pose().popMatrix();
            guiGraphics.disableScissor();
        }

        // Separator
        int sepY = popupY + headerH - 1;
        guiGraphics.fill(popupX + pad - 2, sepY, popupX + popupW - pad + 2, sepY + 1, 0xFF333333);

        // Content: one card, drawn by the shared renderer
        int cardX = popupX + pad;
        int cardY = popupY + headerH + 6;
        int cardW = popupW - pad * 2;
        RecipeCardRenderer.render(guiGraphics, this.font, shape, result, fluidResult, fluids,
                typeId, recipePopupId, cardX, cardY, cardW, false, false);

        // The card draws items and no names, so a slot has to answer for itself on hover.
        ItemStack hoveredSlot = RecipeCardRenderer.stackAt(shape, result, cardX, cardY, cardW,
                mouseX, mouseY);
        if (!hoveredSlot.isEmpty()) {
            renderTooltip(guiGraphics, hoveredSlot.getHoverName().getString() + "\n§8"
                    + BuiltInRegistries.ITEM.getKey(hoveredSlot.getItem()), mouseX, mouseY);
        } else {
            String hoveredFluid = RecipeCardRenderer.fluidAt(shape, fluidResult, fluids,
                    cardX, cardY, cardW, mouseX, mouseY);
            if (!hoveredFluid.isEmpty()) {
                renderTooltip(guiGraphics, FluidIcon.nameOf(hoveredFluid) + "\n§8" + hoveredFluid,
                        mouseX, mouseY);
            }
        }
    }

    // =============================================
    // LOCK ACTIONS POPUP
    // =============================================

    /**
     * The per-row action map of whichever tab is asking, or null where narrowing an entry to
     * some actions would mean nothing.
     *
     * <p>Was a switch on three tab indices, which is why a fourth rich tab had no way in. Mod
     * exceptions stay out deliberately, exactly as that switch left them out: an exception
     * carves a hole in the mods category rather than locking anything, so it has no action to
     * narrow.
     */
    private Map<Integer, List<String>> getLockActionsMapForTab(int tab) {
        CategoryTab categoryTab = sectionAt(tab);
        if (!(categoryTab instanceof RichEntryCategoryTab<?> rich)) return null;
        if ("historystages:mod_exceptions".equals(categoryTab.categoryId())) return null;
        return rich.lockActionsByIndex();
    }

    /**
     * The action vocabulary of the tab's category — ten for items, tags and mods, seven for
     * fluids, whatever an addon declared for its own.
     */
    private List<String> lockActionsForTab(int tab) {
        CategoryTab categoryTab = sectionAt(tab);
        if (categoryTab != null) {
            LockCategory<?> category = LockCategories.byId(categoryTab.categoryId());
            if (category != null) return category.lockActions();
        }
        return net.bananemdnsa.historystages.api.lock.LockActions.ITEM;
    }

    /**
     * The actions the stage settings fix for every entry of this tab, with their value
     * (true = locked), or null when none are. Items, tags and mods share one map; fluids have
     * their own.
     */
    private Map<String, Boolean> fixedLockActionsForTab(int tab) {
        if (isAnyTab(tab, CAT_ITEMS, CAT_TAGS, CAT_MODS)) return editFixedItemLockActions;
        if (isTab(tab, CAT_FLUIDS)) return editFixedFluidLockActions;
        if (isTab(tab, "historystages:enchantments")) return editFixedEnchantmentLockActions;
        if (isTab(tab, "historystages:effects")) return editFixedEffectLockActions;
        return null;
    }

    private static Map<String, Boolean> copyOrNull(Map<String, Boolean> map) {
        return map != null ? new LinkedHashMap<>(map) : null;
    }

    private void openLockActionsPopup(int tab, int idx) {
        Map<Integer, List<String>> map = getLockActionsMapForTab(tab);
        if (map == null) return;
        List<String> vocabulary = lockActionsForTab(tab);
        Map<String, Boolean> fixed = fixedLockActionsForTab(tab);
        List<String> own = map.get(idx);
        lockActionsPopup.show(vocabulary, own, fixed, blocked -> {
            // A fixed action shows the stage's value, not the entry's. Put the entry's own value
            // back before storing, so releasing the action in the settings later restores the
            // entry as the user set it instead of leaving the stage's value behind.
            List<String> keep = new ArrayList<>(blocked);
            if (fixed != null) {
                for (String action : fixed.keySet()) {
                    boolean ownBlocked = own == null || own.contains(action);
                    keep.remove(action);
                    if (ownBlocked) keep.add(action);
                }
            }
            // All blocked is the default an entry gets without a list, so store it as no list.
            if (keep.size() == vocabulary.size()) {
                map.remove(idx);
            } else {
                map.put(idx, keep);
            }
            hasChanges = true;
        });
    }

    /**
     * The actions popup for an enchantment or effect row. Same handling of fixed actions as
     * {@link #openLockActionsPopup}: the entry keeps its own value for anything the stage fixes.
     */
    private void openLevelledActionsPopup(int tab, LevelledEntryCategoryTab levelled, int idx) {
        List<String> vocabulary = levelled.vocabulary();
        Map<String, Boolean> fixed = fixedLockActionsForTab(tab);
        List<String> own = levelled.lockActions(idx);
        lockActionsPopup.show(vocabulary, own, fixed, blocked -> {
            List<String> keep = new ArrayList<>(blocked);
            if (fixed != null) {
                for (String action : fixed.keySet()) {
                    boolean ownBlocked = own == null || own.contains(action);
                    keep.remove(action);
                    if (ownBlocked) keep.add(action);
                }
            }
            levelled.setLockActions(idx, keep);
        });
    }

    /**
     * Which item types a row applies to. Checked = locked. An enchantment offers the items it can
     * go on plus the book; an effect offers the item types that carry potions.
     */
    private void openItemTypesPopup(LevelledEntryCategoryTab levelled, int idx, String id) {
        List<String> types = levelled.isEnchantments()
                ? net.bananemdnsa.historystages.data.lock.ItemTypeChoices.forEnchantment(
                        this.minecraft.level.registryAccess(), id)
                : net.bananemdnsa.historystages.data.lock.ItemTypeChoices.forEffect();
        String name = levelled.isEnchantments()
                ? SearchableEnchantmentList.displayName(id) : SearchableEffectList.displayName(id);
        var popup = new net.bananemdnsa.historystages.client.editor.widget.popup.ItemTypesPopup(
                name, types, levelled.excludedItemTypes(idx), spared -> levelled.setExcludedItemTypes(idx, spared));
        popup.show(this.width / 2, this.height / 2, this.width);
        actionOverlay = popup;
    }

    /** "Every level", then "from level II" up to what the game knows, as a pick list. */
    private void openLevelChoices(LevelledEntryCategoryTab levelled, int idx, String id) {
        int max = levelled.isEnchantments()
                ? net.bananemdnsa.historystages.data.lock.ItemTypeChoices.maxEnchantmentLevel(
                        this.minecraft.level.registryAccess(), id)
                : net.bananemdnsa.historystages.data.lock.ItemTypeChoices.maxEffectLevel(id);
        int current = levelled.minLevel(idx);
        List<net.bananemdnsa.historystages.api.editor.widget.ChoiceOverlay.Option> options = new ArrayList<>();
        for (int level : levelled.levelChoices(max, current)) {
            String label = level == 1
                    ? Component.translatable("editor.historystages.levelled.every_level").getString()
                    : Component.translatable("editor.historystages.levelled.from_level",
                            Component.translatable("enchantment.level." + level)).getString();
            if (level == current) label = "\u2714 " + label;
            options.add(net.bananemdnsa.historystages.api.editor.widget.ChoiceOverlay.Option.of(label,
                    () -> levelled.setMinLevel(idx, level)));
        }
        var overlay = new net.bananemdnsa.historystages.api.editor.widget.ChoiceOverlay(
                Component.translatable("editor.historystages.dialog.min_level").getString(), options);
        overlay.show(this.width / 2, this.height / 2, this.width);
        actionOverlay = overlay;
    }

    // ===== Spawn sources popup =====

    /** Removes the entry at removedIdx and shifts all higher indices down by 1. */
    private static void shiftLockActionsMap(Map<Integer, List<String>> map, int removedIdx) {
        map.remove(removedIdx);
        Map<Integer, List<String>> shifted = new HashMap<>();
        for (var e : map.entrySet()) {
            int key = e.getKey();
            shifted.put(key > removedIdx ? key - 1 : key, e.getValue());
        }
        map.clear();
        map.putAll(shifted);
    }

    private static void shiftStringMap(Map<Integer, String> map, int removedIdx) {
        map.remove(removedIdx);
        Map<Integer, String> shifted = new HashMap<>();
        for (var e : map.entrySet()) {
            int key = e.getKey();
            shifted.put(key > removedIdx ? key - 1 : key, e.getValue());
        }
        map.clear();
        map.putAll(shifted);
    }

    // =============================================

    private void drawSmallText(GuiGraphicsExtractor guiGraphics, String text, int x, int y, int color) {
        guiGraphics.pose().pushMatrix();
        guiGraphics.pose().translate(x, y);
        guiGraphics.pose().scale(SMALL_SCALE, SMALL_SCALE);
        guiGraphics.text(this.font, text, 0, 0, TextColors.legacy(color), false);
        guiGraphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClicked(event.x(), event.y(), event.button());
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ingredientUsagePopup.isVisible()) { return ingredientUsagePopup.mouseClicked(mouseX, mouseY); }
        if (modEntityPopup.isVisible()) { return modEntityPopup.mouseClicked(mouseX, mouseY); }
        if (modStructurePopup.isVisible()) { return modStructurePopup.mouseClicked(mouseX, mouseY); }
        if (modBiomePopup.isVisible()) { return modBiomePopup.mouseClicked(mouseX, mouseY); }
        if (modCropPopup.isVisible()) { return modCropPopup.mouseClicked(mouseX, mouseY); }
        if (lockActionsPopup.isVisible()) { return lockActionsPopup.mouseClicked(mouseX, mouseY, button); }
        if (tradeLevelsPopup.isVisible()) { return tradeLevelsPopup.mouseClicked(mouseX, mouseY); }
        if (interactionActionsPopup.isVisible()) { return interactionActionsPopup.mouseClicked(mouseX, mouseY, button); }
        if (filterItemSearch.isVisible()) { if (filterItemSearch.mouseClicked(mouseX, mouseY)) return true; }
        if (filterTagSearch.isVisible()) { if (filterTagSearch.mouseClicked(mouseX, mouseY)) return true; }
        // The row menu sits on top of the popup, so let it consume the click first (its own
        // handler runs further down).
        if (interactionItemsPopup.isVisible() && !contextMenu.isVisible()) {
            boolean handled = interactionItemsPopup.mouseClicked(mouseX, mouseY, button);
            // Closing the popup drops the edit context so a later init() doesn't re-open it.
            if (!interactionItemsPopup.isVisible()) interactionItemsTarget = null;
            return handled;
        }
        if (spawnControlPopup.isVisible()) { return spawnControlPopup.mouseClicked(mouseX, mouseY, button); }
        if (generationLimitPopup.isVisible()) { return generationLimitPopup.mouseClicked(mouseX, mouseY); }
        if (overridePopupVisible) { return handleOverridePopupClick(mouseX, mouseY, button); }
        if (recipePopupVisible) {
            // Click outside popup closes everything
            if (mouseX < cachedPopupX || mouseX > cachedPopupX + cachedPopupW
                    || mouseY < cachedPopupY || mouseY > cachedPopupY + cachedPopupH) {
                closeRecipePopup();
                hideCategoryPickers();
                return true;
            }
            return true; // consume clicks inside popup
        }
        if (contextMenu.isVisible()) {
            contextMenu.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        if (actionOverlay() != null) return actionOverlay().mouseClicked(mouseX, mouseY);
        if (moreActions.mouseClicked(mouseX, mouseY, button, this.font)) return true;
        if (anyCategoryPicker(pk -> pk.mouseClicked(mouseX, mouseY))) return true;

        // The active tab, after the context menu and the pickers and before this screen's own
        // handling. Earlier and a click on an open picker lands in the content behind it; later
        // and a focused field never sees ESC, because this screen has already acted on it.
        CategoryTab inputTab = categoryTabs.get(activeTab);
        if (inputTab != null && inputTab.mouseClicked(inputContext(mouseX, mouseY), button))
            return true;
        // The section bar sits above the list, so it is checked before anything that measures
        // from listTop() — which already has the bar's strip subtracted out of it.
        if (button == 0 && sectionBarClicked(mouseX, mouseY)) return true;
        if (iconSearch.isVisible()) { if (iconSearch.mouseClicked(mouseX, mouseY)) return true; }

        // Unfocus/clear category search when clicking outside the box + dropdown
        if (categorySearchBox != null && categorySearchBox.isFocused()) {
            boolean inSearchBox = mouseX >= categorySearchBoxX && mouseX < categorySearchBoxX + categorySearchBoxW
                    && mouseY >= 22 && mouseY < 22 + SearchBar.HEIGHT;
            int dropH = Math.min(MAX_DROPDOWN_ENTRIES, categoryDropdownSuggestions.size()) * DROPDOWN_ENTRY_H + 4;
            boolean inDropdown = categoryDropdownVisible && mouseX >= categorySearchBoxX
                    && mouseX < categorySearchBoxX + categorySearchBoxW
                    && mouseY >= 42 && mouseY < 42 + dropH;
            if (!inSearchBox && !inDropdown) {
                categoryDropdownVisible = false;
                categorySearchFilter = "";
                categorySearchBox.setText("");
                categorySearchBox.setFocused(false);
            }
        }

        // Category search dropdown clicks
        if (categoryDropdownVisible && !categoryDropdownSuggestions.isEmpty()) {
            int dropX = categorySearchBoxX;
            int dropY = 42;
            int dropW = categorySearchBoxW;
            int visibleRows = Math.min(MAX_DROPDOWN_ENTRIES, categoryDropdownSuggestions.size());
            int dropH = visibleRows * DROPDOWN_ENTRY_H + 4;
            if (mouseX >= dropX && mouseX < dropX + dropW && mouseY >= dropY && mouseY < dropY + dropH) {
                int visIdx = (int) (mouseY - dropY - 2) / DROPDOWN_ENTRY_H;
                int idx = visIdx + categoryDropdownScrollOffset;
                if (idx >= 0 && idx < categoryDropdownSuggestions.size()) {
                    String target = categoryDropdownSuggestions.get(idx);
                    // Scroll main list so the target entry is visible
                    List<String> list = getActiveList();
                    int targetIdx = list.indexOf(target);
                    if (targetIdx >= 0) {
                        int targetY = targetIdx * (CARD_HEIGHT + CARD_GAP);
                        scrollOffset = Math.max(0, Math.min(maxScroll, targetY));
                        smoothScrollOffset.set((float) scrollOffset);
                    }
                    Minecraft.getInstance().getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
                categoryDropdownVisible = false;
                categorySearchFilter = "";
                if (categorySearchBox != null) categorySearchBox.setText("");
                return true;
            }
        }

        if (categorySearchBox != null && categorySearchBox.mouseClicked(mouseX, mouseY)) return true;

        if (mouseY >= tabY && mouseY < tabY + TAB_HEIGHT) {
            // Tab scroll arrow clicks
            if (maxTabScroll > 0) {
                int tabAreaLeft = 20;
                int tabAreaRight = this.width - 20;
                if (tabScrollOffset > 0 && mouseX >= tabAreaLeft && mouseX < tabAreaLeft + TAB_ARROW_WIDTH) {
                    tabScrollOffset = Math.max(0, tabScrollOffset - 40);
                    return true;
                }
                if (tabScrollOffset < maxTabScroll && mouseX >= tabAreaRight - TAB_ARROW_WIDTH && mouseX < tabAreaRight) {
                    tabScrollOffset = Math.min(maxTabScroll, tabScrollOffset + 40);
                    return true;
                }
            }
            for (int i = 0; i < tabCount(); i++) {
                int scrolledTabX = tabX[i] - tabScrollOffset;
                if (mouseX >= scrolledTabX && mouseX < scrolledTabX + tabW[i]) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)); switchTab(i); return true; }
            }
        }

        if (super.mouseClicked(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), false)) return true;
        if (selectionBarVisible() && mouseY >= selectionBarTop() && mouseY < listBottom()
                && mouseX >= contentLeft() - 10 && mouseX <= contentRight() + 10) return true;

        int listTop = listTop();
        int listBottom = listBottom();
        int contentLeft = contentLeft();
        int contentRight = contentRight();

        // Scrollbar drag start
        if (button == 0 && maxScroll > 0 && mouseX >= contentRight + 1 && mouseX <= contentRight + 8
                && mouseY >= listTop && mouseY <= listBottom) {
            scrollBarDragging = true;
            updateScrollFromMouse(mouseY, listTop, listBottom);
            return true;
        }

        if (mouseX < contentLeft - 10 || mouseX > contentRight + 10 || mouseY < listTop || mouseY > listBottom)
            return false;

        List<String> list = getActiveList();
        // Which row was hit, asked once instead of walked. A tab that drew its own content is the
        // only thing that knows where its rows ended up — the host's arithmetic describes the rows
        // the host drew, and on the merchant levels there are none to describe.
        TabInputContext hitCtx = inputContext(mouseX, mouseY);
        CategoryTab hitTab = categoryTabs.get(activeTab);
        int hitRow = activeTabDrewItself
                ? (hitTab == null ? -1 : hitTab.rowAt(hitCtx))
                : rowList(activeTab).rowAt(hitCtx, list.size());

        {
            int i = hitRow;
            if (i >= 0 && i < list.size()) {
                validateSelection();
                if (button == 0 && !activeTabDrewItself && (Minecraft.getInstance().hasControlDown() || Minecraft.getInstance().hasShiftDown())) {
                    if (Minecraft.getInstance().hasShiftDown() && selectionAnchor >= 0) {
                        for (int r = Math.min(selectionAnchor, i); r <= Math.max(selectionAnchor, i); r++) {
                            selectedRows.add(r);
                        }
                    } else {
                        if (!selectedRows.remove(i)) selectedRows.add(i);
                        selectionAnchor = i;
                    }
                    touchSelection();
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
                if (button == 0 && !selectedRows.isEmpty()) clearSelection();
                if (button == 1 && selectedRows.contains(i)) {
                    openSelectionMenu(mouseX, mouseY);
                    return true;
                }
                if (button == 1 && !selectedRows.isEmpty()) clearSelection();
                if (button == 0 && isTab(activeTab, CAT_RECIPES)) {
                    // Left-click on recipe card: show recipe detail popup (view-only)
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    recipePopupId = list.get(i);
                    recipePopupVisible = true;
                    return true;
                }
                if (button == 1) {
                    final int entryIdx = i;
                    final String entryValue = list.get(i);
                    final int tabIdx = activeTab;
                    contextMenu = new ContextMenu();
                    // First, because on a zone it is the main action: the row opens the zone on a
                    // left click, and the menu has to offer the same thing rather than only the
                    // two that come with every entry.
                    if (isTab(tabIdx, CAT_ZONES)
                            && sectionAt(tabIdx) instanceof ZoneCategoryTab zones) {
                        contextMenu.addEntry(
                                Component.translatable("editor.historystages.zone.edit").getString(),
                                () -> zones.openAt(entryIdx));
                    }
                    if (isTab(tabIdx, CAT_SLOTS)
                            && sectionAt(tabIdx) instanceof net.bananemdnsa.historystages.client.editor.tab.SlotCategoryTab slots) {
                        contextMenu.addEntry(
                                Component.translatable("editor.historystages.slots.edit").getString(),
                                () -> slots.openAt(entryIdx));
                        contextMenu.addEntry(
                                Component.translatable("editor.historystages.slots.duplicate").getString(),
                                () -> slots.duplicateAt(entryIdx));
                    }
                    if (isTab(tabIdx, CAT_ITEMS)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                                () -> openNbtEditScreen(entryIdx, entryValue));
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.ingredient_usage").getString(),
                                () -> openIngredientUsage(entryValue));
                    }
                    if (isTab(tabIdx, CAT_TAGS)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                                () -> openTagNbtEditScreen(entryIdx, entryValue));
                    }
                    // Fluids belong here too: they carry an action list and text overrides, only
                    // no NBT. Asked by category rather than by tab index, which is exactly what
                    // left them out while the tab sat at the end of the strip.
                    if (getLockActionsMapForTab(tabIdx) != null) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.lock_actions").getString(),
                                () -> openLockActionsPopup(tabIdx, entryIdx));
                    }
                    if (isAnyTab(tabIdx, CAT_ITEMS, CAT_FLUIDS, CAT_TAGS, CAT_MODS) && hasReplaceAxis()) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.text_override").getString(),
                                () -> openOverridePopup(tabIdx, entryIdx));
                    }
                    if (isAnyTab(tabIdx, CAT_ITEMS, CAT_TAGS)) {
                        String disguiseKey = isTab(tabIdx, CAT_TAGS) ? "#" + entryValue : entryValue;
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.disguise").getString(),
                                () -> this.minecraft.gui.setScreen(
                                        new net.bananemdnsa.historystages.client.editor.dialog.DisguiseDialog(
                                                this, disguiseKey, false)));
                    }
                    if (isTab(tabIdx, CAT_SPAWN)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.spawn_control").getString(),
                                () -> spawnControlPopup.show(entryValue, editSpawnRules.get(entryValue), editFixedSpawnRule,
                                        this.width / 2, this.height / 2));
                    }
                    if (isAnyTab(tabIdx, CAT_ATTACK, CAT_INTERACT)) {
                        java.util.Map<String, net.bananemdnsa.historystages.data.NbtFilter> nbtMap =
                                isTab(tabIdx, CAT_ATTACK) ? entityState.attackNbt() : entityState.interactionNbt();
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                                () -> this.minecraft.gui.setScreen(new EntityNbtEditScreen(
                                        this, entryValue, nbtMap.get(entryValue), filter -> {
                                            if (filter.isEmpty()) nbtMap.remove(entryValue);
                                            else nbtMap.put(entryValue, filter);
                                            hasChanges = true;
                                        })));
                    }
                    if (isTab(tabIdx, CAT_INTERACT)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.interaction_actions").getString(),
                                () -> interactionActionsPopup.show(entryValue, editInteractionlockActions.get(entryValue),
                                        editFixedInteractionLockActions));
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.interaction_items").getString(),
                                () -> {
                                    interactionItemsTarget = entryValue;
                                    interactionItemsPopup.show(entryValue);
                                });
                    }
                    // World generation is global and baked into the chunk, so an individual
                    // (per-player) stage has no coherent answer — no settings offered there.
                    if (isTab(tabIdx, CAT_STRUCTURES) && !isIndividual) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.generation").getString(),
                                () -> generationLimitPopup.show(entryValue, generationRuleFor(entryValue),
                                        this.width / 2, this.height / 2));
                    }
                    if (isTab(tabIdx, CAT_MODS)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.edit").getString(),
                                () -> {
                                    pendingModId = entryValue;
                                    pendingModDisplayName = modPickerForNames.getDisplayName(entryValue);
                                    editingModId = entryValue;
                                    boolean entityShown = modEntityPopup.showForMod(pendingModId,
                                            pendingModDisplayName, this.width / 2, this.height / 2, editSpawnlock,
                                            editAttacklock, editInteractionlock);
                                    if (!entityShown && !showModStructurePopup()) {
                                        // Nothing to edit for this mod — surface the reason instead of
                                        // silently doing nothing.
                                        net.minecraft.client.gui.Gui gui = Minecraft.getInstance().gui;
                                        if (gui != null)
                                            gui.hud.getChat().addClientSystemMessage(Component.translatable(
                                                    "editor.historystages.edit.nothing_to_edit",
                                                    pendingModDisplayName));
                                        editingModId = null;
                                    }
                                });
                    }
                    if (isTab(tabIdx, CAT_EXCEPTIONS)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                                () -> openModExceptionNbtEditScreen(entryIdx, entryValue));
                    }
                    // Only the offer section: a profession is an id and a level is a switch, and
                    // neither has a stack to match a criterion against. The criterion is what
                    // tells one enchanted book from another inside a single trade.
                    if (isTab(tabIdx, CAT_TRADES)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                                () -> openTradeNbtEditScreen(entryIdx));
                    }
                    // A profession gates every level unless it says otherwise, and saying
                    // otherwise is the only way to reach one profession's experts without
                    // reaching every other profession's along with them.
                    if (isTab(tabIdx, CAT_TRADE_PROFESSIONS)) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.trade_levels").getString(),
                                () -> tradeLevelsPopup.show(entryValue,
                                        tradeProfessionTab.levelsFor(entryValue)));
                    }
                    if (sectionAt(tabIdx) instanceof LevelledEntryCategoryTab levelled) {
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.min_level").getString(),
                                () -> openLevelChoices(levelled, entryIdx, entryValue));
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.lock_actions").getString(),
                                () -> openLevelledActionsPopup(tabIdx, levelled, entryIdx));
                        contextMenu.addEntry(Component.translatable("editor.historystages.context.item_types").getString(),
                                () -> openItemTypesPopup(levelled, entryIdx, entryValue));
                    }
                    addDeclaredEntryActions(tabIdx, entryIdx);
                    contextMenu.addEntry(Component.translatable("editor.historystages.copy_id").getString(), () -> { Minecraft.getInstance().keyboardHandler.setClipboard(entryValue); EditorToastHandler.copiedToClipboard(entryValue); });
                    contextMenu.addEntry(Component.translatable("editor.historystages.remove").getString(), () -> {
                        removeEntryAt(tabIdx, entryIdx);
                        hasChanges = true; updateMaxScroll();
                    });
                    contextMenu.show((int) mouseX, (int) mouseY, this.font);
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Removes one row the way the right-click "Remove" does. Acts on the section on screen, like
     * every row index here.
     */
    private void removeEntryAt(int tabIdx, int entryIdx) {
        String removedValue = getListForSection(tabIdx).get(entryIdx);
        // A migrated tab owns its extras, including renumbering them.
        CategoryTab migratedTab = categoryTabs.get(tabIdx);
        if (migratedTab != null) migratedTab.removeAt(entryIdx);
        else getListForSection(tabIdx).remove(entryIdx);
        // When removing a mod, also remove mod-linked entities and exceptions from that mod
        if (isTab(tabIdx, CAT_MODS) && removedValue != null) {
            String prefix = removedValue + ":";
            editSpawnlock.removeIf(id -> {
                if (id.startsWith(prefix) && editModLinked.contains(id)) {
                    editSpawnRules.remove(id);
                    return true;
                }
                return false;
            });
            editAttacklock.removeIf(id -> {
                if (id.startsWith(prefix) && editModLinked.contains(id)) {
                    entityState.attackNbt().remove(id);
                    return true;
                }
                return false;
            });
            editInteractionlock.removeIf(id -> {
                if (id.startsWith(prefix) && editModLinked.contains(id)) {
                    editInteractionlockActions.remove(id);
                    editInteractionlockItems.remove(id);
                    entityState.interactionNbt().remove(id);
                    return true;
                }
                return false;
            });
            editModLinked.removeIf(id -> id.startsWith(prefix));
            structureTab.removeModSelectionByPrefix(prefix);
            biomeTab.removeModSelectionByPrefix(prefix);
            cropTab.removeModSelectionByPrefix(prefix);
            // Remove mod exceptions belonging to this mod
            modExceptionTab.removeAllFromMod(prefix);
        }
    }

    // --- Entries of mods that are not installed (#142) ---

    /** Built per call: cheap, and the level can change under an open screen. */
    @Nullable
    private UnknownIdCheck unknownIdCheck() {
        var level = Minecraft.getInstance().level;
        return level == null ? null : new RegistryUnknownIdCheck(level.registryAccess(),
                RegistryUnknownIdCheck.idsOf(net.bananemdnsa.historystages.client.ClientRecipes.all()));
    }

    /**
     * Whether a row points at something the game does not have. Asks the client's registries,
     * which is what the pickers show. Tags, malformed ids and categories without a registry
     * behind them never count.
     */
    private boolean isUnknownRow(CategoryTab section, int index, String entry, @Nullable UnknownIdCheck check) {
        if (section == null || check == null || entry == null) return false;
        return switch (section.categoryId()) {
            case CAT_MODS -> UnknownIdCheck.isValidModId(entry) && check.isUnknownMod(entry);
            case CAT_ITEMS, CAT_EXCEPTIONS -> UnknownIdCheck.isValidId(entry) && check.isUnknownItem(entry);
            case CAT_ATTACK, CAT_SPAWN, CAT_INTERACT ->
                    UnknownIdCheck.isValidId(entry) && check.isUnknownEntity(entry);
            case CAT_FLUIDS -> UnknownIdCheck.isValidId(entry) && check.isUnknownFluid(entry);
            case CAT_ENCHANTMENTS -> UnknownIdCheck.isValidId(entry) && check.isUnknownEnchantment(entry);
            case CAT_EFFECTS -> UnknownIdCheck.isValidId(entry) && check.isUnknownEffect(entry);
            case CAT_RECIPES -> UnknownIdCheck.isValidId(entry) && check.isUnknownRecipe(entry);
            case CAT_CROPS -> UnknownIdCheck.isValidId(entry) && check.isUnknownBlock(entry);
            case CAT_TRADES -> {
                // The row reads "gives ← costs"; the ware is what makes it an offer.
                String gives = section.iconItemId(index);
                yield UnknownIdCheck.isValidId(gives) && check.isUnknownItem(gives);
            }
            default -> false;
        };
    }

    /** Unknown items in an interaction filter. Tags start with '#' and never count. */
    private int unknownFilterItems(String entityId, UnknownIdCheck check) {
        List<net.bananemdnsa.historystages.data.ItemEntry> filter = editInteractionlockItems.get(entityId);
        if (filter == null) return 0;
        int n = 0;
        for (net.bananemdnsa.historystages.data.ItemEntry e : filter) {
            if (UnknownIdCheck.isValidId(e.getId()) && check.isUnknownItem(e.getId())) n++;
        }
        return n;
    }

    /** Every section of every tab that can be edited here, without switching what is on screen. */
    private List<CategoryTab> editableSections() {
        List<CategoryTab> out = new ArrayList<>();
        for (Map.Entry<Integer, CategoryTab> e : categoryTabs.entrySet()) {
            if (isTabDisabled(e.getKey())) continue;
            if (e.getValue() instanceof CompositeCategoryTab composite) {
                for (int i = 0; i < composite.sectionLabels().size(); i++) {
                    if (composite.sectionEnabled(i)) out.add(composite.section(i));
                }
            } else {
                out.add(e.getValue());
            }
        }
        return out;
    }

    /** What the button offers to remove: red rows plus unknown items inside interaction filters. */
    private int countUnknownEntries() {
        UnknownIdCheck check = unknownIdCheck();
        if (check == null) return 0;
        int n = 0;
        for (CategoryTab section : editableSections()) {
            List<String> rows = section.entries();
            for (int i = 0; i < rows.size(); i++) {
                if (isUnknownRow(section, i, rows.get(i), check)) n++;
            }
        }
        for (String entityId : editInteractionlock) {
            int gone = unknownFilterItems(entityId, check);
            n += gone;
            // A filter left empty takes its row along, see pruneUnknownEntries.
            List<net.bananemdnsa.historystages.data.ItemEntry> filter = editInteractionlockItems.get(entityId);
            boolean rowUnknown = UnknownIdCheck.isValidId(entityId) && check.isUnknownEntity(entityId);
            if (gone > 0 && filter != null && gone == filter.size() && !rowUnknown) n++;
        }
        return n;
    }

    /**
     * Takes every unknown entry out of what is being edited. Nothing is saved; Back without saving
     * brings it all back.
     *
     * <p>A filter that loses its last item takes its row along: an empty filter means "any held
     * item" and would lock more than the author asked for. Same rule as the server's prune.
     */
    private int pruneUnknownEntries() {
        UnknownIdCheck check = unknownIdCheck();
        if (check == null) return 0;
        int removed = 0;

        Set<String> emptiedFilters = new HashSet<>();
        for (String entityId : editInteractionlock) {
            List<net.bananemdnsa.historystages.data.ItemEntry> filter = editInteractionlockItems.get(entityId);
            if (filter == null || filter.isEmpty()) continue;
            int before = filter.size();
            filter.removeIf(e -> UnknownIdCheck.isValidId(e.getId()) && check.isUnknownItem(e.getId()));
            removed += before - filter.size();
            if (filter.isEmpty()) emptiedFilters.add(entityId);
        }

        // removeEntryAt works on the section on screen, so each section is shown in turn and the
        // original one put back. Back to front, so the indices still to visit do not move.
        for (Map.Entry<Integer, CategoryTab> e : categoryTabs.entrySet()) {
            int tabIdx = e.getKey();
            if (isTabDisabled(tabIdx)) continue;
            if (e.getValue() instanceof CompositeCategoryTab composite) {
                int shown = composite.activeIndex();
                for (int s = 0; s < composite.sectionLabels().size(); s++) {
                    if (!composite.sectionEnabled(s)) continue;
                    if (s != shown) composite.setActiveIndex(s);
                    removed += pruneSection(tabIdx, check, emptiedFilters);
                }
                composite.setActiveIndex(shown);
            } else {
                removed += pruneSection(tabIdx, check, emptiedFilters);
            }
        }

        if (removed > 0) {
            hasChanges = true;
            updateMaxScroll();
        }
        return removed;
    }

    private int pruneSection(int tabIdx, UnknownIdCheck check, Set<String> emptiedFilters) {
        CategoryTab section = sectionAt(tabIdx);
        List<String> rows = getListForSection(tabIdx);
        boolean interaction = isTab(tabIdx, CAT_INTERACT);
        int removed = 0;
        for (int i = rows.size() - 1; i >= 0; i--) {
            String entry = rows.get(i);
            boolean emptied = interaction && emptiedFilters.contains(entry);
            if (!emptied && !isUnknownRow(section, i, entry, check)) continue;
            removeEntryAt(tabIdx, i);
            removed++;
        }
        return removed;
    }

    private void refreshPruneButton() {
        if (pruneButton == null) return;
        unknownEntryCount = countUnknownEntries();
        Component label = Component.translatable("editor.historystages.prune.stage_button", unknownEntryCount);
        int w = this.font.width(label) + 12;
        pruneButton.setMessage(label);
        pruneButton.setWidth(w);
        pruneButton.setX(this.width - 10 - Badge.width(this.font, stageTypeLabel()) - 6 - w);
        pruneButton.visible = unknownEntryCount > 0;
        // The category search sits between the icon button and whatever is on the right.
        int searchRight = pruneButton.visible ? pruneButton.getX() - 6 : this.width - 80;
        categorySearchBoxW = Math.max(40, Math.min(140, searchRight - categorySearchBoxX));
        categorySearchBox.setPosition(categorySearchBoxX, 22, categorySearchBoxW);
    }

    private void onPruneButton() {
        // Told as the drop in the button's own count, so the toast never says another number
        // than the button did. A mod row takes linked rows along that the count never showed.
        int before = countUnknownEntries();
        pruneUnknownEntries();
        refreshPruneButton();
        int removed = before - unknownEntryCount;
        if (removed > 0) {
            EditorToastHandler.show(net.bananemdnsa.historystages.client.editor.toast.EditorToast.Level.SUCCESS,
                    Component.translatable("editor.historystages.toast.pruned.title"),
                    Component.translatable("editor.historystages.toast.pruned_stage.message", removed));
        }
    }

    private String stageTypeLabel() {
        return Component.translatable(isIndividual
                ? "editor.historystages.stage_type.individual"
                : "editor.historystages.stage_type.global").getString();
    }

    private void openAddDialog() {
        categoryDropdownVisible = false;
        int contentLeft = 30;
        int contentRight = this.width - 30;
        int cw = contentRight - contentLeft;
        CategoryTab categoryTab = categoryTabs.get(activeTab);
        if (categoryTab != null) { categoryTab.openPicker(this.width / 2, this.height / 2, cw); return; }
    }


    /** Appends an entry (plain item ID or "#tag") to the interaction item filter being edited. */
    private void addInteractionFilterEntry(String id) {
        if (interactionItemsTarget == null) return;
        List<net.bananemdnsa.historystages.data.ItemEntry> list =
                editInteractionlockItems.computeIfAbsent(interactionItemsTarget, k -> new ArrayList<>());
        for (net.bananemdnsa.historystages.data.ItemEntry e : list) {
            if (e.getId().equals(id) && !e.hasNbt()) return; // already listed without an NBT criterion
        }
        list.add(new net.bananemdnsa.historystages.data.ItemEntry(id));
        hasChanges = true;
    }

    /** Plain item IDs currently in the edited filter — drives the item picker's selected state. */
    private List<String> interactionFilterIds() {
        List<String> ids = new ArrayList<>();
        if (interactionItemsTarget == null) return ids;
        List<net.bananemdnsa.historystages.data.ItemEntry> list = editInteractionlockItems.get(interactionItemsTarget);
        if (list == null) return ids;
        for (net.bananemdnsa.historystages.data.ItemEntry e : list) {
            if (!e.getId().startsWith("#")) ids.add(e.getId());
        }
        return ids;
    }

    /** Tag IDs (without the "#" prefix) currently in the edited filter — for the tag picker. */
    private List<String> interactionFilterTagIds() {
        List<String> ids = new ArrayList<>();
        if (interactionItemsTarget == null) return ids;
        List<net.bananemdnsa.historystages.data.ItemEntry> list = editInteractionlockItems.get(interactionItemsTarget);
        if (list == null) return ids;
        for (net.bananemdnsa.historystages.data.ItemEntry e : list) {
            if (e.getId().startsWith("#")) ids.add(e.getId().substring(1));
        }
        return ids;
    }

    /** Right-click menu for one interaction item filter row: NBT, copy, duplicate, remove. */
    private void openInteractionItemMenu(String entityId, int index, int mouseX, int mouseY) {
        List<net.bananemdnsa.historystages.data.ItemEntry> list = editInteractionlockItems.get(entityId);
        if (list == null || index < 0 || index >= list.size()) return;
        final String entryId = list.get(index).getId();

        contextMenu = new ContextMenu();
        contextMenu.addEntry(Component.translatable("editor.historystages.context.edit_nbt").getString(),
                () -> openInteractionItemNbtScreen(entityId, index));
        contextMenu.addEntry(Component.translatable("editor.historystages.copy_id").getString(), () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(entryId);
            EditorToastHandler.copiedToClipboard(entryId);
        });
        contextMenu.addEntry(Component.translatable("editor.historystages.duplicate").getString(), () -> {
            List<net.bananemdnsa.historystages.data.ItemEntry> target = editInteractionlockItems.get(entityId);
            if (target == null || index >= target.size()) return;
            target.add(index + 1, target.get(index).copy());
            hasChanges = true;
        });
        contextMenu.addEntry(Component.translatable("editor.historystages.remove").getString(), () -> {
            List<net.bananemdnsa.historystages.data.ItemEntry> target = editInteractionlockItems.get(entityId);
            if (target == null || index >= target.size()) return;
            target.remove(index);
            if (target.isEmpty()) editInteractionlockItems.remove(entityId);
            interactionItemsPopup.clampScroll();
            hasChanges = true;
        });
        contextMenu.show(mouseX, mouseY, this.font);
    }

    /**
     * Opens the shared NBT editor for one interaction filter entry. The editor screen replaces this
     * one, so {@link #interactionItemsTarget} keeps the popup's context and init() re-opens it.
     */
    private void openInteractionItemNbtScreen(String entityId, int index) {
        List<net.bananemdnsa.historystages.data.ItemEntry> list = editInteractionlockItems.get(entityId);
        if (list == null || index < 0 || index >= list.size()) return;
        net.bananemdnsa.historystages.data.ItemEntry entry = list.get(index);
        interactionItemsTarget = entityId;
        this.minecraft.gui.setScreen(new NbtItemEditScreen(this, entry.getId(), false, entry.getNbtFilter(), false, nbt -> {
            List<net.bananemdnsa.historystages.data.ItemEntry> target = editInteractionlockItems.get(entityId);
            if (target == null || index >= target.size()) return;
            target.set(index, net.bananemdnsa.historystages.data.ItemEntry.withFilter(entry.getId(),
                    nbt, null, null, null));
            hasChanges = true;
            saveStage();
        }));
    }

    /**
     * Opens "recipes using this item". Entries with NBT don't count as locked: they lock one
     * variant, and a recipe slot asking for the plain item can still be filled.
     */
    private void openIngredientUsage(String itemId) {
        Set<String> locked = new HashSet<>();
        List<String> items = itemTab.entries();
        for (int i = 0; i < items.size(); i++) {
            if (!itemTab.nbtByIndex().containsKey(i)) locked.add(items.get(i));
        }
        List<String> tags = tagTab.entries();
        for (int i = 0; i < tags.size(); i++) {
            if (tagTab.nbtByIndex().containsKey(i)) continue;
            String raw = tags.get(i).startsWith("#") ? tags.get(i).substring(1) : tags.get(i);
            Identifier tagId = Identifier.tryParse(raw);
            if (tagId == null) continue;
            BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, tagId)).ifPresent(set ->
                    set.forEach(holder -> locked.add(BuiltInRegistries.ITEM.getKey(holder.value()).toString())));
        }
        ingredientUsagePopup.show(itemId, locked, isIndividual,
                recipeTab::entries, itemTab::entries, this.width, this.height);
    }

    private void openNbtEditScreen(int entryIdx, String itemId) {
        net.bananemdnsa.historystages.data.NbtFilter currentNbt = itemTab.nbtByIndex().get(entryIdx);
        this.minecraft.gui.setScreen(new NbtItemEditScreen(this, itemId, false, currentNbt, true, nbt -> {
            if (!nbt.isEmpty()) {
                itemTab.nbtByIndex().put(entryIdx, nbt);
            } else {
                itemTab.nbtByIndex().remove(entryIdx);
            }
            hasChanges = true;
            saveStage();
        }));
    }

    /**
     * The criterion on one gated offer.
     *
     * <p>Reads the offer's result stack when the lock is checked, which is why a criterion is
     * worth having here at all: "the offer selling an enchanted book with <em>this</em>
     * enchantment" is a trade a pack author can name, and the stack to compare against is right
     * there when the question is asked.
     */
    private void openTradeNbtEditScreen(int entryIdx) {
        String itemId = tradeOfferTab.iconItemId(entryIdx);
        if (itemId == null) return;
        this.minecraft.gui.setScreen(new NbtItemEditScreen(this, itemId,
                tradeOfferTab.nbtAt(entryIdx), nbt -> {
                    tradeOfferTab.setNbtAt(entryIdx, nbt);
                    hasChanges = true;
                    saveStage();
                }));
    }

    private void openTagNbtEditScreen(int entryIdx, String tagId) {
        net.bananemdnsa.historystages.data.NbtFilter currentNbt = tagTab.nbtByIndex().get(entryIdx);
        this.minecraft.gui.setScreen(new NbtItemEditScreen(this, tagId, true, currentNbt, true, nbt -> {
            if (!nbt.isEmpty()) {
                tagTab.nbtByIndex().put(entryIdx, nbt);
            } else {
                tagTab.nbtByIndex().remove(entryIdx);
            }
            hasChanges = true;
            saveStage();
        }));
    }

    private void openModExceptionNbtEditScreen(int entryIdx, String itemId) {
        net.bananemdnsa.historystages.data.NbtFilter currentNbt = modExceptionTab.nbtByIndex().get(entryIdx);
        this.minecraft.gui.setScreen(new NbtItemEditScreen(this, itemId, false, currentNbt, true, nbt -> {
            if (!nbt.isEmpty()) {
                modExceptionTab.nbtByIndex().put(entryIdx, nbt);
            } else {
                modExceptionTab.nbtByIndex().remove(entryIdx);
            }
            hasChanges = true;
            saveStage();
        }));
    }

    /** The exception picker: multi-select, NBT-aware, and filtered to the locked mods. */
    private SearchableItemList createModExceptionSearch(
            java.util.function.Consumer<String> onSelect,
            java.util.function.Supplier<java.util.Collection<String>> alreadyAdded) {
        SearchableItemList search = new SearchableItemList(onSelect::accept, alreadyAdded::get);
        search.setMultiSelect(true);
        search.setOnSelectWithNbt((itemId, nbt) -> {
            modExceptionTab.addEntryWithNbt(itemId, nbt);
            hasChanges = true;
            updateMaxScroll();
        });
        search.setModFilter(new java.util.HashSet<>(modTab.entries()));
        return search;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (ingredientUsagePopup.isVisible() && ingredientUsagePopup.mouseDragged(mouseX, mouseY))
            return true;
        if (modEntityPopup.isVisible() && modEntityPopup.mouseDragged(mouseX, mouseY))
            return true;
        if (iconSearch != null && iconSearch.isVisible() && iconSearch.mouseDragged(mouseX, mouseY))
            return true;
        if (actionOverlay() != null) return actionOverlay().mouseDragged(mouseX, mouseY);
        CategoryTab draggedTab = categoryTabs.get(activeTab);
        if (draggedTab != null && draggedTab.mouseDragged(inputContext(mouseX, mouseY), button))
            return true;
        if (anyCategoryPicker(pk -> pk.mouseDragged(mouseX, mouseY)))
            return true;
        if (filterItemSearch.isVisible() && filterItemSearch.mouseDragged(mouseX, mouseY))
            return true;
        if (filterTagSearch.isVisible() && filterTagSearch.mouseDragged(mouseX, mouseY))
            return true;
        if (spawnControlPopup.isVisible() && spawnControlPopup.mouseDragged(mouseX, mouseY)) return true;
        if (interactionItemsPopup.isVisible() && interactionItemsPopup.mouseDragged(mouseX, mouseY))
            return true;
        if (modBiomePopup.isVisible() && modBiomePopup.mouseDragged(mouseX, mouseY))
            return true;
        if (modCropPopup.isVisible() && modCropPopup.mouseDragged(mouseX, mouseY))
            return true;
        if (modStructurePopup.isVisible() && modStructurePopup.mouseDragged(mouseX, mouseY))
            return true;
        if (scrollBarDragging) {
            updateScrollFromMouse(mouseY, listTop(), listBottom());
            return true;
        }
        return super.mouseDragged(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return mouseReleased(event.x(), event.y(), event.button());
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (ingredientUsagePopup.isVisible() && ingredientUsagePopup.mouseReleased())
            return true;
        if (modEntityPopup.isVisible() && modEntityPopup.mouseReleased())
            return true;
        if (modBiomePopup.isVisible() && modBiomePopup.mouseReleased())
            return true;
        if (modCropPopup.isVisible() && modCropPopup.mouseReleased())
            return true;
        if (modStructurePopup.isVisible() && modStructurePopup.mouseReleased())
            return true;
        if (iconSearch != null && iconSearch.isVisible() && iconSearch.mouseReleased())
            return true;
        if (actionOverlay() != null && actionOverlay().mouseReleased()) return true;
        CategoryTab releasedTab = categoryTabs.get(activeTab);
        if (releasedTab != null && releasedTab.mouseReleased(inputContext(mouseX, mouseY), button))
            return true;
        if (anyCategoryPicker(PickerOverlay::mouseReleased))
            return true;
        if (filterItemSearch.isVisible() && filterItemSearch.mouseReleased())
            return true;
        if (filterTagSearch.isVisible() && filterTagSearch.mouseReleased())
            return true;
        if (spawnControlPopup.isVisible() && spawnControlPopup.mouseReleased()) return true;
        if (interactionItemsPopup.isVisible() && interactionItemsPopup.mouseReleased())
            return true;
        if (scrollBarDragging) {
            scrollBarDragging = false;
            return true;
        }
        return super.mouseReleased(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)));
    }

    private void updateScrollFromMouse(double mouseY, int listTop, int listBottom) {
        int listH = listBottom - listTop;
        int thumbHeight = Math.max(20, (int) ((float) listH / (maxScroll + listH) * listH));
        float usableH = listH - thumbHeight;
        if (usableH > 0) {
            float ratio = (float) (mouseY - listTop - thumbHeight / 2.0) / usableH;
            ratio = Math.max(0, Math.min(1, ratio));
            scrollOffset = Math.round(ratio * maxScroll);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
            // Snapped, not eased: while the thumb is held the list must track the
            // cursor exactly, or the thumb drifts from where the pointer is.
            smoothScrollOffset.set((float) scrollOffset);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double delta = scrollY;
        if (spawnControlPopup.isVisible()) {
            return spawnControlPopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        // The generation dialog has nothing to scroll, but swallowing the wheel keeps the entry
        // list behind it from moving while it is open.
        if (generationLimitPopup.isVisible()) return true;
        // Scroll inside category search dropdown
        if (categoryDropdownVisible && !categoryDropdownSuggestions.isEmpty()) {
            int total = categoryDropdownSuggestions.size();
            int maxScroll = Math.max(0, total - MAX_DROPDOWN_ENTRIES);
            int dropH = Math.min(MAX_DROPDOWN_ENTRIES, total) * DROPDOWN_ENTRY_H + 4;
            if (mouseX >= categorySearchBoxX && mouseX < categorySearchBoxX + categorySearchBoxW
                    && mouseY >= 42 && mouseY < 42 + dropH) {
                categoryDropdownScrollOffset = Math.max(0, Math.min(maxScroll,
                        categoryDropdownScrollOffset - (int) Math.signum(delta)));
                return true;
            }
        }
        if (ingredientUsagePopup.isVisible() && ingredientUsagePopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (modEntityPopup.isVisible() && modEntityPopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (modStructurePopup.isVisible() && modStructurePopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (modBiomePopup.isVisible() && modBiomePopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (modCropPopup.isVisible() && modCropPopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        // The card shows the whole recipe at once, so there is nothing left to scroll - but the
        // popup still swallows the wheel so the list behind it stays put.
        if (recipePopupVisible) return true;
        if (actionOverlay() != null)
            return actionOverlay().mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (anyCategoryPicker(pk -> pk.mouseScrolled(mouseX, mouseY, scrollX, scrollY))) return true;
        CategoryTab scrollTab = categoryTabs.get(activeTab);
        if (scrollTab != null && scrollTab.mouseScrolled(inputContext(mouseX, mouseY), scrollX, scrollY))
            return true;
        if (filterItemSearch.isVisible() && filterItemSearch.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (filterTagSearch.isVisible() && filterTagSearch.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (interactionItemsPopup.isVisible() && interactionItemsPopup.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        if (iconSearch.isVisible() && iconSearch.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;

        // Tab area mouse scroll
        if (maxTabScroll > 0 && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT) {
            tabScrollOffset = Math.max(0, Math.min(maxTabScroll, tabScrollOffset - (int)(delta * 30)));
            return true;
        }

        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - delta * 16));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return keyPressed(event.key(), event.scancode(), event.modifiers());
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (moreActions.keyPressed(keyCode)) return true;
        if (overridePopupVisible) {
            if (keyCode == 256) { applyOverrideAndClose(); return true; }
            if (keyCode == 257 || keyCode == 335) { applyOverrideAndClose(); return true; } // Enter
            if (overrideNameField.isFocused() && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.keyPressed(overrideNameField, keyCode, scanCode, modifiers)) return true;
            if (overrideTooltipField.isFocused() && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.keyPressed(overrideTooltipField, keyCode, scanCode, modifiers)) return true;
            return true;
        }
        if (ingredientUsagePopup.isVisible() && ingredientUsagePopup.keyPressed(keyCode)) return true;
        if (modEntityPopup.isVisible() && modEntityPopup.keyPressed(keyCode)) return true;
        if (modStructurePopup.isVisible() && modStructurePopup.keyPressed(keyCode)) return true;
        if (modBiomePopup.isVisible() && modBiomePopup.keyPressed(keyCode)) return true;
        if (modCropPopup.isVisible() && modCropPopup.keyPressed(keyCode)) return true;
        if (spawnControlPopup.isVisible() && spawnControlPopup.keyPressed(keyCode)) return true;
        if (generationLimitPopup.isVisible() && generationLimitPopup.keyPressed(keyCode)) return true;
        if (tradeLevelsPopup.isVisible() && tradeLevelsPopup.keyPressed(keyCode)) return true;
        if (interactionActionsPopup.isVisible() && interactionActionsPopup.keyPressed(keyCode)) return true;
        if (filterItemSearch.isVisible() && filterItemSearch.keyPressed(keyCode)) return true;
        if (filterTagSearch.isVisible() && filterTagSearch.keyPressed(keyCode)) return true;
        if (interactionItemsPopup.isVisible() && interactionItemsPopup.keyPressed(keyCode)) {
            if (!interactionItemsPopup.isVisible()) interactionItemsTarget = null;
            return true;
        }
        if (recipePopupVisible && keyCode == 256) {
            closeRecipePopup();
            return true;
        }
        if (actionOverlay() != null) return actionOverlay().keyPressed(keyCode);
        if (anyCategoryPicker(pk -> pk.keyPressed(keyCode))) return true;
        CategoryTab keyTab = categoryTabs.get(activeTab);
        if (keyTab != null && keyTab.keyPressed(keyCode, scanCode, modifiers)) return true;
        if (iconSearch.isVisible() && iconSearch.keyPressed(keyCode)) return true;

        if (categorySearchBox != null) {
            // One ESC leaves the search completely: the suggestions go with the text, and the
            // bar's own ESC handling then drops the focus. The next ESC closes the screen.
            if (keyCode == 256 && categorySearchBox.isFocused()) {
                categorySearchBox.setText("");
            }
            if (categorySearchBox.keyPressed(keyCode)) return true;
        }

        validateSelection();
        if (net.bananemdnsa.historystages.client.LegacyGui.isSelectAll(keyCode) && !activeTabDrewItself && !getActiveList().isEmpty()
                && (categorySearchBox == null || !categorySearchBox.isFocused())) {
            selectedRows.clear();
            for (int r = 0; r < getActiveList().size(); r++) selectedRows.add(r);
            selectionAnchor = 0;
            touchSelection();
            return true;
        }
        if (!selectedRows.isEmpty()) {
            if (keyCode == 261) { // DELETE
                removeSelected();
                return true;
            }
            if (keyCode == 256) {
                clearSelection();
                return true;
            }
        }

        if (keyCode == 256) {
            if (categoryDropdownVisible) {
                categoryDropdownVisible = false;
                categorySearchFilter = "";
                if (categorySearchBox != null) categorySearchBox.setText("");
                return true;
            }
            tryClose();
            return true;
        }
        return super.keyPressed(new KeyEvent(keyCode, scanCode, modifiers));
    }


    @Override
    public boolean charTyped(CharacterEvent event) {
        return net.bananemdnsa.historystages.client.editor.widget.LegacyInput.eachChar(event.codepoint(), c -> charTyped((char) c, 0));
    }

    public boolean charTyped(char c, int modifiers) {
        if (overridePopupVisible) {
            if (overrideNameField.isFocused() && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.charTyped(overrideNameField, c, modifiers)) return true;
            if (overrideTooltipField.isFocused() && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.charTyped(overrideTooltipField, c, modifiers)) return true;
            return true;
        }
        if (ingredientUsagePopup.isVisible() && ingredientUsagePopup.charTyped(c)) return true;
        if (spawnControlPopup.isVisible() && spawnControlPopup.charTyped(c)) return true;
        if (generationLimitPopup.isVisible() && generationLimitPopup.charTyped(c)) return true;
        if (actionOverlay() != null) return actionOverlay().charTyped(c);
        if (anyCategoryPicker(pk -> pk.charTyped(c))) return true;
        CategoryTab charTab = categoryTabs.get(activeTab);
        if (charTab != null && charTab.charTyped(c, modifiers)) return true;
        if (filterItemSearch.isVisible() && filterItemSearch.charTyped(c)) return true;
        if (filterTagSearch.isVisible() && filterTagSearch.charTyped(c)) return true;
        if (iconSearch.isVisible() && iconSearch.charTyped(c)) return true;
        if (categorySearchBox != null && categorySearchBox.charTyped(c)) return true;
        return super.charTyped(new CharacterEvent(c));
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    private void tryClose() {
        if (hasChanges) {
            Screen overview = parent;
            this.minecraft.gui.setScreen(new ConfirmDialog(this, Component.translatable("editor.historystages.unsaved_warning_title"),
                    Component.translatable("editor.historystages.unsaved_warning"), () -> Minecraft.getInstance().gui.setScreen(overview)));
        } else { this.minecraft.gui.setScreen(parent); }
    }

    private void openStageSettings() {
        this.minecraft.gui.setScreen(new StageSettingsScreen(this,
                editStageId, editDisplayName, editResearchTime,
                editMinPedestalTier, editPedestalTierMode, editMode, editAutoTrigger, editTemporary,
                editHiddenDisplay.copy(), editLoseOnDeath, editShareWithTeam, editInterchangeable,
                editFixedItemLockActions, editFixedFluidLockActions, editFixedInteractionLockActions,
                new StageSettingsScreen.FixedContentActions(editFixedEnchantmentLockActions, editFixedEffectLockActions),
                editFixedSpawnRule, editScrollCompletion,
                editAddonSettings, isNewStage, isIndividual,
                (newId, newName, newTime, newTier, newTierMode, newStageMode, newAutoTrigger,
                 newTemporary, newHidden, newLoseOnDeath, newShareWithTeam, newInterchangeable,
                 newFixedItemActions, newFixedFluidActions, newFixedInteractionActions,
                 newFixedContentActions, newFixedSpawnRule,
                 newScrollCompletion,
                 newAddonSettings, newRelock) -> {
                    editStageId = newId;
                    editDisplayName = newName;
                    editResearchTime = newTime;
                    editMinPedestalTier = newTier;
                    editPedestalTierMode = newTierMode;
                    editMode = newStageMode;
                    editAutoTrigger = newAutoTrigger;
                    editTemporary = newTemporary;
                    editHiddenDisplay = newHidden != null ? newHidden : new net.bananemdnsa.historystages.data.display.HiddenDisplayConfig();
                    editLoseOnDeath = newLoseOnDeath;
                    editShareWithTeam = newShareWithTeam;
                    editInterchangeable = newInterchangeable;
                    editFixedItemLockActions = copyOrNull(newFixedItemActions);
                    editFixedFluidLockActions = copyOrNull(newFixedFluidActions);
                    editFixedInteractionLockActions = copyOrNull(newFixedInteractionActions);
                    editFixedEnchantmentLockActions = copyOrNull(newFixedContentActions.enchantments());
                    editFixedEffectLockActions = copyOrNull(newFixedContentActions.effects());
                    editFixedSpawnRule = newFixedSpawnRule;
                    editScrollCompletion = newScrollCompletion == null ? "" : newScrollCompletion;
                    editAddonSettings = newAddonSettings;
                    editLockTrigger = newRelock.lockTrigger();
                    editNotify = newRelock.notifyMessages();
                    hasChanges = true;
                    // Saving in a sub-screen persists the whole stage, so the user never has to
                    // come back here and press Save again.
                    saveStage();
                },
                this::buildEntrySnapshot,
                new StageSettingsScreen.RelockSettings(editLockTrigger, editNotify).copy()));
    }

    /** True when the stage's hidden-display config has at least one axis set to REPLACE. */
    private boolean hasReplaceAxis() {
        return editHiddenDisplay.getNameMode() == net.bananemdnsa.historystages.data.display.DisplayMode.REPLACE
                || editHiddenDisplay.getTooltipMode() == net.bananemdnsa.historystages.data.display.DisplayMode.REPLACE;
    }

    /**
     * The per-row name-override map of whichever tab is asking.
     *
     * <p>Was a chain of tab-index comparisons ending in "otherwise the items tab", so a new rich
     * tab would have written its overrides straight into the item list. Every caller sits behind
     * an isTab check already, which makes the empty fallback unreachable — it is there so that a
     * future tab loses its own edits visibly rather than corrupting a neighbour's.
     */
    private Map<Integer, String> overrideNameMap(int tab) {
        CategoryTab categoryTab = sectionAt(tab);
        return categoryTab instanceof RichEntryCategoryTab<?> rich
                ? rich.nameTextByIndex() : new HashMap<>();
    }

    /** The tooltip counterpart of {@link #overrideNameMap}. */
    private Map<Integer, String> overrideTooltipMap(int tab) {
        CategoryTab categoryTab = sectionAt(tab);
        return categoryTab instanceof RichEntryCategoryTab<?> rich
                ? rich.tooltipTextByIndex() : new HashMap<>();
    }

    private void openOverridePopup(int tab, int entryIdx) {
        overrideShowName = editHiddenDisplay.getNameMode()
                == net.bananemdnsa.historystages.data.display.DisplayMode.REPLACE;
        overrideShowTooltip = editHiddenDisplay.getTooltipMode()
                == net.bananemdnsa.historystages.data.display.DisplayMode.REPLACE;
        if (!overrideShowName && !overrideShowTooltip) return;

        overridePopupTab = tab;
        overridePopupIdx = entryIdx;
        overrideNameDefault = editHiddenDisplay.getNameText();
        overrideTooltipDefault = editHiddenDisplay.getTooltipText();

        int rows = (overrideShowName ? 1 : 0) + (overrideShowTooltip ? 1 : 0);
        int w = Math.min(300, this.width - 60);
        int h = 30 + rows * 44 + 34;
        int x = (this.width - w) / 2;
        int y = (this.height - h) / 2;
        cachedOverrideX = x; cachedOverrideY = y; cachedOverrideW = w; cachedOverrideH = h;

        int fieldX = x + 12;
        int fieldW = w - 24;
        int cy = y + 30;

        overrideNameField.visible = overrideShowName;
        if (overrideShowName) {
            overrideNameField.setPosition(fieldX, cy + 12);
            overrideNameField.setWidth(fieldW);
            String cur = overrideNameMap(tab).get(entryIdx);
            overrideNameField.setValue(cur != null ? cur : "");
            overrideNameField.setCursorPosition(0);
            overrideNameField.setHighlightPos(0);
            overrideNameField.setHint(Component.literal(overrideNameDefault.isEmpty() ? "—" : overrideNameDefault));
            cy += 44;
        }
        overrideTooltipField.visible = overrideShowTooltip;
        if (overrideShowTooltip) {
            overrideTooltipField.setPosition(fieldX, cy + 12);
            overrideTooltipField.setWidth(fieldW);
            String cur = overrideTooltipMap(tab).get(entryIdx);
            overrideTooltipField.setValue(cur != null ? cur : "");
            overrideTooltipField.setCursorPosition(0);
            overrideTooltipField.setHighlightPos(0);
            overrideTooltipField.setHint(Component.literal(overrideTooltipDefault.isEmpty() ? "—" : overrideTooltipDefault));
        }

        overrideResetBtn.setPosition(x + 12, y + h - 26);
        overrideResetBtn.setWidth(70);
        overrideResetBtn.visible = true;
        overrideDoneBtn.setPosition(x + w - 72, y + h - 26);
        overrideDoneBtn.setWidth(60);
        overrideDoneBtn.visible = true;

        overridePopupVisible = true;
        this.setFocused(overrideShowName ? overrideNameField : overrideTooltipField);
        if (overrideShowName) overrideNameField.setFocused(true);
        else overrideTooltipField.setFocused(true);
    }

    private void applyOverrideAndClose() {
        if (overrideShowName) putOrRemove(overrideNameMap(overridePopupTab), overridePopupIdx, overrideNameField.getValue());
        if (overrideShowTooltip) putOrRemove(overrideTooltipMap(overridePopupTab), overridePopupIdx, overrideTooltipField.getValue());
        hasChanges = true;
        closeOverridePopup();
    }

    private void resetOverride() {
        overrideNameMap(overridePopupTab).remove(overridePopupIdx);
        overrideTooltipMap(overridePopupTab).remove(overridePopupIdx);
        hasChanges = true;
        closeOverridePopup();
    }

    private void closeOverridePopup() {
        overridePopupVisible = false;
        overridePopupIdx = -1;
        overrideNameField.visible = false;
        overrideNameField.setFocused(false);
        overrideTooltipField.visible = false;
        overrideTooltipField.setFocused(false);
        overrideResetBtn.visible = false;
        overrideDoneBtn.visible = false;
        this.setFocused(null);
    }

    private boolean handleOverridePopupClick(double mouseX, double mouseY, int button) {
        boolean inside = mouseX >= cachedOverrideX && mouseX <= cachedOverrideX + cachedOverrideW
                && mouseY >= cachedOverrideY && mouseY <= cachedOverrideY + cachedOverrideH;
        if (!inside) {
            applyOverrideAndClose();
            return true;
        }
        if (net.bananemdnsa.historystages.client.editor.widget.LegacyInput.mouseClicked(overrideResetBtn, mouseX, mouseY, button)) return true;
        if (net.bananemdnsa.historystages.client.editor.widget.LegacyInput.mouseClicked(overrideDoneBtn, mouseX, mouseY, button)) return true;
        if (overrideShowName && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.mouseClicked(overrideNameField, mouseX, mouseY, button)) {
            overrideNameField.setFocused(true);
            overrideTooltipField.setFocused(false);
            return true;
        }
        if (overrideShowTooltip && net.bananemdnsa.historystages.client.editor.widget.LegacyInput.mouseClicked(overrideTooltipField, mouseX, mouseY, button)) {
            overrideTooltipField.setFocused(true);
            overrideNameField.setFocused(false);
            return true;
        }
        return true; // consume any click inside the popup
    }

    private void renderOverridePopup(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(0, 0, this.width, this.height, 0x80000000);
        int x = cachedOverrideX, y = cachedOverrideY, w = cachedOverrideW, h = cachedOverrideH;
        // Card chrome (matches renderCard style)
        g.fill(x, y, x + w, y + h, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1A1A1A);
        g.fill(x + 1, y + 1, x + w - 1, y + 20, 0xFF2D2D2D);
        g.fill(x + 1, y + 20, x + w - 1, y + 21, 0xFF555555);
        g.text(this.font, Component.translatable("editor.historystages.text_override.title").getString(),
                x + 8, y + 7, 0xFFFFCC00, false);

        int cy = y + 30;
        if (overrideShowName) {
            g.text(this.font, Component.translatable("editor.historystages.text_override.name").getString(),
                    x + 12, cy, 0xFFAAAAAA, false);
            overrideNameField.extractRenderState(g, mouseX, mouseY, 0f);
            cy += 44;
        }
        if (overrideShowTooltip) {
            g.text(this.font, Component.translatable("editor.historystages.text_override.tooltip").getString(),
                    x + 12, cy, 0xFFAAAAAA, false);
            overrideTooltipField.extractRenderState(g, mouseX, mouseY, 0f);
        }
        overrideResetBtn.extractRenderState(g, mouseX, mouseY, 0f);
        overrideDoneBtn.extractRenderState(g, mouseX, mouseY, 0f);
    }

    private static void putOrRemove(Map<Integer, String> map, int idx, String value) {
        if (value != null && !value.isEmpty()) {
            map.put(idx, value);
        } else {
            map.remove(idx);
        }
    }

    /**
     * Builds a {@link StageEntry} snapshot from the current edit fields. Used both by
     * {@link #saveStage()} (when persisting) and by the auto-trigger editor (to drive
     * the "Hide stage-locked" filter against the live, unsaved lock data).
     */
    private StageEntry buildEntrySnapshot() {
        // Start from the stage as it was, not from a blank one. Everything below overwrites the
        // fields the editor owns; anything it does not model — an addon category's entries, say —
        // would otherwise be erased on every save, because this snapshot is what gets written to
        // disk. A blank base makes that loss silent and applies to every field added in future.
        StageEntry newEntry = originalEntry != null ? originalEntry.copy() : new StageEntry();
        newEntry.setDisplayName(editDisplayName);
        newEntry.setResearchTime(editResearchTime);
        newEntry.setMinPedestalTier(editMinPedestalTier);
        newEntry.setPedestalTierMode(editPedestalTierMode);
        newEntry.setMode(editMode);
        newEntry.setAutoTrigger(editAutoTrigger);
        newEntry.setLockTrigger(editLockTrigger);
        newEntry.setNotify(editNotify);
        newEntry.setTemporary(editTemporary);
        newEntry.setHiddenDisplay(editHiddenDisplay);
        newEntry.setLoseOnDeath(editLoseOnDeath);
        newEntry.setShareWithTeam(editShareWithTeam);
        newEntry.setInterchangeable(editInterchangeable);
        newEntry.setFixedItemLockActions(editFixedItemLockActions);
        newEntry.setFixedFluidLockActions(editFixedFluidLockActions);
        newEntry.setFixedInteractionLockActions(editFixedInteractionLockActions);
        newEntry.setFixedEnchantmentLockActions(editFixedEnchantmentLockActions);
        newEntry.setFixedEffectLockActions(editFixedEffectLockActions);
        newEntry.setFixedSpawnRule(editFixedSpawnRule);
        newEntry.setLogic(editLogic != null ? editLogic.deepCopy() : null);
        newEntry.setIcon(editIcon);
        newEntry.setScrollCompletion(editScrollCompletion);
        newEntry.setDependencies(editDependencies);
        for (CategoryTab tab : categoryTabs.values()) {
            tab.store(newEntry);
        }
        for (StageSettingsGroup group : StageSettingsGroups.all()) {
            group.store(newEntry, editAddonSettings);
        }
        return newEntry;
    }

    // ============ Multi-selection ============

    private void validateSelection() {
        if (selectedRows.isEmpty()) return;
        if (activeTabDrewItself || sectionAt(activeTab) != selectionOwner
                || getActiveList().size() != selectionListSize) {
            clearSelection();
        }
    }

    private void touchSelection() {
        selectionOwner = sectionAt(activeTab);
        selectionListSize = getActiveList().size();
        updateMaxScroll();
    }

    private void clearSelection() {
        if (selectedRows.isEmpty() && selectionOwner == null) return;
        selectedRows.clear();
        selectionAnchor = -1;
        selectionOwner = null;
        updateMaxScroll();
    }

    private boolean selectionBarVisible() {
        return !selectedRows.isEmpty() && !isAnyPopupVisible();
    }

    private int selectionBarTop() {
        return listBottom() - SELECTION_BAR_H;
    }

    /** Lays the bar's buttons out after the count, and hides them while there is no selection. */
    private void layoutSelectionBar() {
        if (selectionMoveBtn == null) return;
        boolean visible = selectionBarVisible();
        boolean transferable = visible && EntryTransfer.supports(sectionAt(activeTab));
        int y = selectionBarTop() + (SELECTION_BAR_H - 18) / 2;
        int x = contentLeft() - 2 + this.font.width(Component.translatable(
                "editor.historystages.selection.count", selectedRows.size())) + 14;
        for (StyledButton b : List.of(selectionMoveBtn, selectionCopyBtn, selectionIdsBtn,
                selectionRemoveBtn, selectionClearBtn)) {
            boolean show = visible && (transferable || (b != selectionMoveBtn && b != selectionCopyBtn));
            b.visible = show;
            if (!show) continue;
            if (b != selectionClearBtn) b.setWidth(this.font.width(b.getMessage()) + 12);
            b.setX(b == selectionClearBtn ? contentRight() + 10 - 4 - 18 : x);
            b.setY(y);
            if (b != selectionClearBtn) x += b.getWidth() + 4;
        }
    }

    private void openSelectionMenu(double mouseX, double mouseY) {
        contextMenu = new ContextMenu();
        int n = selectedRows.size();
        if (EntryTransfer.supports(sectionAt(activeTab))) {
            contextMenu.addEntry(Component.translatable("editor.historystages.selection.move").getString(),
                    () -> openTransferPicker(false));
            contextMenu.addEntry(Component.translatable("editor.historystages.selection.copy").getString(),
                    () -> openTransferPicker(true));
        }
        contextMenu.addEntry(Component.translatable("editor.historystages.selection.copy_ids").getString(),
                this::copySelectedIds);
        contextMenu.addEntry(Component.translatable("editor.historystages.selection.remove_count", n).getString(),
                this::removeSelected);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        contextMenu.show((int) mouseX, (int) mouseY, this.font);
    }

    private void removeSelected() {
        validateSelection();
        if (selectedRows.isEmpty()) return;
        int tabIdx = activeTab;
        int n = selectedRows.size();
        // The same removal as the right-click "Remove", one row at a time, from the bottom up so
        // the indices still to come do not shift.
        for (int i : selectedRows.descendingSet()) removeEntryAt(tabIdx, i);
        clearSelection();
        hasChanges = true;
        updateMaxScroll();
        refreshPruneButton();
        EditorToastHandler.show(EditorToast.Level.SUCCESS,
                Component.translatable("editor.historystages.toast.selection_removed.title"),
                Component.translatable("editor.historystages.toast.selection_removed.message", n));
    }

    /**
     * One id per line. Tags and mods get the "#" and "@" that "paste list" reads, so a copied
     * selection can be pasted into another stage as it is.
     */
    private void copySelectedIds() {
        validateSelection();
        if (selectedRows.isEmpty()) return;
        String prefix = isTab(activeTab, CAT_TAGS) ? "#" : isTab(activeTab, CAT_MODS) ? "@" : "";
        List<String> list = getActiveList();
        StringBuilder text = new StringBuilder();
        for (int i : selectedRows) {
            if (text.length() > 0) text.append('\n');
            text.append(prefix).append(list.get(i));
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(text.toString());
        EditorToastHandler.show(EditorToast.Level.INFO,
                Component.translatable("editor.historystages.toast.ids_copied.title"),
                Component.translatable("editor.historystages.toast.ids_copied.message", selectedRows.size()));
    }

    private void openTransferPicker(boolean copy) {
        validateSelection();
        if (selectedRows.isEmpty() || !EntryTransfer.supports(sectionAt(activeTab))) return;
        SearchableStageList picker = new SearchableStageList(id -> transferSelected(id, copy), isIndividual);
        picker.setExcludeStageId(originalStageId != null ? originalStageId : editStageId.trim());
        picker.setIncludeTemporary(true);
        picker.show(this.width / 2, this.height / 2, this.width - 60);
        actionOverlay = picker;
    }

    /**
     * Copies the selection into another stage and, for a move, takes it out of this one. Both
     * stages are saved straight away: moving between two stages where only one of them is saved
     * would leave the entries in both, or in neither, depending on which one gets discarded.
     */
    private void transferSelected(String targetId, boolean copy) {
        validateSelection();
        if (selectedRows.isEmpty()) return;
        CategoryTab tab = sectionAt(activeTab);
        StageEntry target = (isIndividual ? StageManager.getIndividualStages() : StageManager.getStages()).get(targetId);
        if (target == null || !EntryTransfer.supports(tab)) return;
        // Checked before anything is sent, so a move never lands in the target while this stage
        // then refuses to save.
        if (!copy && !validateForSave()) return;

        int n = selectedRows.size();
        EntryTransfer.Outcome out = EntryTransfer.copyInto(tab, new java.util.TreeSet<>(selectedRows), target);
        if (out.added() > 0 && !StageSaver.send(targetId, out.target(), isIndividual, false, "")) return;

        if (!copy) {
            // Without the follow-up removals of the right-click "Remove": a mod row would take its
            // linked entity rows along, and those did not travel with it.
            CategoryTab owner = categoryTabs.get(activeTab);
            for (int i : selectedRows.descendingSet()) {
                if (owner != null) owner.removeAt(i);
            }
            clearSelection();
            hasChanges = true;
            updateMaxScroll();
            refreshPruneButton();
            saveStage();
        } else {
            clearSelection();
        }

        String targetName = target.getDisplayName();
        String base = copy ? "editor.historystages.toast.selection_copied" : "editor.historystages.toast.selection_moved";
        Component message = out.skipped() > 0
                ? Component.translatable(base + ".message_skipped", out.added(), targetName, out.skipped())
                : Component.translatable(base + ".message", out.added(), targetName);
        EditorToastHandler.show(EditorToast.Level.SUCCESS, Component.translatable(base + ".title"), message);
    }

    /**
     * Opens "paste list". Items, tags and mods are added the way their pickers add them; the
     * mod picker's follow-up popups are skipped on purpose, a pasted list has already decided.
     */
    private void openPasteDialog() {
        PastedIdSorter.Lookup lookup = new PastedIdSorter.Lookup(
                id -> {
                    net.minecraft.resources.Identifier rl = net.minecraft.resources.Identifier.tryParse(id);
                    return rl != null && BuiltInRegistries.ITEM.containsKey(rl)
                            && BuiltInRegistries.ITEM.getValue(rl) != net.minecraft.world.item.Items.AIR;
                },
                id -> {
                    net.minecraft.resources.Identifier rl = net.minecraft.resources.Identifier.tryParse(id);
                    return rl != null && BuiltInRegistries.ITEM.get(
                            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, rl)).isPresent();
                },
                id -> "minecraft".equals(id) || net.bananemdnsa.historystages.platform.Services.isModLoaded(id));
        this.minecraft.gui.setScreen(new PasteIdListScreen(this, editDisplayName, lookup,
                () -> new PastedIdSorter.Existing(itemTab.entries(), tagTab.entries(), modTab.entries()),
                picked -> {
                    picked.items().forEach(itemTab::addIfAbsent);
                    picked.tags().forEach(tagTab::addIfAbsent);
                    picked.mods().forEach(modTab::addIfAbsent);
                    if (picked.size() > 0) {
                        hasChanges = true;
                        updateMaxScroll();
                        refreshPruneButton();
                        EditorToastHandler.show(EditorToast.Level.SUCCESS,
                                Component.translatable("editor.historystages.toast.pasted.title"),
                                Component.translatable("editor.historystages.toast.pasted.message", picked.size()));
                    }
                }));
    }

    /** Checks what a save needs; on a problem it is shown where the save button shows it. */
    private boolean validateForSave() {
        String id = editStageId.trim();
        if (id.isEmpty()) { saveError = Component.translatable("editor.historystages.id_empty").getString(); return false; }
        if (!id.matches("[a-zA-Z0-9_\\-]+")) { saveError = Component.translatable("editor.historystages.id_invalid").getString(); return false; }
        if (editDisplayName.trim().isEmpty()) { saveError = Component.translatable("editor.historystages.display_name_empty").getString(); return false; }
        saveError = "";
        return true;
    }

    private void saveStage() {
        if (!validateForSave()) return;
        String id = editStageId.trim();

        // Keep the edits pending when the stage is too large, so nothing is lost on a failed save.
        if (StageSaver.send(id, buildEntrySnapshot(), isIndividual, false, targetFolder)) {
            hasChanges = false;
        }
    }

    /** "Logic", with the number of blocks when there are any, so a rule is visible from here. */
    private Component logicButtonLabel() {
        int count = editLogic == null ? 0 : editLogic.size();
        return count == 0
                ? Component.translatable("editor.historystages.logic.button")
                : Component.translatable("editor.historystages.logic.button_count", count);
    }

    private void openLogicEditor() {
        this.minecraft.gui.setScreen(new StageLogicScreen(this, editStageId, editDisplayName, isIndividual,
                editLogic, logic -> {
                    this.editLogic = logic;
                    this.hasChanges = true;
                    saveStage();
                }));
    }

    private void openDependencyEditor() {
        this.minecraft.gui.setScreen(new DependencyEditorScreen(this, editDependencies, isIndividual,
                editStageId, deps -> {
                    this.editDependencies = deps;
                    this.hasChanges = true;
                    saveStage();
                }));
    }

    private SearchableItemList createIconSearch() {
        return new SearchableItemList(id -> {
            editIcon = id;
            hasChanges = true;
            iconSearch = createIconSearch(); // reset to hidden state
        });
    }

    private ItemStack resolveIconPreview() {
        return net.bananemdnsa.historystages.client.ClientToastHandler.resolveIcon(editIcon);
    }

    /** Small button that shows the current stage icon and opens the icon picker when clicked. */
    private class IconPickerButton extends net.minecraft.client.gui.components.AbstractWidget {
        private final Runnable action;

        IconPickerButton(int x, int y, int w, int h, Runnable action) {
            super(x, y, w, h, Component.translatable("editor.historystages.field.icon"));
            this.action = action;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            renderWidget(graphics, mouseX, mouseY, partialTick);
        }

        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean hov = isHoveredOrFocused();
            int bg = hov ? 0x40FFCC00 : 0x20FFFFFF;
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            guiGraphics.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(),
                    hov ? 0xFFFFCC00 : 0xFF555555);
            ItemStack icon = resolveIconPreview();
            if (!icon.isEmpty()) {
                guiGraphics.item(icon, getX() + 1, getY() + 1);
            }
        }

        @Override
        public void onClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            action.run();
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narr) {
            defaultButtonNarrationText(narr);
        }
    }

    @Override public void onClose() { this.minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return true; }

}
