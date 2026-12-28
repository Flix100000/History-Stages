package net.bananemdnsa.historystages.client.editor.graph.node;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.bananemdnsa.historystages.client.editor.widget.EntityPreviewRenderer;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Creature icons on the graph: one cached render entity per type, shared by every stage that
 * shows it. The entity is never ticked for real (that would play sounds and spawn particles);
 * "alive" only advances its age, which is what drives idle animations.
 */
public final class EntityIcons {

    /** Types that failed to build or render: drawn as the item icon for the rest of the session. */
    private static final Set<String> BROKEN = new HashSet<>();
    /** Drawn since the last tick, and whether any stage asked for it alive. */
    private static final Map<LivingEntity, Boolean> SEEN = new IdentityHashMap<>();

    /** Measured models by creature and angle; empty where measuring did not work. */
    private static final Map<String, Optional<CreatureFit.Bounds>> BOUNDS = new HashMap<>();

    private EntityIcons() {}

    /**
     * Draws the creature centred on (cx, cy), fitted into a square of {@code side} pixels.
     * False when it cannot be shown, so the caller draws the item icon instead.
     */
    public static boolean render(GuiGraphics g, String typeId, float cx, float cy, float side, ResolvedStyle.Extras e) {
        if (!renderModel(g, typeId, cx, cy, side, e)) return false;
        LivingEntity entity = EntityPreviewRenderer.getOrCreate(typeId);
        if (entity != null) SEEN.merge(entity, e.entityAlive(), Boolean::logicalOr);
        return true;
    }

    /**
     * As {@link #render}, but a model that would stick out of a {@code box} pixels wide square is
     * shrunk to fit and centred by what it really draws, not by its hitbox.
     */
    public static boolean renderFitted(GuiGraphics g, String typeId, float cx, float cy, float side, float box,
                                       ResolvedStyle.Extras e) {
        if (typeId == null || BROKEN.contains(typeId)) return false;
        LivingEntity entity = EntityPreviewRenderer.getOrCreate(typeId);
        CreatureFit.Bounds bounds = entity == null ? null
                : BOUNDS.computeIfAbsent(typeId + '|' + e.entityYaw() + '|' + e.entityPitch(),
                        key -> Optional.ofNullable(measure(entity, e))).orElse(null);
        if (bounds == null) return render(g, typeId, cx, cy, Math.min(side * (float) e.entityZoom(), box) / (float) e.entityZoom(), e);

        float wanted = scale(entity, side, e);
        CreatureFit fit = CreatureFit.of(bounds, wanted, box);
        g.pose().pushPose();
        g.pose().translate(0, 0, Math.min(200f, fit.lift()));
        boolean drawn = render(g, typeId, cx + fit.dx(), cy + fit.dy(), side * fit.scale() / wanted, e);
        g.pose().popPose();
        return drawn;
    }

    private static float scale(LivingEntity entity, float side, ResolvedStyle.Extras e) {
        return side * (float) e.entityZoom()
                / Math.max(0.1f, Math.max(entity.getBbHeight(), entity.getBbWidth()));
    }

