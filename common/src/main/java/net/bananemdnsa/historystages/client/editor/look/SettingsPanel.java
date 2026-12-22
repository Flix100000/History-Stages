package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.api.editor.widget.Badge;
import net.bananemdnsa.historystages.api.editor.widget.NumberStepper;
import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.widget.ArrowIcons;
import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.bananemdnsa.historystages.client.editor.widget.dropdown.EnumDropdown;
import net.bananemdnsa.historystages.client.editor.widget.list.ConfigRowList;
import net.bananemdnsa.historystages.client.editor.widget.list.RowFlash;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The settings list of a look editor: headings, one control per setting, a reset button at the
 * end of each row, scrolling. What a value means and where it is stored is the {@link Host}'s.
 */
final class SettingsPanel {

    interface Host {

        void set(ConfigEditorScreen.ConfigEntry entry, String value);

        void reset(ConfigEditorScreen.ConfigEntry entry);

        /** What the reset button would do, as its tooltip; null draws no button. */
        String resetTooltip(ConfigEditorScreen.ConfigEntry entry);

        /** For the settings edited in a window of their own: colours, textures, texts. */
        void openDialog(ConfigEditorScreen.ConfigEntry entry);

        /** False dims the row and ignores clicks on it: the setting has no effect as things stand. */
        boolean applies(ConfigEditorScreen.ConfigEntry entry);

        /** Name of the layer an unset row takes its value from, or null for a row that has none. */
        String inheritTag(ConfigEditorScreen.ConfigEntry entry);

        String inheritTooltip(ConfigEditorScreen.ConfigEntry entry);

        /** An enum drawn as a row of tiles, each with a picture of its choice. */
        default boolean tiles(ConfigEditorScreen.ConfigEntry entry) {
            return false;
        }

        /** The picture on a tile, inside {@code x, y, w, h}. */
        default void drawTileIcon(GuiGraphics g, ConfigEditorScreen.ConfigEntry entry, String constant,
                                  int x, int y, int w, int h, int color) {
        }
    }

    /**
     * One line of the list: a heading (no entry) or a setting.
     *
     * @param dependent only matters through the setting above it, and is drawn indented under it
     */
    record Item(String heading, ConfigEditorScreen.ConfigEntry entry, boolean dependent) {}

    private record Placed(Item item, int top, int height) {

        int left(int listLeft) {
            return listLeft + (item.dependent() ? INDENT : 0);
        }
    }

    private static final int ROW_H = ConfigRowList.ENTRY_HEIGHT;
    private static final int SECTION_H = 16;
    /** The label above the tiles of a row. */
    private static final int TILE_LABEL_H = 16;
    private static final int INDENT = 12;
    private static final int SEGMENT_H = 16;
    private static final int RESET_W = 14;
    /** A colour's swatch and hex text, the widest control that cannot move left by itself. */
    private static final int COLOR_W = 58;
    private static final int DIM_OVERLAY = 0xA0101012;

    private final Host host;
    private final Font font = Minecraft.getInstance().font;
    private final ConfigRowList rowList = new ConfigRowList();
    private final RowFlash flash = new RowFlash();
    private final Scrollbar scrollbar = new Scrollbar();
    private final Map<String, NumberStepper> steppers = new HashMap<>();
    private final Map<String, RowNumber> numbers = new HashMap<>();

    private List<Placed> lines = List.of();
    private int left, right, top, bottom;
    private List<ConfigEditorScreen.ConfigEntry> labelled = List.of();
    /** The right edge the label column was measured for; -1 to measure again. */
    private int fittedRight = -1;
    private int maxScroll;
    private double scrollOffset;
    private final Anim smoothScroll = new Anim();
    /** The row {@link #scrollTo} asked for, until a layout can scroll to it. */
    private String pendingKey;

    private EnumDropdown dropdown;

    private ConfigEditorScreen.ConfigEntry hovered;
    private String tipKey;
    private String tipText;

    SettingsPanel(Host host) {
        this.host = host;
        rowList.setLabelColumnWidth(90);
        rowList.setResetColumn(RESET_W);
    }

    // --- Layout --------------------------------------------------------------------------------

    void setBounds(int left, int right, int top, int bottom) {
        this.left = left;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        if (fittedRight != right) fit();
    }

    /** Lines up the controls behind the longest of these labels. */
    void fitLabels(List<ConfigEditorScreen.ConfigEntry> entries) {
        labelled = entries;
        fittedRight = -1;
    }

