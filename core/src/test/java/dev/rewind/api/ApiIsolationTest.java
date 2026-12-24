package dev.rewind.api;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F4-M4-01: bad listeners are isolated and quarantined; recording never breaks. */
public final class ApiIsolationTest implements Case {
    @Override
    public void run() {
        ApiListenerRegistry registry = new ApiListenerRegistry();

        var received = new java.util.ArrayList<ApiEvents.RecordingStartedEvent>();
        registry.addListener(ApiEvents.RecordingStartedEvent.class, received::add);
        registry.dispatch(ApiEvents.RecordingStartedEvent.class,
                new ApiEvents.RecordingStartedEvent(1, "SCREEN_ONLY", 60, 1920, 1080));
        Mini.eq(1, received.size(), "listener got event");

        // throwing listener: isolated, others still run
        var goodReceived = new java.util.ArrayList<ApiEvents.RecordingStoppedEvent>();
        registry.addListener(ApiEvents.RecordingStoppedEvent.class, e -> {
            throw new IllegalStateException("broken listener");
        });
        registry.addListener(ApiEvents.RecordingStoppedEvent.class, goodReceived::add);
        registry.dispatch(ApiEvents.RecordingStoppedEvent.class,
                new ApiEvents.RecordingStoppedEvent(2, 30.0, "/out", false));
        Mini.eq(1, goodReceived.size(), "TC-F4-M4-01: good listener unaffected by bad one");

        // two more failures -> 3 strikes total -> quarantined; good listener survives
        for (int i = 0; i < 2; i++) {
            registry.dispatch(ApiEvents.RecordingStoppedEvent.class,
                    new ApiEvents.RecordingStoppedEvent(10 + i, 1.0, "/out", false));
        }
        Mini.eq(1, registry.listenerCount(ApiEvents.RecordingStoppedEvent.class),
                "good listener still registered (bad quarantined after 3 strikes)");
        Mini.eq(3, goodReceived.size(), "good listener got all 3 events");

        // dedicated registry: the bad listener alone is quarantined after 3 strikes
        ApiListenerRegistry quarantine = new ApiListenerRegistry();
        quarantine.addListener(ApiEvents.RecordingStoppedEvent.class, e -> {
            throw new IllegalStateException("broken listener");
        });
        for (int i = 0; i < 2; i++) {
            quarantine.dispatch(ApiEvents.RecordingStoppedEvent.class,
                    new ApiEvents.RecordingStoppedEvent(i, 1.0, "/out", false));
        }
        Mini.eq(1, quarantine.listenerCount(ApiEvents.RecordingStoppedEvent.class),
                "2 strikes: still registered");
        quarantine.dispatch(ApiEvents.RecordingStoppedEvent.class,
                new ApiEvents.RecordingStoppedEvent(9, 1.0, "/out", false));
        Mini.eq(0, quarantine.listenerCount(ApiEvents.RecordingStoppedEvent.class),
                "bad listener quarantined after 3 strikes");

        // marker service + event flow
        RewindApi api = new RewindApi();
        var markers = new java.util.ArrayList<ApiEvents.MarkerAddedEvent>();
        api.listeners().addListener(ApiEvents.MarkerAddedEvent.class, markers::add);
        api.markers().addMarker(5_000_000, "boss fight", "external-mod", 123456);
        api.markers().addMarker(-1, null, "", 0);
        Mini.eq(2, api.markers().count(), "markers stored");
        Mini.eq(2, markers.size(), "marker events dispatched");
        Mini.eq("boss fight", api.markers().listMarkers().get(0).label(), "label preserved");
        Mini.eq("marker", api.markers().listMarkers().get(1).label(), "blank label defaulted");
        Mini.eq("external", api.markers().listMarkers().get(1).source(), "blank source defaulted");
        Mini.eq(0L, api.markers().listMarkers().get(1).timelineUs(), "negative time clamped");
        api.markers().clear();
        Mini.eq(0, api.markers().count(), "clear works");

        // scene serializer registry isolation
        api.serializers().register("thirdparty/state", s -> "serialized:" + s);
        Mini.isTrue(api.serializers().isRegistered("thirdparty/state"), "registered");
        Mini.eq("serialized:x", api.serializers().serialize("thirdparty/state", "x"), "serialize ok");
        Mini.eq(null, api.serializers().serialize("unknown", "x"), "unknown key -> null");
        api.serializers().register("boom", s -> {
            throw new RuntimeException("boom");
        });
        Mini.eq(null, api.serializers().serialize("boom", "x"), "throwing serializer -> null");
        Mini.isTrue(!api.serializers().isRegistered("boom"), "throwing serializer quarantined");

        // global init: first wins
        RewindApi.initialize(api);
        RewindApi.initialize(new RewindApi());
        Mini.isTrue(RewindApi.get() == api, "initialize is idempotent (first wins)");

        // null-safe
        registry.addListener(null, (java.util.function.Consumer<Object>) null);
        registry.dispatch(null, null);
        Mini.isTrue(true, "null-safe API");
    }
}
