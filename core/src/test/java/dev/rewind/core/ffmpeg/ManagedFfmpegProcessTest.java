package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** TC-F1-M1 (supervisor): lifecycle, pid file, virtual-thread drains, shutdown. */
public final class ManagedFfmpegProcessTest implements Case {

    private static Path harnessRoot() throws Exception {
        return Path.of(Case.class.getProtectionDomain().getCodeSource()
                .getLocation().toURI());
    }

    private static boolean pidFileExists(Path tempDir) throws Exception {
        try (var list = Files.list(tempDir)) {
            return list.anyMatch(f -> f.getFileName().toString().endsWith(".pid"));
        }
    }

    @Override
    public void run() throws Exception {
        Path tempDir = Files.createTempDirectory("rewa-mfp");
        ProgressStateTracker tracker = new ProgressStateTracker(1_000_000L);
        String javaBin = ProcessHandle.current().info().command().orElse("java");

        // 1) long-running child: deterministic liveness, pid file, forced stop
        if (Files.isDirectory(harnessRoot())) {
            AtomicInteger stderrLines = new AtomicInteger();
            ManagedFfmpegProcess longProc = new ManagedFfmpegProcess(
                    List.of(javaBin, "-cp", harnessRoot().toString(),
                            "dev.rewind.test.Snooze", "20000"),
                    tracker, line -> stderrLines.incrementAndGet());
            longProc.start(tempDir);
            Mini.isTrue(longProc.isAlive(), "long-running child is alive");
            Mini.isTrue(pidFileExists(tempDir), "pid file registered while alive (orphan sweeping)");
            longProc.awaitExit(Duration.ofSeconds(5)); // not asleep-safe: destroy path
            Mini.isTrue(!longProc.isAlive(), "child stopped by supervisor");
            Mini.isTrue(!pidFileExists(tempDir), "pid file removed after stop");
        }

        // 2) short-lived child: clean exit path (java -version, exits 0 quickly)
        AtomicInteger shortStderr = new AtomicInteger();
        ManagedFfmpegProcess proc = new ManagedFfmpegProcess(
                List.of(javaBin, "-version"), tracker, line -> shortStderr.incrementAndGet());
        proc.start(tempDir);
        int exit = proc.awaitExit(Duration.ofSeconds(30));
        Mini.eq(0, exit, "java -version exits 0");
        Mini.isTrue(!proc.isAlive(), "not alive after exit");
        Mini.gt(shortStderr.get(), 0, "stderr drained on its own thread");

        // 3) guard rails
        Mini.throwsA(() -> new ManagedFfmpegProcess(List.of(), tracker, null).start(tempDir),
                Exception.class, "empty command rejected (IOException)");
        Mini.throwsA(() -> new ManagedFfmpegProcess(null, tracker, null).start(tempDir),
                Exception.class, "null command rejected");
    }
}
