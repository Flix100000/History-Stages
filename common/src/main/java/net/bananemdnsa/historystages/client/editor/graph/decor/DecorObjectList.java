package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.client.editor.graph.GraphText;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorVisibility;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every decoration object, frontmost first. The way to reach what the map does not give a click
 * on: locked, hidden, covered and broken objects.
 */
final class DecorObjectList extends DecorList {

    private static final int ICON_W = 11;
    private static final int BAD = 0xFFFF8A70;
    private static final int TAG = 0xFFC9A0FF;
    private static final int SELECTED = 0x40C9A0FF;
    private static final int HOVER = 0x18FFFFFF;

    /** Name and icon, worked out once per object: a drag swaps the whole list every frame. */
    private record Row(DecorObject o, String name, ItemStack icon) {}

    private final DecorEditor editor;
    private List<Row> rows = List.of();
    private List<DecorObject> builtFrom;
    private String lastSingle;

    DecorObjectList(DecorEditor editor) {
        this.editor = editor;
    }

    /** Follows the object list. */
    void update() {
        List<DecorObject> now = editor.objects();
        if (now != builtFrom) {
            Map<String, Row> old = new HashMap<>();
            for (Row r : rows) old.put(r.o().id(), r);
            List<Row> out = new ArrayList<>(now.size());
            for (DecorObject.Layer layer : List.of(DecorObject.Layer.ABOVE_LINES, DecorObject.Layer.BELOW_LINES)) {
                for (int i = now.size() - 1; i >= 0; i--) {
                    DecorObject o = now.get(i);
                    if (o.layer() == layer) out.add(row(o, old.get(o.id())));
                }
            }
            rows = out;
            builtFrom = now;
        }
    }

