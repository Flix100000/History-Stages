package net.bananemdnsa.historystages.platform.bus;

import net.bananemdnsa.historystages.util.DebugLogger;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The bus the handlers hang on.
 *
 * <p>NeoForge finds handler classes by scanning the jar for an annotation. Nothing does that here,
 * so the classes are handed over explicitly by the initializer — and a test walks the source tree
 * to make sure the list has not fallen behind, because a handler that is merely never registered
 * fails silently and looks exactly like a rule that does not apply.
 *
 * <p>Dispatch is by the event's own class, not its supertypes. Every handler in this mod
 * subscribes to a concrete event, and matching supertypes as well would mean a handler for
 * {@code PlayerInteractEvent} quietly receiving right-clicks meant for the block variant.
 */
public final class EventBus {

    private record Listener(Method method, Object instance, EventPriority priority) {}

    private static final Map<Class<?>, List<Listener>> LISTENERS = new ConcurrentHashMap<>();
    private static final java.util.Set<Class<?>> STATIC_CLASSES = ConcurrentHashMap.newKeySet();

    private EventBus() {}

    /** Registers the static handler methods of a class. */
    public static void register(Class<?> handlerClass) {
        // A class seen once is not registered again: on NeoForge the annotation scan finds this
        // mod's own handlers too, which Handlers has already put on the bus.
        if (!STATIC_CLASSES.add(handlerClass)) return;
        add(handlerClass, null);
    }

    /** Registers the instance handler methods of an object. */
    public static void register(Object handler) {
        add(handler.getClass(), handler);
    }

    private static void add(Class<?> owner, Object instance) {
        for (Method method : owner.getDeclaredMethods()) {
            SubscribeEvent annotation = method.getAnnotation(SubscribeEvent.class);
            if (annotation == null) {
                continue;
            }
            boolean isStatic = Modifier.isStatic(method.getModifiers());
            if (isStatic == (instance != null)) {
                // Registering a class picks up its static methods, registering an object its
                // instance ones. Silently taking the other kind would call a handler with the
                // wrong receiver, or not at all.
                continue;
            }
            if (method.getParameterCount() != 1 || !Event.class.isAssignableFrom(method.getParameterTypes()[0])) {
                throw new IllegalArgumentException(
                        owner.getName() + "." + method.getName() + " is marked @SubscribeEvent but does not take a single event");
            }
            method.setAccessible(true);
            Class<?> eventType = method.getParameterTypes()[0];
            List<Listener> list = LISTENERS.computeIfAbsent(eventType, key -> new ArrayList<>());
            synchronized (list) {
                list.add(new Listener(method, instance, annotation.priority()));
                list.sort(Comparator.comparingInt(listener -> listener.priority().ordinal()));
            }
        }
    }

    /**
     * Hands the event to every listener for its class and gives it back.
     *
     * <p>Once an event has been cancelled the rest of the listeners are skipped: they would be
     * deciding about something that is no longer going to happen.
     *
     * <p>A handler that throws must not take the game with it. The rules this bus carries are
     * gates on ordinary play — a broken one should lose its own lock, not the interaction, the
     * tick or the spawn it was attached to.
     */
    public static <T extends Event> T post(T event) {
        return post(event, null);
    }

    /**
     * Posts to the handlers registered at {@code priority} only, or to all of them when it is
     * null. A loader whose own bus runs listeners by priority bridges one priority at a time with
     * this, so a platform handler keeps its place among other mods' native handlers.
     */
    public static <T extends Event> T post(T event, @org.jetbrains.annotations.Nullable EventPriority priority) {
        List<Listener> list = LISTENERS.get(event.getClass());
        if (list == null) {
            return event;
        }
        List<Listener> snapshot;
        synchronized (list) {
            snapshot = List.copyOf(list);
        }
        boolean cancellable = event instanceof ICancellableEvent;
        for (Listener listener : snapshot) {
            if (priority != null && listener.priority() != priority) {
                continue;
            }
            if (cancellable && ((ICancellableEvent) event).isCanceled()) {
                break;
            }
            try {
                if (listener.method() == null) {
                    @SuppressWarnings("unchecked")
                    Consumer<Event> consumer = (Consumer<Event>) listener.instance();
                    consumer.accept(event);
                } else {
                    listener.method().invoke(listener.instance(), event);
                }
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                String who = listener.method() == null
                        ? listener.instance().getClass().getName()
                        : listener.method().getDeclaringClass().getSimpleName() + "." + listener.method().getName();
                DebugLogger.warn("Events", who + " failed on "
                        + event.getClass().getSimpleName() + ": " + cause);
            }
        }
        return event;
    }

    /**
     * Adds a single listener without a class to scan.
     *
     * <p>For the places that hand over a lambda rather than a marked method — an integration that
     * only wants to hear about one thing and has no handler class of its own.
     */
    public static <T extends Event> void addListener(Class<T> eventType, Consumer<T> listener) {
        List<Listener> list = LISTENERS.computeIfAbsent(eventType, key -> new ArrayList<>());
        synchronized (list) {
            list.add(new Listener(null, listener, EventPriority.NORMAL));
            list.sort(Comparator.comparingInt(entry -> entry.priority().ordinal()));
        }
    }

    /**
     * Takes a listener off again: a lambda handed to {@link #addListener}, or an object handed to
     * {@link #register(Object)}. For the code that only listens for a while, a test above all.
     */
    public static void unregister(Object listener) {
        for (List<Listener> list : LISTENERS.values()) {
            synchronized (list) {
                list.removeIf(entry -> entry.instance() == listener);
            }
        }
    }

    /** Whether anything at all listens for this event, so a caller can skip building one. */
    public static boolean hasListeners(Class<? extends Event> eventType) {
        List<Listener> list = LISTENERS.get(eventType);
        return list != null && !list.isEmpty();
    }

    /** Whether anything listens to {@code eventType} at {@code priority}. */
    public static boolean hasListeners(Class<? extends Event> eventType, EventPriority priority) {
        List<Listener> list = LISTENERS.get(eventType);
        if (list == null) return false;
        synchronized (list) {
            for (Listener listener : list) {
                if (listener.priority() == priority) return true;
            }
        }
        return false;
    }
}
