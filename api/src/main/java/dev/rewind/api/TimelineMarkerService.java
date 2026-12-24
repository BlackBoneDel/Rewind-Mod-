package dev.rewind.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Marker service for the public API: third-party mods can drop timeline
 * markers during recording (e.g. boss fight phases), which appear in the
 * editor timeline after the session ends.
 */
public final class TimelineMarkerService {

    /** One marker. */
    public record Marker(long timelineUs, String label, String source, long wallClockMs) {
    }

    private final List<Marker> markers = new ArrayList<>();
    private final ApiListenerRegistry registry;

    public TimelineMarkerService() {
        this(null);
    }

    public TimelineMarkerService(ApiListenerRegistry registry) {
        this.registry = registry;
    }

    /** Add a marker (null/blank labels get a default; no exception path). */
    public void addMarker(long timelineUs, String label, String source, long wallClockMs) {
        Marker m = new Marker(Math.max(0, timelineUs),
                label == null || label.isBlank() ? "marker" : label,
                source == null || source.isBlank() ? "external" : source,
                wallClockMs);
        synchronized (markers) {
            markers.add(m);
        }
        if (registry != null) {
            registry.dispatch(dev.rewind.api.ApiEvents.MarkerAddedEvent.class,
                    new dev.rewind.api.ApiEvents.MarkerAddedEvent(timelineUs, m.label(), m.source()));
        }
    }

    public List<Marker> listMarkers() {
        synchronized (markers) {
            return Collections.unmodifiableList(new ArrayList<>(markers));
        }
    }

    public void clear() {
        synchronized (markers) {
            markers.clear();
        }
    }

    public int count() {
        synchronized (markers) {
            return markers.size();
        }
    }
}
