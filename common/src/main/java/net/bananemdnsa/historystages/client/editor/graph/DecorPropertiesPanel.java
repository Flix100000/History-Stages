package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.api.editor.widget.NumberStepper;
import net.bananemdnsa.historystages.api.editor.widget.SegmentBar;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorValidator;
import net.bananemdnsa.historystages.data.graph.decor.DecorVisibility;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The fixed panel on the left of the decoration mode: what the selected object is made of,
 * where it sits in the layers, what it is pinned to and when players see it, plus the list of
 * objects whose stage is gone. Position and size are edited on the map, with the mouse or the
 * arrow keys, so the panel only carries what the map cannot show.
 *
 * <p>The controls are rebuilt whenever the selected object changes, so they always start from
 * the stored values and never hold an edit of their own.
 */
public final class DecorPropertiesPanel {

    public static final int WIDTH = 180;

    private static final int PAD = 6;
    private static final int ROW_H = 18;
    private static final int SECTION_H = 14;
    /** Edge and rule colours of the stage sidebar, so the two read as one family. */
    private static final int EDGE = 0x33FFFFFF;
    private static final int SEPARATOR = 0x22FFFFFF;
    private static final int SECTION = 0;
    private static final int ORPHAN = 0xFFE0B070;

    private sealed interface Control permits Button, Stepper, Segment, Section, Note {}

    private record Button(String label, StyledButton button, int swatch, String full) implements Control {}

    private record Stepper(String label, NumberStepper stepper, String unit) implements Control {}

    private record Segment(String label, List<String> options, int selected, IntConsumer onPick,
                           SegmentBar.State state) implements Control {}

    private record Section(String text, int color) implements Control {}

    private record Note(String text) implements Control {}

    private final DecorEditor editor;
    private int x, y, w, h;
    private Font font;

    private final List<Control> controls = new ArrayList<>();
    private final List<int[]> placed = new ArrayList<>();
    private DecorObject builtFor;
    private int scroll;
    private int maxScroll;
    private int builtOrphans = -1;
    private final List<StyledButton> orphanButtons = new ArrayList<>();

    public DecorPropertiesPanel(DecorEditor editor) {
        this.editor = editor;
    }

    public void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // --- building ----------------------------------------------------------------------------

    private void rebuildIfStale() {
        DecorObject sel = editor.selected();
        List<DecorObject> orphans = editor.orphans();
        if (sel == builtFor && sel != null && orphans.size() == builtOrphans) return;
        if (sel == null && builtFor == null && orphans.size() == builtOrphans && !controls.isEmpty()) return;
        if (sel == null || builtFor == null || !sel.id().equals(builtFor.id())) scroll = 0;
        builtFor = sel;
        builtOrphans = orphans.size();
        controls.clear();
        orphanButtons.clear();
        if (sel == null) {
            controls.add(new Section(t("panel.title"), SECTION));
            controls.add(new Note(t("panel.empty")));
            controls.add(new Note(t("panel.empty.hint")));
        } else {
            build(sel);
        }
        if (!orphans.isEmpty()) {
            controls.add(new Section(Component.translatable("editor.historystages.graph.decor.orphans", orphans.size()).getString(), ORPHAN));
            for (DecorObject o : orphans) {
                controls.add(new Note(o.id() + " \u2192 " + o.pin()));
                StyledButton unpin = StyledButton.of(Component.translatable("editor.historystages.graph.decor.orphan.unpin"),
                        b -> editor.unpin(o), 0, 0, 60, 14);
                StyledButton drop = StyledButton.of(Component.translatable("editor.historystages.graph.decor.delete"),
                        b -> editor.delete(o.id()), 0, 0, 60, 14);
                controls.add(new Button("", unpin, -1, unpin.getMessage().getString()));
                controls.add(new Button("", drop, -1, drop.getMessage().getString()));
            }
        }
    }

