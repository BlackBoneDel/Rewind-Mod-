# Embedding API Guide

RewindAnything exposes a small, exception-isolated API on the client
(`dev.rewind.api`).

```java
RewindApi api = RewindApi.get();          // null until the client initializes
if (api == null) return;                  // never initialize it yourself in third-party code

// 1. Events (isolated: a throwing listener is quarantined after 3 strikes)
api.listeners().addListener(ApiEvents.RecordingStartedEvent.class, e ->
        System.out.println("recording " + e.width() + "x" + e.height() + " @ " + e.fps()));

// 2. Timeline markers (appear in the editor after the session)
api.markers().addMarker(5_000_000L, "boss phase 2", "mymod", System.currentTimeMillis());

// 3. Scene serializers (SCREEN_PLUS_SCENE integrations only)
api.serializers().register("mymod/state", state -> Json.encode(state));
```

Guarantees:

- `dispatch` never propagates listener exceptions; misbehaving listeners are
  quarantined after 3 strikes (TC-F4-M4-01).
- Serializer failures return `null` instead of throwing into the caller.
- Marker labels/sources default to `marker`/`external` when blank.
- The API never grants offline-playback camera powers in live multiplayer
  (INV-02) — capability tokens are issued by the mod only.