    private void fit() {
        fittedRight = right;
        rowList.fitLabelColumn(labelled);
        int widest = 0;
        for (ConfigEditorScreen.ConfigEntry e : labelled) widest = Math.max(widest, rowList.controlX(e, left));
        if (widest + COLOR_W <= controlEnd()) return;
        // Too narrow for one straight column: only the rows that need the room decide it.
        rowList.fitLabelColumn(labelled.stream().filter(e -> !isNumber(e)
                && e.type != ConfigEditorScreen.ConfigType.BOOLEAN
                && e.type != ConfigEditorScreen.ConfigType.ENUM).toList());
    }

    void setItems(List<Item> items) {
        List<Placed> out = new ArrayList<>();
        int y = 0;
        for (Item item : items) {
            if (item.entry() == null && !out.isEmpty()) y += 4;
            int h = item.entry() == null ? SECTION_H : isTiles(item.entry())
                    ? TILE_LABEL_H + TileGrid.height(item.entry().enumConstants.size()) + 4 : ROW_H;
            out.add(new Placed(item, y, h));
            y += h;
        }
        lines = out;
        maxScroll = Math.max(0, y - (bottom - top));
        scrollOffset = Math.min(scrollOffset, maxScroll);
        if (pendingKey != null) {
            for (Placed p : lines) {
                if (p.item().entry() == null || !p.item().entry().key.equals(pendingKey)) continue;
                // Already in view: moving the list would only make the reader look for it again.
                if (p.top() < scrollOffset || p.top() + p.height() > scrollOffset + bottom - top) {
                    int middle = p.top() - (bottom - top - p.height()) / 2;
                    scrollOffset = Math.max(0, Math.min(maxScroll, middle));
                    smoothScroll.set((float) scrollOffset);
                }
                flash.start(pendingKey);
            }
            pendingKey = null;
        }
    }

    /** Brings a row into view and lights it up. A row that is not listed right now is left alone. */
    void scrollTo(String key) {
        pendingKey = key;
    }

    void scrollToTop() {
        scrollOffset = 0;
        smoothScroll.set(0);
    }

    private int screenTop(Placed p) {
        return top - Math.round(smoothScroll.value()) + p.top();
    }

    private boolean isTiles(ConfigEditorScreen.ConfigEntry e) {
        return e.type == ConfigEditorScreen.ConfigType.ENUM && host.tiles(e);
    }

    private static boolean isNumber(ConfigEditorScreen.ConfigEntry e) {
        return e.type == ConfigEditorScreen.ConfigType.INTEGER || e.type == ConfigEditorScreen.ConfigType.DOUBLE;
    }

    /** Where a row's control has to end, short of the reset button. */
    private int controlEnd() {
        return right - RESET_W - 5;
    }

