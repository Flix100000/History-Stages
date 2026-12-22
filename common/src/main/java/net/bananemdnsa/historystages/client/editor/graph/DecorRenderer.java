package net.bananemdnsa.historystages.client.editor.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.AuraMotion;
import net.bananemdnsa.historystages.data.graph.EntityIconLod;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.decor.DecorLayout;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorPaintOrder;
import net.bananemdnsa.historystages.data.graph.decor.GraphDecorData;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Draws the decoration layer: pictures, text boxes and icons the pack author placed on the map.
 *
 * <p>Everything that does not change while the map pans — which objects a player sees, the
 * wrapped lines of every text box, parsed colours, item stacks — is worked out once into a draw
 * list and only rebuilt when the decoration, the stage model or the grid size changes. A frame
 * then only places, culls and draws. Positions are looked up per frame, because a pinned object
 * has to follow its stage while it is being dragged.
 */
final class DecorRenderer {

    /** Hidden-for-players objects in the editor. */
    private static final float EDITOR_FADE = 0.4f;
    private static final QuadBatch IMAGE_BATCH = new QuadBatch();
    /** What sits in {@link #IMAGE_BATCH}, to keep overlapping pictures in list order. */
    private static final DecorPaintOrder IMAGE_ORDER = new DecorPaintOrder();
    /** Missing pictures are reported once, not once per frame. */
    private static final Set<String> WARNED = new HashSet<>();

    private record Entry(DecorObject o, float alpha, ResourceLocation texture, ItemStack stack,
                         List<FormattedCharSequence> lines, int textRgb, int backRgb, int frameRgb) {}

    private final GraphCamera camera;
    private boolean editor;
    private StageGraphModel model;

    private GraphDecorData.Snapshot builtFor;
    private StageGraphModel builtModel;
    private int builtCell = -1;
    private List<Entry> entries = List.of();
    /** Where this pass has drawn models; see {@link #clearIconDepth}. */
    private final List<double[]> iconBounds = new ArrayList<>();

    DecorRenderer(GraphCamera camera) {
        this.camera = camera;
    }

    void setEditor(boolean editor) {
        if (this.editor != editor) builtFor = null;
        this.editor = editor;
    }

    void setModel(StageGraphModel model) {
        this.model = model;
    }

    /** Draws one layer. Called twice a frame, inside the map's clip and pan pose. */
    void draw(GuiGraphics g, Font font, DecorObject.Layer layer, int canvasRgb) {
        if (model == null) return;
        rebuildIfStale(font);
        if (entries.isEmpty()) return;
        float cell = camera.cellSize() * camera.zoom();
        long now = System.currentTimeMillis();
        boolean animate = GraphConfig.GRAPH.animations.get();
        iconBounds.clear();
        for (Entry e : entries) {
            if (e.o().layer() != layer) continue;
            float[] c = centre(e.o());
            if (c == null) continue;
            float w = (float) (e.o().w() * cell), h = (float) (e.o().h() * cell);
            double[] bounds = DecorLayout.bounds(c[0], c[1], w, h, e.o().rotation());
            if (offScreen(bounds)) continue;
            if (overlapsIcon(bounds)) clearIconDepth(g);
            switch (e.o().kind()) {
                case IMAGE -> {
                    if (IMAGE_ORDER.needsFlush(e.texture(), bounds)) flushImages();
                    IMAGE_ORDER.add(e.texture(), bounds);
                    drawImage(g, e, c[0], c[1], w, h, now, animate);
                }
                case TEXT -> {
                    // Text goes straight to the screen, so pictures listed before it must land first.
                    flushImages();
                    drawText(g, font, e, c[0], c[1]);
                }
                case ITEM, ENTITY -> {
                    flushImages();
                    if (drawIcon(g, e, c[0], c[1], w, canvasRgb)) {
                        // A creature may reach past its box.
                        double pad = w / 4;
                        iconBounds.add(new double[]{bounds[0] - pad, bounds[1] - pad, bounds[2] + pad, bounds[3] + pad});
                    }
                }
            }
        }
        flushImages();
        if (!iconBounds.isEmpty()) clearIconDepth(g);
    }

    private static void flushImages() {
        IMAGE_BATCH.flush();
        IMAGE_ORDER.clear();
    }

    private boolean overlapsIcon(double[] bounds) {
        for (double[] icon : iconBounds) if (DecorPaintOrder.overlap(icon, bounds)) return true;
        return false;
    }

    /**
     * Item and creature models are drawn at a raised depth and would punch through whatever comes
     * after them: later decoration on top of them, and the stages. Clearing depth inside the
     * map's clip puts them back behind; everything already on screen stays as it is.
     */
    private void clearIconDepth(GuiGraphics g) {
        flushImages();
        g.flush();
        RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        iconBounds.clear();
    }

