package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.api.editor.widget.NumberStepper;
import net.bananemdnsa.historystages.api.editor.widget.SegmentBar;
import net.bananemdnsa.historystages.client.editor.graph.style.LookConfig;
import net.bananemdnsa.historystages.client.editor.widget.ArrowIcons;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.decor.DecorAlign;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorResize;
import net.bananemdnsa.historystages.data.graph.decor.DecorText;
import net.bananemdnsa.historystages.data.graph.decor.DecorValidator;
import net.bananemdnsa.historystages.data.graph.decor.DecorVisibility;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/**
 * The fixed panel on the left of the decoration mode: the list of all objects on top, and below
 * it what the selected ones are made of, where they sit in the layers, what they are pinned to
 * and when players see them. With several selected, a row shows a value only when all agree on it,
 * and changing it changes all of them. Position and size are edited on the map, with the mouse or
 * the arrow keys. In the player view the panel holds the stages the imagined player has.
 *
 * <p>The controls are rebuilt whenever the selected objects change, so they always start from
 * the stored values. Only a number being typed holds that off.
 */
public final class DecorPropertiesPanel {

    private static final int PAD = 6;
    private static final int ROW_H = 18;
    private static final int SECTION_H = 14;
    private static final int LIST_HEAD = 15;
    /** Column on the right for the reset arrows, kept free on every row so the controls line up. */
    private static final int RESET_W = 13;
    /** Edge and rule colours of the stage sidebar, so the two read as one family. */
    private static final int EDGE = 0x33FFFFFF;
    private static final int SEPARATOR = 0x22FFFFFF;
    private static final int GOLD = 0xFFFFCC00;
    private static final int WARNING = 0xFFE0B070;

    private sealed interface Control permits Button, Buttons, Stepper, Segment, Section, Note {}

    /** What every row with a label shares; {@code reset} is null while the value is the default. */
    private record Head(String label, String tip, Runnable reset) {}

    private record Button(Head head, StyledButton button, int swatch, String full) implements Control {}

    /** Up to three small buttons side by side. */
    private record Buttons(List<StyledButton> buttons) implements Control {}

    private record Stepper(Head head, NumberStepper stepper, String unit) implements Control {}

    /** {@code selected} is -1 while the objects disagree. */
    private record Segment(Head head, List<String> options, int selected, IntConsumer onPick,
                           SegmentBar.State state) implements Control {}

    private record Section(String text) implements Control {}

    private record Note(String text, int color) implements Control {}

    private final DecorEditor editor;
    private final DecorObjectList list;
    private final DecorStageList stages;
    private final Scrollbar bar = new Scrollbar();
    private int x, y, w, h;
    /** Top of the scrolling properties, below the list. */
    private int propsY;
    private Font font;

    private final List<Control> controls = new ArrayList<>();
    private final List<int[]> placed = new ArrayList<>();
    private List<DecorObject> builtFor;
    private List<String> builtIds = List.of();
    private int builtOrphans;
    private float scroll;
    private float maxScroll;
    private final StyledButton allStages, noStages;

    public DecorPropertiesPanel(DecorEditor editor) {
        this.editor = editor;
        list = new DecorObjectList(editor);
        stages = new DecorStageList(editor);
        allStages = StyledButton.of(Component.translatable("editor.historystages.graph.decor.player.all"),
                b -> editor.setPlayerStages(true), 0, 0, 10, 14);
        noStages = StyledButton.of(Component.translatable("editor.historystages.graph.decor.player.none"),
                b -> editor.setPlayerStages(false), 0, 0, 10, 14);
    }