    /** Brings a newly selected object into view. Needs the bounds it is about to be drawn in. */
    void followSelection() {
        List<DecorObject> selected = editor.selected();
        String single = selected.size() == 1 ? selected.get(0).id() : null;
        if (single != null && !single.equals(lastSingle)) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).o().id().equals(single)) reveal(i);
        }
        lastSingle = single;
    }

    private static Row row(DecorObject o, Row before) {
        if (before != null && before.o().kind() == o.kind() && before.o().text().equals(o.text())
                && before.o().texture().equals(o.texture()) && before.o().iconId().equals(o.iconId())) {
            return new Row(o, before.name(), before.icon());
        }
        return new Row(o, nameOf(o), iconOf(o));
    }

    /** What an author would call the object; the raw id when what it shows is gone. */
    static String nameOf(DecorObject o) {
        ResourceLocation rl = ResourceLocation.tryParse(o.iconId());
        return switch (o.kind()) {
            case IMAGE -> o.texture().substring(o.texture().lastIndexOf('/') + 1);
            case TEXT -> GraphText.packText(o.text()).getString().replace('\n', ' ');
            case ITEM -> rl == null || !BuiltInRegistries.ITEM.containsKey(rl) ? o.iconId()
                    : BuiltInRegistries.ITEM.get(rl).getDescription().getString();
            case ENTITY -> rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl) ? o.iconId()
                    : BuiltInRegistries.ENTITY_TYPE.get(rl).getDescription().getString();
        };
    }

    private static ItemStack iconOf(DecorObject o) {
        if (o.kind() == DecorObject.Kind.ITEM) return DecorRenderer.stack(o.iconId());
        ResourceLocation rl = ResourceLocation.tryParse(o.iconId());
        if (o.kind() != DecorObject.Kind.ENTITY || rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) return ItemStack.EMPTY;
        SpawnEggItem egg = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(rl));
        return egg == null ? ItemStack.EMPTY : new ItemStack(egg);
    }

    @Override
    int size() {
        return rows.size();
    }

    private String tag(DecorObject o) {
        if (DecorRenderer.isMissing(o)) return t("tag.missing");
        if (editor.isOrphan(o)) return t("tag.lost_stage");
        if (o.visibility().type() == DecorVisibility.Type.ALWAYS) return "";
        return t(o.visibility().type() == DecorVisibility.Type.FROM ? "visible.from" : "visible.until")
                + " " + editor.stageLabel(o.visibility().stage());
    }

    private boolean isBad(DecorObject o) {
        return DecorRenderer.isMissing(o) || editor.isOrphan(o);
    }

    @Override
    void drawRow(GuiGraphics g, Font font, int index, int rowY, int right, boolean hovered, int mx, int my) {
        Row row = rows.get(index);
        DecorObject o = row.o();
        if (editor.isSelected(o.id())) g.fill(x, rowY, right, rowY + ROW_H, SELECTED);
        else if (hovered) g.fill(x, rowY, right, rowY + ROW_H, HOVER);
        boolean hidden = editor.isHidden(o.id());
        int lockX = lockX(right), eyeX = eyeX(right);

        drawIcon(g, font, row, x + 2, rowY + 2);
        int textX = x + 2 + ICON_W + 2;
        int room = eyeX - 3 - textX;
        String tag = tag(o);
        if (!tag.isEmpty()) {
            tag = MarqueeText.truncate(font, tag, room / 2);
            int tagW = font.width(tag);
            g.drawString(font, tag, eyeX - 3 - tagW, rowY + 3, isBad(o) ? BAD : TAG, false);
            room -= tagW + 4;
        }
        g.drawString(font, MarqueeText.truncate(font, row.name(), room), textX, rowY + 3, hidden ? 0xFF777777 : 0xFFDDDDDD, false);

        drawEye(g, eyeX, rowY + 3, !hidden, hovered && onEye(mx, right));
        drawLock(g, lockX, rowY + 2, o.extra().locked(), hovered && onLock(mx, right));
    }

    private static int lockX(int right) {
        return right - 9;
    }

    private static int eyeX(int right) {
        return right - 21;
    }

    private static boolean onLock(double mx, int right) {
        return mx >= lockX(right) - 2;
    }

    private static boolean onEye(double mx, int right) {
        return !onLock(mx, right) && mx >= eyeX(right) - 2;
    }

    private static void drawIcon(GuiGraphics g, Font font, Row row, int ix, int iy) {
        if (!row.icon().isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(ix, iy, 0);
            // Flat enough to stay below the menus drawn over the panel.
            g.pose().scale(9 / 16f, 9 / 16f, 0.1f);
            g.renderItem(row.icon(), 0, 0);
            g.pose().popPose();
            return;
        }
        if (row.o().kind() == DecorObject.Kind.IMAGE) {
            g.renderOutline(ix, iy + 1, 9, 7, 0xFF9FB4C8);
            g.fill(ix + 2, iy + 5, ix + 7, iy + 7, 0xFF7FA070);
            g.fill(ix + 3, iy + 4, ix + 5, iy + 5, 0xFF7FA070);
            g.fill(ix + 6, iy + 3, ix + 7, iy + 4, 0xFFFFCC00);
            return;
        }
        String letter = row.o().kind() == DecorObject.Kind.TEXT ? "T" : "?";
        g.drawString(font, letter, ix + 2, iy + 1, 0xFFC8C8C8, false);
    }

    private static void drawEye(GuiGraphics g, int ex, int ey, boolean open, boolean hot) {
        int c = hot ? 0xFFFFFFFF : open ? 0xFF9A9A9A : 0xFF555555;
        if (open) {
            g.fill(ex + 2, ey, ex + 7, ey + 1, c);
            g.fill(ex + 1, ey + 1, ex + 2, ey + 2, c);
            g.fill(ex + 7, ey + 1, ex + 8, ey + 2, c);
            g.fill(ex, ey + 2, ex + 1, ey + 4, c);
            g.fill(ex + 8, ey + 2, ex + 9, ey + 4, c);
            g.fill(ex + 1, ey + 4, ex + 2, ey + 5, c);
            g.fill(ex + 7, ey + 4, ex + 8, ey + 5, c);
            g.fill(ex + 2, ey + 5, ex + 7, ey + 6, c);
            g.fill(ex + 3, ey + 2, ex + 6, ey + 4, c);
        } else {
            g.fill(ex, ey + 3, ex + 9, ey + 4, c);
        }
    }

    private static void drawLock(GuiGraphics g, int lx, int ly, boolean locked, boolean hot) {
        int c = hot ? 0xFFFFFFFF : locked ? 0xFFFFCC00 : 0xFF555555;
        g.fill(lx, ly + 4, lx + 7, ly + 9, c);
        g.fill(lx + 1, ly + 1, lx + 2, ly + 4, c);
        g.fill(lx + 2, ly, lx + 5, ly + 1, c);
        // An open shackle does not reach back down.
        g.fill(lx + 5, ly + 1, lx + 6, ly + (locked ? 4 : 2), c);
    }

    @Override
    void clickRow(int index, double mx, double my, int button) {
        String id = rows.get(index).o().id();
        if (button == 1) editor.menuInList(id, mx, my);
        else if (button != 0) return;
        else if (onLock(mx, right())) editor.toggleLocked(id);
        else if (onEye(mx, right())) editor.toggleHidden(id);
        else editor.clickInList(id);
    }

    /** {key, text} for what the mouse rests on, or null. */
    String[] tooltip(int mx, int my) {
        int row = rowAt(mx, my);
        if (row < 0) return null;
        Row r = rows.get(row);
        DecorObject o = r.o();
        if (onLock(mx, right())) return new String[]{"lock:" + o.id(), t(o.extra().locked() ? "tip.unlock" : "tip.lock")};
        if (onEye(mx, right())) return new String[]{"eye:" + o.id(), t(editor.isHidden(o.id()) ? "tip.show" : "tip.hide")};
        String text = r.name();
        if (DecorRenderer.isMissing(o)) {
            text += "\n\u00a7c" + Component.translatable("editor.historystages.graph.decor.tip.missing",
                    o.kind() == DecorObject.Kind.IMAGE ? o.texture() : o.iconId()).getString();
        }
        if (editor.isOrphan(o)) {
            text += "\n\u00a7c" + Component.translatable("editor.historystages.graph.decor.tip.lost_stage",
                    editor.stageLabel(o.pin())).getString();
        }
        String tag = tag(o);
        if (!tag.isEmpty() && !isBad(o)) text += "\n\u00a77" + tag;
        return new String[]{"row:" + o.id(), text};
    }

    private static String t(String key) {
        return Component.translatable("editor.historystages.graph.decor." + key).getString();
    }
}
