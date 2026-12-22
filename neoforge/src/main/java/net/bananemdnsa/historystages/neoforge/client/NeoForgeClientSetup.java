package net.bananemdnsa.historystages.neoforge.client;

import net.bananemdnsa.historystages.client.ClientHandlers;
import net.bananemdnsa.historystages.client.LockDecorator;
import net.bananemdnsa.historystages.client.editor.tab.ClientCategoryEditorSetup;
import net.bananemdnsa.historystages.client.scroll.ScrollPaperColors;
import net.bananemdnsa.historystages.init.ModBlocks;
import net.bananemdnsa.historystages.init.ModItems;
import net.bananemdnsa.historystages.init.ModMenuTypes;
import net.bananemdnsa.historystages.screen.ResearchPedestalScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only wiring on NeoForge. Reached only on the physical client. */
public final class NeoForgeClientSetup {

    private NeoForgeClientSetup() {}

    public static void register(IEventBus modBus) {
        ClientHandlers.register();
        modBus.addListener(RegisterMenuScreensEvent.class, event ->
                event.register(ModMenuTypes.RESEARCH_MENU.get(), ResearchPedestalScreen::new));
        modBus.addListener(RegisterItemDecorationsEvent.class, NeoForgeClientSetup::decorations);
        modBus.addListener(RegisterColorHandlersEvent.Item.class, event -> event.register(ScrollPaperColors::item,
                ModItems.RESEARCH_SCROLL.get(), ModItems.RESEARCH_SCROLL_OPEN.get()));
        modBus.addListener(RegisterColorHandlersEvent.Block.class, event -> ModBlocks.SCROLL_SHELVES.values()
                .forEach(shelf -> event.register(ScrollPaperColors::shelf, shelf.get())));
        // After the common registration window, so the lock categories are frozen first.
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(ClientCategoryEditorSetup::run));
    }

    /** The lock overlay goes on every item, including those registered late by other mods. */
    private static void decorations(RegisterItemDecorationsEvent event) {
        LockDecorator decorator = new LockDecorator();
        for (Item item : BuiltInRegistries.ITEM) {
            event.register(item, decorator);
        }
    }
}