    /** A share of the window, so it neither crowds a small one nor cuts names short on a large one. */
    public static int widthFor(int screenWidth) {
        return Math.max(180, Math.min(236, Math.round(screenWidth * 0.32f)));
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
        List<DecorObject> sel = editor.selected();
        int orphans = 0;
        for (DecorObject o : sel) if (editor.isOrphan(o)) orphans++;
        if (builtFor != null && sel.equals(builtFor) && orphans == builtOrphans) return;
        List<String> ids = sel.stream().map(DecorObject::id).toList();
        boolean same = builtFor != null && ids.equals(builtIds);
        // A sync must not take away a number that is being typed.
        if (same && isEditing()) return;
        if (!same) scroll = 0;
        builtFor = sel;
        builtIds = ids;
        builtOrphans = orphans;
        controls.clear();
        if (sel.isEmpty()) {
            controls.add(new Note(t(editor.objects().isEmpty() ? "panel.empty.none" : "panel.empty"), dim()));
            controls.add(new Note(t("panel.empty.hint"), dim()));
        } else {
            build(sel, orphans);
        }
    }

    private void build(List<DecorObject> sel, int orphans) {
        DecorObject first = sel.get(0);
        boolean one = sel.size() == 1;
        boolean sameKind = sel.stream().allMatch(o -> o.kind() == first.kind());
        controls.add(new Section(one ? t("kind." + first.kind().name().toLowerCase(Locale.ROOT)) + " \u00b7 " + DecorObjectList.nameOf(first)
                : t("panel.several", sel.size())));
        if (one && DecorRenderer.isMissing(first)) {
            controls.add(new Note(t("tip.missing", first.kind() == DecorObject.Kind.IMAGE ? first.texture() : first.iconId()), WARNING));
        }
        if (orphans > 0) {
            controls.add(new Note(one ? t("tip.lost_stage", editor.stageLabel(first.pin())) : t("panel.lost_stages", orphans), WARNING));
            controls.add(wide(t("unpin"), () -> editor.editSelected(o -> editor.isOrphan(o) ? editor.unpinned(o) : o)));
        }
        if (!one) buildAlign(sel.size());
        if (sameKind) {
            switch (first.kind()) {
                case IMAGE -> buildImage(sel);
                case TEXT -> buildText(sel);
                case ITEM -> {
                    if (one) controls.add(value("row.item", DecorObjectList.nameOf(first), () -> editor.editMain(first)));
                }
                case ENTITY -> buildCreature(sel);
            }
        }
        controls.add(new Section(t("panel.place")));
        number(sel, "row.rotation", 0, 359, 15, 0, "\u00b0", o -> (int) Math.round(o.rotation()) % 360, (o, v) -> o.withRotation(v));
        number(sel, "row.opacity", 0, 100, 10, 100, "%", o -> (int) Math.round(o.opacity() * 100), (o, v) -> o.withOpacity(v / 100.0));
        choice(sel, "row.layer", List.of(t("layer.below"), t("layer.above")), 0, o -> o.layer().ordinal(),
                (o, i) -> o.withLayer(DecorObject.Layer.values()[i]));
        boolean allPinned = sel.stream().allMatch(o -> o.pin() != null);
        String pin = common(sel, o -> o.pin() == null ? t("pin.none") : editor.stageLabel(o.pin()));
        controls.add(new Button(new Head(t("row.pin"), tip("row.pin"), sel.stream().allMatch(o -> o.pin() == null) ? null : editor::unpinSelected),
                press(allPinned ? editor::unpinSelected : () -> editor.startPick(DecorEditor.PickTarget.PIN)), -1, pin == null ? "..." : pin));
        buildVisibility(sel);
    }

    private void buildAlign(int count) {
        controls.add(new Section(t("panel.align")));
        controls.add(alignRow(DecorAlign.LEFT, DecorAlign.CENTER, DecorAlign.RIGHT));
        controls.add(alignRow(DecorAlign.TOP, DecorAlign.MIDDLE, DecorAlign.BOTTOM));
        if (count > 2) controls.add(alignRow(DecorAlign.SPREAD));
    }

    private Buttons alignRow(DecorAlign... hows) {
        List<StyledButton> out = new ArrayList<>();
        for (DecorAlign how : hows) {
            out.add(StyledButton.of(Component.literal(t("align." + how.name().toLowerCase(Locale.ROOT))),
                    b -> editor.align(how), 0, 0, 10, 14));
        }
        return new Buttons(out);
    }

