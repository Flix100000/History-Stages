package net.bananemdnsa.historystages.fabric.platform.client;

import net.bananemdnsa.historystages.platform.client.ClientLoaderPlatform;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/** {@link ClientLoaderPlatform} on Fabric API's fluid rendering. */
public final class FabricClientPlatform implements ClientLoaderPlatform {

    @Override
    public @Nullable TextureAtlasSprite fluidSprite(Fluid fluid) {
        return FluidVariantRendering.getSprite(FluidVariant.of(net.bananemdnsa.historystages.fabric.platform.FabricPlatform.source(fluid)));
    }

    @Override
    public int fluidTint(Fluid fluid) {
        return FluidVariantRendering.getColor(FluidVariant.of(net.bananemdnsa.historystages.fabric.platform.FabricPlatform.source(fluid)));
    }
}
