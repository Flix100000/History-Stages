package net.bananemdnsa.historystages.client.editor.graph.preview;

import net.bananemdnsa.historystages.client.editor.graph.GraphRenderer;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraPainter;
import net.bananemdnsa.historystages.client.editor.graph.node.EntityIcons;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapeGeometry;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapes;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** The preview of the node style editors: the sample map, and one stage per state side by side below. */
public final class StatesScene implements PreviewPane.Scene {

    /**
     * @param map      what the map is drawn from; its styles are the strip's as well
     * @param selected the state being edited
     *                 or null while the settings count for all of them
     * @param creature shows the edited stages with a creature instead of their item
     * @param subject  the one stage or preset being edited, or null for the style of all stages
     * @param mapNote  leaves out the strip and puts this text on the map instead; null for neither
     */
    public record Input(ViewScene.Input map, NodeState selected, boolean creature, boolean animations,
                        Subject subject, String mapNote) {}

    /**
     * One stage on the map wears the edited style, the ones around it keep theirs.
     *
     * @param id       shown as its name where the style asks for the id
     * @param icon     item id; like the id, the label and the creature null for the sample's own
     * @param creature entity type it is drawn with
     * @param others   the style of the stages around it
     */
    public record Subject(String id, String label, String icon, String creature, GraphStyleSource others) {}

    private static final int STRIP_MIN = 56;
    private static final int STRIP_MAX = 92;
    /** Below this the map would be too low to make anything out. */
    private static final int MAP_MIN = 50;
    private static final int NAME_H = 11;
    private static final int CAPTION_H = 11;
    private static final int CELL = 0xFF1A1A1A;
    private static final float SMALL = 0.75f;

    private final Function<Boolean, Input> input;
    private final ViewScene map = new ViewScene();
    private StageGraphModel model = SampleGraph.model();
    /** What {@link #model} was made for. */
    private String shownSubject = "";
    private final Map<String, ItemStack> items = new HashMap<>();
    private final Map<NodeState, int[]> cells = new EnumMap<>(NodeState.class);
    /** {x, y, w, h}, or null while there is no room for the map. */
    private int[] mapRect;

    /** @param input asked every frame; true for the saved state instead of the edited one */
    public StatesScene(Function<Boolean, Input> input) {
        this.input = input;
        map.showTooltips();
    }

    @Override
    public void render(GuiGraphics g, Font font, boolean saved, int x, int y, int w, int h,
                       int mouseX, int mouseY, float partialTick) {
        Input in = input.apply(saved);
        String edited = SampleGraph.stageIn(in.selected() == null ? NodeState.REACHABLE : in.selected());
        placeSubject(in.subject(), edited);
        map.pointAtStage(edited);
        if (in.mapNote() != null) {
            mapRect = new int[]{x, y, w, h};
            cells.clear();
            map.render(g, font, mapInput(in, edited), x, y, w, h, mouseX, mouseY, partialTick);
            renderNote(g, font, in.mapNote(), x, y, w, h);
            return;
        }
        int strip = Math.max(STRIP_MIN, Math.min(STRIP_MAX, h * 2 / 5));
        if (h - strip - 1 < MAP_MIN) strip = h;
        int stripY = y + h - strip;
        mapRect = strip == h ? null : new int[]{x, y, w, h - strip - 1};
        if (mapRect != null) {
            boolean over = mouseY < stripY;
            map.render(g, font, mapInput(in, edited), x, y, w, mapRect[3], over ? mouseX : -1, over ? mouseY : -1, partialTick);
            g.fill(x, stripY - 1, x + w, stripY, 0xFF3D3D3D);
        }
        cells.clear();
        NodeState[] states = NodeState.values();
        for (int i = 0; i < states.length; i++) {
            int x0 = x + w * i / states.length, x1 = x + w * (i + 1) / states.length;
            int[] cell = {x0, stripY, x1 - x0, strip};
            cells.put(states[i], cell);
            renderCell(g, font, in, states[i], cell, inside(cell, mouseX, mouseY));
        }
    }

    private void placeSubject(Subject subject, String key) {
        String wanted = subject == null ? "" : key + '|' + subject.label() + '|' + subject.icon();
        if (wanted.equals(shownSubject)) return;
        shownSubject = wanted;
        model = subject == null ? SampleGraph.model() : SampleGraph.model(key, subject.label(), subject.icon());
        map.setModel(model);
    }

    private ViewScene.Input mapInput(Input in, String edited) {
        Subject subject = in.subject();
        if (subject == null) return in.map();
        ViewScene.Input m = in.map();
        String editedId = model.nodes().get(edited).stageId();
        return new ViewScene.Input(m.look(), m.base(), m.title(), m.value(), new GraphStyleSource() {
            @Override
            public ResolvedStyle style(String stageId, boolean individual, NodeState state) {
                return (editedId.equals(stageId) ? m.styles() : subject.others()).style(stageId, individual, state);
            }

            @Override
            public String creature(String stageId, boolean individual) {
                return editedId.equals(stageId) ? creatureOf(in) : subject.others().creature(stageId, individual);
            }
        }, m.linesOnly(), m.markStage());
    }

    /** The creature the edited stages are drawn with, or null for their item. */
    private static String creatureOf(Input in) {
        // Without a world there is nothing to create one in.
        if (Minecraft.getInstance().level == null) return null;
        if (in.subject() != null && in.subject().creature() != null) return in.subject().creature();
        return in.creature() ? SampleGraph.CREATURE : null;
    }

