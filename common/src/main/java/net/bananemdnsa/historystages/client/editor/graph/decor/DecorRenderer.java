package net.bananemdnsa.historystages.client.editor.graph.decor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.graph.GraphCamera;
import net.bananemdnsa.historystages.client.editor.graph.GraphText;
import net.bananemdnsa.historystages.client.editor.graph.GraphUnlocks;
import net.bananemdnsa.historystages.client.editor.graph.QuadBatch;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraTextures;
import net.bananemdnsa.historystages.client.editor.graph.node.EntityIcons;
import net.bananemdnsa.historystages.client.editor.graph.node.EntitySnapshots;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.AuraMotion;
import net.bananemdnsa.historystages.data.graph.EntityIconLod;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.decor.DecorLayout;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorPaintOrder;
import net.bananemdnsa.historystages.data.graph.decor.DecorText;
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
public final class DecorRenderer {

    /** Hidden-for-players objects in the editor. */
    private static final float EDITOR_FADE = 0.4f;
    private static final QuadBatch IMAGE_BATCH = new QuadBatch();
    /** What sits in {@link #IMAGE_BATCH}, to keep overlapping pictures in list order. */
    private static final DecorPaintOrder IMAGE_ORDER = new DecorPaintOrder();
    /** Missing pictures are reported once, not once per frame. */
    private static final Set<String> WARNED = new HashSet<>();

    private record Entry(DecorObject o, float alpha, ResourceLocation texture, ItemStack stack,
                         List<FormattedCharSequence> lines, int textRgb, int backRgb, int frameRgb,
                         ResolvedStyle.Extras creature, boolean missing) {}

    private final GraphCamera camera;
    private boolean editor;
    private StageGraphModel model;

    private GraphDecorData.Snapshot builtFor;
    private StageGraphModel builtModel;
    private int builtCell = -1;
    private List<Entry> entries = List.of();
    /** Where this pass has drawn models; see {@link #clearIconDepth}. */
    private final List<double[]> iconBounds = new ArrayList<>();

    public DecorRenderer(GraphCamera camera) {
        this.camera = camera;
    }

    /** Objects this author has hidden for the moment. */
    private Set<String> hidden = Set.of();

    public void setHidden(Set<String> ids) {
        hidden = Set.copyOf(ids);
        builtFor = null;
    }

    public void setEditor(boolean editor) {
        if (this.editor != editor) builtFor = null;
        this.editor = editor;
    }

    public void setModel(StageGraphModel model) {
        this.model = model;
    }

