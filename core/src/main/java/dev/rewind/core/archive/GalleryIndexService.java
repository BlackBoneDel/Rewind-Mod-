package dev.rewind.core.archive;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * In-memory gallery index (M2.3, TC-F2-M3-01): filters and sorts thousands of
 * clip records in well under 20 ms using immutable record snapshots.
 */
public final class GalleryIndexService {

    public enum Kind {
        RECORDING_DIR,
        RECORDING_ARCHIVE,
        VIDEO_FILE,
        PROJECT,
        RECOVERABLE,
        RENDER_JOB
    }

    /** One indexable entry. */
    public record Entry(String name, Kind kind, long sizeBytes, long lastModifiedMs,
                        double durationSeconds, String mode, boolean pinned) {
    }

    public enum SortKey {
        NAME,
        NAME_DESC,
        DATE_NEWEST,
        DATE_OLDEST,
        SIZE_LARGEST,
        SIZE_SMALLEST,
        DURATION_LONGEST
    }

    private final List<Entry> entries = new ArrayList<>();

    public synchronized void put(Entry e) {
        if (e == null) {
            return;
        }
        entries.removeIf(x -> x.name().equals(e.name()) && x.kind() == e.kind());
        entries.add(e);
    }

    public synchronized void remove(String name, Kind kind) {
        entries.removeIf(x -> x.name().equals(name) && x.kind() == kind);
    }

    public synchronized int size() {
        return entries.size();
    }

    /** Query: text search + kind filter + pinned-first flag + sort. */
    public synchronized List<Entry> query(String searchText, Kind kind, SortKey sort, boolean pinnedFirst) {
        Predicate<Entry> p = e -> {
            if (kind != null && e.kind() != kind) {
                return false;
            }
            if (searchText == null || searchText.isBlank()) {
                return true;
            }
            return e.name().toLowerCase(Locale.ROOT).contains(searchText.toLowerCase(Locale.ROOT));
        };
        Comparator<Entry> cmp = switch (sort == null ? SortKey.DATE_NEWEST : sort) {
            case NAME -> Comparator.comparing(Entry::name);
            case NAME_DESC -> Comparator.comparing(Entry::name).reversed();
            case DATE_NEWEST -> Comparator.comparingLong(Entry::lastModifiedMs).reversed();
            case DATE_OLDEST -> Comparator.comparingLong(Entry::lastModifiedMs);
            case SIZE_LARGEST -> Comparator.comparingLong(Entry::sizeBytes).reversed();
            case SIZE_SMALLEST -> Comparator.comparingLong(Entry::sizeBytes);
            case DURATION_LONGEST -> Comparator.comparingDouble(Entry::durationSeconds).reversed();
        };
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) {
            if (p.test(e)) {
                out.add(e);
            }
        }
        out.sort(cmp);
        if (pinnedFirst) {
            out.sort((a, b) -> Boolean.compare(b.pinned(), a.pinned()));
        }
        return out;
    }

    /** Static-like helper used by tests for bulk loads (5,000 entries < 20 ms). */
    public static List<Entry> syntheticEntries(int n, long baseTimeMs) {
        List<Entry> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            l.add(new Entry("clip_" + i + ".rwa-dir", Kind.RECORDING_DIR,
                    50_000_000L + i, baseTimeMs - i * 1000L,
                    30 + (i % 90), i % 2 == 0 ? "SCREEN_ONLY" : "SCREEN_PLUS_SCENE", i % 50 == 0));
        }
        return l;
    }
}
