package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** The strip under the title bar while decorating: adding, snapping and the player view. */
public final class DecorToolbar {

    public static final int HEIGHT = 20;

    private static final int BUTTON_H = 14;
    private static final int GAP = 4;
    private static final int PAD = 6;

    private record Item(StyledButton button, String label, String tip) {}

    private final DecorEditor editor;
    private final List<Item> adds = new ArrayList<>();
    /** Stands in for the four when the window is too narrow for them. */
    private final Item addMenu;
    private final Item snap, player;
    private int x, y, w;
    private List<Item> shown = List.of();

    public DecorToolbar(DecorEditor editor) {
        this.editor = editor;
        adds.add(item("kind.image", "add.image", () -> editor.addKind(DecorObject.Kind.IMAGE, null)));
        adds.add(item("kind.text", "add.text", () -> editor.addKind(DecorObject.Kind.TEXT, null)));
        adds.add(item("kind.item", "add.item", () -> editor.addKind(DecorObject.Kind.ITEM, null)));
        adds.add(item("kind.entity", "add.creature", () -> editor.addKind(DecorObject.Kind.ENTITY, null)));
        addMenu = item("toolbar.add", "toolbar.add.tip", this::openAddMenu);
        snap = item("toolbar.snap", "toolbar.snap.tip", editor::toggleSnapping);
        player = item("toolbar.player", "toolbar.player.tip", () -> editor.setPlayerView(!editor.playerView()));
    }

    private static Item item(String label, String tip, Runnable press) {
        return new Item(StyledButton.of(Component.empty(), b -> press.run(), 0, 0, 10, BUTTON_H), t(label), t(tip));
    }

    private void openAddMenu() {
        ContextMenu menu = new ContextMenu();
        menu.addEntry(t("add.image"), () -> editor.addKind(DecorObject.Kind.IMAGE, null));
        menu.addEntry(t("add.text"), () -> editor.addKind(DecorObject.Kind.TEXT, null));
        menu.addEntry(t("add.item"), () -> editor.addKind(DecorObject.Kind.ITEM, null));
        menu.addEntry(t("add.creature"), () -> editor.addKind(DecorObject.Kind.ENTITY, null));
        editor.host().showContextMenu(menu, addMenu.button().getX(), y + HEIGHT);
    }

    public void setBounds(int x, int y, int w) {
        this.x = x;
        this.y = y;
        this.w = w;
    }

    public void render(GuiGraphics g, Font font, int mx, int my) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + w, y + HEIGHT, 0xFF17171B);
        g.fill(x, y + HEIGHT - 1, x + w, y + HEIGHT, 0x33FFFFFF);

        int right = x + w - PAD;
        right = place(font, player, right - width(font, player.label()), editor.playerView()) - GAP;
        right = place(font, snap, right - width(font, snap.label()), editor.snapping()) - GAP;

        int need = 0;
        for (Item i : adds) need += width(font, "+ " + i.label()) + GAP;
        boolean narrow = x + PAD + need > right;
        shown = new ArrayList<>(narrow ? List.of(addMenu) : adds);
        int left = x + PAD;
        for (Item i : shown) {
            String label = "+ " + i.label();
            i.button().setMessage(Component.literal(label));
            i.button().setX(left);
            i.button().setY(y + 2);
            i.button().setWidth(width(font, label));
            i.button().active = !editor.playerView();
            left += i.button().getWidth() + GAP;
        }
        snap.button().active = !editor.playerView();
        shown.add(snap);
        shown.add(player);
        for (Item i : shown) i.button().render(g, mx, my, 0f);

        String hint = editor.playerView() ? "" : t("toolbar.hint");
        int hintW = font.width(hint);
        if (hintW > 0 && hintW + 16 <= right - left) {
            g.drawString(font, hint, left + (right - left - hintW) / 2, y + 6, 0xFF888888, false);
        }
        g.pose().popPose();
    }

    private int place(Font font, Item item, int bx, boolean on) {
        Component label = Component.literal(item.label());
        item.button().setMessage(on ? label.copy().withStyle(ChatFormatting.GOLD) : label);
        item.button().setX(bx);
        item.button().setY(y + 2);
        item.button().setWidth(width(font, item.label()));
        return bx;
    }

    private static int width(Font font, String label) {
        return font.width(label) + 14;
    }

    private boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + HEIGHT;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (!contains(mx, my)) return false;
        for (Item i : shown) if (i.button().mouseClicked(mx, my, button)) return true;
        return true;
    }

    /** {key, text} for the button under the mouse, or null. */
    public String[] tooltip(int mx, int my) {
        if (!contains(mx, my)) return null;
        for (Item i : shown) {
            StyledButton b = i.button();
            if (mx >= b.getX() && mx < b.getX() + b.getWidth() && my >= b.getY() && my < b.getY() + b.getHeight()) {
                return new String[]{"toolbar:" + i.label(), i.tip()};
            }
        }
        return null;
    }

    private static String t(String key) {
        return Component.translatable("editor.historystages.graph.decor." + key).getString();
    }
}
