package net.bananemdnsa.historystages;

import net.minecraftforge.common.ForgeConfigSpec;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookSchema;
import org.apache.commons.lang3.tuple.Pair;

import java.util.Arrays;
import java.util.List;

/**
 * {@code graph.toml} — everything the Stage Graph looks like and reveals. Server-owned and
 * synced, like the gameplay config.
 *
 * <p>Its own spec rather than another block in {@link Config.Gameplay} because it has close to two hundred keys;
 * folded into the common file they would drown the settings around them, and the
 * generic sync in {@code SyncGraphConfigPacket} only works on a spec that contains nothing else.
 */
public class GraphConfig {

    public enum NodeShape { RECT, ROUNDED, CIRCLE, DIAMOND, HEXAGON, OCTAGON, PENTAGON, SHIELD, STAR, NONE }

    public enum LabelMode { NONE, ID, DISPLAY_NAME }

    public enum EdgeRouting { STRAIGHT, ORTHOGONAL, CURVED, ORTHOGONAL_ROUNDED, METRO }

    public enum EdgeStyle { SOLID, DASHED }

    public enum CanvasBackground { GRID, SOLID, TEXTURE, IMAGE }
    public enum BackgroundFit { STRETCH, COVER }

    /** What the player view reveals. Carried over unchanged from the old {@code [graph]} block. */
    public enum GraphVisibility { ALL, PROGRESSIVE, PROGRESSIVE_STRICT, UNLOCKED_ONLY }

    /** One node appearance block; six of these exist (3 states x 2 stage collections). */
    public static class StyleBlock {
        public final ForgeConfigSpec.EnumValue<NodeShape> shape;
        public final ForgeConfigSpec.DoubleValue size;
        public final ForgeConfigSpec.IntValue cornerRadius;
        public final ForgeConfigSpec.ConfigValue<String> border;
        public final ForgeConfigSpec.IntValue borderWidth;
        public final ForgeConfigSpec.ConfigValue<String> fill;
        public final ForgeConfigSpec.DoubleValue fillOpacity;
        public final ForgeConfigSpec.EnumValue<LabelMode> label;
        public final ForgeConfigSpec.ConfigValue<String> labelColor;
        public final ForgeConfigSpec.BooleanValue checkmark;
        public final ForgeConfigSpec.DoubleValue iconSize;
        public final ForgeConfigSpec.ConfigValue<String> aura;
        public final ForgeConfigSpec.DoubleValue auraSize;
        public final ForgeConfigSpec.DoubleValue auraOpacity;
        public final ForgeConfigSpec.BooleanValue auraSpin;
        public final ForgeConfigSpec.BooleanValue auraPulse;
        public final ForgeConfigSpec.ConfigValue<String> tooltipBorder;
        public final ForgeConfigSpec.DoubleValue entityYaw;
        public final ForgeConfigSpec.DoubleValue entityPitch;
        public final ForgeConfigSpec.DoubleValue entityZoom;
        public final ForgeConfigSpec.BooleanValue entityAlive;

