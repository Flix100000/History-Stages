package net.bananemdnsa.historystages.client.editor.paste;

import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.MouseButtonEvent;
import net.bananemdnsa.historystages.api.editor.widget.AbstractModalScreen;
import net.bananemdnsa.historystages.client.editor.widget.dialog.FormatTextArea;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * "Paste list": the author drops a list or a whole script on the left, the right side shows what
 * was found and where each id will land. Nothing is added until the button is pressed.
 */
public final class PasteIdListScreen extends AbstractModalScreen {

    /** What the confirm button hands back: ids per tab, ready for {@code addIfAbsent}. */
    public record Picked(List<String> items, List<String> tags, List<String> mods) {
        public int size() {
            return items.size() + tags.size() + mods.size();
        }
    }

    // Same field look as the other text dialogs (see AbstractInputScreen).
    private static final int FIELD_BG = 0xFF0D0D0D;
    private static final int FIELD_BORDER = 0xFF4A4A4A;
    private static final int GOLD = 0xFFFFCC00;
    private static final int RED = 0xFFE06060;
    private static final int GREY = 0xFF888888;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int LINE_H = 11;

    private final PastedIdSorter.Lookup lookup;
    private final Supplier<PastedIdSorter.Existing> existing;
    private final Consumer<Picked> onDone;
    private final FormatTextArea area;

    private PastedIdSorter.Result result =
            new PastedIdSorter.Result(List.of(), List.of(), List.of(), List.of(), List.of());

    private boolean takeItems = true;
    private boolean takeTags = true;
    private boolean takeMods = true;
    // Off by default: an unknown id locks nothing until its mod is installed, which is only what
    // somebody wants when preparing a stage for a mod they have not added yet.
    private boolean takeUnknown = false;

    /** Checkbox rows drawn last frame, so a click hits what is on screen: {x, y, w, group}. */
    private final List<int[]> checkHits = new ArrayList<>();

    public PasteIdListScreen(Screen parent, String stageName, PastedIdSorter.Lookup lookup,
                             Supplier<PastedIdSorter.Existing> existing, Consumer<Picked> onDone) {
        super(parent, Component.translatable("editor.historystages.paste.title", stageName));
        this.lookup = lookup;
        this.existing = existing;
        this.onDone = onDone;
        this.area = new FormatTextArea(net.minecraft.client.Minecraft.getInstance().font, 65536);
        this.area.setHint(Component.translatable("editor.historystages.paste.hint").getString());
        this.area.setFocused(true);
        this.area.setKeepPastedLineBreaks(true);
        this.area.setOnChange(text -> resort());
    }

    private void resort() {
        result = PastedIdSorter.sort(IdListParser.parse(area.getValue()), lookup, existing.get());
    }

    @Override
    protected int dialogWidth() {
        return Math.min(460, this.width - 40);
    }

    @Override
    protected int contentHeight() {
        // Fixed per init, see AbstractModalScreen: a growing height would make the box jump.
        return Math.max(90, Math.min(200, this.height - 110));
    }

    @Override
    protected Component confirmLabel() {
        return Component.translatable("editor.historystages.paste.confirm", picked().size());
    }

    @Override
    protected boolean canConfirm() {
        return picked().size() > 0;
    }

    // Typing in the field must not add the list by accident.
    @Override
    protected boolean confirmOnEnter() {
        return false;
    }

    @Override
    protected void onConfirm() {
        Picked picked = picked();
        this.minecraft.gui.setScreen(parent);
        onDone.accept(picked);
    }

    private Picked picked() {
        List<String> items = new ArrayList<>(takeItems ? result.items() : List.of());
        List<String> tags = new ArrayList<>(takeTags ? result.tags() : List.of());
        List<String> mods = new ArrayList<>(takeMods ? result.mods() : List.of());
        if (takeUnknown) {
            for (String shown : result.unknown()) {
                if (shown.startsWith("#")) tags.add(shown.substring(1));
                else if (shown.startsWith("@")) mods.add(shown.substring(1));
                else items.add(shown);
            }
        }
        return new Picked(items, tags, mods);
    }

    /** The confirm button, kept so its label can carry the live count. */
    private net.minecraft.client.gui.components.AbstractButton confirmButton;

    @Override
    protected void init() {
        super.init();
        // The base adds confirm first, before cancel, and this dialog adds no widgets of its own.
        confirmButton = null;
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractButton b) {
                confirmButton = b;
                break;
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (confirmButton != null) {
            confirmButton.setMessage(confirmLabel());
            confirmButton.active = canConfirm();
        }
    }

