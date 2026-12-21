package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.client.editor.widget.EntityPreviewRenderer;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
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

        float bbH = Math.max(0.1f, entity.getBbHeight()), bbW = Math.max(0.1f, entity.getBbWidth());
        float scale = side * (float) e.entityZoom() / Math.max(bbH, bbW);

        float body = entity.yBodyRot, bodyO = entity.yBodyRotO, yRot = entity.getYRot(), xRot = entity.getXRot();
        float head = entity.yHeadRot, headO = entity.yHeadRotO;
        entity.yBodyRot = entity.yBodyRotO = 180f;
        entity.setYRot(180f);
        entity.setXRot(0f);
        entity.yHeadRot = entity.yHeadRotO = 180f;
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(e.entityPitch()))
                .rotateY((float) Math.toRadians(e.entityYaw()));
        // Each push makes a new Pose, so the top one before the call marks where to unwind to.
        com.mojang.blaze3d.vertex.PoseStack.Pose top = g.pose().last();
        try {
            InventoryScreen.renderEntityInInventory(g, cx, cy, scale,
                    new Vector3f(0f, bbH / 2f, 0f), pose, null, entity);
        } catch (Exception ex) {
            // Vanilla only tidies up after a render that finished: unwind its pose, switch entity
            // shadows back on and restore the item lighting, or the failure leaks into the frame.
            for (int guard = 0; g.pose().last() != top && guard < 16; guard++) g.pose().popPose();
            var mc = net.minecraft.client.Minecraft.getInstance();
            mc.getEntityRenderDispatcher().setRenderShadow(true);
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
            try {
                mc.renderBuffers().bufferSource().endBatch();
            } catch (Exception ignored) {
                // A half-written vertex cannot be finished; dropping the batch is the best left.
            }
            return broken(typeId, ex.toString());
        } finally {
            entity.yBodyRot = body;
            entity.yBodyRotO = bodyO;
            entity.setYRot(yRot);
            entity.setXRot(xRot);
            entity.yHeadRot = head;
            entity.yHeadRotO = headO;
        }
        return true;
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