    private void buildImage(List<DecorObject> sel) {
        DecorObject first = sel.get(0);
        if (sel.size() == 1) {
            controls.add(value("row.texture", DecorObjectList.nameOf(first), () -> editor.editMain(first)));
        }
        choice(sel, "row.shape", List.of(t("shape.keep"), t("shape.free")), 0, o -> o.extra().freeSize() ? 1 : 0,
                (o, i) -> i == 1 ? o.withFreeSize(true) : DecorEditor.inOwnShape(o.withFreeSize(false)));
        if (sel.stream().anyMatch(o -> !o.extra().freeSize() && !DecorEditor.isInOwnShape(o))) {
            controls.add(wide(t("shape.restore"), () -> editor.editSelected(DecorEditor::inOwnShape)));
        }
    }

    private void buildText(List<DecorObject> sel) {
        DecorObject first = sel.get(0);
        if (sel.size() == 1) {
            controls.add(value("row.text", t("row.text.edit"), () -> editor.editMain(first)));
            DecorObject fitted = fitted(first);
            if (fitted != null) {
                controls.add(new Note(t("text.cut_off"), WARNING));
                controls.add(wide(t("text.fit"), () -> editor.edit(first.id(), o -> {
                    DecorObject now = fitted(o);
                    return now == null ? o : now;
                })));
            }
        }
        number(sel, "row.text_size", DecorValidator.MIN_TEXT_SIZE, DecorValidator.MAX_TEXT_SIZE, 25, 100, "%",
                o -> o.extra().textSize(), DecorObject::withTextSize);
        choice(sel, "row.align", List.of(t("align.left"), t("align.center"), t("align.right")), 0,
                o -> o.extra().align().ordinal(), (o, i) -> o.withAlign(DecorObject.Align.values()[i]));
        colour(sel, "row.text_color", DecorObject.DEFAULT_TEXT_COLOR, DecorObject::textColor,
                (o, c) -> o.withColors(c, o.frameColor(), o.backColor(), o.backOpacity()));
        colour(sel, "row.frame_color", "", DecorObject::frameColor,
                (o, c) -> o.withColors(o.textColor(), c, o.backColor(), o.backOpacity()));
        colour(sel, "row.back_color", DecorObject.DEFAULT_BACK_COLOR, DecorObject::backColor,
                (o, c) -> o.withColors(o.textColor(), o.frameColor(), c, o.backOpacity()));
        number(sel, "row.back_opacity", 0, 100, 10, (int) Math.round(DecorObject.DEFAULT_BACK_OPACITY * 100), "%",
                o -> (int) Math.round(o.backOpacity() * 100),
                (o, v) -> o.withColors(o.textColor(), o.frameColor(), o.backColor(), v / 100.0));
        number(sel, "row.padding", 0, DecorValidator.MAX_PADDING, 1, DecorObject.DEFAULT_PADDING, "",
                DecorObject::padding, (o, v) -> o.withPadding(v));
    }

    /** The text object grown downwards until every line shows, or null when they already do. */
    private DecorObject fitted(DecorObject o) {
        int cell = editor.cellSize();
        int lines = DecorRenderer.wrap(font, o, cell).size();
        float lineH = DecorRenderer.lineHeight(font, o);
        if (DecorText.rows((int) Math.floor(o.h() * cell), o.padding(), lineH) >= lines) return null;
        double cells = Math.ceil((DecorText.neededPx(lines, o.padding(), lineH) + 1) * 100.0 / cell) / 100;
        return cells <= o.h() ? null : DecorResize.apply(o, 0, 1, 0, cells - o.h() / 2, false, 0);
    }

    private void buildCreature(List<DecorObject> sel) {
        DecorObject first = sel.get(0);
        if (sel.size() == 1) {
            controls.add(value("row.creature", DecorObjectList.nameOf(first), () -> editor.editMain(first)));
        }
        number(sel, "row.yaw", -180, 180, 15, 30, "\u00b0", o -> o.extra().yaw(), DecorObject::withYaw);
        number(sel, "row.zoom", DecorValidator.MIN_ZOOM, DecorValidator.MAX_ZOOM, 25, 100, "%",
                o -> o.extra().zoom(), DecorObject::withZoom);
    }