        StyleBlock(ForgeConfigSpec.Builder builder, NodeShape defShape, String defBorder,
                   String defFill, boolean defCheckmark) {
            shape = builder.comment("Node outline: RECT, ROUNDED, CIRCLE, DIAMOND, HEXAGON, OCTAGON, PENTAGON, SHIELD, STAR, or NONE (icon only).")
                    .defineEnum("shape", defShape);
            size = builder.comment("Scale relative to the base node size.")
                    .defineInRange("size", 1.0, 0.25, 4.0);
            cornerRadius = builder.comment("Corner radius in pixels.",
                            "Currently has NO effect: the ROUNDED shape is drawn from a texture",
                            "generated once at a fixed relative radius, so the corners cannot",
                            "change per node. Kept so existing files keep loading.")
                    .defineInRange("cornerRadius", 4, 0, 16);
            border = builder.comment("Border colour, #RRGGBB.")
                    .define("border", defBorder);
            borderWidth = builder.comment("Border thickness in pixels.")
                    .defineInRange("borderWidth", 2, 0, 6);
            fill = builder.comment("Fill colour, #RRGGBB.")
                    .define("fill", defFill);
            fillOpacity = builder.comment("Fill opacity, 0.0 = transparent, 1.0 = solid.")
                    .defineInRange("fillOpacity", 0.35, 0.0, 1.0);
            label = builder.comment("Text under the node: NONE, ID or DISPLAY_NAME.")
                    .defineEnum("label", LabelMode.DISPLAY_NAME);
            labelColor = builder.comment("Label colour, #RRGGBB.")
                    .define("labelColor", "#DDDDDD");
            checkmark = builder.comment("Draw the status badge on the node? A tick on unlocked stages,",
                            "a red no-entry sign on stages blocked by their logic.")
                    .define("checkmark", defCheckmark);
            iconSize = builder.comment("Icon scale (item or creature), separate from the node size.")
                    .defineInRange("iconSize", 1.0, 0.5, 4.0);
            aura = builder.comment("Texture drawn behind the node, e.g. historystages:textures/graph/aura/fire.png. Empty = none.")
                    .define("aura", "");
            auraSize = builder.comment("Aura width as a multiple of the node diameter.")
                    .defineInRange("auraSize", 2.0, 0.5, 6.0);
            auraOpacity = builder.comment("Aura opacity, 0.0 = invisible, 1.0 = as painted.")
                    .defineInRange("auraOpacity", 1.0, 0.0, 1.0);
            auraSpin = builder.comment("Turn the aura slowly?")
                    .define("auraSpin", false);
            auraPulse = builder.comment("Let the aura grow and shrink a little?")
                    .define("auraPulse", false);
            tooltipBorder = builder.comment("Frame colour of the player tooltip, #RRGGBB. Empty = the look's own frame.")
                    .define("tooltipBorder", "");
            entityYaw = builder.comment("Creature icon: turn in degrees.")
                    .defineInRange("entityYaw", 30.0, -180.0, 180.0);
            entityPitch = builder.comment("Creature icon: tilt in degrees.")
                    .defineInRange("entityPitch", 0.0, -45.0, 45.0);
            entityZoom = builder.comment("Creature icon: zoom on top of the fitted size.")
                    .defineInRange("entityZoom", 1.0, 0.25, 10.0);
            entityAlive = builder.comment("Creature icon: play its idle animation?")
                    .define("entityAlive", false);
        }
    }

    public static class Graph {

        // [general]
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.ConfigValue<String> title;
        public final ForgeConfigSpec.BooleanValue showSidebar;
        public final ForgeConfigSpec.BooleanValue sidebarOpen;
        public final ForgeConfigSpec.BooleanValue showLegend;
        public final ForgeConfigSpec.BooleanValue legendOpen;

        // [canvas]
        public final ForgeConfigSpec.EnumValue<CanvasBackground> background;
        public final ForgeConfigSpec.ConfigValue<String> backgroundTexture;
        public final ForgeConfigSpec.ConfigValue<String> backgroundColor;
        public final ForgeConfigSpec.EnumValue<BackgroundFit> backgroundFit;
        public final ForgeConfigSpec.IntValue backgroundTileSize;
        public final ForgeConfigSpec.BooleanValue imageGrid;
        public final ForgeConfigSpec.IntValue gridSize;
        public final ForgeConfigSpec.DoubleValue startZoom;
        public final ForgeConfigSpec.DoubleValue minZoom;
        public final ForgeConfigSpec.DoubleValue maxZoom;
        public final ForgeConfigSpec.BooleanValue fitOnOpen;
        public final ForgeConfigSpec.BooleanValue animations;
        public final ForgeConfigSpec.BooleanValue pulseReachable;

        // [visibility]
        public final ForgeConfigSpec.EnumValue<GraphVisibility> visibilityMode;
        public final ForgeConfigSpec.BooleanValue respectHiddenDisplay;
        public final ForgeConfigSpec.BooleanValue showIndividualStages;

        // [panel]
        public final ForgeConfigSpec.BooleanValue showStageDeps;
        public final ForgeConfigSpec.BooleanValue showItems;
        public final ForgeConfigSpec.BooleanValue showXp;
        public final ForgeConfigSpec.BooleanValue showAdvancements;
        public final ForgeConfigSpec.BooleanValue showKills;
        public final ForgeConfigSpec.BooleanValue showStats;
        public final ForgeConfigSpec.BooleanValue showScoreboard;
        public final ForgeConfigSpec.BooleanValue showTriggers;
        public final ForgeConfigSpec.BooleanValue showUnlocks;
        public final ForgeConfigSpec.BooleanValue showDescription;
        public final ForgeConfigSpec.BooleanValue showBlockedReason;