    private void build(DecorObject o) {
        // Every control changes the object as it is by then: one click can first commit a typed
        // number and then its own change, and the second must not put back what the first replaced.
        String id = o.id();
        controls.add(new Section(t("kind." + o.kind().name().toLowerCase(java.util.Locale.ROOT)) + " \u00b7 " + o.id(), SECTION));
        switch (o.kind()) {
            case IMAGE -> controls.add(button(t("row.texture"), shortPath(o.texture()), -1, () -> editor.editMain(o)));
            case TEXT -> {
                controls.add(button(t("row.text"), t("row.text.edit"), -1, () -> editor.editMain(o)));
                controls.add(colour(t("row.text_color"), o.textColor(), DecorObject.DEFAULT_TEXT_COLOR,
                        c -> editor.edit(id, cur -> cur.withColors(c, cur.frameColor(), cur.backColor(), cur.backOpacity()))));
                controls.add(colour(t("row.frame_color"), o.frameColor(), "",
                        c -> editor.edit(id, cur -> cur.withColors(cur.textColor(), c, cur.backColor(), cur.backOpacity()))));
                if (!o.frameColor().isEmpty()) {
                    // The colour dialog can only hand back a colour, never "none".
                    controls.add(button("", t("frame.remove"), -1, () -> editor.edit(id,
                            cur -> cur.withColors(cur.textColor(), "", cur.backColor(), cur.backOpacity()))));
                }
                controls.add(colour(t("row.back_color"), o.backColor(), DecorObject.DEFAULT_BACK_COLOR,
                        c -> editor.edit(id, cur -> cur.withColors(cur.textColor(), cur.frameColor(), c, cur.backOpacity()))));
                controls.add(stepper(t("row.back_opacity"), 0, 100, 10, (int) Math.round(o.backOpacity() * 100), "%",
                        v -> editor.edit(id, cur -> cur.withColors(cur.textColor(), cur.frameColor(), cur.backColor(), v / 100.0))));
                controls.add(stepper(t("row.padding"), 0, DecorValidator.MAX_PADDING, 1, o.padding(), "",
                        v -> editor.edit(id, cur -> cur.withPadding(v))));
            }
            case ITEM -> controls.add(button(t("row.item"), itemName(o.iconId()), -1, () -> editor.editMain(o)));
            case ENTITY -> controls.add(button(t("row.creature"), creatureName(o.iconId()), -1, () -> editor.editMain(o)));
        }
        controls.add(new Section(t("panel.place"), SECTION));
        controls.add(stepper(t("row.rotation"), 0, 359, 15, (int) Math.round(o.rotation()) % 360, "\u00b0",
                v -> editor.edit(id, cur -> cur.withRotation(v))));
        controls.add(stepper(t("row.opacity"), 0, 100, 10, (int) Math.round(o.opacity() * 100), "%",
                v -> editor.edit(id, cur -> cur.withOpacity(v / 100.0))));
        controls.add(new Segment(t("row.layer"), List.of(t("layer.below"), t("layer.above")),
                o.layer() == DecorObject.Layer.BELOW_LINES ? 0 : 1,
                i -> editor.edit(id, cur -> cur.withLayer(i == 0 ? DecorObject.Layer.BELOW_LINES : DecorObject.Layer.ABOVE_LINES)),
                new SegmentBar.State()));
        controls.add(button(t("row.pin"), o.pin() == null ? t("pin.none") : editor.stageLabel(o.pin()), -1,
                () -> {
                    if (o.pin() == null) editor.startPick(DecorEditor.PickTarget.PIN);
                    else editor.unpin(o);
                }));
        controls.add(new Section(t("panel.visible"), SECTION));
        DecorVisibility v = o.visibility();
        int sel = switch (v.type()) {
            case ALWAYS -> 0;
            case FROM -> 1;
            case UNTIL -> 2;
        };
        controls.add(new Segment(t("row.visible"), List.of(t("visible.always"), t("visible.from"), t("visible.until")), sel,
                i -> {
                    if (i == 0) {
                        editor.edit(id, cur -> cur.withVisibility(DecorVisibility.ALWAYS));
                    } else if (v.stage() == null) {
                        // No stage yet: the choice waits for a stage to be clicked on the map.
                        editor.startConditionPick(i == 1 ? DecorVisibility.Type.FROM : DecorVisibility.Type.UNTIL);
                    } else {
                        editor.edit(id, cur -> cur.withVisibility(new DecorVisibility(
                                i == 1 ? DecorVisibility.Type.FROM : DecorVisibility.Type.UNTIL, v.stage())));
                    }
                }, new SegmentBar.State()));
        if (v.type() != DecorVisibility.Type.ALWAYS) {
            controls.add(button(t("row.stage"), editor.stageLabel(v.stage()), -1,
                    () -> editor.startConditionPick(v.type())));
        }
    }