    /** The segments' boxes ({x, y, w, h} each), or null where they do not fit beside the label. */
    private int[][] segmentRects(ConfigEditorScreen.ConfigEntry e, int rowLeft, int y) {
        if (e.type != ConfigEditorScreen.ConfigType.ENUM || e.enumConstants.isEmpty()) return null;
        int n = e.enumConstants.size();
        int[] widths = new int[n];
        int total = -2;
        for (int i = 0; i < n; i++) {
            widths[i] = font.width(ConfigRowList.enumLabel(e, e.enumConstants.get(i))) + 10;
            total += widths[i] + 2;
        }
        // Room for the tag even while the row has its own value: the control must not change
        // its kind just because somebody picked something.
        String tag = host.inheritTag(e);
        int end = controlEnd() - (tag == null ? 0 : Badge.width(font, tag) + 7);
        // Right-aligned, so they may reach back as far as the label: the value column alone is
        // too narrow for most of them.
        int labelEnd = rowLeft + 8 + font.width(Component.translatable(e.labelKey)) + 10;
        int x = Math.min(rowList.controlX(e, rowLeft), end - total);
        if (x < labelEnd) return null;
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) {
            out[i] = new int[]{x, y + (ROW_H - SEGMENT_H) / 2, widths[i], SEGMENT_H};
            x += widths[i] + 2;
        }
        return out;
    }

    /** The tiles' boxes ({x, y, w, h} each) under the label, sharing the row's width. */
    private int[][] tileRects(ConfigEditorScreen.ConfigEntry e, int rowLeft, int y) {
        int x = rowLeft + 6;
        return TileGrid.boxes(e.enumConstants.size(), x, y + TILE_LABEL_H, right - 4 - x);
    }

    /** The boxes of an enum's choices when they are all on show, or null for any other control. */
    private int[][] choiceRects(ConfigEditorScreen.ConfigEntry e, int rowLeft, int y) {
        return isTiles(e) ? tileRects(e, rowLeft, y) : segmentRects(e, rowLeft, y);
    }

    private static int indexAt(int[][] rects, double mx, double my) {
        for (int i = 0; i < rects.length; i++) {
            int[] b = rects[i];
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) return i;
        }
        return -1;
    }

    private boolean overReset(ConfigEditorScreen.ConfigEntry e, int y, double mx, double my) {
        return mx >= right - RESET_W && mx < right && my >= y && my < y + ROW_H && host.resetTooltip(e) != null;
    }

    private RowNumber number(ConfigEditorScreen.ConfigEntry e) {
        return numbers.computeIfAbsent(e.key,
                k -> RowNumber.of(k, e.min, e.max, e.type == ConfigEditorScreen.ConfigType.DOUBLE));
    }

    private NumberStepper stepper(ConfigEditorScreen.ConfigEntry e, int rowLeft, int y) {
        RowNumber n = number(e);
        NumberStepper s = steppers.computeIfAbsent(e.key, k -> new NumberStepper(n.min(), n.max(), n.step(),
                n.shown(e.value), v -> host.set(e, n.stored(v))).allowTypedZero());
        if (!s.isEditing()) s.setValue(n.shown(e.value));
        s.setPosition(stepperX(e, rowLeft),
                y + (ROW_H - NumberStepper.HEIGHT) / 2);
        return s;
    }

    // --- Rendering -----------------------------------------------------------------------------

    void render(GuiGraphics g, int mx, int my) {
        smoothScroll.approach((float) scrollOffset, Timing.SCROLL_HALF_LIFE_MS);
        smoothScroll.settle((float) scrollOffset, 0.5f);
        hovered = null;
        tipKey = null;
        tipText = null;

        // What lies under an open list or outside the band is not being pointed at.
        boolean covered = dropdown != null && dropdown.isExpanded() || scrollbar.isDragging();
        int hx = covered || my < top || my >= bottom ? -1 : mx;
        int hy = hx == -1 ? -1 : my;
        g.enableScissor(left - 6, top, right + 6, bottom);
        for (Placed p : lines) {
            int y = screenTop(p);
            if (y >= bottom || y + p.height() <= top) continue;
            if (p.item().entry() == null) {
                String text = Component.translatable(p.item().heading()).getString().toUpperCase(Locale.ROOT);
                g.drawString(font, text, left + 2, y + 6, 0xFFE0B040, false);
                int tx = left + 2 + font.width(text) + 6;
                if (tx < right) g.fill(tx, y + 10, right, y + 11, 0x30FFFFFF);
            } else {
                renderRow(g, p, y, hx, hy);
            }
        }
        g.disableScissor();
        scrollbar.render(g, right + 8, top, bottom, smoothScroll.value(), maxScroll, mx, my);
    }

    private void renderRow(GuiGraphics g, Placed p, int y, int mx, int my) {
        ConfigEditorScreen.ConfigEntry e = p.item().entry();
        int rowLeft = p.left(left);
        int h = p.height();
        if (p.item().dependent()) g.fill(left + 4, y, left + 5, y + h, 0x30FFFFFF);
        flash.render(g, e.key, left, y, right, y + h);

        int[][] choices = choiceRects(e, rowLeft, y);
        if (choices != null) {
            renderOwnRow(g, e, rowLeft, y, h, mx, my);
            if (isTiles(e)) renderTiles(g, e, choices, mx, my);
            else renderSegments(g, e, choices, mx, my);
        } else if (isNumber(e)) {
            renderOwnRow(g, e, rowLeft, y, h, mx, my);
            if (e.varies) {
                g.drawString(font, Component.translatable("editor.historystages.graph.style.varies"),
                        hintX(e, rowLeft), y + 8, 0xFF777777, false);
            } else {
                NumberStepper s = stepper(e, rowLeft, y);
                s.render(g, font, mx, my);
                g.drawString(font, number(e).unit(), stepperX(e, rowLeft) + NumberStepper.width() + 4, y + 8, 0xFF999999, false);
            }
        } else {
            rowList.renderRow(g, e, rowLeft, y, right, mx, my);
        }

        boolean live = host.applies(e);
        String reset = host.resetTooltip(e);
        boolean overReset = overReset(e, y, mx, my);
        if (reset != null) {
            ArrowIcons.draw(g, ArrowIcons.RESET, right - RESET_W / 2, h > ROW_H ? y + 9 : y + 12,
                    overReset ? 0xFFFFCC00 : 0xFF888888);
        }
        if (!live) g.fill(left - 4, y, right + 4, y + h, DIM_OVERLAY);

        if (mx < left || mx > right || my < y || my >= y + h) return;
        hovered = e;
        int choice = choices == null ? -1 : indexAt(choices, mx, my);
        String choiceText = choice < 0 ? null : ConfigRowList.enumDescription(e.enumType, e.enumConstants.get(choice));
        if (!live) {
            tip("na:" + e.key, Component.translatable("editor.historystages.look.not_applicable").getString());
        } else if (overReset) {
            tip("reset:" + e.key, reset);
        } else if (overTag(e, choices != null, rowLeft, y, mx, my)) {
            tip("inherit:" + e.key, host.inheritTooltip(e));
        } else if (choiceText != null) {
            tip("choice:" + e.key + ":" + choice, choiceText);
        } else {
            String desc = I18n.exists(e.descKey) ? I18n.get(e.descKey) : null;
            if (labelCut(e, rowLeft)) {
                String label = I18n.get(e.labelKey);
                desc = desc == null ? label : "§f" + label + "§r\n" + desc;
            }
            if (rowList.textureCut(e, rowLeft, right)) desc = "§f" + e.value + "§r" + (desc == null ? "" : "\n" + desc);
            // The source, where the row had no room for its tag.
            if (e.inherited && e.inheritTagFull != null && !e.inheritTagFull.equals(e.inheritTag)
                    && !tagShown(e, choices != null, rowLeft)) {
                desc = desc == null ? e.inheritTagFull : desc + "\n§8" + e.inheritTagFull;
            }
            if (desc != null) tip(e.descKey, desc);
        }
    }

    private int stepperX(ConfigEditorScreen.ConfigEntry e, int rowLeft) {
        int width = NumberStepper.width() + 4 + font.width(number(e).unit());
        return Math.min(rowList.controlX(e, rowLeft), controlEnd() - width);
    }

    /** True where a number's label has to be cut short in front of its stepper. */
    private boolean labelCut(ConfigEditorScreen.ConfigEntry e, int rowLeft) {
        return isNumber(e) && font.width(Component.translatable(e.labelKey)) > labelRoom(e, rowLeft);
    }

    private int labelRoom(ConfigEditorScreen.ConfigEntry e, int rowLeft) {
        return stepperX(e, rowLeft) - rowLeft - 8 - 3;
    }

    private void tip(String key, String text) {
        tipKey = key;
        tipText = text;
    }

    /** Whether the row has room for the tag that names where its value comes from. */
    private boolean tagShown(ConfigEditorScreen.ConfigEntry e, boolean choices, int rowLeft) {
        if (!e.inherited || e.inheritTag == null) return false;
        if (choices) return true;
        if (!isNumber(e)) return rowList.visibleInheritTag(e, rowLeft, right) != null;
        int end = stepperX(e, rowLeft) + NumberStepper.width() + 4 + font.width(number(e).unit());
        return end + 6 <= right - RESET_W - 6 - Badge.width(font, e.inheritTag);
    }

    /** Where a number says that it differs per state, in place of its stepper. */
    private int hintX(ConfigEditorScreen.ConfigEntry e, int rowLeft) {
        return Math.min(rowList.controlX(e, rowLeft), stepperX(e, rowLeft));
    }

    private boolean overTag(ConfigEditorScreen.ConfigEntry e, boolean choices, int rowLeft, int y, int mx, int my) {
        if (!choices && !isNumber(e)) return rowList.overInheritTag(e, rowLeft, right, y, mx, my);
        if (!tagShown(e, choices, rowLeft)) return false;
        int w = Badge.width(font, e.inheritTag);
        return Badge.contains(right - RESET_W - 6 - w, tagY(y), w, mx, my);
    }

    private static int tagY(int y) {
        return y + (ROW_H - Badge.HEIGHT) / 2;
    }

    /** Hover wash, label and tag of a row whose control is drawn here instead of by {@link ConfigRowList}. */
    private void renderOwnRow(GuiGraphics g, ConfigEditorScreen.ConfigEntry e, int rowLeft, int y, int h, int mx, int my) {
        boolean over = mx >= rowLeft && mx <= right && my >= y && my < y + h;
        if (over) {
            g.fill(rowLeft, y, right, y + h, 0x15FFFFFF);
            g.fill(rowLeft, y, rowLeft + 1, y + h, 0xCCFFCC00);
        }
        int color = e.inherited ? (over ? 0xFF999999 : 0xFF777777) : (over ? 0xFFFFFFFF : 0xFFCCCCCC);
        String label = I18n.get(e.labelKey);
        if (labelCut(e, rowLeft)) {
            label = font.plainSubstrByWidth(label, labelRoom(e, rowLeft) - font.width("...")) + "...";
        }
        g.drawString(font, label, rowLeft + 8, h > ROW_H ? y + 5 : y + 8, color, false);
        if (tagShown(e, !isNumber(e), rowLeft)) {
            int w = Badge.width(font, e.inheritTag);
            ConfigRowList.drawTag(g, font, e.inheritTag, right - RESET_W - 6 - w, tagY(y), w);
        }
    }

    private void renderSegments(GuiGraphics g, ConfigEditorScreen.ConfigEntry e, int[][] rects, int mx, int my) {
        int over = indexAt(rects, mx, my);
        for (int i = 0; i < rects.length; i++) {
            int[] b = rects[i];
            String constant = e.enumConstants.get(i);
            boolean active = !e.varies && constant.equals(e.value);
            // Grey rather than gold while the choice is the base style's and not this row's.
            int mark = e.inherited ? 0x999999 : 0xFFCC00;
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3],
                    active ? 0x40000000 | mark : over == i ? 0x30FFFFFF : 0x18FFFFFF);
            if (active) g.fill(b[0], b[1] + b[3] - 2, b[0] + b[2], b[1] + b[3], 0xFF000000 | mark);
            g.drawCenteredString(font, ConfigRowList.enumLabel(e, constant), b[0] + b[2] / 2, b[1] + 4,
                    active && !e.inherited ? 0xFFFFFFFF : active || over == i ? 0xFFDDDDDD : 0xFF999999);
        }
    }

    private void renderTiles(GuiGraphics g, ConfigEditorScreen.ConfigEntry e, int[][] rects, int mx, int my) {
        int over = indexAt(rects, mx, my);
        for (int i = 0; i < rects.length; i++) {
            int[] b = rects[i];
            String constant = e.enumConstants.get(i);
            boolean active = !e.varies && constant.equals(e.value);
            int frame = active ? (e.inherited ? 0xFF999999 : 0xFFFFCC00) : over == i ? 0xFF6A6A6A : 0xFF3A3A3A;
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], frame);
            g.fill(b[0] + 1, b[1] + 1, b[0] + b[2] - 1, b[1] + b[3] - 1, active ? 0xFF2E2A1A : 0xFF1C1C1C);
            int ink = active ? 0xFFFFFFFF : over == i ? 0xFFDDDDDD : 0xFFAAAAAA;
            host.drawTileIcon(g, e, constant, b[0] + 4, b[1] + 3, b[2] - 8, 16, ink);
            String label = ConfigRowList.enumLabel(e, constant).getString();
            float scale = Math.min(0.75f, (b[2] - 4) / (float) Math.max(1, font.width(label)));
            g.pose().pushPose();
            g.pose().translate(b[0] + b[2] / 2f, b[1] + b[3] - 9, 0);
            g.pose().scale(scale, scale, 1f);
            g.drawString(font, label, -font.width(label) / 2, 0, ink, false);
            g.pose().popPose();
        }
    }

    /** The open dropdown, over everything else of the screen. */
    void renderPopup(GuiGraphics g, int mx, int my) {
        if (dropdown == null) return;
        dropdown.renderButton(g, font, mx, my);
        dropdown.renderPopup(g, font, mx, my);
        // Closed and faded out: from here on the row draws itself again.
        if (!dropdown.isShowing()) dropdown = null;
    }

    boolean popupOpen() {
        return dropdown != null && dropdown.isExpanded();
    }

    ConfigEditorScreen.ConfigEntry hovered() {
        return hovered;
    }

    /** Identifies the tooltip of the last frame, or null for none. */
    String tipKey() {
        return tipKey;
    }

    String tipText() {
        return tipText;
    }

    // --- Input ---------------------------------------------------------------------------------

    /**
     * Before anything else on the screen gets the click: closes an open dropdown and takes over
     * a number still being typed, so that pressing Save, Done or a tab does not lose it.
     *
     * @return true when the click was for the dropdown
     */
    boolean clickedFirst(double mx, double my) {
        for (NumberStepper s : steppers.values()) {
            // A stepper half scrolled out reaches under the tabs, where the click is not for it.
            boolean own = my >= top && my < bottom && s.isMouseOver(mx, my);
            if (s.isEditing() && !own) s.commitEdit();
        }
        if (dropdown == null) return false;
        boolean wasExpanded = dropdown.isExpanded();
        if (dropdown.mouseClicked(mx, my)) return true;
        dropdown = null;
        return wasExpanded;
    }

    void closePopup() {
        dropdown = null;
    }

    /** Takes over a number that is still being typed. */
    void commitEdit() {
        for (NumberStepper s : steppers.values()) s.commitEdit();
    }

    boolean isEditing() {
        for (NumberStepper s : steppers.values()) if (s.isEditing()) return true;
        return false;
    }

    boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        if (scrollbar.mouseClicked(mx, my)) {
            dragScroll(my);
            return true;
        }
        if (my < top || my >= bottom || mx < left || mx > right) return false;
        for (Placed p : lines) {
            ConfigEditorScreen.ConfigEntry e = p.item().entry();
            int y = screenTop(p);
            if (e == null || my < y || my >= y + p.height()) continue;
            if (!host.applies(e)) return true;
            int rowLeft = p.left(left);
            if (overReset(e, y, mx, my)) {
                click();
                host.reset(e);
                return true;
            }
            int[][] choices = choiceRects(e, rowLeft, y);
            if (choices != null) {
                int i = indexAt(choices, mx, my);
                if (i < 0) return false;
                click();
                host.set(e, e.enumConstants.get(i));
                return true;
            }
            // Its hint covers a control that is not there yet, so a click there cannot mean a value.
            boolean hint = e.varies && (isNumber(e) || e.type == ConfigEditorScreen.ConfigType.BOOLEAN);
            if (isNumber(e) && !hint) return stepper(e, rowLeft, y).mouseClicked(mx, my);
            if (!rowList.hitTest(e, rowLeft, right, y, mx, my)) return false;
            click();
            if (hint) {
                host.set(e, e.value);
                return true;
            }
            switch (e.type) {
                case BOOLEAN -> {
                    Boolean picked = rowList.toggleValueAt(e, rowLeft, mx);
                    if (picked != null) host.set(e, String.valueOf(picked.booleanValue()));
                }
                case ENUM -> openDropdown(e, rowLeft, y);
                default -> host.openDialog(e);
            }
            return true;
        }
        return false;
    }

    private void openDropdown(ConfigEditorScreen.ConfigEntry e, int rowLeft, int y) {
        // Picking the inherited value is still a choice, and the dropdown drops what it shows already.
        dropdown = new EnumDropdown(e.enumConstants, e.value, ConfigRowList.DROPDOWN_MIN_WIDTH,
                constant -> ConfigRowList.enumLabel(e, constant), picked -> host.set(e, picked));
        if (e.inherited) dropdown.alwaysFires();
        dropdown.setPosition(rowList.controlX(e, rowLeft), y + ConfigRowList.DROPDOWN_INSET_Y);
        dropdown.expand();
    }

    private void dragScroll(double my) {
        scrollOffset = scrollbar.scrollFor(my);
        // While the thumb is held the list tracks the mouse exactly.
        smoothScroll.set((float) scrollOffset);
        dropdown = null;
    }

    boolean mouseDragged(double my) {
        if (!scrollbar.isDragging()) return false;
        dragScroll(my);
        return true;
    }

    boolean mouseReleased() {
        if (!scrollbar.isDragging()) return false;
        scrollbar.mouseReleased();
        return true;
    }

    boolean mouseScrolled(double mx, double notches) {
        if (maxScroll <= 0 || mx > right + 14) return false;
        commitEdit();
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - notches * 16));
        return true;
    }

    boolean keyPressed(int keyCode) {
        if (isEditing()) {
            for (NumberStepper s : steppers.values()) s.keyPressed(keyCode);
            // Nothing else reacts while a number is typed.
            return true;
        }
        if (keyCode == 256 && popupOpen()) {
            dropdown = null;
            return true;
        }
        return false;
    }

    boolean charTyped(char c) {
        if (!isEditing()) return false;
        for (NumberStepper s : steppers.values()) s.charTyped(c);
        return true;
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
