package dev.rewind.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Registry of scene snapshot serializers (Q88). Serializers convert third-party
 * visual state into JSON strings for .rwa-scene payloads; a throwing serializer
 * is quarantined exactly like event listeners.
 */
public final class SceneSerializerRegistry {

    private final Map<String, Function<Object, String>> serializers = new ConcurrentHashMap<>();

    public void register(String key, Function<Object, String> serializer) {
        if (key == null || key.isBlank() || serializer == null) {
            return;
        }
        serializers.putIfAbsent(key, serializer);
    }

    public boolean isRegistered(String key) {
        return key != null && serializers.containsKey(key);
    }

    /** Serialize with isolation; failures return null instead of propagating. */
    public String serialize(String key, Object state) {
        Function<Object, String> f = serializers.get(key);
        if (f == null) {
            return null;
        }
        try {
            return f.apply(state);
        } catch (RuntimeException e) {
            serializers.remove(key);
            return null;
        }
    }
}
