package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.HistoryStages;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/**
 * Forgets which look textures exist whenever resources reload, so a texture from a resource pack
 * turned on later shows without a restart.
 */
public final class LookReloadListener implements ResourceManagerReloadListener, IdentifiableResourceReloadListener {

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "look_textures");

    private LookReloadListener() {}

    /** Called once from the client entrypoint. */
    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new LookReloadListener());
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        LookPainter.forgetTextures();
    }
}
