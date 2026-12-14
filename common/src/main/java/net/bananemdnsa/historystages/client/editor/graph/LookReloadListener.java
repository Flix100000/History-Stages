package net.bananemdnsa.historystages.client.editor.graph;

import dev.architectury.registry.ReloadListenerRegistry;
import net.bananemdnsa.historystages.HistoryStages;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/**
 * Forgets which look textures exist whenever resources reload, so a texture from a resource pack
 * turned on later shows without a restart.
 */
public final class LookReloadListener {

    private LookReloadListener() {}

    public static void register() {
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES,
                (ResourceManagerReloadListener) manager -> LookPainter.forgetTextures(),
                Identifier.fromNamespaceAndPath(HistoryStages.MOD_ID, "look_textures"));
    }
}
