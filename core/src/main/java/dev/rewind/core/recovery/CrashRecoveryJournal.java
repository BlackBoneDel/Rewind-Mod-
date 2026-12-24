package dev.rewind.core.recovery;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

/**
 * Append-only WAL for crash recovery (C29, TC-F2-M2-02): every record is
 * `<CRC32_hex>|<json>\n` and the channel is force(true) flushed every 2 s.
 * Recovery tolerates:
 *  - a truncated final line;
 *  - trailing 0x00 blocks (NTFS/ext4 page tails);
 *  - garbage CRCs (dropped, not fatal).
 */
public final class CrashRecoveryJournal {

    public static final String EXTENSION = ".wal";

    /** Record types. */
    public static final String SEGMENT = "segment";
    public static final String SESSION = "session";
    public static final String MARKER = "marker";

    private final FileChannel channel;
    private final Path file;
    private long pendingWrites;
    private final long flushEveryN;

    public CrashRecoveryJournal(Path file, long flushEveryRecords) throws IOException {
        this.file = file;
        this.flushEveryN = Math.max(1, flushEveryRecords);
        Files.createDirectories(file.toAbsolutePath().getParent());
        this.channel = FileChannel.open(file,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
    }

    /** Append a record; returns false when the write failed (caller should stop recording). */
    public boolean append(String type, String jsonPayload) {
        String json = "{\"type\":\"" + escape(type) + "\",\"data\":" + jsonPayload + "}";
        CRC32 crc = new CRC32();
        crc.update(json.getBytes(StandardCharsets.UTF_8));
        String line = String.format("%08x|%s\n", crc.getValue(), json);
        ByteBuffer buf = ByteBuffer.wrap(line.getBytes(StandardCharsets.UTF_8));
        try {
            while (buf.hasRemaining()) {
                channel.write(buf);
            }
            pendingWrites++;
            if (pendingWrites >= flushEveryN) {
                force();
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Flush + fsync (called every 2 s by the disk thread and on stop). */
    public void force() throws IOException {
        channel.force(true);
        pendingWrites = 0;
    }

    public void close() throws IOException {
        force();
        channel.close();
    }

    public Path file() {
        return file;
    }

    /* --------------------------- recovery --------------------------- */

    /** Parsed record. */
    public record Record(String type, String data, int lineIndex) {
    }

    public record RecoveryResult(List<Record> records, int totalLines, int corruptedLines) {
    }

    /** Read a journal tolerating truncation and 0x00 tails. */
    public static RecoveryResult readRecoverable(Path walFile) {
        List<Record> records = new ArrayList<>();
        int corrupted = 0;
        int total = 0;
        if (!Files.exists(walFile)) {
            return new RecoveryResult(records, 0, 0);
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(walFile);
        } catch (IOException e) {
            return new RecoveryResult(records, 0, 1);
        }
        int i = 0;
        int lineIdx = 0;
        while (i < bytes.length) {
            int nl = indexOf(bytes, (byte) '\n', i);
            if (nl < 0) {
                // tail without newline: a torn write only when it holds real
                // data; pure 0x00 padding is tolerated (INV: 0x00-tail tolerant)
                boolean hasData = false;
                for (int k = i; k < bytes.length; k++) {
                    if (bytes[k] != 0) {
                        hasData = true;
                        break;
                    }
                }
                if (hasData) {
                    corrupted++;
                }
                break;
            }
            int end = nl;
            int start = i;
            i = nl + 1;
            lineIdx++;
            total++;
            // strip trailing 0x00 padding
            while (end > start && bytes[end - 1] == 0) {
                end--;
            }
            if (end <= start) {
                corrupted++;
                continue;
            }
            String line = new String(bytes, start, end - start, StandardCharsets.UTF_8).trim();
            if (line.isEmpty()) {
                corrupted++;
                continue;
            }
            int bar = line.indexOf('|');
            if (bar <= 0) {
                corrupted++;
                continue;
            }
            String crcHex = line.substring(0, bar);
            String json = line.substring(bar + 1);
            CRC32 crc = new CRC32();
            crc.update(json.getBytes(StandardCharsets.UTF_8));
            if (!String.format("%08x", crc.getValue()).equals(crcHex)) {
                corrupted++;
                continue;
            }
            String type = extractType(json);
            records.add(new Record(type, json, lineIdx));
        }
        return new RecoveryResult(records, total, corrupted);
    }

    private static int indexOf(byte[] data, byte target, int from) {
        for (int i = from; i < data.length; i++) {
            if (data[i] == target) {
                return i;
            }
        }
        return -1;
    }

    private static String extractType(String json) {
        int t = json.indexOf("\"type\":\"");
        if (t < 0) {
            return "";
        }
        int start = t + 8;
        int end = json.indexOf('"', start);
        if (end < 0) {
            return "";
        }
        return json.substring(start, end);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
