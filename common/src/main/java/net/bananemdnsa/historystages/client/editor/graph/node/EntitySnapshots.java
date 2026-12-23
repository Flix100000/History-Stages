package net.bananemdnsa.historystages.client.editor.graph.node;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Still pictures of creature icons, for when the graph is zoomed out too far for the live model
 * to be worth its cost. Each creature/angle/zoom combination is photographed once into a small
 * texture and then drawn like any other textured quad, batched with the rest.
 *
 * <p>Photographing switches the framebuffer, so it never happens mid-draw: a missing picture is
 * queued and taken by {@link #bakePending()} at the start of the next frame.
 */
public final class EntitySnapshots {

    /** Pixels of the picture; it spans EntityIconLod.stillCover icon squares, so a zoomed-in creature still fits. */
    private static final int SIZE = 128;
    /** Photographs per frame, so opening a graph full of creatures does not stall one frame. */
    private static final int BAKES_PER_FRAME = 4;

    /**
     * Pictures kept at once, 64 KB of video memory each. Every step of a turn or zoom slider asks
     * for a new one, so without a limit an evening in the style editor adds up.
     */
    private static final int MAX_PICTURES = 256;
    /** A picture drawn this recently is never thrown out, or a huge map would take it again each frame. */
    private static final long KEEP_MS = 2000;

    /** Least recently drawn first. */
    private static final Map<String, Picture> BAKED = new LinkedHashMap<>(16, 0.75f, true);
    private static final Set<String> FAILED = new java.util.HashSet<>();
    private static final Map<String, Pending> PENDING = new java.util.LinkedHashMap<>();
    private static int counter;

    private static final class Picture {
        final ResourceLocation texture;
        long lastDrawn;

        Picture(ResourceLocation texture, long now) {
            this.texture = texture;
            this.lastDrawn = now;
        }
    }

    private record Pending(String typeId, ResolvedStyle.Extras extras) {}

    private EntitySnapshots() {}

    private static String key(String typeId, ResolvedStyle.Extras e) {
        return typeId + '|' + e.entityYaw() + '|' + e.entityPitch() + '|' + e.entityZoom();
    }

    /** The picture, or null while it is not taken yet (queued) or cannot be. */
    public static ResourceLocation get(String typeId, ResolvedStyle.Extras e) {
        String key = key(typeId, e);
        Picture picture = BAKED.get(key);
        if (picture != null) {
            picture.lastDrawn = Util.getMillis();
            return picture.texture;
        }
        if (!FAILED.contains(key)) PENDING.putIfAbsent(key, new Pending(typeId, e));
        return null;
    }

    /** True once taking this picture has failed; the caller then draws the item icon. */
    public static boolean failed(String typeId, ResolvedStyle.Extras e) {
        return FAILED.contains(key(typeId, e));
    }

    /** Takes the queued pictures; call at the start of a frame, before anything is drawn. */
    public static void bakePending() {
        if (PENDING.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int done = 0;
        var it = PENDING.entrySet().iterator();
        while (it.hasNext() && done < BAKES_PER_FRAME) {
            var next = it.next();
            it.remove();
            done++;
            ResourceLocation tex = bake(mc, next.getValue());
            if (tex == null) FAILED.add(next.getKey());
            else BAKED.put(next.getKey(), new Picture(tex, Util.getMillis()));
        }
        dropOldest(mc);
    }

    private static void dropOldest(Minecraft mc) {
        long now = Util.getMillis();
        var it = BAKED.values().iterator();
        while (BAKED.size() > MAX_PICTURES && it.hasNext()) {
            Picture oldest = it.next();
            if (now - oldest.lastDrawn < KEEP_MS) return;
            mc.getTextureManager().release(oldest.texture);
            it.remove();
        }
    }

    private static ResourceLocation bake(Minecraft mc, Pending p) {
        TextureTarget target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        modelView.pushMatrix();
        boolean drawn = false;
        try {
            target.setClearColor(0f, 0f, 0f, 0f);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, SIZE, SIZE, 0, 1000f, 21000f),
                    VertexSorting.ORTHOGRAPHIC_Z);
            modelView.identity();
            modelView.translate(0f, 0f, -11000f);
            RenderSystem.applyModelViewMatrix();
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            float cover = net.bananemdnsa.historystages.data.graph.EntityIconLod.stillCover(p.extras().entityZoom());
            drawn = EntityIcons.renderModel(g, p.typeId(), SIZE / 2f, SIZE / 2f, SIZE / cover, p.extras());
            g.flush();
            if (!drawn) return null;

            NativeImage image = new NativeImage(SIZE, SIZE, false);
            DynamicTexture texture;
            try {
                RenderSystem.bindTexture(target.getColorTextureId());
                image.downloadTexture(0, false);
                image.flipY();
                texture = new DynamicTexture(image);
            } catch (Exception e) {
                image.close();
                throw e;
            }
            // Drawn at a fraction of its size while panning; linear filtering keeps it from shimmering.
            texture.setFilter(true, false);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "graph_creature_" + (counter++));
            mc.getTextureManager().register(id, texture);
            return id;
        } catch (Exception e) {
            net.bananemdnsa.historystages.util.DebugLogger.warn("Stage Graph",
                    "Could not take a still picture of " + p.typeId() + ": " + e + "; using the item icon.");
            return null;
        } finally {
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            target.destroyBuffers();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    /** Frees every picture. Called on a resource reload; new ones are taken on demand. */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Picture picture : BAKED.values()) mc.getTextureManager().release(picture.texture);
        BAKED.clear();
        FAILED.clear();
        PENDING.clear();
    }
}