        // [edges]
        public final ForgeConfigSpec.ConfigValue<String> edgeColorMet;
        public final ForgeConfigSpec.ConfigValue<String> edgeColorOpen;
        public final ForgeConfigSpec.ConfigValue<String> edgeColorNext;
        public final ForgeConfigSpec.IntValue edgeWidth;
        public final ForgeConfigSpec.EnumValue<EdgeStyle> edgeStyleMet;
        public final ForgeConfigSpec.EnumValue<EdgeStyle> edgeStyleOpen;
        public final ForgeConfigSpec.EnumValue<EdgeRouting> edgeRouting;
        public final ForgeConfigSpec.BooleanValue edgeArrowheads;
        public final ForgeConfigSpec.EnumValue<EdgeStyle> orGroupStyle;

        // [style.<collection>.<state>]
        public final StyleBlock globalUnlocked;
        public final StyleBlock globalReachable;
        public final StyleBlock globalLocked;
        public final StyleBlock globalBlocked;
        public final StyleBlock individualUnlocked;
        public final StyleBlock individualReachable;
        public final StyleBlock individualLocked;
        public final StyleBlock individualBlocked;

        Graph(ForgeConfigSpec.Builder builder) {
            builder.comment(
                    "Stage Graph — the progression map players open from the pause screen and",
                    "admins open from the in-game editor.",
                    "The [visibility] section affects ONLY the player view; the editor view always",
                    "shows everything. Everything else applies to both."
            ).push("general");

            enabled = builder
                    .comment("Show the 'Stage Graph' button in the pause screen for players?",
                            "Off by default: the graph reveals how the pack is structured, so a pack",
                            "author should switch it on deliberately rather than find it already there.",
                            "Turning it off only removes the player button — admins can always reach the",
                            "graph through the in-game editor or with '/history graph'. [Default: false]")
                    .define("enabled", false);
            title = builder
                    .comment("Screen title. Either literal text or a translation key.",
                            "Literal text may carry & colour codes, e.g. &6Progression.")
                    .define("title", "graph.historystages.title");
            showSidebar = builder
                    .comment("Show the searchable stage list on the left? [Default: true]")
                    .define("showSidebar", true);
            sidebarOpen = builder
                    .comment("Start with the sidebar expanded rather than collapsed to its rail? [Default: true]")
                    .define("sidebarOpen", true);
            showLegend = builder.comment("Show the legend? [Default: true]").define("showLegend", true);
            legendOpen = builder.comment("Start with the legend expanded? [Default: false]")
                    .define("legendOpen", false);
            builder.pop();

            builder.comment("Canvas behaviour and background.").push("canvas");
            background = builder.comment("GRID, SOLID, TEXTURE (tiled, moves with the map) or IMAGE (one picture, stays still).")
                    .defineEnum("background", CanvasBackground.GRID);
            backgroundTexture = builder
                    .comment("Texture tiled behind the graph when background = TEXTURE.",
                            "A full texture path, e.g. minecraft:textures/block/polished_andesite.png.",
                            "Blank, unparseable or missing falls back to the plain colour, so a typo",
                            "leaves a readable canvas rather than a missing-texture chequerboard.")
                    .define("backgroundTexture", net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground.DEFAULT_TEXTURE);
            backgroundColor = builder
                    .comment("Base colour of the canvas, #RRGGBB. Shows under the grid, on its own",
                            "for SOLID, and wherever a texture is missing. [Default: #17171A]")
                    .define("backgroundColor", "#17171A");
            backgroundFit = builder
                    .comment("How an IMAGE background fills the canvas: STRETCH to the whole area, or COVER",
                            "it keeping the picture's proportions and cropping the overhang. [Default: COVER]")
                    .defineEnum("backgroundFit", BackgroundFit.COVER);
            backgroundTileSize = builder
                    .comment("Size of one TEXTURE tile in pixels at zoom 1.0; 0 = the grid cell size. [Default: 0]")
                    .defineInRange("backgroundTileSize", 0, 0, 512);
            imageGrid = builder.comment("Draw the grid over an IMAGE background? [Default: false]")
                    .define("imageGrid", false);
            gridSize = builder.comment("Pixels per grid cell at zoom 1.0.")
                    .defineInRange("gridSize", 48, 16, 160);
            startZoom = builder.defineInRange("startZoom", 1.0, 0.1, 4.0);
            minZoom = builder.defineInRange("minZoom", 0.3, 0.05, 1.0);
            maxZoom = builder.defineInRange("maxZoom", 2.5, 1.0, 8.0);
            fitOnOpen = builder
                    .comment("Player view only: fit the viewport to the visible nodes on open.",
                            "Keep this on — filtered-out stages leave gaps in the map, and without",
                            "fitting a fresh world opens on empty space. [Default: true]")
                    .define("fitOnOpen", true);
            animations = builder.comment("Play hover, open and drop animations? [Default: true]")
                    .define("animations", true);
            pulseReachable = builder.comment("Let reachable stages breathe: their border brightens and fades.",
                            "Off while animations is off. [Default: true]")
                    .define("pulseReachable", true);
            builder.pop();

            builder.comment("How much of the map the PLAYER view reveals. The editor ignores this.")
                    .push("visibility");
            visibilityMode = builder
                    .comment("ALL                = every stage, including standalone ones.",
                            "PROGRESSIVE        = unlocked stages plus their direct neighbours, and everything currently researchable.",
                            "PROGRESSIVE_STRICT = the same, minus the researchable stages that hang off nothing the player owns",
                            "                     (free-standing roots, and stages that only ask for items or XP).",
                            "UNLOCKED_ONLY      = only stages the player has already unlocked.",
                            "A stage removed by this filter takes its edges with it — no placeholder node.")
                    .defineEnum("mode", GraphVisibility.PROGRESSIVE);
            respectHiddenDisplay = builder
                    .comment("Mask the NAME of stages that carry a 'hidden_display' config?",
                            "This is not the same as the filter above: such a stage is still drawn and",
                            "still connected, it just shows as '???'. [Default: true]")
                    .define("respectHiddenDisplay", true);
            showIndividualStages = builder
                    .comment("Show individual (per-player) stages in the graph? [Default: true]")
                    .define("showIndividualStages", true);
            builder.pop();

            builder.comment("Which sections the detail panel on the right shows.").push("panel");
            showStageDeps = builder.define("showStageDeps", true);
            showItems = builder.define("showItems", true);
            showXp = builder.define("showXp", true);
            showAdvancements = builder.define("showAdvancements", true);
            showKills = builder.define("showKills", true);
            showStats = builder.define("showStats", true);
            showScoreboard = builder.define("showScoreboard", true);
            showTriggers = builder
                    .comment("Show auto-unlock triggers for AUTO/TEMPORARY stages? These reveal the",
                            "condition that unlocks a stage. [Default: true]")
                    .define("showTriggers", true);
            showUnlocks = builder.comment("Show the 'unlocks' list — what this stage leads to?")
                    .define("showUnlocks", true);
            showDescription = builder.comment("Show the per-stage info text from graph_stages.json?")
                    .define("showDescription", true);
            showBlockedReason = builder.comment("Show why a blocked stage is blocked ('Blocked while ...')?",
                            "Under blockedDisplay = PLAIN in visual.toml only the heading shows. [Default: true]")
                    .define("showBlockedReason", true);
            builder.pop();

            builder.comment("Dependency lines.").push("edges");
            edgeColorMet = builder.comment("Colour of a satisfied dependency, #RRGGBB.")
                    .define("colorMet", "#88BB88");
            edgeColorOpen = builder.comment("Colour of an open dependency, #RRGGBB. Kept dim, so the lines",
                            "that matter right now stand out from everything further ahead.")
                    .define("colorOpen", "#666666");
            edgeColorNext = builder.comment("Colour of a met dependency that leads to a stage the player can",
                            "research now: the next step. Drawn one pixel wider. #RRGGBB.")
                    .define("colorNext", "#ECECEC");
            edgeWidth = builder.defineInRange("width", 2, 1, 6);
            edgeStyleMet = builder
                    .comment("Line style for a satisfied AND dependency.")
                    .defineEnum("styleMet", EdgeStyle.SOLID);
            edgeStyleOpen = builder
                    .comment("Line style for an unsatisfied AND dependency.",
                            "Solid by default so the two visual axes stay separate: the LINE STYLE",
                            "says AND vs OR, the COLOUR says satisfied vs open. Setting this to",
                            "DASHED makes an open AND dependency look like an OR one — the graph",
                            "compensates by drawing OR groups with a finer dotted pattern, but the",
                            "distinction is much weaker.")
                    .defineEnum("styleOpen", EdgeStyle.SOLID);
            edgeRouting = builder.comment("STRAIGHT, ORTHOGONAL, ORTHOGONAL_ROUNDED (right angles with rounded",
                            "elbows), METRO (horizontal with 45 degree transitions) or CURVED.")
                    .defineEnum("routing", EdgeRouting.ORTHOGONAL_ROUNDED);
            edgeArrowheads = builder.define("arrowheads", true);
            orGroupStyle = builder
                    .comment("Line style for dependencies inside an OR group.",
                            "Dashed by default, against solid AND dependencies — that is the whole",
                            "signal for 'one of these is enough'.")
                    .defineEnum("orGroupStyle", EdgeStyle.DASHED);
            builder.pop();

            builder.comment("Node appearance, per lock state and per stage collection.",
                            "A stage may override any of these individually in",
                            "settings/graph_stages.json.",
                            "",
                            "The status badge (checkmark) is on for UNLOCKED and BLOCKED only. A tick",
                            "means 'you have this'; putting one on a reachable stage claims something is",
                            "done when it is merely available next. On a blocked stage the badge is a",
                            "no-entry sign instead, which says why it cannot be researched.")
                    .push("style");

            builder.push("global");
            globalUnlocked = styleBlock(builder, "unlocked", NodeShape.ROUNDED, "#44CC99", "#2E8B62", true);
            globalReachable = styleBlock(builder, "reachable", NodeShape.ROUNDED, "#DDBB44", "#8A7220", false);
            globalLocked = styleBlock(builder, "locked", NodeShape.ROUNDED, "#555555", "#787878", false);
            globalBlocked = styleBlock(builder, "blocked", NodeShape.ROUNDED, "#CC4444", "#5A1E1E", true);
            builder.pop();

            builder.push("individual");
            individualUnlocked = styleBlock(builder, "unlocked", NodeShape.DIAMOND, "#44CC99", "#2E8B62", true);
            individualReachable = styleBlock(builder, "reachable", NodeShape.DIAMOND, "#DDBB44", "#8A7220", false);
            individualLocked = styleBlock(builder, "locked", NodeShape.DIAMOND, "#555555", "#787878", false);
            individualBlocked = styleBlock(builder, "blocked", NodeShape.DIAMOND, "#CC4444", "#5A1E1E", true);
            builder.pop();

            builder.pop(); // style

            builder.comment("How the graph screen and the stage window look. Edited with the three",
                            "look editors (Config > Graph). In [look.view] and [look.window] an empty",
                            "colour or INHERIT means: use the value from [look.base].").push("look");
            lookTable(builder, "base", LookSchema.BASE);
            lookTable(builder, "view", LookSchema.VIEW);
            lookTable(builder, "window", LookSchema.WINDOW);
            builder.pop(); // look
        }