    private void buildVisibility(List<DecorObject> sel) {
        controls.add(new Section(t("panel.visible")));
        List<DecorVisibility.Type> types = List.of(DecorVisibility.Type.ALWAYS, DecorVisibility.Type.FROM, DecorVisibility.Type.UNTIL);
        Integer type = common(sel, o -> types.indexOf(o.visibility().type()));
        boolean allHaveStage = sel.stream().allMatch(o -> o.visibility().stage() != null);
        Runnable always = () -> editor.editSelected(o -> o.withVisibility(DecorVisibility.ALWAYS));
        controls.add(new Segment(new Head(t("row.visible"), tip("row.visible"), type != null && type == 0 ? null : always),
                List.of(t("visible.always"), t("visible.from"), t("visible.until")), type == null ? -1 : type,
                i -> {
                    if (i == 0) always.run();
                    // Without a stage the choice waits for one to be clicked on the map.
                    else if (!allHaveStage) editor.startConditionPick(types.get(i));
                    else editor.editSelected(o -> o.withVisibility(new DecorVisibility(types.get(i), o.visibility().stage())));
                }, new SegmentBar.State()));
        if (type != null && type != 0) {
            String stage = common(sel, o -> editor.stageLabel(o.visibility().stage()));
            controls.add(value("row.stage", stage == null ? "..." : stage, () -> editor.startConditionPick(types.get(type))));
        }
    }

    /** What all objects agree on, or null. */
    private static <T> T common(List<DecorObject> sel, Function<DecorObject, T> get) {
        T value = get.apply(sel.get(0));
        for (DecorObject o : sel) if (!get.apply(o).equals(value)) return null;
        return value;
    }

    // Every control changes the objects as they are by then: one click can first commit a typed
    // number and then its own change, and the second must not put back what the first replaced.

    private void number(List<DecorObject> sel, String key, int min, int max, int step, int def, String unit,
                        ToIntFunction<DecorObject> get, BiFunction<DecorObject, Integer, DecorObject> set) {
        IntFunction<UnaryOperator<DecorObject>> to = v -> o -> set.apply(o, v);
        Integer value = common(sel, get::applyAsInt);
        NumberStepper stepper = new NumberStepper(min, max, step, get.applyAsInt(sel.get(0)), v -> editor.editSelected(to.apply(v)));
        if (min <= 0) stepper.allowTypedZero();
        stepper.setMixed(value == null);
        Runnable reset = value != null && value == def ? null : () -> editor.editSelected(to.apply(def));
        controls.add(new Stepper(new Head(t(key), tip(key), reset), stepper, unit));
    }

    private void choice(List<DecorObject> sel, String key, List<String> options, int def,
                        Function<DecorObject, Integer> get, BiFunction<DecorObject, Integer, DecorObject> set) {
        IntConsumer pick = i -> editor.editSelected(o -> set.apply(o, i));
        Integer value = common(sel, get);
        Runnable reset = value != null && value == def ? null : () -> pick.accept(def);
        controls.add(new Segment(new Head(t(key), tip(key), reset), options, value == null ? -1 : value, pick, new SegmentBar.State()));
    }

    private void colour(List<DecorObject> sel, String key, String def, Function<DecorObject, String> get,
                        BiFunction<DecorObject, String, DecorObject> set) {
        Function<String, UnaryOperator<DecorObject>> to = c -> o -> set.apply(o, c);
        String value = common(sel, get);
        String shown = value == null ? "..." : value.isEmpty() ? t("frame.none") : value;
        Runnable reset = value != null && value.equalsIgnoreCase(def) ? null : () -> editor.editSelected(to.apply(def));
        String start = value == null ? get.apply(sel.get(0)) : value;
        Runnable open = () -> editor.host().openColorDialog(Component.literal(t(key)), start, def,
                c -> editor.colourLive(to.apply(c)), c -> editor.colourDone(to.apply(c)), editor::colourCancelled);
        controls.add(new Button(new Head(t(key), tip(key), reset), press(open), value == null ? -1 : GraphColors.parse(value, -1), shown));
    }

