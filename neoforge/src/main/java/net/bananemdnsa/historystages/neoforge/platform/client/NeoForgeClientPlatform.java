package net.bananemdnsa.historystages.neoforge.platform.client;

import net.bananemdnsa.historystages.platform.client.ClientLoaderPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.jetbrains.annotations.Nullable;

/** {@link ClientLoaderPlatform} on NeoForge's client fluid extensions. */
public final class NeoForgeClientPlatform implements ClientLoaderPlatform {

    @Override
    public @Nullable TextureAtlasSprite fluidSprite(Fluid fluid) {
        // Contractually only the empty fluid answers null here, but it is a defaulted method and
        // a mod that never overrides it lands on exactly this.
        ResourceLocation texture = IClientFluidTypeExtensions.of(fluid).getStillTexture();
        if (texture == null) return null;
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    @Override
    public int fluidTint(Fluid fluid) {
        return IClientFluidTypeExtensions.of(fluid).getTintColor();
    }
}
