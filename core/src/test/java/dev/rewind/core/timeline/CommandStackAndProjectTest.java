package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.ArrayList;
import java.util.List;

/** TC-F3-M1A-01: 200 commands -> 200 undo -> 200 redo with matching hashes. */
public final class CommandStackAndProjectTest implements Case {
    @Override
    public void run() {
        ProjectDocument doc = new ProjectDocument();
        List<String> audit = new ArrayList<>();
        CommandStack stack = new CommandStack(audit::add);

        String initialHash = doc.structuralHash();
        // 200 split/insert commands
        for (int i = 0; i < 200; i++) {
            final long start = i * 1_000_000L;
            final String id = "clip-" + i;
            stack.execute("Insert " + id,
                    () -> doc.insertClip(ProjectDocument.TrackKind.VIDEO, new ProjectDocument.Clip(
                            id, start, 500_000, 0, "", 1.0d)),
                    () -> doc.removeClip(id));
        }
        Mini.eq(200, stack.undoDepth(), "200 commands recorded (cap 200)");
        Mini.eq(200, audit.size(), "audit trail complete");
        Mini.isTrue(!stack.canRedo(), "no redo after fresh commands");

        // undo all
        for (int i = 0; i < 200; i++) {
            stack.undo();
        }
        Mini.eq(initialHash, doc.structuralHash(), "TC-F3-M1A-01: 200 undo returns initial state");
        Mini.isTrue(!stack.canUndo(), "undo stack empty");
        Mini.eq(200, stack.redoDepth(), "200 redo available");

        // redo all
        for (int i = 0; i < 200; i++) {
            stack.redo();
        }
        Mini.isTrue(!stack.canRedo(), "redo drained");
        Mini.eq(200, stack.undoDepth(), "undo refilled");

        // cap: add 5 more -> oldest dropped
        for (int i = 200; i < 205; i++) {
            final String id = "clip-" + i;
            final long start = i * 1_000_000L;
            stack.execute("Insert " + id,
                    () -> doc.insertClip(ProjectDocument.TrackKind.VIDEO, new ProjectDocument.Clip(
                            id, start, 500_000, 0, "", 1.0d)),
                    () -> doc.removeClip(id));
        }
        Mini.eq(200, stack.undoDepth(), "TC cap: exactly 200 kept");
        stack.clear();
        Mini.eq(0, stack.undoDepth(), "clear empties");

        // project serialization round trip
        ProjectDocument p = new ProjectDocument();
        p.insertClip(ProjectDocument.TrackKind.VIDEO, new ProjectDocument.Clip(
                "c1", 0, 5_000_000, 0, "/media/a.mkv", 1.0d));
        p.insertClip(ProjectDocument.TrackKind.AUDIO_MIC, new ProjectDocument.Clip(
                "c2", 0, 5_000_000, 0, "/media/mic.flac", 1.0d));
        String json = p.toJson();
        ProjectDocument back = ProjectDocument.fromJson(json);
        Mini.eq(p.structuralHash(), back.structuralHash(), "project round trip hash equal");
        Mini.eq(2, back.tracks.stream().mapToInt(t -> t.clips.size()).sum(), "clips preserved");
        Mini.contains(json, "\"schemaVersion\": 1", "project schema");

        // unknown schema rejected
        Mini.throwsA(() -> ProjectDocument.fromJson("{\"schemaVersion\":9}"),
                IllegalArgumentException.class, "wrong schema rejected");
        Mini.throwsA(() -> ProjectDocument.fromJson("{}"),
                IllegalArgumentException.class, "missing schema rejected");

        // remove + recompute duration
        Mini.isTrue(p.removeClip("c1"), "remove returns true");
        Mini.eq(5_000_000L, p.durationUs, "duration recomputed");
        Mini.isTrue(!p.removeClip("c1"), "second remove false");

        // insert keeps sorted order
        ProjectDocument sorted = new ProjectDocument();
        sorted.insertClip(ProjectDocument.TrackKind.VIDEO,
                new ProjectDocument.Clip("a", 5_000_000, 1_000_000, 0, "", 1.0d));
        sorted.insertClip(ProjectDocument.TrackKind.VIDEO,
                new ProjectDocument.Clip("b", 1_000_000, 1_000_000, 0, "", 1.0d));
        Mini.eq("b", sorted.track(ProjectDocument.TrackKind.VIDEO, null).clips.get(0).id(),
                "insertion keeps order");
        Mini.throwsA(() -> sorted.insertClip(ProjectDocument.TrackKind.CAMERA,
                new ProjectDocument.Clip("x", 0, 1, 0, "", 1.0d)),
                IllegalArgumentException.class, "missing track rejected");
    }
}
