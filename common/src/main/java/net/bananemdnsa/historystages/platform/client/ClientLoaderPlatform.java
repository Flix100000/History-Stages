package net.bananemdnsa.historystages.platform.client;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/**
 * The client half of {@link net.bananemdnsa.historystages.platform.LoaderPlatform}: what only a
 * client can answer. A service of its own so that a dedicated server never loads a class naming
 * client types; only client code reaches {@link ClientServices}.
 */
public interface ClientLoaderPlatform {

    /** The still texture of a fluid, or null when its mod registered none. */
    @Nullable TextureAtlasSprite fluidSprite(Fluid fluid);

    /** The ARGB tint the fluid's texture is drawn with. */
    int fluidTint(Fluid fluid);
}
