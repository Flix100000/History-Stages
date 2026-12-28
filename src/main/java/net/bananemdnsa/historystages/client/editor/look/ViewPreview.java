package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.graph.preview.LookPreview;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;

import java.util.List;

/** A preview with the sample graph view in it, and the stage card over it if there is one. */
abstract class ViewPreview implements PreviewPane.Scene {

    private final ViewScene view;
    private final LookPreview card;

    /** @param card null for the graph view alone */
    ViewPreview(ViewScene view, LookPreview card) {
        this.view = view;
        this.card = card;
    }

    private boolean overCard(double mx, double my) {
        return card != null && card.contains(mx, my);
    }

    @Override
    public String partAt(double mx, double my) {
        return overCard(mx, my) ? card.partAt(mx, my) : view.partAt(mx, my);
    }

    @Override
    public List<int[]> partRects(String tab) {
        return card != null ? card.partRects(tab) : view.partRects(tab);
    }

    @Override
    public int[] pointAt() {
        return view.pointAt();
    }

    @Override
    public void sweep(float zoom) {
        view.sweep(zoom);
    }

    @Override
    public void pan(double dx, double dy) {
        view.pan(dx, dy);
    }

    @Override
    public void settle() {
        view.settle();
    }

    @Override
    public void zoom(double mx, double my, double notches) {
        if (overCard(mx, my)) card.scroll(notches);
        else view.zoom(mx, my, notches);
    }

    @Override
    public void fit() {
        view.fit();
    }
}
