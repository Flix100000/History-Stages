package net.bananemdnsa.historystages.client;

import net.bananemdnsa.historystages.client.disguise.ClientDisguises;
import net.bananemdnsa.historystages.client.scroll.OpenScrollHandler;
import net.bananemdnsa.historystages.commands.ClientDebugCommand;
import net.bananemdnsa.historystages.commands.ClientScreenCommand;
import net.bananemdnsa.historystages.events.ToastClickHandler;
import net.bananemdnsa.historystages.events.TooltipEventHandler;
import net.bananemdnsa.historystages.platform.bus.EventBus;

import java.util.List;

/**
 * The client half of the handler list, kept apart so a dedicated server never names these
 * classes. See {@code events.Handlers}.
 */
public final class ClientHandlers {

    private ClientHandlers() {}

    public static final List<Class<?>> CLIENT = List.of(
            ClientApiEvents.class,
            net.bananemdnsa.historystages.client.slotlock.ClientSlotPick.class,
            net.bananemdnsa.historystages.client.slotlock.SlotLockClient.class,
            ClientDisconnectHandler.class,
            ClientFluidRecipeIndex.class,
            ClientDisguises.class,
            EditorButtonHandler.class,
            LockBorderRenderer.class,
            OpaqueDepthTarget.class,
            LockOverlayRenderer.class,
            OpenScrollHandler.class,
            TradeLockNoticeRenderer.class,
            ZoneBorderRenderer.class,
            ZoneOverlayRenderer.class,
            ZoneSelectionRenderer.class,
            ClientDebugCommand.class,
            ClientScreenCommand.class,
            net.bananemdnsa.historystages.client.editor.SmokeTour.class,
            ToastClickHandler.class,
            TooltipEventHandler.class,
            net.bananemdnsa.historystages.demo.DemoAddonCategoryEditor.class,
            net.bananemdnsa.historystages.demo.DemoRelicSetEditor.class,
            net.bananemdnsa.historystages.demo.DemoRequirementEditor.class);

    public static void register() {
        for (Class<?> handler : CLIENT) {
            EventBus.register(handler);
        }
        net.bananemdnsa.historystages.client.editor.graph.LookReloadListener.register();
    }
}