    // --- draw list ---------------------------------------------------------------------------

    private void rebuildIfStale(Font font) {
        GraphDecorData.Snapshot snap = GraphDecorData.get();
        int cell = camera.cellSize();
        if (snap == builtFor && model == builtModel && cell == builtCell) return;
        builtFor = snap;
        builtModel = model;
        builtCell = cell;
        List<Entry> out = new ArrayList<>(snap.objects().size());
        for (DecorObject o : snap.objects()) {
            boolean shown = DecorLayout.visible(o.visibility(), DecorRenderer::unlocked);
            if (!shown && !editor) continue;
            float alpha = (float) o.opacity() * (shown ? 1f : EDITOR_FADE);
            switch (o.kind()) {
                case IMAGE -> {
                    ResourceLocation tex = texture(o.texture());
                    if (tex != null) out.add(new Entry(o, alpha, tex, null, null, 0, 0, 0));
                }
                case TEXT -> {
                    int wrap = Math.max(8, (int) Math.floor(o.w() * cell) - 2 * o.padding());
                    List<FormattedCharSequence> lines = font.split(GraphText.packText(o.text()), wrap);
                    out.add(new Entry(o, alpha, null, null, lines, rgb(o.textColor()), rgb(o.backColor()),
                            o.frameColor().isEmpty() ? -1 : rgb(o.frameColor())));
                }
                case ITEM -> {
                    ItemStack stack = stack(o.iconId());
                    if (!stack.isEmpty()) out.add(new Entry(o, alpha, null, stack, null, 0, 0, 0));
                }
                case ENTITY -> out.add(new Entry(o, alpha, null, null, null, 0, 0, 0));
            }
        }
        entries = out;
    }

    /**
     * A stage that does not exist counts as not unlocked. Asked of the stages themselves and not
     * of the map: a stage the map leaves out can still be unlocked.
     */
    private static boolean unlocked(String key) {
        String id = key.substring(2);
        boolean exists = key.startsWith("i:") ? StageManager.getIndividualStages().containsKey(id)
                : StageManager.getStages().containsKey(id);
        return exists && GraphUnlocks.isUnlocked(key);
    }

    /**
     * Found pictures by path. A drag rebuilds the draw list every frame, and asking the resource
     * manager for every picture each time is a walk over all packs. Cleared when the graph opens,
     * so a resource reload is picked up.
     */
    private static final java.util.Map<String, java.util.Optional<ResourceLocation>> FOUND = new java.util.HashMap<>();

    static void clearTextureCache() {
        FOUND.clear();
    }

    private static ResourceLocation texture(String path) {
        return FOUND.computeIfAbsent(path, p -> {
            ResourceLocation rl = ResourceLocation.tryParse(p);
            if (rl != null && Minecraft.getInstance().getResourceManager().getResource(rl).isPresent()) {
                return java.util.Optional.of(rl);
            }
            if (WARNED.add(p)) DebugLogger.warn("Stage Graph", "Decoration picture " + p + " was not found; it is not drawn.");
            return java.util.Optional.empty();
        }).orElse(null);
    }

    private static ItemStack stack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item item = rl == null ? null : BuiltInRegistries.ITEM.get(rl);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static int rgb(String hex) {
        return GraphColors.parse(hex, 0xFFFFFF);
    }

    // --- placing -----------------------------------------------------------------------------

    /** Screen centre in the pan pose's pixel grid, or null for an orphan. */
    private float[] centre(DecorObject o) {
        double[] pos = DecorLayout.position(o, key -> {
            StageGraphModel.Node node = model.nodes().get(key);
            if (node == null) return null;
            GraphPos p = node.pos();
            return new double[]{p.x(), p.y()};
        });
        if (pos == null) return null;
        double cell = (double) camera.cellSize() * camera.zoom();
        return new float[]{(float) (Math.floor(camera.panX()) + pos[0] * cell),
                (float) (Math.floor(camera.panY()) + pos[1] * cell)};
    }

    private boolean offScreen(double[] b) {
        return b[2] < camera.viewX() || b[0] > camera.viewX() + camera.viewW()
                || b[3] < camera.viewY() || b[1] > camera.viewY() + camera.viewH();
    }

    // --- kinds -------------------------------------------------------------------------------

