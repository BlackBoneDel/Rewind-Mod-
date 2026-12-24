package dev.rewind.core.diagnostics;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Structured, rate-limited, privacy-anonymizing logger (TC-F0-M3-05):
 *  - ring buffer of the last 100 events for the diagnostic bundle;
 *  - per-key rate limiting (default 5 events / 10 s);
 *  - anonymizes absolute paths, usernames, IPv4/IPv6 and hostnames BEFORE
 *    storage — the ring buffer never contains raw personal data.
 */
public final class RewindLogger {

    public enum Level {
        DEBUG,
        INFO,
        WARN,
        ERROR
    }

    /** One buffered event. */
    public record Event(Instant at, Level level, String category, String message) {
    }

    private static final Pattern USER_PATH = Pattern.compile("(/[A-Za-z][A-Za-z0-9_.-]*){2,}/");
    public static final Pattern IPV4 = Pattern.compile(
            "\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");
    private static final Pattern IPV6 = Pattern.compile(
            "\\b(?:[0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}\\b"
                    + "|\\b(?:[0-9a-fA-F]{1,4}:){1,6}:(?:[0-9a-fA-F]{1,4}(?::[0-9a-fA-F]{1,4})*)?\\b");
    private static final Pattern WINDOWS_PATH = Pattern.compile(
            "[A-Za-z]:\\\\(?:[^\\\\/:*?\"<>|\\r\\n]+\\\\)*[^\\\\/:*?\"<>|\\r\\n]*");

    private static final int MAX_EVENTS = 100;
    private static final int RATE_LIMIT_MAX = 5;
    private static final long RATE_LIMIT_WINDOW_MS = 10_000;

    private final Deque<Event> events = new ArrayDeque<>();
    private final Map<String, RateWindow> rates = new ConcurrentHashMap<>();
    private final AtomicLong suppressed = new AtomicLong();

    private static final class RateWindow {
        long windowStartMs;
        int count;
    }

    public synchronized void log(Level level, String category, String message) {
        long now = System.currentTimeMillis();
        RateWindow w = rates.computeIfAbsent(category + ":" + level, k -> new RateWindow());
        if (now - w.windowStartMs > RATE_LIMIT_WINDOW_MS) {
            w.windowStartMs = now;
            w.count = 0;
        }
        w.count++;
        if (w.count > RATE_LIMIT_MAX) {
            suppressed.incrementAndGet();
            return;
        }
        events.addLast(new Event(Instant.now(), level, category, anonymize(message)));
        while (events.size() > MAX_EVENTS) {
            events.removeFirst();
        }
    }

    public void info(String category, String message) {
        log(Level.INFO, category, message);
    }

    public void warn(String category, String message) {
        log(Level.WARN, category, message);
    }

    public void error(String category, String message) {
        log(Level.ERROR, category, message);
    }

    /** Public check used by DiagnosticBundleBuilder.isClean. */
    public static boolean containsIpv4(String s) {
        return s != null && IPV4.matcher(s).find();
    }

    public synchronized List<Event> recentEvents() {
        return new ArrayList<>(events);
    }

    public synchronized long suppressedCount() {
        return suppressed.get();
    }

    /** Anonymize paths, usernames, IPs and server addresses. */
    public static String anonymize(String message) {
        if (message == null) {
            return "";
        }
        String s = message;
        s = WINDOWS_PATH.matcher(s).replaceAll("<PATH>");
        s = USER_PATH.matcher(s).replaceAll("<USER>/");
        s = IPV4.matcher(s).replaceAll("<IP>");
        s = IPV6.matcher(s).replaceAll("<IP6>");
        s = s.replaceAll("(?i)(server|host|address)\\s*[=:]\\s*\\S+", "$1=<ANON>");
        return s;
    }
}
