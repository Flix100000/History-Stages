package net.bananemdnsa.historystages.data;

import net.bananemdnsa.historystages.data.lock.world.BiomeLocks;
import net.bananemdnsa.historystages.data.lock.world.BiomeLocksAdapter;
import net.bananemdnsa.historystages.data.lock.zone.ZoneEntry;
import net.bananemdnsa.historystages.data.lock.zone.ZoneEntryListAdapter;
import net.bananemdnsa.historystages.data.lock.entity.EntityLocks;
import net.bananemdnsa.historystages.data.lock.trade.TradeLocks;
import net.bananemdnsa.historystages.data.lock.FixedLockActions;
import net.bananemdnsa.historystages.data.display.HiddenDisplayConfig;
import net.bananemdnsa.historystages.data.lock.NamedLockEntry;
import net.bananemdnsa.historystages.data.lock.NamedLockEntryListAdapter;
import net.bananemdnsa.historystages.data.lock.world.StructureGenerationRule;
import net.bananemdnsa.historystages.data.lock.world.StructureLocks;
import net.bananemdnsa.historystages.data.lock.world.StructureLocksAdapter;

import com.google.gson.GsonBuilder;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;
import net.bananemdnsa.historystages.data.auto.AutoTrigger;
import net.bananemdnsa.historystages.data.relock.LockTrigger;
import net.bananemdnsa.historystages.data.temporary.TemporaryConfig;
import net.bananemdnsa.historystages.research.TierMode;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class StageEntry {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson COMPACT_GSON = new GsonBuilder().create();

    @SerializedName("display_name")
    private String displayName;

    @SerializedName("mode")
    private String mode;   // "default" | "auto" | "external" | "temporary" | "conditional"; null → default

    @SerializedName("auto_trigger")
    private AutoTrigger autoTrigger;

    @SerializedName("temporary")
    private TemporaryConfig temporary; // only used when mode == "temporary"

    @SerializedName("lock_trigger")
    private LockTrigger lockTrigger;

    /** Null = the mode's default: conditional stages stay quiet, everything else announces. */
    @SerializedName("notify")
    private Boolean notify;

    @SerializedName("research_time")
    private int researchTime; // 0 = use global config default

    @SerializedName("min_pedestal_tier")
    private int minPedestalTier; // 0/missing → treated as 1 (works on every tier)

    @SerializedName("pedestal_tier_mode")
    private String pedestalTierMode; // "min" or "exact"; null → "min"

    @SerializedName("icon")
    private String icon; // item id, null = use default (research scroll)

    @SerializedName("scroll_completion")
    private String scrollCompletion; // "consume" | "replace" | "open"; null → use config default

    @JsonAdapter(ItemEntryListAdapter.class)
    private List<ItemEntry> items;

    @JsonAdapter(NamedLockEntryListAdapter.class)
    private List<NamedLockEntry> tags;

    @JsonAdapter(NamedLockEntryListAdapter.class)
    private List<NamedLockEntry> mods;

    @SerializedName("mod_exceptions")
    @JsonAdapter(ItemEntryListAdapter.class)
    private List<ItemEntry> modExceptions;

    /**
     * Gated fluids. Matched through whatever container is carrying the fluid, so one entry here
     * covers every bucket and tank item of that fluid, in any mod, without naming one of them.
     */
    @JsonAdapter(FluidEntryListAdapter.class)
    private List<FluidEntry> fluids;

    /**
     * Gated enchantments. Read off the stack like fluids, so one entry covers every book and every
     * piece of gear carrying it, and the stations that would apply it.
     */
    @JsonAdapter(LevelledLockEntryListAdapter.Enchantments.class)
    private List<LevelledLockEntry> enchantments;

    /**
     * Gated potion effects, matched on potion items and at the brewing stand only.
     *
     * <p>Both lists stay null while empty, so a stage that uses neither gains no bytes on disk or
     * on the wire; the save packet has a hard size limit.
     */
    @JsonAdapter(LevelledLockEntryListAdapter.Effects.class)
    private List<LevelledLockEntry> effects;

    private List<String> recipes;
    private List<String> dimensions;

    @JsonAdapter(StructureLocksAdapter.class)
    private StructureLocks structures;

    @JsonAdapter(BiomeLocksAdapter.class)
    private BiomeLocks biomes;

    /** Plants that do not grow while this stage is locked. Global stages only. */
    @JsonAdapter(net.bananemdnsa.historystages.data.lock.world.CropLocksAdapter.class)
    private net.bananemdnsa.historystages.data.lock.world.CropLocks crops;

    /** Inventory and container slots kept shut while this stage is locked. Null when empty. */
    @SerializedName("slots")
    private List<net.bananemdnsa.historystages.data.lock.slot.SlotLockEntry> slotLocks;

    /**
     * Gated areas in the world. Unlike every other category these carry their own rules rather
     * than reading them from the common config — one zone can burn, the next only block
     * interaction.
     */
    @JsonAdapter(ZoneEntryListAdapter.class)
    private List<ZoneEntry> zones;

    /** Paper colour of this stage's scrolls as {@code #RRGGBB}; null keeps the plain parchment. */
    @SerializedName("scroll_color")
    private String scrollColor;
    private EntityLocks entities;

    /**
     * Gated merchant offers: items, professions and merchant levels. Three lists that are asked
     * separately and share only the editor tab — the same shape {@link EntityLocks} has.
     */
    private TradeLocks trades;

    private List<DependencyGroup> dependencies;

    @SerializedName("hidden_display")
    private HiddenDisplayConfig hiddenDisplay;

    /** Individual stages only: revoke the stage as soon as the player dies. Absent = off. */
    @SerializedName("lose_on_death")
    private Boolean loseOnDeath;

    /** Individual stages only: unlocking it hands it to the player's teammates too. Absent = off. */
    @SerializedName("share_with_team")
    private Boolean shareWithTeam;

    /**
     * Stages carrying this flag that gate the same subject stand in for each other: one of them
     * unlocked is enough. Stages without it still all have to be unlocked. Absent = off.
     */
    private Boolean interchangeable;

    /**
     * Lock actions fixed for every item/tag/mod and every fluid entry of this stage, each with its
     * value (locked or allowed) that wins over the entry's own. Absent = nothing fixed.
     */
    @SerializedName("fixed_lock_actions")
    private FixedLockActions fixedLockActions;

    /**
     * SpawnControl rows fixed for every spawnlock entry of this stage. Absent = nothing fixed.
     * Global stages only, like spawnlock itself.
     */
    @SerializedName("fixed_spawn_rule")
    @JsonAdapter(net.bananemdnsa.historystages.data.lock.FixedSpawnRuleAdapter.class)
    private net.bananemdnsa.historystages.data.lock.spawn.FixedSpawnRule fixedSpawnRule;

    /**
     * Logic blocks, kept as the raw array for the same reason {@link #addons} is: a block type this
     * version does not know must come back out of a save unchanged. {@link #getLogicBlocks()} is
     * the parsed view.
     */
    private com.google.gson.JsonArray logic;

    /** Parsed {@link #logic}, built on first use. Not serialised; reset whenever the array is set. */
    private transient List<net.bananemdnsa.historystages.data.logic.LogicBlock> parsedLogic;

    /**
     * Raw storage for lock categories registered by other mods, keyed by category id.
     *
     * <p>Deliberately {@link JsonElement} and not a parsed type: a stage file must survive being
     * loaded and saved by an instance that does not have the owning addon installed. Anything
     * typed here would be dropped on read and gone on the next save, which is exactly the bug
     * this block exists to prevent.
     *
     * <p>Null rather than empty when unused, so saving a stage that has no addon data does not
     * add an {@code "addons": {}} key to the file.
     */
    @SerializedName("addons")
    private Map<String, JsonElement> addons;

    /**
     * Raw storage for settings groups registered by other mods, keyed by group id.
     *
     * <p>Deliberately {@link JsonElement} for the same reason as {@link #addons}: a stage file
     * must survive being loaded and saved by an instance that does not have the owning addon
     * installed. A separate block rather than a corner of {@code addons} because that block has
     * one documented owner — the lock categories — and a group id that happened to match a
     * category id would silently overwrite it.
     *
     * <p>Null rather than empty when unused, so a stage with no addon settings gains no key.
     */
    @SerializedName("addon_settings")
    private Map<String, JsonElement> addonSettings;

    public StageEntry() {
        this.items = new ArrayList<>();
        this.tags = new ArrayList<>();
        this.mods = new ArrayList<>();
        // tags/mods are List<NamedLockEntry>, initialized as empty lists above
        this.modExceptions = new ArrayList<>();
        this.fluids = new ArrayList<>();
        this.recipes = new ArrayList<>();
        this.dimensions = new ArrayList<>();
        this.structures = new StructureLocks();
        this.biomes = new BiomeLocks();
        this.entities = new EntityLocks();
        this.trades = new TradeLocks();
    }

    public String getDisplayName() {
        return displayName != null ? displayName : "Unknown Stage";
    }

    public int getResearchTime() {
        return researchTime; // 0 means "use global default from config"
    }

    public int getMinPedestalTier() {
        int t = minPedestalTier;
        if (t < 1) return 1;
        if (t > 4) return 4;
        return t;
    }

    public TierMode getPedestalTierMode() {
        return TierMode.parse(pedestalTierMode, TierMode.MIN);
    }

    /** Returns the stage's mode, defaulting to DEFAULT if unset or unknown. */
    public StageMode getMode() {
        return StageMode.parse(mode);
    }

    /** Raw mode string from JSON — used by StageManager to log warnings on unknown values. */
    public String getRawMode() { return mode; }

    public void setMode(StageMode m) {
        this.mode = (m != null ? m : StageMode.DEFAULT).serialize();
    }

    /** Returns the auto-trigger config, or null if none is set. */
    public AutoTrigger getAutoTrigger() {
        return autoTrigger;
    }

    public void setAutoTrigger(AutoTrigger autoTrigger) {
        this.autoTrigger = autoTrigger;
    }

    public LockTrigger getLockTrigger() { return lockTrigger; }
    public void setLockTrigger(LockTrigger lockTrigger) { this.lockTrigger = lockTrigger; }
    public Boolean getRawNotify() { return notify; }
    public void setNotify(Boolean notify) { this.notify = notify; }

    /** Whether unlock/lock messages for this stage are shown at all (the global config still applies). */
    public boolean resolvedNotify() {
        return notify != null ? notify : getMode() != StageMode.CONDITIONAL;
    }

    /** Returns the temporary-mode config, or null if none is set. */
    public TemporaryConfig getTemporary() {
        return temporary;
    }

    public void setTemporary(TemporaryConfig temporary) {
        this.temporary = temporary;
    }

    /** Returns the custom icon item id, or "" if not set (use default). Never null (matches neoforge). */
    public String getIcon() {
        return icon != null ? icon : "";
    }

    /** Returns the per-stage scroll completion override, or "" if not set (use config default). */
    public String getScrollCompletion() {
        return scrollCompletion != null ? scrollCompletion : "";
    }

    /** Returns item IDs of entries WITHOUT NBT criteria (simple ID-only locks). */
    public List<String> getItems() {
        if (items == null) return new ArrayList<>();
        return items.stream()
                .filter(e -> !e.hasNbt())
                .map(ItemEntry::getId)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns ALL item IDs (with and without NBT) — for display/counting only. */
    public List<String> getAllItemIds() {
        if (items == null) return new ArrayList<>();
        return items.stream().map(ItemEntry::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns the full item entries with NBT data. */
    public List<ItemEntry> getItemEntries() {
        return items != null ? items : new ArrayList<>();
    }

    /** Returns the full fluid entries. */
    public List<FluidEntry> getFluidEntries() {
        return fluids != null ? fluids : new ArrayList<>();
    }

    public List<LevelledLockEntry> getEnchantmentEntries() {
        return enchantments != null ? enchantments : new ArrayList<>();
    }

    public List<String> getAllEnchantmentIds() {
        return getEnchantmentEntries().stream().map(LevelledLockEntry::getId)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public List<LevelledLockEntry> getEffectEntries() {
        return effects != null ? effects : new ArrayList<>();
    }

    public List<String> getAllEffectIds() {
        return getEffectEntries().stream().map(LevelledLockEntry::getId)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Fluid IDs only — for the reverse index, the overview counters and the debug log. */
    public List<String> getAllFluidIds() {
        if (fluids == null) return new ArrayList<>();
        return fluids.stream().map(FluidEntry::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns tag IDs only (no lock_actions). For backwards-compatible iteration. */
    public List<String> getTags() {
        if (tags == null) return new ArrayList<>();
        return tags.stream().map(NamedLockEntry::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Tag IDs WITHOUT an NBT criterion — for stackless matching paths where NBT can't be evaluated. */
    public List<String> getNbtFreeTags() {
        if (tags == null) return new ArrayList<>();
        return tags.stream()
                .filter(t -> !t.hasNbt())
                .map(NamedLockEntry::getId)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns the full tag entries including lock_actions. */
    public List<NamedLockEntry> getTagEntries() {
        return tags != null ? tags : new ArrayList<>();
    }

    /** Returns mod IDs only (no lock_actions). For backwards-compatible iteration. */
    public List<String> getMods() {
        if (mods == null) return new ArrayList<>();
        return mods.stream().map(NamedLockEntry::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns the full mod entries including lock_actions. */
    public List<NamedLockEntry> getModEntries() {
        return mods != null ? mods : new ArrayList<>();
    }

    /** Returns item IDs of mod exception entries WITHOUT NBT criteria. */
    public List<String> getModExceptions() {
        if (modExceptions == null) return new ArrayList<>();
        return modExceptions.stream()
                .filter(e -> !e.hasNbt())
                .map(ItemEntry::getId)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns ALL mod exception item IDs (with and without NBT) — for display/counting only. */
    public List<String> getAllModExceptionIds() {
        if (modExceptions == null) return new ArrayList<>();
        return modExceptions.stream().map(ItemEntry::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Returns the full mod exception entries with NBT data. */
    public List<ItemEntry> getModExceptionEntries() {
        return modExceptions != null ? modExceptions : new ArrayList<>();
    }

    /**
     * Checks if a specific item is excepted from mod locking in this stage.
     * Returns true if the item should NOT be locked even though its mod is in the mods list.
     */
    public boolean isModExcepted(String itemId, net.minecraft.world.item.ItemStack stack) {
        if (modExceptions == null || modExceptions.isEmpty()) return false;
        for (ItemEntry exEntry : modExceptions) {
            if (exEntry.getId().equals(itemId)) {
                if (exEntry.hasNbt()) {
                    if (stack != null && NbtMatcher.matches(stack, exEntry.getNbtFilter())) {
                        return true;
                    }
                } else {
                    return true;
                }
            }
        }
        return false;
    }

    public List<String> getRecipes() { return recipes != null ? recipes : new ArrayList<>(); }

    public List<String> getDimensions() {
        return dimensions != null ? dimensions : new ArrayList<>();
    }

    public List<String> getStructures() {
        return structures != null ? structures.getStructures() : new ArrayList<>();
    }

    public List<String> getStructureModLinked() {
        return structures != null ? structures.getModLinked() : new ArrayList<>();
    }

    /** Generation restrictions for this stage's structure entries. */
    public List<StructureGenerationRule> getStructureGenerationRules() {
        return structures != null ? structures.getGenerationRules() : new ArrayList<>();
    }

    public List<String> getBiomes() {
        return biomes != null ? biomes.getBiomes() : new ArrayList<>();
    }

    public List<String> getBiomeModLinked() {
        return biomes != null ? biomes.getModLinked() : new ArrayList<>();
    }

    public List<ZoneEntry> getZones() {
        return zones != null ? zones : new ArrayList<>();
    }

    public String getScrollColor() { return scrollColor != null ? scrollColor : ""; }

    public EntityLocks getEntities() {
        return entities != null ? entities : new EntityLocks();
    }

    /** The whole trades block. Never null; an absent one reads as three empty lists. */
    public TradeLocks getTrades() {
        return trades != null ? trades : new TradeLocks();
    }

    /** Gated single offers, with whatever criterion each carries. */
    public List<TradeOfferEntry> getTradeOffers() {
        return getTrades().getOffers();
    }

    /** What the gated offers hand over — for the overview counters and the debug log. */
    public List<String> getAllTradeItemIds() {
        return getTrades().getOfferedItemIds();
    }

    /** Gated professions, with whatever level narrowing each carries. */
    public List<TradeProfessionEntry> getTradeProfessionEntries() {
        return getTrades().getProfessions();
    }

    /**
     * Profession ids only — for the overview counters, the dual-phase check and the debug log.
     *
     * <p>Kept under the name it had when a profession was nothing but an id, because every caller
     * that wants the plain list still wants exactly this.
     */
    public List<String> getTradeProfessions() {
        return getTrades().getProfessionIds();
    }

    /** Merchant levels that show this player nothing, as numbers in string form. */
    public List<String> getTradeLevels() {
        return getTrades().getLevels();
    }

    public List<DependencyGroup> getDependencies() {
        return dependencies != null ? dependencies : new ArrayList<>();
    }

    /** Returns the hidden-display config, never null (a default all-OFF config when unset). */
    public HiddenDisplayConfig getHiddenDisplay() {
        return hiddenDisplay != null ? hiddenDisplay : new HiddenDisplayConfig();
    }

    public void setHiddenDisplay(HiddenDisplayConfig config) {
        this.hiddenDisplay = (config != null && !config.isNoop()) ? config : null;
    }

    /** True if this (individual) stage is revoked when its owner dies. */
    public boolean isLoseOnDeath() {
        return loseOnDeath != null && loseOnDeath;
    }

    /** Stores null when off so the key stays out of stages that don't use it. */
    public void setLoseOnDeath(boolean lose) {
        this.loseOnDeath = lose ? Boolean.TRUE : null;
    }

    /** True if this (individual) stage is handed to the unlocking player's teammates too. */
    public boolean isShareWithTeam() {
        return shareWithTeam != null && shareWithTeam;
    }

    /** Stores null when off so the key stays out of stages that don't use it. */
    public void setShareWithTeam(boolean share) {
        this.shareWithTeam = share ? Boolean.TRUE : null;
    }

    /** True if this stage forms an OR group with the other flagged stages gating the same thing. */
    public boolean isInterchangeable() {
        return interchangeable != null && interchangeable;
    }

    /** Stores null when off so the key stays out of stages that don't use it. */
    public void setInterchangeable(boolean value) {
        this.interchangeable = value ? Boolean.TRUE : null;
    }

    /** Fixed actions for items, tags and mods (true = locked, false = allowed), or null. */
    @Nullable
    public Map<String, Boolean> getFixedItemLockActions() {
        return fixedLockActions != null ? fixedLockActions.getItems() : null;
    }

    /** Fixed actions for fluids (true = locked, false = allowed), or null. */
    @Nullable
    public Map<String, Boolean> getFixedFluidLockActions() {
        return fixedLockActions != null ? fixedLockActions.getFluids() : null;
    }

    /** Fixed interaction actions (true = locked, false = allowed), or null. */
    @Nullable
    public Map<String, Boolean> getFixedInteractionLockActions() {
        return fixedLockActions != null ? fixedLockActions.getInteractions() : null;
    }

    /** Fixed actions for enchantment entries (true = locked, false = allowed), or null. */
    @Nullable
    public Map<String, Boolean> getFixedEnchantmentLockActions() {
        return fixedLockActions != null ? fixedLockActions.getEnchantments() : null;
    }

    /** Fixed actions for potion-effect entries (true = locked, false = allowed), or null. */
    @Nullable
    public Map<String, Boolean> getFixedEffectLockActions() {
        return fixedLockActions != null ? fixedLockActions.getEffects() : null;
    }

    /** null or empty fixes nothing for items, tags and mods. */
    public void setFixedItemLockActions(@Nullable Map<String, Boolean> actions) {
        setFixedLockActions(actions, getFixedFluidLockActions(), getFixedInteractionLockActions(),
                getFixedEnchantmentLockActions(), getFixedEffectLockActions());
    }

    /** null or empty fixes nothing for fluids. */
    public void setFixedFluidLockActions(@Nullable Map<String, Boolean> actions) {
        setFixedLockActions(getFixedItemLockActions(), actions, getFixedInteractionLockActions(),
                getFixedEnchantmentLockActions(), getFixedEffectLockActions());
    }

    /** null or empty fixes nothing for interaction-locked mobs. */
    public void setFixedInteractionLockActions(@Nullable Map<String, Boolean> actions) {
        setFixedLockActions(getFixedItemLockActions(), getFixedFluidLockActions(), actions,
                getFixedEnchantmentLockActions(), getFixedEffectLockActions());
    }

    /** null or empty fixes nothing for enchantment entries. */
    public void setFixedEnchantmentLockActions(@Nullable Map<String, Boolean> actions) {
        setFixedLockActions(getFixedItemLockActions(), getFixedFluidLockActions(),
                getFixedInteractionLockActions(), actions, getFixedEffectLockActions());
    }

    /** null or empty fixes nothing for potion-effect entries. */
    public void setFixedEffectLockActions(@Nullable Map<String, Boolean> actions) {
        setFixedLockActions(getFixedItemLockActions(), getFixedFluidLockActions(),
                getFixedInteractionLockActions(), getFixedEnchantmentLockActions(), actions);
    }

    private void setFixedLockActions(@Nullable Map<String, Boolean> items, @Nullable Map<String, Boolean> fluids,
                                     @Nullable Map<String, Boolean> interactions,
                                     @Nullable Map<String, Boolean> enchantments,
                                     @Nullable Map<String, Boolean> effects) {
        FixedLockActions next = new FixedLockActions(items, fluids, interactions, enchantments, effects);
        // No empty object in the file for a stage that never used this.
        this.fixedLockActions = next.isEmpty() ? null : next;
    }

    /**
     * The action list that really applies to an item, tag or mod entry of this stage: the entry's
     * own list with the fixed actions set to their stage value. Every lock check has to go
     * through this — reading the entry directly misses the fixed actions.
     */
    @Nullable
    public List<String> effectiveItemLockActions(@Nullable List<String> entryActions) {
        return FixedLockActions.apply(entryActions, getFixedItemLockActions(),
                net.bananemdnsa.historystages.api.lock.LockActions.ITEM);
    }

    /** {@link #effectiveItemLockActions} for enchantment entries. */
    @Nullable
    public List<String> effectiveEnchantmentLockActions(@Nullable List<String> entryActions) {
        return FixedLockActions.apply(entryActions, getFixedEnchantmentLockActions(),
                net.bananemdnsa.historystages.api.lock.LockActions.ENCHANTMENT);
    }

    /** {@link #effectiveItemLockActions} for potion-effect entries. */
    @Nullable
    public List<String> effectiveEffectLockActions(@Nullable List<String> entryActions) {
        return FixedLockActions.apply(entryActions, getFixedEffectLockActions(),
                net.bananemdnsa.historystages.api.lock.LockActions.EFFECT);
    }

    /** {@link #effectiveItemLockActions} for interaction-locked mobs. */
    @Nullable
    public List<String> effectiveInteractionLockActions(@Nullable List<String> entryActions) {
        return FixedLockActions.apply(entryActions, getFixedInteractionLockActions(),
                net.bananemdnsa.historystages.data.lock.entity.EntityInteractionLockEntry.ALL_ACTIONS);
    }

    /** {@link #effectiveItemLockActions} for fluid entries. */
    @Nullable
    public List<String> effectiveFluidLockActions(@Nullable List<String> entryActions) {
        return FixedLockActions.apply(entryActions, getFixedFluidLockActions(),
                net.bananemdnsa.historystages.api.lock.LockActions.FLUID);
    }

    /** The fixed SpawnControl rows, or null when none are. */
    @Nullable
    public net.bananemdnsa.historystages.data.lock.spawn.FixedSpawnRule getFixedSpawnRule() {
        return fixedSpawnRule;
    }

    /** null or a rule without rows fixes nothing. */
    public void setFixedSpawnRule(@Nullable net.bananemdnsa.historystages.data.lock.spawn.FixedSpawnRule rule) {
        this.fixedSpawnRule = rule == null || rule.isEmpty() ? null : rule;
    }

    /**
     * The spawnlock entries as they really apply, fixed rows included. Every spawn check has to
     * read these — {@code getEntities().getSpawnlock()} is what the user typed per mob, and is
     * what the editor and the save path need instead.
     */
    public List<net.bananemdnsa.historystages.data.lock.entity.EntitySpawnLockEntry> getEffectiveSpawnlock() {
        List<net.bananemdnsa.historystages.data.lock.entity.EntitySpawnLockEntry> own = getEntities().getSpawnlock();
        if (fixedSpawnRule == null) return own;
        List<net.bananemdnsa.historystages.data.lock.entity.EntitySpawnLockEntry> out = new ArrayList<>(own.size());
        for (net.bananemdnsa.historystages.data.lock.entity.EntitySpawnLockEntry entry : own) {
            out.add(entry == null ? null : fixedSpawnRule.apply(entry));
        }
        return out;
    }

    /** The raw logic array, or null when the stage has none. Do not mutate; set a new one. */
    @Nullable
    public com.google.gson.JsonArray getLogic() {
        return logic;
    }

    /** Stores null for an empty array so the key stays out of stages that don't use it. */
    public void setLogic(@Nullable com.google.gson.JsonArray value) {
        this.logic = (value == null || value.isEmpty()) ? null : value;
        this.parsedLogic = null;
    }

    public List<net.bananemdnsa.historystages.data.logic.LogicBlock> getLogicBlocks() {
        List<net.bananemdnsa.historystages.data.logic.LogicBlock> parsed = parsedLogic;
        if (parsed == null) {
            parsed = net.bananemdnsa.historystages.data.logic.LogicCodec.read(logic);
            parsedLogic = parsed;
        }
        return parsed;
    }

    public boolean hasLogic() {
        return logic != null && !logic.isEmpty();
    }

    public boolean hasDependencies() {
        if (dependencies == null || dependencies.isEmpty()) return false;
        return dependencies.stream().anyMatch(g -> !g.isEmpty());
    }

    /** This category's raw entries, or null when the stage has none. */
    @Nullable
    public JsonElement addonEntries(String categoryId) {
        return addons == null ? null : addons.get(categoryId);
    }

    /** Replaces one category's raw entries. A null element removes the category from the stage. */
    public void setAddonEntries(String categoryId, @Nullable JsonElement entries) {
        if (entries == null) {
            if (addons != null) {
                addons.remove(categoryId);
                if (addons.isEmpty()) addons = null;
            }
            return;
        }
        if (addons == null) addons = new LinkedHashMap<>();
        addons.put(categoryId, entries);
    }

    /** Every addon category id this stage carries data for, installed or not. */
    public Set<String> addonCategoryIds() {
        return addons == null ? Set.of() : Set.copyOf(addons.keySet());
    }

    /** This group's raw values, or null when the stage has none. */
    @Nullable
    public JsonElement addonSettings(String groupId) {
        return addonSettings == null ? null : addonSettings.get(groupId);
    }

    /** Replaces one group's raw values. A null element removes the group from the stage. */
    public void setAddonSettings(String groupId, @Nullable JsonElement values) {
        if (values == null) {
            if (addonSettings != null) {
                addonSettings.remove(groupId);
                if (addonSettings.isEmpty()) addonSettings = null;
            }
            return;
        }
        if (addonSettings == null) addonSettings = new LinkedHashMap<>();
        addonSettings.put(groupId, values);
    }

    /** Every settings-group id this stage carries values for, installed or not. */
    public Set<String> addonSettingsGroupIds() {
        return addonSettings == null ? Set.of() : Set.copyOf(addonSettings.keySet());
    }

    // --- Setters ---

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public void setResearchTime(int researchTime) {
        this.researchTime = researchTime;
    }

    public void setMinPedestalTier(int tier) {
        if (tier < 1) tier = 1;
        if (tier > 4) tier = 4;
        this.minPedestalTier = tier;
    }

    public void setPedestalTierMode(TierMode mode) {
        this.pedestalTierMode = (mode != null ? mode : TierMode.MIN).serialize();
    }

    public void setIcon(String icon) {
        this.icon = (icon != null && !icon.isEmpty()) ? icon : null;
    }

    public void setScrollCompletion(String value) {
        this.scrollCompletion = (value != null && !value.isEmpty()) ? value : null;
    }

    /** Sets items from simple string IDs (no NBT). */
    public void setItems(List<String> items) {
        if (items == null) {
            this.items = new ArrayList<>();
        } else {
            this.items = items.stream()
                    .map(ItemEntry::new)
                    .collect(Collectors.toCollection(ArrayList::new));
        }
    }

    /** Sets items from full ItemEntry list (with NBT support). */
    public void setItemEntries(List<ItemEntry> items) {
        this.items = items != null ? new ArrayList<>(items) : new ArrayList<>();
    }

    public void setEnchantmentEntries(List<LevelledLockEntry> entries) {
        this.enchantments = entries != null && !entries.isEmpty() ? new ArrayList<>(entries) : null;
    }

    public void setEffectEntries(List<LevelledLockEntry> entries) {
        this.effects = entries != null && !entries.isEmpty() ? new ArrayList<>(entries) : null;
    }

    /** Sets the gated fluids. */
    public void setFluidEntries(List<FluidEntry> fluids) {
        this.fluids = fluids != null ? new ArrayList<>(fluids) : new ArrayList<>();
    }

    /** Sets tags from plain IDs (no lock_actions — all actions locked). */
    public void setTags(List<String> tags) {
        if (tags == null) {
            this.tags = new ArrayList<>();
        } else {
            this.tags = tags.stream()
                    .map(NamedLockEntry::new)
                    .collect(Collectors.toCollection(ArrayList::new));
        }
    }

    /** Sets tags from full NamedLockEntry list (preserves lock_actions). */
    public void setTagEntries(List<NamedLockEntry> tags) {
        this.tags = tags != null ? new ArrayList<>(tags) : new ArrayList<>();
    }

    /** Sets mods from plain IDs (no lock_actions — all actions locked). */
    public void setMods(List<String> mods) {
        if (mods == null) {
            this.mods = new ArrayList<>();
        } else {
            this.mods = mods.stream()
                    .map(NamedLockEntry::new)
                    .collect(Collectors.toCollection(ArrayList::new));
        }
    }

    /** Sets mods from full NamedLockEntry list (preserves lock_actions). */
    public void setModEntries(List<NamedLockEntry> mods) {
        this.mods = mods != null ? new ArrayList<>(mods) : new ArrayList<>();
    }

    /** Sets mod exceptions from simple string IDs (no NBT). */
    public void setModExceptions(List<String> modExceptions) {
        if (modExceptions == null) {
            this.modExceptions = new ArrayList<>();
        } else {
            this.modExceptions = modExceptions.stream()
                    .map(ItemEntry::new)
                    .collect(Collectors.toCollection(ArrayList::new));
        }
    }

    /** Sets mod exceptions from full ItemEntry list (with NBT support). */
    public void setModExceptionEntries(List<ItemEntry> modExceptions) {
        this.modExceptions = modExceptions != null ? new ArrayList<>(modExceptions) : new ArrayList<>();
    }

    public void setRecipes(List<String> recipes) {
        this.recipes = recipes != null ? new ArrayList<>(recipes) : new ArrayList<>();
    }

    public void setDimensions(List<String> dimensions) {
        this.dimensions = dimensions != null ? new ArrayList<>(dimensions) : new ArrayList<>();
    }

    public void setStructures(List<String> structures) {
        if (this.structures == null) this.structures = new StructureLocks();
        this.structures.setStructures(structures);
    }

    public void setStructureModLinked(List<String> modLinked) {
        if (this.structures == null) this.structures = new StructureLocks();
        this.structures.setModLinked(modLinked);
    }

    public void setStructureGenerationRules(List<StructureGenerationRule> rules) {
        if (this.structures == null) this.structures = new StructureLocks();
        this.structures.setGenerationRules(rules);
    }

    public void setBiomes(List<String> biomes) {
        if (this.biomes == null) this.biomes = new BiomeLocks();
        this.biomes.setBiomes(biomes);
    }

    public void setBiomeModLinked(List<String> modLinked) {
        if (this.biomes == null) this.biomes = new BiomeLocks();
        this.biomes.setModLinked(modLinked);
    }

    public List<String> getCrops() {
        return crops != null ? crops.getCrops() : new ArrayList<>();
    }

    public List<String> getCropModLinked() {
        return crops != null ? crops.getModLinked() : new ArrayList<>();
    }

    public void setCrops(List<String> crops) {
        if (this.crops == null) this.crops = new net.bananemdnsa.historystages.data.lock.world.CropLocks();
        this.crops.setCrops(crops);
    }

    public void setCropModLinked(List<String> modLinked) {
        if (this.crops == null) this.crops = new net.bananemdnsa.historystages.data.lock.world.CropLocks();
        this.crops.setModLinked(modLinked);
    }

    /** Live list when present; an empty stage hands out a fresh list that is not stored. */
    public List<net.bananemdnsa.historystages.data.lock.slot.SlotLockEntry> getSlotLocks() {
        return slotLocks != null ? slotLocks : new ArrayList<>();
    }

    public void setSlotLocks(List<net.bananemdnsa.historystages.data.lock.slot.SlotLockEntry> slotLocks) {
        // Null rather than empty, so stages without slot locks keep their files unchanged.
        this.slotLocks = slotLocks == null || slotLocks.isEmpty() ? null : new ArrayList<>(slotLocks);
    }

    public void setZones(List<ZoneEntry> zones) {
        this.zones = zones != null ? new ArrayList<>(zones) : new ArrayList<>();
    }

    public void setScrollColor(String value) {
        this.scrollColor = (value != null && !value.isBlank()) ? value : null;
    }

    public void setTrades(TradeLocks trades) {
        this.trades = trades != null ? trades : new TradeLocks();
    }

    public void setTradeOffers(List<TradeOfferEntry> offers) {
        ensureTrades().setOffers(offers);
    }

    public void setTradeProfessionEntries(List<TradeProfessionEntry> professions) {
        ensureTrades().setProfessions(professions);
    }

    /** Sets professions from bare ids, each gating every level. */
    public void setTradeProfessions(List<String> professionIds) {
        List<TradeProfessionEntry> entries = new ArrayList<>();
        if (professionIds != null) {
            for (String id : professionIds) entries.add(new TradeProfessionEntry(id));
        }
        ensureTrades().setProfessions(entries);
    }

    public void setTradeLevels(List<String> levels) {
        ensureTrades().setLevels(levels);
    }

    /**
     * The block itself, created on demand.
     *
     * <p>{@link #getTrades()} deliberately hands back a throwaway when the field is absent, so
     * that reading never writes. A setter has to reach the real one, or the value goes into the
     * throwaway and vanishes — which looks exactly like the editor not saving.
     */
    private TradeLocks ensureTrades() {
        if (trades == null) trades = new TradeLocks();
        return trades;
    }

    public void setEntities(EntityLocks entities) {
        this.entities = entities != null ? entities : new EntityLocks();
    }

    public void setDependencies(List<DependencyGroup> dependencies) {
        this.dependencies = dependencies != null ? new ArrayList<>(dependencies) : new ArrayList<>();
    }

    public StageEntry copy() {
        StageEntry copy = new StageEntry();
        copy.setDisplayName(getDisplayName());
        copy.setResearchTime(researchTime);
        copy.setMinPedestalTier(getMinPedestalTier());
        copy.setPedestalTierMode(getPedestalTierMode());
        copy.setIcon(icon);
        copy.setScrollCompletion(scrollCompletion);
        copy.setItemEntries(getItemEntries().stream().map(ItemEntry::copy).collect(Collectors.toList()));
        copy.setTagEntries(getTagEntries().stream().map(NamedLockEntry::copy).collect(Collectors.toList()));
        copy.setModEntries(getModEntries().stream().map(NamedLockEntry::copy).collect(Collectors.toList()));
        copy.setModExceptionEntries(getModExceptionEntries().stream().map(ItemEntry::copy).collect(Collectors.toList()));
        copy.setFluidEntries(getFluidEntries().stream().map(FluidEntry::copy).collect(Collectors.toList()));
        copy.setEnchantmentEntries(getEnchantmentEntries().stream().map(LevelledLockEntry::copy).collect(Collectors.toList()));
        copy.setEffectEntries(getEffectEntries().stream().map(LevelledLockEntry::copy).collect(Collectors.toList()));
        copy.setRecipes(getRecipes());
        copy.setDimensions(getDimensions());
        copy.setStructures(getStructures());
        copy.setStructureModLinked(getStructureModLinked());
        copy.setStructureGenerationRules(getStructureGenerationRules());
        copy.setBiomes(getBiomes());
        copy.setBiomeModLinked(getBiomeModLinked());
        copy.setCrops(getCrops());
        copy.setCropModLinked(getCropModLinked());
        copy.setSlotLocks(getSlotLocks().stream()
                .map(net.bananemdnsa.historystages.data.lock.slot.SlotLockEntry::copy)
                .collect(Collectors.toList()));
        copy.setZones(getZones().stream().map(ZoneEntry::copy).collect(Collectors.toList()));
        copy.setScrollColor(getScrollColor());
        EntityLocks locksCopy = new EntityLocks();
        locksCopy.setAttacklockEntries(getEntities().getAttacklockEntries());
        locksCopy.setInteractionlock(getEntities().getInteractionlock());
        locksCopy.setSpawnlock(getEntities().getSpawnlock());
        locksCopy.setModLinked(getEntities().getModLinked());
        copy.setEntities(locksCopy);
        TradeLocks tradesCopy = new TradeLocks();
        tradesCopy.setOffers(getTradeOffers());
        tradesCopy.setProfessions(getTradeProfessionEntries());
        tradesCopy.setLevels(getTradeLevels());
        copy.setTrades(tradesCopy);
        copy.setDependencies(getDependencies().stream().map(DependencyGroup::copy).collect(Collectors.toList()));
        copy.mode = this.mode;
        copy.autoTrigger = (this.autoTrigger != null) ? this.autoTrigger.copy() : null;
        copy.lockTrigger = (this.lockTrigger != null) ? this.lockTrigger.copy() : null;
        copy.notify = this.notify;
        copy.temporary = (this.temporary != null) ? this.temporary.copy() : null;
        copy.hiddenDisplay = (this.hiddenDisplay != null) ? this.hiddenDisplay.copy() : null;
        copy.loseOnDeath = this.loseOnDeath;
        copy.shareWithTeam = this.shareWithTeam;
        copy.interchangeable = this.interchangeable;
        copy.fixedLockActions = this.fixedLockActions != null ? this.fixedLockActions.copy() : null;
        // Immutable, so sharing it is a copy.
        copy.fixedSpawnRule = this.fixedSpawnRule;
        copy.logic = this.logic != null ? this.logic.deepCopy() : null;
        if (this.addons != null) {
            Map<String, JsonElement> addonsCopy = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : this.addons.entrySet()) {
                addonsCopy.put(e.getKey(), e.getValue().deepCopy());
            }
            copy.addons = addonsCopy;
        }
        if (this.addonSettings != null) {
            Map<String, JsonElement> settingsCopy = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : this.addonSettings.entrySet()) {
                settingsCopy.put(e.getKey(), e.getValue().deepCopy());
            }
            copy.addonSettings = settingsCopy;
        }
        return copy;
    }

    /** Pretty-printed form, used for the stage files on disk so they stay hand-editable. */
    public String toJson() {
        return GSON.toJson(this);
    }

    /**
     * Same data as {@link #toJson()} but without indentation or line breaks. Used when a stage
     * travels over the network: the pretty-printed form is close to twice the size, which is
     * what pushes big stages over the string size limit of the save packet.
     */
    public String toCompactJson() {
        return COMPACT_GSON.toJson(this);
    }
}