    private static Quaternionf angle(ResolvedStyle.Extras e) {
        return new Quaternionf().rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(e.entityPitch()))
                .rotateY((float) Math.toRadians(e.entityYaw()));
    }

    /**
     * Runs the creature's renderer once into a buffer that only notes where the corners land, with
     * the same transforms as {@link #draw} at one pixel per
     * unit. Null when the renderer draws nothing this way, as one with its own GL calls would.
     */
    private static CreatureFit.Bounds measure(LivingEntity entity, ResolvedStyle.Extras e) {
        CreatureFit.Collector corners = new CreatureFit.Collector();
        VertexConsumer sink = new VertexConsumer() {
            @Override public VertexConsumer vertex(double x, double y, double z) {
                corners.add((float) x, (float) y, (float) z);
                return this;
            }
            @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
            @Override public VertexConsumer uv(float u, float v) { return this; }
            @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
            @Override public VertexConsumer uv2(int u, int v) { return this; }
            @Override public VertexConsumer normal(float x, float y, float z) { return this; }
            @Override public void endVertex() {}
            @Override public void defaultColor(int r, int g, int b, int a) {}
            @Override public void unsetDefaultColor() {}
        };
        PoseStack pose = new PoseStack();
        pose.scale(1f, 1f, -1f);
        pose.translate(0f, Math.max(0.1f, entity.getBbHeight()) / 2f, 0f);
        pose.mulPose(angle(e));
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher();
        boolean hitboxes = dispatcher.shouldRenderHitBoxes();
        dispatcher.setRenderShadow(false);
        dispatcher.setRenderHitBoxes(false);
        try {
            facingForward(entity, () -> dispatcher.render(entity, 0, 0, 0, 0f, 1f, pose, type -> sink, 15728880));
            return corners.bounds();
        } catch (Exception ex) {
            DebugLogger.warn("Stage Graph", "Could not measure the creature icon "
                    + entity.getType().getDescriptionId() + ": " + ex);
            return null;
        } finally {
            dispatcher.setRenderShadow(true);
            dispatcher.setRenderHitBoxes(hitboxes);
        }
    }

    /** Turns body and head to the front while {@code draw} runs, and back again after. */
    private static void facingForward(LivingEntity entity, Runnable draw) {
        float body = entity.yBodyRot, bodyO = entity.yBodyRotO, yRot = entity.getYRot(), xRot = entity.getXRot();
        float head = entity.yHeadRot, headO = entity.yHeadRotO;
        entity.yBodyRot = entity.yBodyRotO = 180f;
        entity.setYRot(180f);
        entity.setXRot(0f);
        entity.yHeadRot = entity.yHeadRotO = 180f;
        try {
            draw.run();
        } finally {
            entity.yBodyRot = body;
            entity.yBodyRotO = bodyO;
            entity.setYRot(yRot);
            entity.setXRot(xRot);
            entity.yHeadRot = head;
            entity.yHeadRotO = headO;
        }
    }

    /** The model alone, with no ageing bookkeeping — also what a still picture is taken of. */
    static boolean renderModel(GuiGraphics g, String typeId, float cx, float cy, float side, ResolvedStyle.Extras e) {
        if (typeId == null || BROKEN.contains(typeId)) return false;
        // The entity registry answers an unknown id with the pig, so a removed mod's creature
        // would quietly turn into one; ask whether the id is registered at all first.
        net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(typeId);
        if (rl == null || !net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            return broken(typeId, "is not a registered creature");
        }
        LivingEntity entity = EntityPreviewRenderer.getOrCreate(typeId);
        if (entity == null) return broken(typeId, "could not be created");

        float bbH = Math.max(0.1f, entity.getBbHeight());
        float scale = scale(entity, side, e);
        // Each push makes a new Pose, so the top one before the call marks where to unwind to.
        com.mojang.blaze3d.vertex.PoseStack.Pose top = g.pose().last();
        try {
            facingForward(entity, () -> draw(g, cx, cy, scale, bbH / 2f, angle(e), entity));
        } catch (Exception ex) {
            // draw() only tidies up after a render that finished: unwind its pose, switch entity
            // shadows back on and restore the item lighting, or the failure leaks into the frame.
            for (int guard = 0; g.pose().last() != top && guard < 16; guard++) g.pose().popPose();
            var mc = net.minecraft.client.Minecraft.getInstance();
            mc.getEntityRenderDispatcher().setRenderShadow(true);
            Lighting.setupFor3DItems();
            try {
                mc.renderBuffers().bufferSource().endBatch();
            } catch (Exception ignored) {
                // A half-written vertex cannot be finished; dropping the batch is the best left.
            }
            return broken(typeId, ex.toString());
        }
        return true;
    }

    /**
     * What {@code InventoryScreen.renderEntityInInventory} does. The 1.20.1 one takes whole pixels
     * for position and size, which makes a creature jitter while the map is panned or zoomed.
     */
    private static void draw(GuiGraphics g, float x, float y, float scale, float lift, Quaternionf angle,
                             LivingEntity entity) {
        g.pose().pushPose();
        g.pose().translate(x, y, 50f);
        g.pose().mulPoseMatrix(new Matrix4f().scaling(scale, scale, -scale));
        g.pose().translate(0f, lift, 0f);
        g.pose().mulPose(angle);
        Lighting.setupForEntityInInventory();
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        RenderSystem.runAsFancy(() ->
                dispatcher.render(entity, 0, 0, 0, 0f, 1f, g.pose(), g.bufferSource(), 15728880));
        g.flush();
        dispatcher.setRenderShadow(true);
        g.pose().popPose();
        Lighting.setupFor3DItems();
    }

    public static boolean isBroken(String typeId) {
        return BROKEN.contains(typeId);
    }

    /** Once per client tick: ages the creatures drawn alive since the last one. */
    public static void tickVisible(boolean animate) {
        if (animate) {
            for (Map.Entry<LivingEntity, Boolean> seen : SEEN.entrySet()) {
                if (!seen.getValue()) continue;
                seen.getKey().tickCount++;
                // The dragon's wings run on their own clock, which only its AI step advances;
                // stepping that AI on a model that is not in the world is not safe, so the clock
                // is moved here at roughly the rate of a calm flight.
                if (seen.getKey() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
                    dragon.oFlapTime = dragon.flapTime;
                    dragon.flapTime += 0.1f;
                }
            }
        }
        SEEN.clear();
    }

    private static boolean broken(String typeId, String why) {
        BROKEN.add(typeId);
        DebugLogger.warn("Stage Graph", "Creature icon " + typeId + " " + why + "; using the item icon.");
        return false;
    }
}
