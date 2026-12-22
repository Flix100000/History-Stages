package net.bananemdnsa.historystages.client.editor.graph.preview;

import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.graph.card.CardFit;
import net.bananemdnsa.historystages.client.editor.graph.card.StageCardContent;
import net.bananemdnsa.historystages.client.editor.graph.card.StageCardRenderer;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.bananemdnsa.historystages.data.graph.look.WindowLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The stage window in a look editor's preview: a made-up stage drawn by the real card renderer. */
public final class LookPreview {

    private static final int PAD = StageCardRenderer.PAD;
    /** Room above an entry block it is scrolled to, so its heading is in view with it. */
    private static final int HEADING_LEAD = 18;
    private static final int FRAME_GAP = 5;

    private final StageCardContent sample = StageCardContent.sample();
    private final Scrollbar scrollbar = new Scrollbar();
    private StageCardRenderer card;

    private CardFit fit;
    private int x, y;
    private float scroll;
    private final Anim smoothScroll = new Anim();
    private String target;
    private boolean scrollToTarget;
    private boolean overBody;

    /** Scrolls the body to this block (see {@link StageCardRenderer.Part}) once; null leaves it alone. */
    public void showBlock(String block) {
        if (Objects.equals(block, target)) return;
        target = block;
        scrollToTarget = block != null;
    }

    /** The stage card for the sample stage, centred in {@code x, y, w, h} and shrunk to fit. */
    public void renderCard(GuiGraphics g, Font font, WindowLook look, GraphStyleSource styles, boolean animations,
                           int areaX, int areaY, int areaW, int areaH, int mouseX, int mouseY) {
        if (card == null) card = new StageCardRenderer(font, look);
        card.setLook(look);
        card.setPreview(styles, animations);

        fit = CardFit.of(areaW, areaH, width -> new int[]{
                card.headerHeight(sample, width - PAD * 2), card.bodyHeight(sample, width - PAD * 2)});
        x = areaX + Math.round((areaW - fit.width() * fit.scale()) / 2f);
        y = areaY + Math.max(0, Math.round((areaH - fit.height() * fit.scale()) / 2f));
        int maxScroll = fit.bodyH() - fit.bodyVisible();
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        smoothScroll.approach(scroll, Timing.SCROLL_HALF_LIFE_MS);
        smoothScroll.settle(scroll, 0.5f);
        int scrolled = Math.round(Math.max(0, Math.min(maxScroll, smoothScroll.value())));

        int w = fit.width(), inner = w - PAD * 2;
        int bodyTop = bodyTop(), bodyBottom = bodyTop + fit.bodyVisible();
        int mx = (int) Math.floor((mouseX - x) / fit.scale());
        int my = (int) Math.floor((mouseY - y) / fit.scale());
        overBody = mx >= PAD && mx < PAD + inner && my >= bodyTop && my < bodyBottom;

        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(fit.scale(), fit.scale(), 1f);
        card.frame(g, 0, 0, w, fit.height(), 1f);
        card.headerBackground(g, 0, 0, w, PAD + fit.headerH() - 4);
        card.header(g, sample, PAD, PAD, inner, mx, my);
        StageCardRenderer.scissor(g, PAD, bodyTop, PAD + inner, bodyBottom);
        card.body(g, sample, PAD, bodyTop - scrolled, inner, overBody ? mx : -1, overBody ? my : -1);
        g.disableScissor();
        scrollbar.render(g, w - PAD + (PAD - Scrollbar.WIDTH) / 2, bodyTop, bodyBottom, scrolled, maxScroll, -1, -1);
        int[] button = card.buttonRect(PAD, w - PAD, fit.height() - PAD);
        boolean over = mx >= button[0] && mx < button[0] + button[2] && my >= button[1] && my < button[1] + button[3];
        card.button(g, Component.translatable("editor.historystages.close"), button, over ? 1f : 0f);
        g.pose().popPose();

        if (scrollToTarget) {
            scrollToTarget = false;
            for (StageCardRenderer.Part p : card.parts()) {
                if (!p.block().equals(target)) continue;
                int lead = "entries".equals(p.tab()) ? HEADING_LEAD : 2;
                scroll = Math.max(0, Math.min(maxScroll, p.y() + scrolled - bodyTop - lead));
                break;
            }
        }
    }

    private int bodyTop() {
        return PAD + fit.headerH();
    }

    public boolean contains(double mx, double my) {
        return fit != null && mx >= x && mx < x + fit.width() * fit.scale()
                && my >= y && my < y + fit.height() * fit.scale();
    }

    public void scroll(double notches) {
        scroll -= (float) notches * 22;
    }

    /** The stage window tab the thing under the point belongs to; the frame is what nothing else covers. */
    public String partAt(double mx, double my) {
        if (!contains(mx, my)) return null;
        for (StageCardRenderer.Part p : card.parts()) {
            int[] r = onScreen(p);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) return p.tab();
        }
        return "frame";
    }

    /** What a tab of the stage window editor changes, as last drawn. */
    public List<int[]> partRects(String tab) {
        if (fit == null) return List.of();
        if ("frame".equals(tab)) {
            // Clear of the edge: border, corners and accent are what the author is looking at.
            return List.of(new int[]{x - FRAME_GAP, y - FRAME_GAP, Math.round(fit.width() * fit.scale()) + FRAME_GAP * 2,
                    Math.round(fit.height() * fit.scale()) + FRAME_GAP * 2});
        }
        List<int[]> out = new ArrayList<>();
        for (StageCardRenderer.Part p : card.parts()) if (p.tab().equals(tab)) out.add(onScreen(p));
        return out;
    }

    /** Body parts end where the body is cut off; one scrolled out has no height left. */
    private int[] onScreen(StageCardRenderer.Part p) {
        int top = p.y(), bottom = p.y() + p.h();
        if ("text".equals(p.tab()) || "entries".equals(p.tab())) {
            top = Math.max(top, bodyTop());
            bottom = Math.min(bottom, bodyTop() + fit.bodyVisible());
        }
        int x0 = x + Math.round(p.x() * fit.scale()) - 1, y0 = y + Math.round(top * fit.scale()) - 1;
        if (bottom <= top) return new int[]{x0, y0, 0, 0};
        return new int[]{x0, y0, Math.round(p.w() * fit.scale()) + 2, Math.round((bottom - top) * fit.scale()) + 2};
    }

    /** The name the card preview cut short under the cursor, for the screen's tooltip. */
    public String hoveredName() {
        return card == null || !overBody ? null : card.hoveredName();
    }
}
