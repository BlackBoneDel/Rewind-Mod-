package dev.rewind.core.ffmpeg;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Supervisor for one external FFmpeg process (C11, C15):
 *  - TWO virtual threads (Java 21) drain stdout (`-progress pipe:1`) and
 *    stderr (diagnostics) concurrently — a chatty stderr cannot deadlock us;
 *  - graceful close: write "q" to stdin (pipe) / close stdin on Windows,
 *    SIGTERM on Unix; after 10 s grace: destroyForcibly();
 *  - PIDs are logged to temp/ffmpeg.pids for orphan detection (TempSweeper);
 *  - progress parsing is delegated to {@link ProgressStateTracker} (only
 *    out_time_us; stderr % strings are never parsed).
 */
public final class ManagedFfmpegProcess {

    private final List<String> argv;
    private final ProgressStateTracker tracker;
    private final Consumer<String> stderrSink;
    private Process process;
    private Path pidFile;

    public ManagedFfmpegProcess(List<String> argv, ProgressStateTracker tracker, Consumer<String> stderrSink) {
        this.argv = List.copyOf(argv);
        this.tracker = tracker;
        this.stderrSink = stderrSink == null ? s -> {
        } : stderrSink;
    }

    public synchronized void start(Path tempDir) throws IOException {
        if (process != null) {
            throw new IllegalStateException("already started");
        }
        ProcessBuilder pb = new ProcessBuilder(argv);
        pb.redirectErrorStream(false);
        process = pb.start();
        if (tempDir != null) {
            try {
                Files.createDirectories(tempDir);
                pidFile = tempDir.resolve("ffmpeg-" + process.pid() + ".pid");
                Files.writeString(pidFile, Long.toString(process.pid()), StandardCharsets.UTF_8);
            } catch (IOException | RuntimeException ignored) {
                pidFile = null;
            }
        }
        Thread outT = Thread.ofVirtual().name("rewa-ffmpeg-stdout-" + process.pid()).unstarted(() -> {
            try (var in = process.getInputStream()) {
                byte[] buf = new byte[4096];
                StringBuilder line = new StringBuilder();
                int n;
                while ((n = in.read(buf)) > 0) {
                    for (int i = 0; i < n; i++) {
                        char c = (char) buf[i];
                        if (c == '\n') {
                            tracker.onProgressLine(line.toString());
                            line.setLength(0);
                        } else {
                            line.append(c);
                        }
                    }
                }
                if (!line.isEmpty()) {
                    tracker.onProgressLine(line.toString());
                }
            } catch (IOException ignored) {
                // stream closed on exit
            }
        });
        Thread errT = Thread.ofVirtual().name("rewa-ffmpeg-stderr-" + process.pid()).unstarted(() -> {
            try (var in = process.getErrorStream()) {
                byte[] buf = new byte[4096];
                StringBuilder line = new StringBuilder();
                int n;
                while ((n = in.read(buf)) > 0) {
                    for (int i = 0; i < n; i++) {
                        char c = (char) buf[i];
                        if (c == '\n') {
                            stderrSink.accept(line.toString());
                            tracker.onStderrLine(line.toString());
                            line.setLength(0);
                        } else {
                            line.append(c);
                        }
                    }
                }
            } catch (IOException ignored) {
                // stream closed on exit
            }
        });
        outT.start();
        errT.start();
    }

    /** Write raw frame bytes to the process stdin (capture pipeline). */
    public synchronized void write(byte[] data) throws IOException {
        if (process == null) {
            throw new IllegalStateException("not started");
        }
        process.getOutputStream().write(data);
    }

    public synchronized void flushStdin() throws IOException {
        if (process != null) {
            process.getOutputStream().flush();
        }
    }

    /** Close stdin signaling EOF (normal end of a capture or export). */
    public synchronized void closeStdin() {
        if (process != null) {
            try {
                process.getOutputStream().close();
            } catch (IOException ignored) {
                // already closed
            }
        }
    }

    /** Request cooperative stop ("q" on the progress pipe / stdin). */
    public synchronized void requestGracefulStop() {
        if (process == null || !process.isAlive()) {
            return;
        }
        try {
            process.getOutputStream().write('q');
            process.getOutputStream().write('\n');
            process.getOutputStream().flush();
        } catch (IOException e) {
            // fall through to hard stop path
        }
    }

    /** Wait for exit within grace, then destroy, then destroyForcibly (returns exit code). */
    public synchronized int awaitExit(Duration grace) throws InterruptedException {
        if (process == null) {
            return -1;
        }
        if (!process.waitFor(grace.toMillis(), TimeUnit.MILLISECONDS)) {
            process.destroy();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
        cleanupPidFile();
        int code = process.exitValue();
        if (code == 0) {
            tracker.markExitedOk();
        } else {
            tracker.markFailed();
        }
        return code;
    }

    public synchronized boolean isAlive() {
        return process != null && process.isAlive();
    }

    /** Kill immediately (crash paths, STR-05). */
    public synchronized void destroyForcibly() {
        if (process != null && process.isAlive()) {
            process.destroyForcibly();
        }
        cleanupPidFile();
    }

    private void cleanupPidFile() {
        if (pidFile != null) {
            try {
                Files.deleteIfExists(pidFile);
            } catch (IOException ignored) {
                // sweeper will clean it later
            }
        }
    }
}
