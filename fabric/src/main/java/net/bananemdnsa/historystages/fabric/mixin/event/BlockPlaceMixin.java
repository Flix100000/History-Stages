package net.bananemdnsa.historystages.fabric.mixin.event;

import net.bananemdnsa.historystages.platform.bus.EventBus;
import net.bananemdnsa.historystages.platform.event.level.BlockEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Raises the block-placed event, which the auto-trigger for placing a block and the zone backstop
 * for building listen to.
 *
 * <p>It fires right before the block goes into the level, with the state the item is about to put
 * down (already turned to face the player) and the state it replaces. That is the last moment a
 * refusal is still clean: cancelling makes {@code placeBlock} report failure, so {@code place}
 * returns FAIL and neither the block nor the item count changes. NeoForge raises its event after
 * the fact and rolls the block back on a cancel; the outcome a listener sees is the same.
 */
@Mixin(BlockItem.class)
public abstract class BlockPlaceMixin {

    @Inject(method = "placeBlock", at = @At("HEAD"), cancellable = true)
    private void historystages$raise(BlockPlaceContext context, BlockState state,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (context.getPlayer() == null || context.getLevel().isClientSide()) {
            return;
        }
        BlockState replaced = context.getLevel().getBlockState(context.getClickedPos());
        BlockEvent.EntityPlaceEvent event = EventBus.post(new BlockEvent.EntityPlaceEvent(
                context.getLevel(), context.getClickedPos(), state, replaced, context.getPlayer()));
        if (event.isCanceled()) {
            cir.setReturnValue(false);
        }
    }
}
