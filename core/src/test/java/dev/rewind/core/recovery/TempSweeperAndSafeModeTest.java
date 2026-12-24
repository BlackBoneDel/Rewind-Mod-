package dev.rewind.core.recovery;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/** TC-F2-M2-03 (sweeper) + TC-F0-M3-03 (SafeModeGuard). */
public final class TempSweeperAndSafeModeTest implements Case {
    @Override
    public void run() throws Exception {
        Path temp = Files.createTempDirectory("rewa-temp");

        // active lock (fresh) is kept; stale lock deleted
        Path activeLock = temp.resolve("session.lock");
        Path staleLock = temp.resolve("old.lock");
        Path pid = temp.resolve("ffmpeg-1234.pid");
        Path tmp = temp.resolve("render.tmp");
        Files.writeString(activeLock, "now");
        Files.writeString(staleLock, "old");
        Files.setLastModifiedTime(staleLock,
                java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() - 60_000));
        Files.writeString(pid, "1234");
        Files.writeString(tmp, "data");

        var result = TempSweeper.sweep(temp, Duration.ofSeconds(30));
        Mini.eq(3, result.deleted(), "stale lock + pid + tmp deleted");
        Mini.eq(1, result.keptLocks(), "active lock kept");
        Mini.isTrue(Files.exists(activeLock), "active .lock preserved (TC-F2-M2-03)");
        Mini.isTrue(!Files.exists(staleLock), "stale .lock removed");
        Mini.isTrue(!Files.exists(pid), "orphan pid removed");
        Mini.isTrue(!Files.exists(tmp), "tmp removed");

        // traversal entry skipped, not fatal
        Path weird = temp.resolve("..weird");
        Files.writeString(weird, "x");
        var r2 = TempSweeper.sweep(temp, Duration.ofSeconds(30));
        Mini.gt(r2.skippedSuspicious() + r2.deleted() + r2.keptLocks(), 0, "sweep never crashes");

        // nonexistent dir safe
        TempSweeper.sweep(temp.resolve("nope"), Duration.ofSeconds(1));
        Mini.isTrue(true, "missing dir tolerated");

        // ---- SafeModeGuard (TC-F0-M3-03) ----
        Path temp2 = Files.createTempDirectory("rewa-safe");
        SafeModeGuard guard = new SafeModeGuard(temp2, 2);
        Mini.isTrue(!guard.onStartup(), "first boot: no orphan lock -> normal mode");
        guard.onClientStable();
        Mini.isTrue(!Files.exists(temp2.resolve("startup.lock")), "stable boot clears lock");

        // simulate failed boot: lock left behind
        Files.writeString(temp2.resolve("startup.lock"), "crash");
        SafeModeGuard guard2 = new SafeModeGuard(temp2, 2);
        Mini.isTrue(guard2.onStartup(), "TC-F0-M3-03: second consecutive failure activates Safe Mode");
        Mini.isTrue(!SafeModeGuard.shadowRewindAllowed(true), "Safe Mode disables shadow");
        Mini.isTrue(!SafeModeGuard.sceneCaptureAllowed(true), "Safe Mode disables scene");
        Mini.isTrue(!SafeModeGuard.openalLoopbackAllowed(true), "Safe Mode disables loopback");
        Mini.isTrue(!SafeModeGuard.vulkanBridgeAllowed(true), "Safe Mode disables vulkan");
        Mini.isTrue(SafeModeGuard.shadowRewindAllowed(false), "normal mode allows shadow");

        // recovery: stable boot resets the counter
        guard2.onClientStable();
        SafeModeGuard guard3 = new SafeModeGuard(temp2, 2);
        Mini.isTrue(!guard3.onStartup(), "counter resets after a healthy boot");
        guard3.onClientStable();

        // read-only temp dir must not crash the boot path
        Path readOnly = Files.createTempDirectory("rewa-ro");
        Files.setPosixFilePermissions(readOnly,
                java.nio.file.attribute.PosixFilePermissions.fromString("r-xr-xr-x"));
        SafeModeGuard guard4 = new SafeModeGuard(readOnly, 2);
        guard4.onStartup();
        Mini.isTrue(true, "read-only temp tolerated");
        Files.setPosixFilePermissions(readOnly,
                java.nio.file.attribute.PosixFilePermissions.fromString("rwxrwxrwx"));
    }
}
