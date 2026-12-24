package dev.rewind.test;

/** Harness helper: sleeps N ms (default 20000) — a controllable long-running child process. */
public final class Snooze {
    private Snooze() {
    }

    public static void main(String[] args) throws Exception {
        long ms = args.length > 0 ? Long.parseLong(args[0]) : 20_000L;
        Thread.sleep(ms);
    }
}
