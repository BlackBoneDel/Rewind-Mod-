package dev.rewind.core.recovery;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** TC-F2-M2-02: WAL survives truncated line #10 AND 4 KB of 0x00 padding. */
public final class WalRecoveryTest implements Case {
    @Override
    public void run() throws Exception {
        Path dir = Files.createTempDirectory("rewa-wal");
        Path wal = dir.resolve("session.wal");

        // write 10 segment records
        CrashRecoveryJournal j = new CrashRecoveryJournal(wal, 100);
        for (int i = 1; i <= 10; i++) {
            j.append(CrashRecoveryJournal.SEGMENT,
                    "{\"path\":\"seg_%06d.mkv\",\"startUs\":%d}".formatted(i, i * 2_000_000L));
        }
        j.close();
        for (int i = 1; i <= 10; i++) {
            Files.writeString(dir.resolve("seg_%06d.mkv".formatted(i)),
                    "segment-data-" + i + "-" + "x".repeat(64));
        }

        // full read: 10 records, 0 corrupted
        var full = CrashRecoveryJournal.readRecoverable(wal);
        Mini.eq(10, full.records().size(), "10 clean records");
        Mini.eq(0, full.corruptedLines(), "0 corrupted on clean file");
        Mini.eq(CrashRecoveryJournal.SEGMENT, full.records().get(0).type(), "type extracted");

        // truncation mid-line (crash during write)
        byte[] raw = Files.readAllBytes(wal);
        Path truncated = dir.resolve("truncated.wal");
        Files.write(truncated, java.util.Arrays.copyOf(raw, raw.length - 20));
        var t = CrashRecoveryJournal.readRecoverable(truncated);
        Mini.eq(9, t.records().size(), "TC-F2-M2-02: truncated final line -> 9/10 recovered");
        Mini.eq(1, t.corruptedLines(), "truncated line counted");

        // 4 KB of 0x00 tail (NTFS/ext4 page padding)
        Path padded = dir.resolve("padded.wal");
        byte[] paddedBytes = new byte[raw.length + 4096];
        System.arraycopy(raw, 0, paddedBytes, 0, raw.length);
        Files.write(padded, paddedBytes);
        var p = CrashRecoveryJournal.readRecoverable(padded);
        Mini.eq(10, p.records().size(), "TC-F2-M2-02: 0x00 tail -> 10/10 recovered");

        // garbage CRC line dropped, others kept
        Path garbage = dir.resolve("garbage.wal");
        byte[] g = new byte[raw.length + 80];
        System.arraycopy(raw, 0, g, 0, raw.length);
        byte[] junk = "deadbeef|{\"type\":\"segment\"}\n".getBytes();
        System.arraycopy(junk, 0, g, raw.length, junk.length);
        Files.write(garbage, g);
        var gr = CrashRecoveryJournal.readRecoverable(garbage);
        Mini.eq(10, gr.records().size(), "bad-CRC line dropped");
        Mini.eq(1, gr.corruptedLines(), "bad-CRC counted");

        // scanning finds the journal and its segments
        List<StartupRecoveryScanner.RecoverableSession> sessions = StartupRecoveryScanner.scan(dir);
        Mini.gt(sessions.size(), 0, "scanner found journals");
        StartupRecoveryScanner.RecoverableSession session = sessions.stream()
                .filter(s -> s.journal().getFileName().toString().equals("session.wal")).findFirst().orElseThrow();
        Mini.eq(10, session.segmentFiles().size(), "all segment paths resolved");

        // executor builds a RECOVERED workspace
        Path outRoot = dir.resolve("recordings");
        Path recovered = RecoveryExecutor.recover(session, outRoot);
        Mini.isTrue(recovered != null && recovered.getFileName().toString().contains("RECOVERED"),
                "RECOVERED dir created");
        Mini.eq(10, countFiles(recovered.resolve("video")), "10 segments copied");
        Mini.isTrue(Files.exists(recovered.resolve("manifest.json")), "manifest written");
        Mini.isTrue(Files.readString(recovered.resolve("manifest.json")).contains("\"recovered\": true"),
                "manifest marked recovered");

        // empty journal produces nothing
        Path empty = dir.resolve("empty.wal");
        Files.writeString(empty, "");
        var emptyScan = StartupRecoveryScanner.scan(dir).stream()
                .filter(s -> s.journal().getFileName().toString().equals("empty.wal")).findFirst();
        Mini.isTrue(emptyScan.isPresent(), "empty journal scanned");
        Mini.eq(null, RecoveryExecutor.recover(emptyScan.get(), outRoot), "no records -> no recovery");

        // traversal attempts are neutralized
        Path evil = dir.resolve("evil.wal");
        CrashRecoveryJournal evilJ = new CrashRecoveryJournal(evil, 1);
        evilJ.append(CrashRecoveryJournal.SEGMENT, "{\"path\":\"../../etc/passwd\"}");
        evilJ.close();
        var evilSession = StartupRecoveryScanner.scan(dir).stream()
                .filter(s -> s.journal().getFileName().toString().equals("evil.wal")).findFirst().orElseThrow();
        Mini.eq(0, evilSession.segmentFiles().size(), "path traversal blocked");
    }

    private static int countFiles(Path dir) throws Exception {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (var s = Files.list(dir)) {
            return (int) s.count();
        }
    }
}