        /**
         * Declared from {@link LookSchema} rather than key by key: the resolver and the editors read
         * the same table, so the three can never disagree about a default. Values are read back
         * through {@code GraphConfigCodec.collect()} and {@code LookResolver}, so no field is kept.
         */
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void lookTable(ForgeConfigSpec.Builder builder, String name, List<LookSchema.Key> keys) {
            builder.push(name);
            for (LookSchema.Key k : keys) {
                switch (k.kind()) {
                    case COLOR, TEXTURE -> builder.define(k.leaf(), k.def());
                    case INT -> builder.defineInRange(k.leaf(), Integer.parseInt(k.def()), k.min(), k.max());
                    case BOOL -> builder.define(k.leaf(), Boolean.parseBoolean(k.def()));
                    case ENUM -> {
                        Class type = k.enumType();
                        Enum def = Enum.valueOf(type, k.def());
                        // INHERIT only means something where there is a base to inherit from.
                        List acceptable = Arrays.stream((Enum[]) type.getEnumConstants())
                                .filter(c -> k.baseBacked() || !Look.INHERIT.equals(c.name()))
                                .toList();
                        builder.defineEnum(k.leaf(), def, acceptable);
                    }
                }
            }
            builder.pop();
        }

        private static StyleBlock styleBlock(ForgeConfigSpec.Builder builder, String state,
                                             NodeShape shape, String border, String fill,
                                             boolean checkmark) {
            builder.push(state);
            StyleBlock block = new StyleBlock(builder, shape, border, fill, checkmark);
            builder.pop();
            return block;
        }
    }

    public static final ForgeConfigSpec GRAPH_SPEC;
    public static final Graph GRAPH;

    static {
        final Pair<Graph, ForgeConfigSpec> pair = new ForgeConfigSpec.Builder().configure(Graph::new);
        GRAPH = pair.getLeft();
        GRAPH_SPEC = pair.getRight();
    }
}
