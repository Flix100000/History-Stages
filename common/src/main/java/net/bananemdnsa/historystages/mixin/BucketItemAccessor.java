package net.bananemdnsa.historystages.mixin;

import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The fluid a bucket holds, which vanilla keeps private. */
@Mixin(BucketItem.class)
public interface BucketItemAccessor {

    @Accessor("content")
    Fluid historystages$content();
}
