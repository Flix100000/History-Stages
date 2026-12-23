package net.bananemdnsa.historystages.client.editor.graph.card;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.api.dependency.Requirement;
import net.bananemdnsa.historystages.api.dependency.RequirementDisplay;
import net.bananemdnsa.historystages.api.dependency.RequirementResult;
import net.bananemdnsa.historystages.api.trigger.TriggerCondition;
import net.bananemdnsa.historystages.client.display.BlockedLines;
import net.bananemdnsa.historystages.client.editor.graph.GraphText;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.node.EntityIcons;
import net.bananemdnsa.historystages.client.editor.trigger.TriggerLabels;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.auto.AutoTrigger;
import net.bananemdnsa.historystages.data.auto.CombineMode;
import net.bananemdnsa.historystages.data.dependency.ItemTagResolution;
import net.bananemdnsa.historystages.data.dependency.RequirementTypes;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.logic.StageLogicGate;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the stage window shows, independent of how it looks: built from a real stage by
 * {@link #forNode}, or as the fixed example the stage-window editor previews.
 *
 * <p>Requirement data is shown exactly as {@code ClientDependencyCache} delivered it; fulfilment
 * is never re-derived here.
 *
 * @param anonymous a "???" stage, whose id must not be shown either
 * @param creature entity type shown instead of the icon, or null
 * @param subtitle line under the title, or null
 */
public record StageCardContent(Component title, String stageId, boolean individual, boolean anonymous,
                               NodeState state, ItemStack icon, String creature, Component subtitle, Component description,
                               List<Block> blocks) {

    /**
     * One requirement, unlock or trigger line.
     *
     * @param tag item tag whose items the icon walks through, or null; see {@link #shownIcon()}
     */
    public record Entry(Component label, String stageId, boolean individual, NodeState stageState,
                        Boolean met, String amount, ItemStack icon, int count, String tag) {

        Entry(Component label, String stageId, boolean individual, NodeState stageState,
              Boolean met, String amount, ItemStack icon, int count) {
            this(label, stageId, individual, stageState, met, amount, icon, count, null);
        }

        /** The icon for this moment. The content is built once, so a tag's has to be asked for while drawing. */
        ItemStack shownIcon() {
            return tag == null ? icon : ItemTagResolution.displayStack(tag, null, System.currentTimeMillis());
        }

        /** An entry with no state of its own: neither met nor open, and no stage. */
        static Entry neutral(Component label) {
            return new Entry(label, null, false, null, null, "", ItemStack.EMPTY, 1);
        }
    }

    public enum SectionKind { STAGES, ITEMS, OTHER, TEXT }

    public sealed interface Block permits Lines, Section {}

    /** Free text in fixed colours: loading, blocked reasons, revoke warnings, the empty hint. */
    public record Lines(List<Line> lines) implements Block {}

    public record Line(Component text, int argb) {}

    public record Section(Component heading, SectionKind kind, List<Entry> entries, boolean counted) implements Block {
        /** "met / total" over entries that have a status; null when none has. */
        public String counter() {
            if (!counted) return null;
            int met = 0;
            int total = 0;
            for (Entry e : entries) {
                if (e.met() == null) continue;
                total++;
                if (e.met()) met++;
            }
            return total == 0 ? null : met + " / " + total;
        }
    }

    private static final int HINT = 0xFFAAAAAA;
    private static final int BLOCKED = 0xFFFF5555;
    private static final int WARNING = 0xFFFFAA00;
    private static final int REASON = 0xFFCCCCCC;

    /** The seven built-in sections, in the order players already know. */
    static final List<String> BUILT_IN_SECTION_ORDER = List.of(
            "editor.historystages.graph.section.stage_deps",
            "editor.historystages.graph.section.items",
            "editor.historystages.graph.section.xp",
            "editor.historystages.graph.section.advancements",
            "editor.historystages.graph.section.kills",
            "editor.historystages.graph.section.stats",
            "editor.historystages.graph.section.scoreboard");

    /**
     * @param dep             cached dependency data, null while not answered
     * @param requestUnanswered the window stopped asking; say so instead of "loading"
     */
    public static StageCardContent forNode(StageGraphModel model, StageGraphModel.Node node,
                                           RequirementResult dep, boolean requestUnanswered) {
        GraphConfig.Graph cfg = GraphConfig.GRAPH;
        List<Block> blocks = new ArrayList<>();

        Component description = null;
        if (cfg.showDescription.get()) {
            String raw = GraphStageData.get().description(node.stageId(), node.individual());
            // An anonymous node gives nothing away: its text would name what the "???" hides.
            if (node.anonymous() && raw != null && !raw.isBlank()) raw = StageLogicGate.HIDDEN_NAME;
            if (raw != null && !raw.isBlank()) description = describe(raw);
        }

        if (node.state() == NodeState.BLOCKED && cfg.showBlockedReason.get()) {
            List<Line> lines = new ArrayList<>();
            var blocked = BlockedLines.forLocalPlayer(node.stageId(), node.individual());
            lines.add(new Line(BlockedLines.header(), BLOCKED));
            for (var reason : BlockedLines.reasonLines(blocked, node.individual())) {
                lines.add(new Line(bullet(reason.indent()).append(reason.text()), REASON));
            }
            blocks.add(new Lines(lines));
        }

        if (!node.anonymous()) {
            var revoke = BlockedLines.revokeBlocks(node.stageId(), node.individual());
            if (!revoke.isEmpty()) {
                List<Line> lines = new ArrayList<>();
                for (var block : revoke) {
                    lines.add(new Line(BlockedLines.revokeHeader(), WARNING));
                    for (var reason : BlockedLines.conditionLines(block, node.individual())) {
                        lines.add(new Line(bullet(reason.indent()).append(reason.text()), REASON));
                    }
                }
                blocks.add(new Lines(lines));
            }
        }

        boolean anyRequirementSection = cfg.showStageDeps.get() || cfg.showItems.get() || cfg.showXp.get()
                || cfg.showAdvancements.get() || cfg.showKills.get() || cfg.showStats.get()
                || cfg.showScoreboard.get();
        if (anyRequirementSection && dep == null) {
            String key = requestUnanswered
                    ? "editor.historystages.graph.detail.no_answer"
                    : "editor.historystages.graph.detail.loading";
            blocks.add(new Lines(List.of(new Line(Component.translatable(key), HINT))));
        }

        if (dep != null) {
            // Sections come from the registry, so an addon's requirement kind still lands somewhere.
            Map<String, List<String>> sections = new LinkedHashMap<>();
            for (Requirement requirement : RequirementTypes.all()) {
                sections.computeIfAbsent(requirement.sectionLangKey(), key -> new ArrayList<>())
                        .add(requirement.id());
            }
            List<String> ordered = new ArrayList<>(BUILT_IN_SECTION_ORDER);
            for (String key : sections.keySet()) if (!ordered.contains(key)) ordered.add(key);
            for (String key : ordered) {
                List<String> types = sections.get(key);
                if (types == null || !sectionVisible(cfg, key)) continue;
                addRequirements(blocks, model, dep, key, Set.copyOf(types));
            }
        }

        if (cfg.showTriggers.get()) addTriggers(blocks, node);
        if (cfg.showUnlocks.get()) addUnlocks(blocks, model, node);

        if (blocks.isEmpty() && description == null) {
            blocks.add(new Lines(List.of(new Line(
                    Component.translatable("editor.historystages.graph.detail.empty"), HINT))));
        }

        // A "???" stage keeps both to itself, as it does its name.
        String creature = node.anonymous() ? null
                : GraphStageData.get().entityIcon(node.stageId(), node.individual());
        if (creature != null && EntityIcons.isBroken(creature)) creature = null;
        String subtitle = node.anonymous() ? null
                : GraphStageData.get().subtitle(node.stageId(), node.individual());

        String label = node.label() == null || node.label().isEmpty() ? node.stageId() : node.label();
        return new StageCardContent(Component.literal(label), node.stageId(), node.individual(),
                node.anonymous(), node.state(), stack(node.icon()), creature, subtitle == null ? null : GraphText.packText(subtitle),
                description, List.copyOf(blocks));
    }

    /** The fixed "Iron Age" example of the stage-window editor's preview. */
    public static StageCardContent sample() {
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.stage_deps"),
                SectionKind.STAGES, List.of(
                sampleStage("editor.historystages.look.sample.stage_a", NodeState.UNLOCKED, true),
                sampleStage("editor.historystages.look.sample.stage_b", NodeState.REACHABLE, false)), true));
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.items"),
                SectionKind.ITEMS, List.of(
                sampleItem(Items.IRON_INGOT, 8, true), sampleItem(Items.FURNACE, 1, true),
                sampleItem(Items.COAL, 16, false), sampleItem(Items.IRON_PICKAXE, 1, false)), true));
        // Plain text entries: the only kind that wears the state marker whatever the other two look like.
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.kills"),
                SectionKind.OTHER, List.of(new Entry(EntityType.ZOMBIE.getDescription(), null, false, null,
                false, "3/10", ItemStack.EMPTY, 1)), true));
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.unlocks"),
                SectionKind.STAGES, List.of(
                sampleStage("editor.historystages.look.sample.stage_c", NodeState.LOCKED, null),
                sampleStage("editor.historystages.look.sample.stage_d", NodeState.BLOCKED, null)), false));
        return new StageCardContent(Component.translatable("editor.historystages.look.sample.title"),
                "iron_age", false, false, NodeState.REACHABLE, new ItemStack(Items.IRON_INGOT),
                "minecraft:iron_golem", Component.translatable("editor.historystages.look.sample.subtitle"),
                Component.translatable("editor.historystages.look.sample.description"), List.copyOf(blocks));
    }

    private static Entry sampleStage(String key, NodeState state, Boolean met) {
        return new Entry(Component.translatable(key), null, false, state, met, "", ItemStack.EMPTY, 1);
    }

    private static Entry sampleItem(net.minecraft.world.item.Item item, int count, boolean met) {
        return new Entry(item.getDescription(), null, false, null, met, met ? "" : "0/" + count,
                new ItemStack(item), count);
    }

    private static boolean sectionVisible(GraphConfig.Graph cfg, String key) {
        return switch (key) {
            case "editor.historystages.graph.section.stage_deps" -> cfg.showStageDeps.get();
            case "editor.historystages.graph.section.items" -> cfg.showItems.get();
            case "editor.historystages.graph.section.xp" -> cfg.showXp.get();
            case "editor.historystages.graph.section.advancements" -> cfg.showAdvancements.get();
            case "editor.historystages.graph.section.kills" -> cfg.showKills.get();
            case "editor.historystages.graph.section.stats" -> cfg.showStats.get();
            case "editor.historystages.graph.section.scoreboard" -> cfg.showScoreboard.get();
            // An addon section has no toggle and cannot get one; showing it is the honest fallback.
            default -> true;
        };
    }

    private static void addRequirements(List<Block> blocks, StageGraphModel model, RequirementResult dep,
                                        String headerKey, Set<String> types) {
        List<Entry> entries = new ArrayList<>();
        boolean allStages = true;
        boolean allItems = true;
        for (RequirementResult.GroupResult group : dep.getGroups()) {
            for (RequirementResult.EntryResult e : group.getEntries()) {
                if (!types.contains(e.getType())) continue;
                entries.add(requirement(model, e));
                allStages &= "stage".equals(e.getType());
                allItems &= "item".equals(e.getType()) || "item_tag".equals(e.getType());
            }
        }
        if (entries.isEmpty()) return;
        SectionKind kind = allStages ? SectionKind.STAGES : allItems ? SectionKind.ITEMS : SectionKind.OTHER;
        blocks.add(new Section(Component.translatable(headerKey), kind, entries, true));
    }

    /**
     * One requirement, shown only as far as this view can vouch for it: a deposited requirement
     * has no status here, since without a pedestal the server reports it as untouched.
     */
    private static Entry requirement(StageGraphModel model, RequirementResult.EntryResult e) {
        RequirementDisplay.Kind kind = RequirementDisplay.kindOf(e.getType(), e.canDeposit());
        boolean met = e.isFulfilled();
        Boolean status = RequirementDisplay.showsStatus(kind) ? met : null;
        String amount = RequirementDisplay.showsAmount(kind) && !met ? e.getCurrent() + "/" + e.getRequired() : "";
        Component label = Component.literal(e.getDescription());
        if ("stage".equals(e.getType())) {
            StageGraphModel.Node target = findNode(model, e.getId());
            NodeState state = target != null ? target.state() : met ? NodeState.UNLOCKED : NodeState.LOCKED;
            return new Entry(label, e.getId(), target != null && target.individual(), state, status, amount,
                    ItemStack.EMPTY, 1);
        }
        // Away from any pedestal there is usually no choice yet, so the icon cycles through the tag.
        String tag = "item_tag".equals(e.getType()) && (e.getSettledId() == null || e.getSettledId().isEmpty())
                ? e.getId() : null;
        return new Entry(label, null, false, null, status, amount, iconFor(e), Math.max(1, e.getRequired()), tag);
    }

    private static StageGraphModel.Node findNode(StageGraphModel model, String stageId) {
        StageGraphModel.Node n = model.nodes().get(StageManager.graphKey(stageId, false));
        return n != null ? n : model.nodes().get(StageManager.graphKey(stageId, true));
    }

    private static ItemStack iconFor(RequirementResult.EntryResult e) {
        if ("item_tag".equals(e.getType())) {
            return ItemTagResolution.displayStack(e.getId(), e.getSettledId(), System.currentTimeMillis());
        }
        if (!"item".equals(e.getType())) return ItemStack.EMPTY;
        return stack(e.getId());
    }

    /** {@code BuiltInRegistries.ITEM.get} answers air for an unknown id, so emptiness is the guard. */
    private static ItemStack stack(String id) {
        if (id == null || id.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(rl));
        return s.isEmpty() ? ItemStack.EMPTY : s;
    }

    private static void addTriggers(List<Block> blocks, StageGraphModel.Node node) {
        StageEntry entry = node.individual()
                ? StageManager.getIndividualStages().get(node.stageId())
                : StageManager.getStages().get(node.stageId());
        if (entry == null || !entry.getMode().usesAutoTrigger()) return;
        AutoTrigger trigger = entry.getAutoTrigger();
        if (trigger == null || trigger.isEmpty()) return;

        List<Entry> entries = new ArrayList<>();
        String modeKey = trigger.resolvedMode() == CombineMode.ANY
                ? "editor.historystages.auto_trigger.combine.any"
                : "editor.historystages.auto_trigger.combine.all";
        entries.add(Entry.neutral(Component.translatable(modeKey)));
        for (TriggerCondition t : trigger.getTriggers()) {
            entries.add(Entry.neutral(Component.literal(TriggerLabels.typeLabel(t) + ": " + TriggerLabels.valueText(t))));
        }
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.triggers"),
                SectionKind.TEXT, entries, false));
    }

    /** Stages that list this one as a prerequisite, read straight off the model's edges. */
    private static void addUnlocks(List<Block> blocks, StageGraphModel model, StageGraphModel.Node node) {
        String key = StageManager.graphKey(node.stageId(), node.individual());
        List<Entry> entries = new ArrayList<>();
        for (StageGraphModel.Edge edge : model.edges()) {
            if (!edge.fromKey().equals(key)) continue;
            StageGraphModel.Node target = model.nodes().get(edge.toKey());
            if (target == null) continue;
            String label = target.label() == null || target.label().isEmpty() ? target.stageId() : target.label();
            // No met/open: an unlock is a consequence of this stage, not a requirement.
            entries.add(new Entry(Component.literal(label), target.stageId(), target.individual(),
                    target.state(), null, "", ItemStack.EMPTY, 1));
        }
        if (entries.isEmpty()) return;
        blocks.add(new Section(Component.translatable("editor.historystages.graph.section.unlocks"),
                SectionKind.STAGES, entries, false));
    }

    private static net.minecraft.network.chat.MutableComponent bullet(int indent) {
        return Component.literal(indent > 0 ? "   • " : " • ");
    }

    /**
     * A description is a lang key or literal text; literal text may carry {@code &} colour codes,
     * which is what the rich text editor behind this field writes.
     */
    private static Component describe(String raw) {
        return I18n.exists(raw) ? Component.translatable(raw) : Component.literal(raw.replace('&', '§'));
    }
}