    private static void drawImage(GuiGraphics g, Entry e, float cx, float cy, float w, float h,
                                  long now, boolean animate) {
        int a = Math.round(255 * e.alpha());
        if (a < 1) return; // QuadBatch reads alpha 0 as opaque
        // An animated texture is a strip of frames; a GUI texture does not tick on its own.
        AuraTextures.Info info = AuraTextures.get(e.o().texture());
        int frames = Math.max(1, info.frameCount());
        int frame = AuraMotion.frameIndex(now, frames, info.frametimeTicks(), animate);
        double rad = Math.toRadians(e.o().rotation());
        float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
        float hw = w / 2f, hh = h / 2f;
        Matrix4f m = g.pose().last().pose();
        // Corner (x, y) turned by rad with screen y down: (x·cos − y·sin, x·sin + y·cos).
        IMAGE_BATCH.quad(e.texture(), m,
                cx + (-hw * cos - hh * sin), cy + (-hw * sin + hh * cos),   // bottom-left
                cx + (hw * cos - hh * sin), cy + (hw * sin + hh * cos),     // bottom-right
                cx + (hw * cos + hh * sin), cy + (hw * sin - hh * cos),     // top-right
                cx + (-hw * cos + hh * sin), cy + (-hw * sin - hh * cos),   // top-left
                0f, frame / (float) frames, 1f, (frame + 1) / (float) frames, (a << 24) | 0xFFFFFF);
    }

    private void drawText(GuiGraphics g, Font font, Entry e, float cx, float cy) {
        DecorObject o = e.o();
        int cell = camera.cellSize();
        float boxW = (float) (o.w() * cell), boxH = (float) (o.h() * cell);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float) o.rotation()));
        g.pose().scale(camera.zoom(), camera.zoom(), 1f);
        int x0 = Math.round(-boxW / 2f), y0 = Math.round(-boxH / 2f);
        int x1 = Math.round(boxW / 2f), y1 = Math.round(boxH / 2f);
        int back = Math.round(255 * e.alpha() * (float) o.backOpacity());
        if (back > 0) g.fill(x0, y0, x1, y1, (back << 24) | e.backRgb());
        int textA = Math.round(255 * e.alpha());
        if (e.frameRgb() >= 0 && textA >= 4) g.renderOutline(x0, y0, x1 - x0, y1 - y0, (textA << 24) | e.frameRgb());
        // Font treats an alpha under 4 as "no alpha given" and draws it opaque.
        if (textA >= 4) {
            int y = y0 + o.padding();
            for (FormattedCharSequence line : e.lines()) {
                if (y + font.lineHeight > y1 - o.padding() + 1) break;
                g.drawString(font, line, x0 + o.padding(), y, (textA << 24) | e.textRgb(), false);
                y += font.lineHeight;
            }
        }
        g.pose().popPose();
    }

    private boolean drawIcon(GuiGraphics g, Entry e, float cx, float cy, float side, int canvasRgb) {
        if (side < 6f) return false;
        DecorObject o = e.o();
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float) o.rotation()));
        boolean drawn;
        if (o.kind() == DecorObject.Kind.ITEM) {
            g.pose().pushPose();
            g.pose().scale(side / 16f, side / 16f, 1f);
            g.renderItem(e.stack(), -8, -8);
            g.pose().popPose();
            drawn = true;
        } else {
            drawn = drawCreature(g, o.iconId(), side, e.alpha());
        }
        // Models ignore alpha, so a faded icon gets a veil in the canvas colour instead.
        float veil = 1f - Math.min(1f, e.alpha());
        if (drawn && veil > 0.01f) {
            int half = Math.round(side / 2f);
            g.pose().translate(0, 0, 400);
            g.fill(-half, -half, half, half, (Math.round(255 * veil) << 24) | canvasRgb);
        }
        g.pose().popPose();
        return drawn;
    }

    private static boolean drawCreature(GuiGraphics g, String id, float side, float alpha) {
        ResolvedStyle.Extras style = ResolvedStyle.Extras.DEFAULT;
        boolean broken = EntityIcons.isBroken(id);
        ResourceLocation still = null;
        if (!broken && !EntityIconLod.useModel(side)) {
            still = EntitySnapshots.get(id, style);
            broken = EntitySnapshots.failed(id, style);
        }
        switch (EntityIconLod.choose(side, true, broken, still != null)) {
            case MODEL -> {
                return EntityIcons.render(g, id, 0, 0, side, style);
            }
            case STILL -> {
                // A still is a plain picture and fades by itself; no veil needed.
                int a = Math.round(255 * Math.min(1f, alpha));
                if (a < 1) return false; // QuadBatch reads alpha 0 as opaque
                float half = side * EntityIconLod.stillCover(style.entityZoom()) / 2f;
                QuadBatch batch = IMAGE_BATCH;
                batch.rect(still, g.pose().last().pose(), -half, -half, half, half, (a << 24) | 0xFFFFFF);
                batch.flush();
                return false;
            }
            default -> {
                return false;
            }
        }
    }
}
