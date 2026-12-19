package net.bananemdnsa.historystages.client;

import net.bananemdnsa.historystages.client.disguise.ClientDisguises;
import net.bananemdnsa.historystages.client.scroll.OpenScrollHandler;
import net.bananemdnsa.historystages.client.slotlock.ClientSlotPick;
import net.bananemdnsa.historystages.client.slotlock.SlotLockClient;
import net.bananemdnsa.historystages.events.ToastClickHandler;
import net.bananemdnsa.historystages.events.TooltipEventHandler;
import net.bananemdnsa.historystages.platform.bus.EventBus;

import java.util.List;

/**
 * The client half of the handler list, kept apart so a dedicated server never names these classes.
 *
 * <p>See {@code Handlers} for why the list exists at all.
 */
public final class ClientHandlers {

    private ClientHandlers() {}

    public static final List<Class<?>> CLIENT = List.of(
            ClientApiEvents.class,
            ClientDisconnectHandler.class,
            ClientFluidRecipeIndex.class,
            ClientDisguises.class,
            EditorButtonHandler.class,
            LockBorderRenderer.class,
            LockOverlayRenderer.class,
            OpenScrollHandler.class,
            TradeLockNoticeRenderer.class,
            ZoneBorderRenderer.class,
            ZoneOverlayRenderer.class,
            ZoneSelectionRenderer.class,
            ToastClickHandler.class,
            ClientSlotPick.class,
            SlotLockClient.class,
            TooltipEventHandler.class);

    public static void register() {
        for (Class<?> handler : CLIENT) {
            EventBus.register(handler);
        }
    }
}