    private static StyledButton press(Runnable action) {
        return StyledButton.of(Component.empty(), b -> action.run(), 0, 0, 10, 14);
    }

    private static Button value(String key, String value, Runnable action) {
        return new Button(new Head(t(key), tip(key), null), press(action), -1, value);
    }

    /** A button across the whole row. */
    private static Button wide(String text, Runnable action) {
        return new Button(new Head("", null, null), press(action), -1, text);
    }

    private static String t(String key, Object... args) {
        return Component.translatable("editor.historystages.graph.decor." + key, args).getString();
    }

    private static String tip(String key) {
        return t(key + ".tip");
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
            case Note n -> Math.max(1, font.split(Component.literal(n.text()), noteWidth()).size()) * font.lineHeight + 4;
            default -> ROW_H;
        };
    }

    private int noteWidth() {
        return w - PAD * 2 - Scrollbar.WIDTH;
    }

    /** Right edge of the controls; room for the scroll bar is always kept, so nothing jumps. */
    private int right() {
        return x + w - PAD - Scrollbar.WIDTH - RESET_W;
    }

    public void render(GuiGraphics g, Font font, int mx, int my) {
        this.font = font;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + w, y + h, bg());
        g.fill(x + w - 1, y, x + w, y + h, EDGE);
        if (editor.playerView()) renderStages(g, mx, my);
        else renderObjects(g, mx, my);
        g.pose().popPose();
    }

    private void renderStages(GuiGraphics g, int mx, int my) {
        stages.update();
        g.drawString(font, MarqueeText.truncate(font, t("player.title"), w - PAD * 2), x + PAD, y + PAD, GOLD, false);
        int half = (w - PAD * 2 - 4) / 2;
        placeWide(allStages, x + PAD, y + PAD + 12, half);
        placeWide(noStages, x + PAD + half + 4, y + PAD + 12, half);
        allStages.render(g, mx, my, 0f);
        noStages.render(g, mx, my, 0f);
        int top = y + PAD + 31;
        stages.setBounds(x + PAD, top, w - PAD - 3, Math.max(0, y + h - top - 2));
        stages.render(g, font, mx, my);
    }

    private static void placeWide(StyledButton b, int bx, int by, int bw) {
        b.setX(bx);
        b.setY(by);
        b.setWidth(bw);
    }

    private void renderObjects(GuiGraphics g, int mx, int my) {
        stages.clear();
        rebuildIfStale();
        list.update();
        g.drawString(font, MarqueeText.truncate(font, t("list.title", list.size(), DecorValidator.MAX_OBJECTS), w - PAD * 2),
                x + PAD, y + 5, GOLD, false);
        // Half the panel at most while something is selected, or the settings would have no room.
        int content = 0;
        for (Control c : controls) content += rowHeight(c);
        content += PAD * 2;
        int room = h - LIST_HEAD;
        int most = Math.max(room - content, builtFor.isEmpty() ? 0 : Math.round(room * 0.4f));
        int listH = Math.min(list.size() * DecorList.ROW_H, Math.max(0, Math.min(room, most)));
        list.setBounds(x + 3, y + LIST_HEAD, w - 6, listH);
        list.followSelection();
        list.render(g, font, mx, my);
        propsY = y + LIST_HEAD + listH + 2;
        g.fill(x, propsY - 1, x + w - 1, propsY, SEPARATOR);

        maxScroll = Math.max(0, content - (y + h - propsY));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        g.enableScissor(x, propsY, x + w - 1, y + h);
        int cy = propsY + PAD - Math.round(scroll);
        // Controls scrolled out under the list must not light up there.
        int hoverY = my >= propsY ? my : -1000;
        placed.clear();
        for (Control c : controls) {
            int rh = rowHeight(c);
            placed.add(new int[]{cy, rh});
            if (cy + rh >= propsY && cy <= y + h) drawControl(g, c, cy, mx, hoverY);
            cy += rh;
        }
        g.disableScissor();
        bar.render(g, x + w - Scrollbar.WIDTH - 2, propsY, y + h, scroll, maxScroll, mx, my);
    }

    private void drawControl(GuiGraphics g, Control c, int cy, int mx, int my) {
        int right = right();
        switch (c) {
            case Section s -> {
                g.drawString(font, MarqueeText.truncate(font, s.text(), noteWidth()), x + PAD, cy + 5, GOLD, false);
                g.fill(x + PAD, cy + SECTION_H + 1, right + RESET_W, cy + SECTION_H + 2, SEPARATOR);
            }
            case Note n -> {
                int ly = cy + 2;
                for (var line : font.split(Component.literal(n.text()), noteWidth())) {
                    g.drawString(font, line, x + PAD, ly, n.color(), false);
                    ly += font.lineHeight;
                }
            }
            case Button b -> {
                boolean alone = b.head().label().isEmpty();
                int bx = x + PAD;
                int end = alone ? right + RESET_W : right;
                if (!alone) {
                    int labelW = Math.min(font.width(b.head().label()) + 6, (right - x - PAD) / 2);
                    // Buttons share an edge, unless a long label pushes one further right.
                    bx += Math.max(labelW, (right - x - PAD) * 2 / 5);
                    drawHead(g, b.head(), cy, bx - x - PAD - 4, mx, my);
                }
                int sw = b.swatch() >= 0 ? 12 : 0;
                if (sw > 0) {
                    g.fill(bx, cy + 3, bx + 10, cy + 13, 0xFF000000);
                    g.fill(bx + 1, cy + 4, bx + 9, cy + 12, 0xFF000000 | b.swatch());
                }
                placeWide(b.button(), bx + sw, cy + 1, Math.max(10, end - bx - sw));
                b.button().setMessage(Component.literal(MarqueeText.truncate(font, b.full(), end - bx - sw - 12)));
                b.button().render(g, mx, my, 0f);
            }
            case Buttons b -> {
                int n = b.buttons().size(), bw = (right + RESET_W - x - PAD - (n - 1) * 3) / n;
                for (int i = 0; i < n; i++) {
                    placeWide(b.buttons().get(i), x + PAD + i * (bw + 3), cy + 1, bw);
                    b.buttons().get(i).render(g, mx, my, 0f);
                }
            }
            case Stepper s -> {
                int unitW = s.unit().isEmpty() ? 0 : font.width("%") + 3;
                int sx = right - unitW - NumberStepper.width();
                drawHead(g, s.head(), cy, sx - x - PAD - 4, mx, my);
                s.stepper().setPosition(sx, cy + 2);
                s.stepper().render(g, font, mx, my);
                if (unitW > 0) g.drawString(font, s.unit(), right - unitW + 3, cy + 5, dim(), false);
            }
            case Segment s -> {
                int sx = right - SegmentBar.width(font, s.options());
                drawHead(g, s.head(), cy, sx - x - PAD - 4, mx, my);
                int hovered = SegmentBar.segmentAt(font, sx, cy + 2, mx, my, s.options());
                s.state().update(s.selected(), hovered, s.options().size());
                // With nothing chosen the fill sits one place to the left of the bar, cut off here.
                g.enableScissor(sx, cy + 2, right, cy + 2 + SegmentBar.height());
                SegmentBar.draw(g, font, sx, cy + 2, s.options(), s.selected(), s.state(), new boolean[0]);
                g.disableScissor();
            }
        }
    }

    private void drawHead(GuiGraphics g, Head head, int cy, int available, int mx, int my) {
        g.drawString(font, MarqueeText.truncate(font, head.label(), Math.max(10, available)), x + PAD, cy + 5, text(), false);
        if (head.reset() != null) {
            ArrowIcons.draw(g, ArrowIcons.RESET, right() + RESET_W / 2 + 1, cy + 9, onReset(mx, my, cy) ? 0xFFFFFFFF : 0xFF999999);
        }
    }

    private boolean onReset(double mx, double my, int cy) {
        return mx >= right() + 1 && mx < right() + RESET_W + 1 && my >= cy && my < cy + ROW_H;
    }

    private static Head headOf(Control c) {
        return switch (c) {
            case Button b -> b.head();
            case Stepper s -> s.head();
            case Segment s -> s.head();
            default -> null;
        };
    }

    /** {key, text} for what the mouse rests on, or null. */
    public String[] tooltip(int mx, int my) {
        if (!contains(mx, my) || editor.playerView()) return null;
        if (list.contains(mx, my)) return list.tooltip(mx, my);
        int i = controlAt(mx, my);
        Head head = i < 0 ? null : headOf(controls.get(i));
        if (head == null) return null;
        if (head.reset() != null && onReset(mx, my, placed.get(i)[0])) return new String[]{"reset:" + i, t("tip.reset")};
        if (head.tip() == null) return null;
        // A name cut short is worth more than the explanation next to it.
        String full = controls.get(i) instanceof Button b && !b.button().getMessage().getString().equals(b.full()) ? b.full() + "\n\u00a77" : "";
        return new String[]{"prop:" + i, full + head.tip()};
    }

    private int controlAt(double mx, double my) {
        if (!contains(mx, my) || my < propsY) return -1;
        for (int i = 0; i < placed.size() && i < controls.size(); i++) {
            if (my >= placed.get(i)[0] && my < placed.get(i)[0] + placed.get(i)[1]) return i;
        }
        return -1;
    }

    // --- input -------------------------------------------------------------------------------

    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!contains(mx, my)) return false;
        if (editor.playerView()) {
            stages.mouseScrolled(mx, my, delta);
            return true;
        }
        if (list.mouseScrolled(mx, my, delta)) return true;
        scroll = (float) Math.max(0, Math.min(maxScroll, scroll - delta * ROW_H));
        return true;
    }

    public boolean mouseDragged(double my) {
        if (editor.playerView()) return stages.mouseDragged(my);
        if (list.mouseDragged(my)) return true;
        if (!bar.isDragging()) return false;
        scroll = bar.scrollFor(my);
        return true;
    }

    public boolean mouseReleased() {
        boolean held = bar.isDragging();
        bar.mouseReleased();
        return list.mouseReleased() | stages.mouseReleased() | held;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        // A click elsewhere commits a running number edit first.
        for (Control c : controls) {
            if (c instanceof Stepper s && s.stepper().isEditing() && !s.stepper().isMouseOver(mx, my)) s.stepper().commitEdit();
        }
        if (!contains(mx, my)) return false;
        if (editor.playerView()) {
            if (!allStages.mouseClicked(mx, my, button) && !noStages.mouseClicked(mx, my, button)) stages.mouseClicked(mx, my, button);
            return true;
        }
        if (list.mouseClicked(mx, my, button) || button != 0) return true;
        if (bar.mouseClicked(mx, my)) {
            scroll = bar.scrollFor(my);
            return true;
        }
        int i = controlAt(mx, my);
        if (i < 0) return true;
        Control c = controls.get(i);
        int cy = placed.get(i)[0];
        Head head = headOf(c);
        if (head != null && head.reset() != null && onReset(mx, my, cy)) {
            head.reset().run();
            return true;
        }
        switch (c) {
            case Button b -> b.button().mouseClicked(mx, my, 0);
            case Buttons b -> {
                for (StyledButton one : b.buttons()) if (one.mouseClicked(mx, my, 0)) break;
            }
            case Stepper s -> s.stepper().mouseClicked(mx, my);
            case Segment s -> {
                int idx = SegmentBar.segmentAt(font, right() - SegmentBar.width(font, s.options()), cy + 2, mx, my, s.options());
                if (idx >= 0 && idx != s.selected()) s.onPick().accept(idx);
            }
            default -> { }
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