    /** Draws one layer. Called twice a frame, inside the map's clip and pan pose. */
    public void draw(GuiGraphics g, Font font, DecorObject.Layer layer, int canvasRgb) {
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
            // A zoomed creature reaches past its box, and counts as on screen while any of it is.
            float grow = e.creature() == null ? 1f : Math.max(1f, e.o().extra().zoom() / 100f);
            double[] bounds = DecorLayout.bounds(c[0], c[1], w * grow, h * grow, e.o().rotation());
            if (offScreen(bounds)) continue;
            if (overlapsIcon(bounds)) clearIconDepth(g);
            if (e.missing()) {
                flushImages();
                drawMissing(g, font, c[0], c[1], w, h, e.o().rotation());
                continue;
            }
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
                        double pad = w * grow / 4;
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
            if (hidden.contains(o.id())) continue;
            boolean shown = DecorLayout.visible(o.visibility(), DecorRenderer::unlocked);
            if (!shown && !editor) continue;
            float alpha = (float) o.opacity() * (shown ? 1f : EDITOR_FADE);
            if (isMissing(o)) {
                // A player sees nothing there; the author has to be able to find and fix it.
                if (editor) out.add(new Entry(o, 1f, null, null, null, 0, 0, 0, null, true));
                continue;
            }
            switch (o.kind()) {
                case IMAGE -> {
                    ResourceLocation tex = texture(o.texture());
                    if (tex != null) out.add(new Entry(o, alpha, tex, null, null, 0, 0, 0, null, false));
                }
                case TEXT -> {
                    out.add(new Entry(o, alpha, null, null, wrap(font, o, cell), rgb(o.textColor()), rgb(o.backColor()),
                            o.frameColor().isEmpty() ? -1 : rgb(o.frameColor()), null, false));
                }
                case ITEM -> {
                    ItemStack stack = stack(o.iconId());
                    if (!stack.isEmpty()) out.add(new Entry(o, alpha, null, stack, null, 0, 0, 0, null, false));
                }
                case ENTITY -> out.add(new Entry(o, alpha, null, null, null, 0, 0, 0, creatureView(o), false));
            }
        }
        entries = out;
    }

    /** The text broken into the lines its box draws. */
    static List<FormattedCharSequence> wrap(Font font, DecorObject o, int cell) {
        double room = (Math.floor(o.w() * cell) - 2 * o.padding()) * 100 / o.extra().textSize();
        return font.split(GraphText.packText(o.text()), Math.max(8, (int) Math.floor(room)));
    }

    static float lineHeight(Font font, DecorObject o) {
        return font.lineHeight * o.extra().textSize() / 100f;
    }

    private static ResolvedStyle.Extras creatureView(DecorObject o) {
        ResolvedStyle.Extras d = ResolvedStyle.Extras.DEFAULT;
        return new ResolvedStyle.Extras(d.iconSize(), d.aura(), d.auraSize(), d.auraOpacity(), d.auraSpin(), d.auraPulse(),
                d.tooltipBorder(), o.extra().yaw(), d.entityPitch(), o.extra().zoom() / 100.0, d.entityAlive());
    }

    /** What it shows is gone: a picture file, an item or a creature that no pack or mod brings any more. */
    static boolean isMissing(DecorObject o) {
        return switch (o.kind()) {
            case IMAGE -> texture(o.texture()) == null;
            case TEXT -> false;
            case ITEM -> stack(o.iconId()).isEmpty();
            case ENTITY -> {
                ResourceLocation rl = ResourceLocation.tryParse(o.iconId());
                yield rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl) || EntityIcons.isBroken(o.iconId());
            }
        };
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

    static ItemStack stack(String id) {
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

    /** A red box where something would be if its file, item or creature were there. */
    private static void drawMissing(GuiGraphics g, Font font, float cx, float cy, float w, float h, double rotation) {
        int hw = Math.max(3, Math.round(w / 2)), hh = Math.max(3, Math.round(h / 2));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float) rotation));
        g.fill(-hw, -hh, hw, hh, 0x80401410);
        g.renderOutline(-hw, -hh, 2 * hw, 2 * hh, 0xFFFF8A70);
        String label = net.minecraft.network.chat.Component.translatable("editor.historystages.graph.decor.tag.missing").getString();
        if (font.width(label) + 4 <= 2 * hw && 2 * hh >= 12) g.drawString(font, label, -font.width(label) / 2, -4, 0xFFFF8A70, false);
        g.pose().popPose();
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
            float scale = o.extra().textSize() / 100f;
            int rows = Math.min(e.lines().size(), DecorText.rows(y1 - y0, o.padding(), lineHeight(font, o)));
            float room = (x1 - x0 - 2 * o.padding()) / scale;
            g.pose().translate(x0 + o.padding(), y0 + o.padding(), 0);
            g.pose().scale(scale, scale, 1f);
            for (int i = 0; i < rows; i++) {
                FormattedCharSequence line = e.lines().get(i);
                int x = switch (o.extra().align()) {
                    case LEFT -> 0;
                    case CENTER -> Math.round((room - font.width(line)) / 2);
                    case RIGHT -> Math.round(room - font.width(line));
                };
                g.drawString(font, line, x, i * font.lineHeight, (textA << 24) | e.textRgb(), false);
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
            drawn = drawCreature(g, o.iconId(), side, e.alpha(), e.creature());
        }
        // Models ignore alpha, so a faded icon gets a veil in the canvas colour instead.
        float veil = 1f - Math.min(1f, e.alpha());
        if (drawn && veil > 0.01f) {
            int half = Math.round(side / 2f * (e.creature() == null ? 1f : Math.max(1f, o.extra().zoom() / 100f)));
            g.pose().translate(0, 0, 400);
            g.fill(-half, -half, half, half, (Math.round(255 * veil) << 24) | canvasRgb);
        }
        g.pose().popPose();
        return drawn;
    }

    private static boolean drawCreature(GuiGraphics g, String id, float side, float alpha, ResolvedStyle.Extras style) {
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