    /** Over the lower edge of the map. */
    private static void renderNote(GuiGraphics g, Font font, String note, int x, int y, int w, int h) {
        List<FormattedCharSequence> lines = font.split(Component.literal(note), w - 8);
        int lineY = y + h - 3 - lines.size() * 10;
        if (lineY < y + h / 2) return;
        g.enableScissor(x, y, x + w, y + h);
        g.pose().pushPose();
        // The stages' icons lie higher than plain drawing.
        g.pose().translate(0, 0, 300);
        g.fill(x, lineY - 3, x + w, y + h, 0xC0000000);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x + 4, lineY, 0xFFBBBBBB, false);
            lineY += 10;
        }
        g.pose().popPose();
        g.disableScissor();
    }

    private void renderCell(GuiGraphics g, Font font, Input in, NodeState state, int[] cell, boolean hovered) {
        int x = cell[0], y = cell[1], w = cell[2], h = cell[3];
        boolean selected = state == in.selected();
        ResolvedStyle style = in.map().styles().style("", false, state);
        ResolvedStyle.Extras extras = style.extras();
        int cx = x + w / 2, cy = y + NAME_H + (h - NAME_H - CAPTION_H) / 2;
        // As on the map at its normal zoom, and smaller only where the cell has no room for that.
        int room = Math.max(3, Math.min(w / 2 - 5, (h - NAME_H - CAPTION_H) / 2 - 2));
        int r = Math.min(room, Math.max(3, Math.round(GraphRenderer.BASE_NODE_RADIUS * (float) style.size())));

        // An aura may be several times as wide as its stage.
        g.enableScissor(x, y, x + w, y + h);
        g.fill(x, y, x + w, y + h, CELL);
        if (selected || hovered) g.fill(x, y, x + w, y + h, selected ? 0x20FFCC00 : 0x14FFFFFF);
        AuraPainter.draw(g, extras, cx, cy, r, net.minecraft.Util.getMillis(), in.animations());
        NodeShapes.draw(g, style.shape(), cx, cy, r, style.fillArgb(), style.border(), Math.max(0, style.borderWidth()));
        if (style.checkmark()) NodeShapes.statusBadge(g, state, cx, cy, r, style.border());
        renderIcon(g, in, state, extras, cx, cy, NodeShapeGeometry.iconSide(r, extras.iconSize()));

        g.pose().pushPose();
        // A large icon reaches over the texts.
        g.pose().translate(0, 0, 300);
        String name = Component.translatable("editor.historystages.config.graph.style.state."
                + state.name().toLowerCase(Locale.ROOT)).getString();
        text(g, font, name, cx, y + 3, w - 4, SMALL, selected ? 0xFFFFCC00 : 0xFF999999);
        String caption = caption(in, style, state);
        if (caption != null) {
            int own = in.map().look().labelColor();
            text(g, font, caption, cx, y + h - CAPTION_H, w - 4, 1f, 0xFF000000 | (own >= 0 ? own : style.labelColor()));
        }
        if (selected) g.fill(x, y + h - 2, x + w, y + h, 0xFFFFCC00);
        g.pose().popPose();
        g.disableScissor();
    }

    private void renderIcon(GuiGraphics g, Input in, NodeState state, ResolvedStyle.Extras extras,
                            int cx, int cy, float side) {
        if (side < 6f) return;
        String creature = creatureOf(in);
        if (creature != null && EntityIcons.render(g, creature, cx, cy, side, extras)) return;
        String icon = in.subject() != null && in.subject().icon() != null ? in.subject().icon()
                : model.nodes().get(SampleGraph.stageIn(state)).icon();
        ItemStack stack = items.computeIfAbsent(icon, StatesScene::itemOf);
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(cx - side / 2f, cy - side / 2f, 0);
        g.pose().scale(side / 16f, side / 16f, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private static ItemStack itemOf(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(rl));
    }

    private String caption(Input in, ResolvedStyle style, NodeState state) {
        Subject subject = in.subject();
        return switch (style.label()) {
            case "NONE" -> null;
            case "ID" -> subject != null && subject.id() != null ? subject.id() : Component.translatable("editor.historystages.config.graph.style.sample_id").getString();
            default -> subject != null && subject.label() != null ? subject.label() : model.nodes().get(SampleGraph.stageIn(state)).label();
        };
    }

    /** Centred on {@code cx}, and shrunk where it is too wide. */
    private static void text(GuiGraphics g, Font font, String text, int cx, int y, int maxW, float scale, int color) {
        float s = Math.min(scale, maxW / (float) Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, text, -font.width(text) / 2, 0, color, false);
        g.pose().popPose();
    }

    private static boolean inside(int[] r, double mx, double my) {
        return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    // --- For the pane --------------------------------------------------------------------------

    /** A state in lower case; {@code all} for the whole strip, {@code background} for the map. */
    @Override
    public List<int[]> partRects(String part) {
        if ("background".equals(part)) return mapRect == null ? List.of() : List.of(mapRect);
        List<int[]> out = new ArrayList<>();
        cells.forEach((state, cell) -> {
            if ("all".equals(part) || state.name().equalsIgnoreCase(part)) out.add(cell);
        });
        return out;
    }

    /** The state under the point, in lower case. */
    @Override
    public String partAt(double mx, double my) {
        NodeState state = mapRect != null && inside(mapRect, mx, my) ? map.stateAt(mx, my) : null;
        for (Map.Entry<NodeState, int[]> e : cells.entrySet()) if (inside(e.getValue(), mx, my)) state = e.getKey();
        return state == null ? null : state.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public int[] pointAt() {
        return mapRect == null ? null : map.pointAt();
    }

    @Override
    public void pan(double dx, double dy) {
        map.pan(dx, dy);
    }

    @Override
    public void settle() {
        map.settle();
    }

    @Override
    public void zoom(double mx, double my, double notches) {
        if (mapRect != null && inside(mapRect, mx, my)) map.zoom(mx, my, notches);
    }

    @Override
    public void fit() {
        map.fit();
    }
}
