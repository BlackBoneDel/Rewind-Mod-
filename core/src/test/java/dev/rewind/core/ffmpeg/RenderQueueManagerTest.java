package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.ArrayList;
import java.util.List;

/** TC-F4-M2-03: isolation of failing job #2, CPU fallback, #3 completes. */
public final class RenderQueueManagerTest implements Case {
    @Override
    public void run() {
        List<String> log = new ArrayList<>();
        List<RenderQueueManager.Job> jobs = List.of(
                new RenderQueueManager.Job("j1", true),
                new RenderQueueManager.Job("j2", true),
                new RenderQueueManager.Job("j3", false));
        RenderQueueManager.Summary s = RenderQueueManager.run(jobs,
                job -> job.id().equals("j1"), // only j1 succeeds on HW
                job -> !job.id().equals("j3"), // cpu fails for j3 (bad input simulation)
                log);
        Mini.eq(3, s.total(), "3 jobs");
        Mini.eq(1, s.completedHardware(), "j1 on hardware");
        Mini.eq(1, s.completedCpuFallback(), "j2 falls back to CPU");
        Mini.eq(1, s.failed(), "j3 fails");
        Mini.isTrue(!s.allCompleted(), "summary honest");
        Mini.contains(String.join("\n", s.log()), "j2: COMPLETED_CPU_FALLBACK", "fallback logged");
        Mini.contains(String.join("\n", s.log()), "j1: COMPLETED_HARDWARE", "hw success logged");

        // exception in HW path isolates and falls back
        RenderQueueManager.Summary s2 = RenderQueueManager.run(
                List.of(new RenderQueueManager.Job("boom", true)),
                job -> {
                    throw new IllegalStateException("nvenc crash");
                },
                job -> true, log);
        Mini.eq(1, s2.completedCpuFallback(), "HW crash falls back to CPU");
        Mini.eq(0, s2.failed(), "no job lost");
        Mini.contains(String.join("\n", s2.log()), "nvenc crash", "exception logged");
        Mini.contains(String.join("\n", s2.log()), "COMPLETED_CPU_FALLBACK", "crash fell back");

        // empty queue
        RenderQueueManager.Summary empty = RenderQueueManager.run(List.of(),
                j -> true, j -> true, log);
        Mini.eq(0, empty.total(), "empty queue ok");
        Mini.isTrue(empty.allCompleted(), "vacuously complete");
    }
}