    @Override
    protected void renderContent(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        int h = contentHeight();
        int half = (w - 8) / 2;

        // Left: the field.
        g.fill(x, y, x + half, y + h, area.isFocused() ? GOLD : FIELD_BORDER);
        g.fill(x + 1, y + 1, x + half - 1, y + h - 1, FIELD_BG);
        area.setBounds(x + 1, y + 1, half - 2, h - 2);
        area.render(g, mouseX, mouseY);

        // Right: what was found.
        int rx = x + half + 8;
        int rw = w - half - 8;
        g.fill(rx, y, rx + rw, y + h, FIELD_BORDER);
        g.fill(rx + 1, y + 1, rx + rw - 1, y + h - 1, 0xFF0A0A0A);
        checkHits.clear();

        int cx = rx + 5;
        int cy = y + 5;
        int textW = rw - 10;
        if (result.addable() == 0 && result.unknown().isEmpty() && result.alreadyPresent().isEmpty()) {
            g.text(font, Component.translatable("editor.historystages.paste.empty"), cx, cy, GREY, false);
            return;
        }
        g.text(font, Component.translatable("editor.historystages.paste.summary",
                result.addable(), result.unknown().size(), result.alreadyPresent().size()), cx, cy, GOLD, false);
        cy += LINE_H + 4;

        int bottom = y + h - 4;
        cy = group(g, 0, "editor.historystages.paste.group.items", result.items(), takeItems, TEXT, cx, cy, textW, bottom);
        cy = group(g, 1, "editor.historystages.paste.group.tags", prefixed("#", result.tags()), takeTags, TEXT, cx, cy, textW, bottom);
        cy = group(g, 2, "editor.historystages.paste.group.mods", prefixed("@", result.mods()), takeMods, TEXT, cx, cy, textW, bottom);
        cy = group(g, 3, "editor.historystages.paste.group.unknown", result.unknown(), takeUnknown, RED, cx, cy, textW, bottom);
        if (!result.unknown().isEmpty() && cy + LINE_H <= bottom) {
            g.text(font, font.plainSubstrByWidth(
                    Component.translatable("editor.historystages.paste.unknown_hint").getString(), textW),
                    cx + 12, cy, GREY, false);
            cy += LINE_H + 2;
        }
        if (!result.alreadyPresent().isEmpty() && cy + LINE_H <= bottom) {
            String line = Component.translatable("editor.historystages.paste.already",
                    String.join(", ", result.alreadyPresent())).getString();
            g.text(font, ellipsize(line, textW), cx, cy, GREY, false);
        }
    }

    private int group(GuiGraphicsExtractor g, int id, String key, List<String> ids, boolean on, int colour,
                      int x, int y, int w, int bottom) {
        if (ids.isEmpty() || y + LINE_H > bottom) return y;
        g.fill(x, y, x + 9, y + 9, colour == RED ? 0xFF804040 : 0xFF777777);
        g.fill(x + 1, y + 1, x + 8, y + 8, 0xFF000000);
        if (on) g.fill(x + 2, y + 2, x + 7, y + 7, colour == RED ? RED : GOLD);
        g.text(font, Component.translatable(key, ids.size()), x + 13, y + 1, on ? colour : GREY, false);
        checkHits.add(new int[]{x, y, w, id});
        y += LINE_H;
        if (y + LINE_H <= bottom) {
            g.text(font, ellipsize(String.join(", ", ids), w - 12), x + 12, y, 0xFF999999, false);
            y += LINE_H;
        }
        return y + 3;
    }

    private static List<String> prefixed(String prefix, List<String> ids) {
        List<String> out = new ArrayList<>(ids.size());
        for (String id : ids) out.add(prefix + id);
        return out;
    }

    private String ellipsize(String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("…")) + "…";
    }

    // ============ Input ============

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!isOpenSettled()) return true;
        if (area.mouseClicked(mx, my, button)) return true;
        for (int[] hit : checkHits) {
            if (button == 0 && mx >= hit[0] && mx < hit[0] + hit[2] && my >= hit[1] && my < hit[1] + LINE_H) {
                switch (hit[3]) {
                    case 0 -> takeItems = !takeItems;
                    case 1 -> takeTags = !takeTags;
                    case 2 -> takeMods = !takeMods;
                    default -> takeUnknown = !takeUnknown;
                }
                return true;
            }
        }
        if (!area.contains(mx, my)) area.setFocused(false);
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return area.mouseDragged(mx, my) || super.mouseDragged(new MouseButtonEvent(mx, my, new MouseButtonInfo(button, 0)), dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        return area.mouseScrolled(mx, my, scrollY) || super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode != 256 && area.keyPressed(keyCode, modifiers)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return charTyped((char) event.codepoint(), 0);
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return area.charTyped(codePoint) || super.charTyped(new CharacterEvent(codePoint));
    }
}
