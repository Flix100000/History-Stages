package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.HistoryStages;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Forgets which look textures exist whenever resources reload, so a texture from a resource pack
 * turned on later shows without a restart.
 */
@Mod.EventBusSubscriber(modid = HistoryStages.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class LookReloadListener {

    private LookReloadListener() {}

    @SubscribeEvent
    public static void onRegister(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            LookPainter.forgetTextures();
            // A pack may have changed how the creatures look.
            net.bananemdnsa.historystages.client.editor.graph.node.EntitySnapshots.clear();
        });
    }
}
