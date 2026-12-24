package dev.rewind.core.ffmpeg;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Background export queue (Q66, TC-F4-M2-03): renders jobs sequentially with
 * per-job isolation — a failing hardware render falls back to the CPU encoder,
 * a crashing job never aborts the rest of the queue, and the caller gets a
 * full per-job summary. Pure logic; the ffmpeg invocation is injected.
 */
public final class RenderQueueManager {

    /** One queued export. */
    public record Job(String id, boolean preferHardware) {
    }

    /** Outcome of one job. */
    public enum Status {
        COMPLETED_HARDWARE,
        COMPLETED_CPU_FALLBACK,
        FAILED
    }

    /** Queue summary. */
    public record Summary(int total, int completedHardware, int completedCpuFallback,
                          int failed, List<String> log) {
        public boolean allCompleted() {
            return failed == 0;
        }
    }

    private RenderQueueManager() {
    }

    /**
     * Executes jobs in order. {@code hardwareRender} and {@code cpuFallback}
     * receive the job and return true on success. A hardware failure
     * automatically retries on CPU; an exception from either path is caught,
     * logged and isolated from later jobs.
     */
    public static Summary run(List<Job> jobs,
                              Function<Job, Boolean> hardwareRender,
                              Function<Job, Boolean> cpuFallback,
                              List<String> logSink) {
        Objects.requireNonNull(jobs);
        List<String> log = logSink != null ? logSink : new ArrayList<>();
        int hw = 0;
        int cpu = 0;
        int failed = 0;
        for (Job job : jobs) {
            try {
                if (job.preferHardware() && Boolean.TRUE.equals(hardwareRender.apply(job))) {
                    hw++;
                    log.add("job " + job.id() + ": COMPLETED_HARDWARE");
                    continue;
                }
            } catch (RuntimeException e) {
                // hardware encoder crashed — isolate and fall back to CPU (INV: no job lost)
                log.add("job " + job.id() + ": HARDWARE_ERROR (" + e.getClass().getSimpleName()
                        + ": " + e.getMessage() + ")");
            }
            try {
                if (Boolean.TRUE.equals(cpuFallback.apply(job))) {
                    cpu++;
                    log.add("job " + job.id() + ": COMPLETED_CPU_FALLBACK");
                } else {
                    failed++;
                    log.add("job " + job.id() + ": FAILED (cpu fallback returned false)");
                }
            } catch (RuntimeException e) {
                failed++;
                log.add("job " + job.id() + ": FAILED (" + e.getClass().getSimpleName()
                        + ": " + e.getMessage() + ")");
            }
        }
        return new Summary(jobs.size(), hw, cpu, failed, List.copyOf(log));
    }
}
