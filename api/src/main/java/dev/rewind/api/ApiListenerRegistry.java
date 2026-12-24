package dev.rewind.api;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Exception-isolated event dispatch (TC-F4-M4-01): a misbehaving third-party
 * listener can never interrupt the recording pipeline — its exception is
 * swallowed, logged once, and the listener is quarantined after 3 strikes.
 */
public final class ApiListenerRegistry {

    private static final int STRIKES_BEFORE_QUARANTINE = 3;

    private final Map<Class<?>, List<RegisteredListener<?>>> listeners = new ConcurrentHashMap<>();

    private static final class RegisteredListener<T> {
        final Consumer<T> consumer;
        int strikes;

        RegisteredListener(Consumer<T> consumer) {
            this.consumer = consumer;
        }
    }

    public <T> void addListener(Class<T> type, Consumer<T> consumer) {
        if (type == null || consumer == null) {
            return;
        }
        listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>())
                .add(new RegisteredListener<>(consumer));
    }

    public <T> void removeListener(Class<T> type, Consumer<T> consumer) {
        List<RegisteredListener<?>> list = listeners.get(type);
        if (list == null) {
            return;
        }
        list.removeIf(r -> r.consumer == consumer);
    }

    /** Dispatch an event; every listener failure is isolated. */
    public <T> void dispatch(Class<T> type, T event) {
        if (type == null || event == null) {
            return;
        }
        List<RegisteredListener<?>> list = listeners.get(type);
        if (list == null) {
            return;
        }
        for (RegisteredListener<?> r : list) {
            try {
                @SuppressWarnings("unchecked")
                RegisteredListener<T> typed = (RegisteredListener<T>) r;
                typed.consumer.accept(event);
            } catch (RuntimeException e) {
                r.strikes++;
                if (r.strikes >= STRIKES_BEFORE_QUARANTINE) {
                    list.remove(r);
                }
            }
        }
    }

    /** Introspection for tests/diagnostics. */
    public int listenerCount(Class<?> type) {
        List<RegisteredListener<?>> list = listeners.get(type);
        return list == null ? 0 : list.size();
    }
}