    private Button button(String label, String value, int swatch, Runnable onPress) {
        return new Button(label, StyledButton.of(Component.literal(value), b -> onPress.run(), 0, 0, 10, 14), swatch, value);
    }

    private Button colour(String label, String hex, String def, java.util.function.Consumer<String> onPick) {
        int rgb = GraphColors.parse(hex, -1);
        String shown = rgb < 0 ? t("frame.none") : hex;
        return new Button(label, StyledButton.of(Component.literal(shown),
                b -> editor.host().openColorDialog(Component.literal(label), hex, def, onPick), 0, 0, 10, 14), rgb, shown);
    }

    private static Stepper stepper(String label, int min, int max, int step, int value, String unit, IntConsumer onChange) {
        return new Stepper(label, new NumberStepper(min, max, step, value, onChange), unit);
    }

    /** The name a player knows, not the registry id; the id when the item is gone. */
    private static String itemName(String id) {
        net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
        if (rl == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl)) return id;
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl).getDescription().getString();
    }

    private static String creatureName(String id) {
        net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
        if (rl == null || !net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) return id;
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(rl).getDescription().getString();
    }

    private static String shortPath(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? path : path.substring(slash + 1);
    }

    private static String t(String key) {
        return Component.translatable("editor.historystages.graph.decor." + key).getString();
    }

    // --- rendering ----------------------------------------------------------------------------

    /** Same chrome as the stage sidebar it stands in for: box colour, edge, section rule. */
    private static net.bananemdnsa.historystages.data.graph.look.ViewLook look() {
        return LookConfig.get().view();
    }

    private static int bg() {
        int a = Math.round(255 * look().sidebarOpacity() / 100f);
        return (Math.max(a, 0xE0) << 24) | look().boxColor();
    }

    private static int text() {
        return 0xFF000000 | look().textColor();
    }

    private static int dim() {
        return 0xFF000000 | look().dimColor();
    }

    private int rowHeight(Control c) {
        return switch (c) {
            case Section s -> SECTION_H + 4;
            case Note n -> Math.max(1, font.split(Component.literal(n.text()), w - PAD * 2).size()) * font.lineHeight + 4;
            default -> ROW_H;
        };
    }

    public void render(GuiGraphics g, Font font, int mx, int my) {
        this.font = font;
        rebuildIfStale();
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + w, y + h, bg());
        g.fill(x + w - 1, y, x + w, y + h, EDGE);

        int content = 0;
        for (Control c : controls) content += rowHeight(c);
        maxScroll = Math.max(0, content + PAD * 2 - h);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        g.enableScissor(x, y, x + w - 1, y + h);
        int cy = y + PAD - scroll;
        int right = x + w - PAD - (maxScroll > 0 ? 4 : 0);
        placed.clear();
        for (Control c : controls) {
            int rh = rowHeight(c);
            placed.add(new int[]{cy, rh});
            if (cy + rh >= y && cy <= y + h) drawControl(g, font, c, cy, right, mx, my);
            cy += rh;
        }
        g.disableScissor();
        if (maxScroll > 0) {
            int trackH = h - 4;
            int thumbH = Math.max(12, trackH * h / (content + PAD * 2));
            int thumbY = y + 2 + (trackH - thumbH) * scroll / maxScroll;
            g.fill(x + w - 4, thumbY, x + w - 2, thumbY + thumbH, 0x66FFFFFF);
        }
        g.pose().popPose();
    }

    private void drawControl(GuiGraphics g, Font font, Control c, int cy, int right, int mx, int my) {
        switch (c) {
            case Section s -> {
                int color = s.color() == ORPHAN ? ORPHAN : dim();
                g.drawString(font, MarqueeText.truncate(font, s.text(), right - x - PAD), x + PAD, cy + 5, color, false);
                g.fill(x + PAD, cy + SECTION_H + 1, right, cy + SECTION_H + 2, SEPARATOR);
            }
            case Note n -> {
                int ly = cy + 2;
                for (var line : font.split(Component.literal(n.text()), w - PAD * 2)) {
                    g.drawString(font, line, x + PAD, ly, n.text().contains("\u2192") ? text() : dim(), false);
                    ly += font.lineHeight;
                }
            }
            case Button b -> {
                // Label left, control filling the rest; without a label the button spans the row.
                int bw;
                int bx;
                if (b.label().isEmpty()) {
                    bx = x + PAD;
                    bw = right - bx;
                } else {
                    int labelW = Math.min(font.width(b.label()) + 6, (right - x - PAD) / 2);
                    drawLabel(g, font, b.label(), cy, labelW - 6);
                    bx = x + PAD + labelW;
                    bw = right - bx;
                }
                int sw = b.swatch() >= 0 ? 12 : 0;
                if (sw > 0) {
                    g.fill(bx, cy + 3, bx + 10, cy + 13, 0xFF000000);
                    g.fill(bx + 1, cy + 4, bx + 9, cy + 12, 0xFF000000 | b.swatch());
                }
                b.button().setX(bx + sw);
                b.button().setY(cy + 1);
                b.button().setWidth(Math.max(10, bw - sw));
                b.button().setMessage(Component.literal(MarqueeText.truncate(font, b.full(), bw - sw - 8)));
                b.button().render(g, mx, my, 0f);
            }
            case Stepper s -> {
                int unitW = s.unit().isEmpty() ? 0 : font.width(s.unit()) + 3;
                int sx = right - unitW - NumberStepper.width();
                drawLabel(g, font, s.label(), cy, sx - x - PAD - 4);
                s.stepper().setPosition(sx, cy + 2);
                s.stepper().render(g, font, mx, my);
                if (unitW > 0) g.drawString(font, s.unit(), right - unitW + 3, cy + 5, dim(), false);
            }
            case Segment s -> {
                int sx = right - SegmentBar.width(font, s.options());
                drawLabel(g, font, s.label(), cy, sx - x - PAD - 4);
                int hovered = SegmentBar.segmentAt(font, sx, cy + 2, mx, my, s.options());
                s.state().update(s.selected(), hovered, s.options().size());
                SegmentBar.draw(g, font, sx, cy + 2, s.options(), s.selected(), s.state(), new boolean[0]);
            }
        }
    }

    private void drawLabel(GuiGraphics g, Font font, String label, int cy, int available) {
        g.drawString(font, MarqueeText.truncate(font, label, Math.max(10, available)), x + PAD, cy + 5, text(), false);
    }

    // --- input -------------------------------------------------------------------------------

    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!contains(mx, my)) return false;
        scroll = (int) Math.max(0, Math.min(maxScroll, scroll - delta * ROW_H));
        return true;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        // A click elsewhere commits a running number edit first.
        for (Control c : controls) {
            if (c instanceof Stepper s && s.stepper().isEditing() && !s.stepper().isMouseOver(mx, my)) s.stepper().commitEdit();
        }
        if (!contains(mx, my)) return false;
        if (button != 0) return true;
        int right = x + w - PAD - (maxScroll > 0 ? 4 : 0);
        for (int i = 0; i < placed.size() && i < controls.size(); i++) {
            Control c = controls.get(i);
            int cy = placed.get(i)[0];
            if (my < cy || my >= cy + placed.get(i)[1]) continue;
            switch (c) {
                case Button b -> {
                    if (b.button().mouseClicked(mx, my, 0)) return true;
                }
                case Stepper s -> {
                    if (s.stepper().mouseClicked(mx, my)) return true;
                }
                case Segment s -> {
                    int sx = right - SegmentBar.width(font, s.options());
                    int idx = SegmentBar.segmentAt(font, sx, cy + 2, mx, my, s.options());
                    if (idx >= 0 && idx != s.selected()) {
                        s.onPick().accept(idx);
                        return true;
                    }
                }
                default -> { }
            }
        }
        return true;
    }

    public boolean keyPressed(int key) {
        for (Control c : controls) if (c instanceof Stepper s && s.stepper().keyPressed(key)) return true;
        return false;
    }

    public boolean charTyped(char ch) {
        for (Control c : controls) if (c instanceof Stepper s && s.stepper().charTyped(ch)) return true;
        return false;
    }

    public boolean isEditing() {
        for (Control c : controls) if (c instanceof Stepper s && s.stepper().isEditing()) return true;
        return false;
    }
}
