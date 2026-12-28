package net.bananemdnsa.historystages.client.editor.graph.node;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.bananemdnsa.historystages.data.graph.AuraMotion;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.minecraft.client.gui.GuiGraphics;

/** One aura drawn on its own, for the style editor's preview. The graph batches them instead. */
public final class AuraPainter {

    private AuraPainter() {}

    public static void draw(GuiGraphics g, ResolvedStyle.Extras x, int cx, int cy, int r, long now, boolean animate) {
        if (x.aura().isEmpty() || x.auraOpacity() <= 0) return;
        AuraTextures.Info info = AuraTextures.get(x.aura());
        if (info == AuraTextures.NONE) return;
        float half = (float) (r * x.auraSize()) * AuraMotion.scale(now, animate && x.auraPulse());
        int side = Math.max(1, Math.round(half * 2));
        int frame = AuraMotion.frameIndex(now, info.frameCount(), info.frametimeTicks(), animate);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(AuraMotion.rotationDeg(now, animate && x.auraSpin())));
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1f, 1f, 1f, (float) Math.min(1.0, x.auraOpacity()));
        g.blit(info.tex(), -side / 2, -side / 2, side, side, 0, frame * info.size(),
                info.size(), info.size(), info.size(), info.size() * info.frameCount());
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        g.pose().popPose();
    }
}
