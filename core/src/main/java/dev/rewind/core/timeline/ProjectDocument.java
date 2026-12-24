package dev.rewind.core.timeline;

import dev.rewind.core.config.Json;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Multi-track project model (`.rwa-proj`, M3.1A): track kinds VIDEO,
 * AUDIO_GAME, AUDIO_MIC, AUDIO_VOICE, AUDIO_IMPORTED, EFFECTS, OVERLAY_TEXT,
 * OVERLAY_IMAGE, CAMERA. Serialization is schemaVersion 1 JSON.
 */
public final class ProjectDocument {

    public enum TrackKind {
        VIDEO,
        AUDIO_GAME,
        AUDIO_MIC,
        AUDIO_VOICE,
        AUDIO_IMPORTED,
        EFFECTS,
        OVERLAY_TEXT,
        OVERLAY_IMAGE,
        CAMERA
    }

    /** One clip on a track. */
    public record Clip(String id, long startUs, long durationUs, long sourceInUs,
                       String mediaPath, double speed) {
        public long endUs() {
            return startUs + durationUs;
        }
    }

    /** One track. */
    public static final class Track {
        public final TrackKind kind;
        public final String name;
        public final List<Clip> clips = new ArrayList<>();
        public double volume = 1.0d;

        public Track(TrackKind kind, String name) {
            this.kind = kind;
            this.name = name;
        }
    }

    public String id = UUID.randomUUID().toString();
    public final List<Track> tracks = new ArrayList<>();
    public long durationUs;

    public ProjectDocument() {
        tracks.add(new Track(TrackKind.VIDEO, "Video"));
        tracks.add(new Track(TrackKind.AUDIO_GAME, "Game"));
        tracks.add(new Track(TrackKind.AUDIO_MIC, "Microphone"));
    }

    public Track track(TrackKind kind, String name) {
        for (Track t : tracks) {
            if (t.kind == kind && (name == null || t.name.equals(name))) {
                return t;
            }
        }
        return null;
    }

    /** Insert a clip keeping sorted order by start time. */
    public void insertClip(TrackKind kind, Clip clip) {
        Track t = track(kind, null);
        if (t == null) {
            throw new IllegalArgumentException("no such track: " + kind);
        }
        int idx = 0;
        for (int i = 0; i < t.clips.size(); i++) {
            if (t.clips.get(i).startUs() < clip.startUs()) {
                idx = i + 1;
            }
        }
        t.clips.add(idx, clip);
        recomputeDuration();
    }

    /** Remove a clip by id from any track; returns true when found. */
    public boolean removeClip(String clipId) {
        for (Track t : tracks) {
            boolean removed = t.clips.removeIf(c -> c.id().equals(clipId));
            if (removed) {
                recomputeDuration();
                return true;
            }
        }
        return false;
    }

    private void recomputeDuration() {
        long max = 0;
        for (Track t : tracks) {
            for (Clip c : t.clips) {
                max = Math.max(max, c.endUs());
            }
        }
        durationUs = max;
    }

    /* ------------------------- serialization ------------------------- */

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"schemaVersion\": 1,\n  \"id\": \"").append(id).append("\",\n");
        sb.append("  \"durationUs\": ").append(durationUs).append(",\n  \"tracks\": [\n");
        for (int t = 0; t < tracks.size(); t++) {
            Track tr = tracks.get(t);
            sb.append("    {\"kind\":\"").append(tr.kind.name()).append("\",\"name\":\"")
                    .append(tr.name).append("\",\"volume\":").append(tr.volume).append(",\"clips\":[");
            for (int c = 0; c < tr.clips.size(); c++) {
                Clip cl = tr.clips.get(c);
                if (c > 0) {
                    sb.append(", ");
                }
                sb.append("{\"id\":\"").append(cl.id()).append("\",\"start\":").append(cl.startUs())
                        .append(",\"dur\":").append(cl.durationUs())
                        .append(",\"srcIn\":").append(cl.sourceInUs())
                        .append(",\"speed\":").append(cl.speed())
                        .append(",\"media\":\"").append(cl.mediaPath() == null ? "" : cl.mediaPath())
                        .append("\"}");
            }
            sb.append("]}");
            if (t < tracks.size() - 1) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append("  ]\n}\n");
        return sb.toString();
    }

    /** Parse back (accepts the exact output of toJson). */
    public static ProjectDocument fromJson(String text) {
        Object root = Json.parse(text);
        Map<String, Object> map = Json.asMap(root);
        long schema = Json.asLong(map.get("schemaVersion"), 0);
        if (schema != 1) {
            throw new IllegalArgumentException("unsupported project schema " + schema);
        }
        ProjectDocument doc = new ProjectDocument();
        doc.tracks.clear(); // parse exactly the stored track layout
        doc.id = Json.asString(map.get("id"), doc.id);
        doc.durationUs = Json.asLong(map.get("durationUs"), 0);
        for (Object t : Json.asList(map.get("tracks"))) {
            Map<String, Object> tm = Json.asMap(t);
            TrackKind kind = Json.asEnum(tm.get("kind"), TrackKind.class, TrackKind.VIDEO);
            String name = Json.asString(tm.get("name"), kind.name());
            Track track = new Track(kind, name);
            track.volume = Json.asDouble(tm.get("volume"), 1.0d);
            for (Object c : Json.asList(tm.get("clips"))) {
                Map<String, Object> cm = Json.asMap(c);
                track.clips.add(new Clip(
                        Json.asString(cm.get("id"), UUID.randomUUID().toString()),
                        Json.asLong(cm.get("start"), 0),
                        Json.asLong(cm.get("dur"), 0),
                        Json.asLong(cm.get("srcIn"), 0),
                        Json.asString(cm.get("media"), ""),
                        Json.asDouble(cm.get("speed"), 1.0d)));
            }
            doc.tracks.add(track);
        }
        return doc;
    }

    /** Structural hash for undo/redo equality assertions. */
    public String structuralHash() {
        return Integer.toHexString(toJson().hashCode()) + "-" + tracks.size() + "-" + durationUs;
    }
}
