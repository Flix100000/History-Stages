package net.bananemdnsa.historystages.neoforge.events;

import net.bananemdnsa.historystages.platform.bus.EventBus;
import net.bananemdnsa.historystages.platform.bus.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The client-only events. Never loaded on a dedicated server: every type in here pulls in
 * {@code net.minecraft.client}.
 */
public final class ClientBridge {

    private ClientBridge() {}

    public static void register(IEventBus bus) {
        Bridges.listen(bus, ClientPlayerNetworkEvent.LoggingOut.class, ClientBridge::loggingOut);
        Bridges.listen(bus, ClientTickEvent.Post.class, ClientBridge::tickPost);
        Bridges.listen(bus, RecipesUpdatedEvent.class, ClientBridge::recipesUpdated);
        Bridges.listen(bus, RenderGuiEvent.Post.class, ClientBridge::renderGuiPost);
        Bridges.listen(bus, RenderLevelStageEvent.class, ClientBridge::renderLevelStage);
        Bridges.listen(bus, net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Background.class,
                ClientBridge::containerBackground);
        Bridges.listen(bus, net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground.class,
                ClientBridge::containerForeground);
        Bridges.listen(bus, ScreenEvent.Init.Post.class, ClientBridge::screenInitPost);
        Bridges.listen(bus, ScreenEvent.Render.Post.class, ClientBridge::screenRenderPost);
        Bridges.listenCancellable(bus, ScreenEvent.MouseButtonPressed.Pre.class, ClientBridge::mousePressedPre);
        Bridges.listenCancellable(bus, ScreenEvent.KeyPressed.Pre.class, ClientBridge::keyPressedPre);
        Bridges.listenCancellable(bus, ScreenEvent.Opening.class, ClientBridge::screenOpening);
    }

    private static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ClientPlayerNetworkEvent.LoggingOut.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ClientPlayerNetworkEvent.LoggingOut(
                    event.getPlayer()), priority);
        }
    }

    private static void tickPost(ClientTickEvent.Post event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ClientTickEvent.Post.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ClientTickEvent.Post(), priority);
        }
    }

    /** NeoForge's counterpart of the platform {@code RecipesUpdatedEvent}. */


    private static void recipesUpdated(RecipesUpdatedEvent event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.RecipesUpdatedEvent.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.RecipesUpdatedEvent(
                    event.getRecipeManager()), priority);
        }
    }

    private static void renderLevelStage(RenderLevelStageEvent event, EventPriority priority) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || !Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.RenderLevelStageEvent.class, priority)) {
            return;
        }
        EventBus.post(new net.bananemdnsa.historystages.platform.event.client.RenderLevelStageEvent(
                net.bananemdnsa.historystages.platform.event.client.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS,
                event.getPoseStack(), event.getCamera()), priority);
    }

    private static void renderGuiPost(RenderGuiEvent.Post event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.RenderGuiEvent.Post.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.RenderGuiEvent.Post(
                    event.getGuiGraphics()), priority);
        }
    }

    /** The overlays draw on either side of the translucent terrain; see the platform event. */



    private static void containerBackground(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Background event,
                                            EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ContainerScreenEvent.Render.Background.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ContainerScreenEvent.Render.Background(
                    event.getContainerScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY()), priority);
        }
    }

    private static void containerForeground(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground event,
                                            EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ContainerScreenEvent.Render.Foreground.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ContainerScreenEvent.Render.Foreground(
                    event.getContainerScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY()), priority);
        }
    }

    private static void screenInitPost(ScreenEvent.Init.Post event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Init.Post.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Init.Post(
                    event.getScreen(), event::addListener), priority);
        }
    }

    private static void screenRenderPost(ScreenEvent.Render.Post event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Render.Post.class, priority)) {
            EventBus.post(new net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Render.Post(
                    event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY(),
                    event.getPartialTick()), priority);
        }
    }

    private static void mousePressedPre(ScreenEvent.MouseButtonPressed.Pre event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ScreenEvent.MouseButtonPressed.Pre.class, priority)) {
            Bridges.post(event, new net.bananemdnsa.historystages.platform.event.client.ScreenEvent.MouseButtonPressed.Pre(
                    event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton()), priority);
        }
    }

    private static void keyPressedPre(ScreenEvent.KeyPressed.Pre event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ScreenEvent.KeyPressed.Pre.class, priority)) {
            Bridges.post(event, new net.bananemdnsa.historystages.platform.event.client.ScreenEvent.KeyPressed.Pre(
                    event.getScreen(), event.getKeyCode(), event.getScanCode(), event.getModifiers()), priority);
        }
    }

    private static void screenOpening(ScreenEvent.Opening event, EventPriority priority) {
        if (Bridges.wanted(net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Opening.class, priority)) {
            Bridges.post(event, new net.bananemdnsa.historystages.platform.event.client.ScreenEvent.Opening(
                    event.getCurrentScreen(), event.getNewScreen()), priority);
        }
    }
}
