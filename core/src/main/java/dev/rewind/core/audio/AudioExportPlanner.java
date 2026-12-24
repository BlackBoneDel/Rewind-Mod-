package dev.rewind.core.audio;

import dev.rewind.core.config.RwEnums;

import java.util.ArrayList;
import java.util.List;

/**
 * Plans `-map` / codec / disposition arguments for the three multi-track
 * output modes (Q69, TC-F4-M1-02):
 *  (A) SINGLE_MIX — one amix'd stereo track;
 *  (B) EMBEDDED_LABELED_TRACKS — Mix/Game/Microphone/Voice with titles;
 *  (C) SEPARATE_STEMS — one .wav/.flac per source track.
 */
public final class AudioExportPlanner {

    public enum TrackKind {
        MIX("Mix"),
        GAME("Game"),
        MICROPHONE("Microphone"),
        VOICE("Voice"),
        IMPORTED("Imported");

        public final String label;

        TrackKind(String label) {
            this.label = label;
        }
    }

    public record Plan(List<String> args, List<String> outputFiles) {
    }

    private AudioExportPlanner() {
    }

    /** Mode A: mix all present tracks with amix. */
    public static Plan singleMix(List<String> inputIndexes, long audioBitrateKbps) {
        if (inputIndexes.isEmpty()) {
            return new Plan(List.of("-an"), List.of());
        }
        List<String> args = new ArrayList<>();
        if (inputIndexes.size() == 1) {
            args.add("-map");
            args.add("0:a:" + inputIndexes.get(0));
        } else {
            StringBuilder filter = new StringBuilder();
            for (int i = 0; i < inputIndexes.size(); i++) {
                filter.append(i == 0 ? "" : ":").append("[").append(inputIndexes.get(i)).append(":a]");
            }
            filter.append("amix=inputs=").append(inputIndexes.size()).append(":normalize=0[aout]");
            args.add("-filter_complex");
            args.add(filter.toString());
            args.add("-map");
            args.add("[aout]");
        }
        args.add("-c:a");
        args.add("aac");
        args.add("-b:a");
        args.add(audioBitrateKbps + "k");
        return new Plan(List.copyOf(args), List.of());
    }

    /** Mode B: every track embedded and labeled (mkv/webm/mov support it; mp4 too). */
    public static Plan embeddedLabeledTracks(List<TrackKind> kinds) {
        List<String> args = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            args.add("-map");
            args.add("0:a:" + i);
            args.add("-c:a:" + i);
            args.add(kinds.get(i) == TrackKind.VOICE ? "opus" : "aac");
            args.add("-metadata:s:a:" + i);
            args.add("title=" + kinds.get(i).label);
        }
        if (kinds.isEmpty()) {
            args.add("-an");
        }
        return new Plan(List.copyOf(args), List.of());
    }

    /** Mode C: separate stems (.wav) — one output per track. */
    public static Plan separateStems(List<TrackKind> kinds, String outputDir) {
        List<String> files = new ArrayList<>();
        for (TrackKind k : kinds) {
            files.add(outputDir + "/track_" + k.name().toLowerCase() + ".wav");
        }
        return new Plan(List.of("-map", "0:a?"), List.copyOf(files));
    }

    /** Choose mode from config (INV-07). */
    public static Plan plan(RwEnums.AudioOutputMode mode, List<TrackKind> kinds,
                            long audioBitrateKbps, String outputDir) {
        return switch (mode) {
            case SINGLE_MIX -> singleMix(indexList(kinds.size()), audioBitrateKbps);
            case EMBEDDED_LABELED_TRACKS -> embeddedLabeledTracks(kinds);
            case SEPARATE_STEMS -> separateStems(kinds, outputDir);
        };
    }

    private static List<String> indexList(int n) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            l.add(Integer.toString(i));
        }
        return l;
    }
}
