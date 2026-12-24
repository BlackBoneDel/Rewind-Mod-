package dev.rewind.api;

/**
 * Public embedding API (Q88, M4.4): one entrypoint, exception-isolated
 * listeners, marker service and scene serializer registry.
 */
public final class RewindApi {

    private static volatile RewindApi instance;
    private final ApiListenerRegistry listeners = new ApiListenerRegistry();
    private final TimelineMarkerService markers = new TimelineMarkerService(listeners);
    private final SceneSerializerRegistry serializers = new SceneSerializerRegistry();

    /** Creates a fresh API instance (the client bootstrap registers the global one). */
    public RewindApi() {
    }

    /** Global accessor (null until the client initializes it). */
    public static RewindApi get() {
        return instance;
    }

    /** Called once by the client bootstrap; later calls are ignored. */
    public static void initialize(RewindApi api) {
        if (instance == null && api != null) {
            instance = api;
        }
    }

    /** Register clips markers (add/list/clear). */
    public TimelineMarkerService markers() {
        return markers;
    }

    /** Event listeners (RecordingStarted/Stopped/ShadowClipSaved...). */
    public ApiListenerRegistry listeners() {
        return listeners;
    }

    /** Scene serializer registry (SCREEN_PLUS_SCENE integrations). */
    public SceneSerializerRegistry serializers() {
        return serializers;
    }
}
