package net.bananemdnsa.historystages.client.scroll;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.init.ModBlocks;
import net.bananemdnsa.historystages.init.ModItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hands {@link ScrollPaperColors} to the game for the scroll items and the shelves. */
@Mod.EventBusSubscriber(modid = HistoryStages.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ScrollPaperColorSetup {

    private ScrollPaperColorSetup() {}

    @SubscribeEvent
    public static void items(RegisterColorHandlersEvent.Item event) {
        event.register(ScrollPaperColors::item, ModItems.RESEARCH_SCROLL.get(), ModItems.RESEARCH_SCROLL_OPEN.get());
    }

    @SubscribeEvent
    public static void blocks(RegisterColorHandlersEvent.Block event) {
        ModBlocks.SCROLL_SHELVES.values().forEach(shelf -> event.register(ScrollPaperColors::shelf, shelf.get()));
    }
}
