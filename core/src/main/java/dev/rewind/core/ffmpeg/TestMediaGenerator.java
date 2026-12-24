package dev.rewind.core.ffmpeg;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Deterministic synthetic test media (M0.4 step 1): a mono s16 WAV with a
 * 1 kHz tone (optional blink window) and a P6 PPM frame sequence with a white
 * pulse frame — exactly the A/V pair tools/qa/sync_probe.py expects. Also
 * writes NV12 raw frames for the color matrix integration checks.
 */
public final class TestMediaGenerator {

    private TestMediaGenerator() {
    }

    /** s16le mono RIFF/WAVE; tone at {@code freqHz}, silent outside blink. */
    public static Path writeWavTone(Path file, int sampleRate, double seconds,
                                    double freqHz, double blinkStartSec, double blinkEndSec)
            throws IOException {
        int frames = (int) Math.round(seconds * sampleRate);
        byte[] pcm = new byte[frames * 2];
        ByteBuffer bb = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames; i++) {
            double t = i / (double) sampleRate;
            short v = (t >= blinkStartSec && t <= blinkEndSec)
                    ? (short) (12000 * Math.sin(2 * Math.PI * freqHz * t)) : 0;
            bb.putShort(v);
        }
        byte[] header = new byte[44];
        ByteBuffer h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
        h.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(sampleRate).putInt(sampleRate * 2).putShort((short) 2).putShort((short) 16);
        h.put("data".getBytes()).putInt(pcm.length);
        ByteBuffer out = ByteBuffer.allocate(header.length + pcm.length);
        out.put(header).put(pcm);
        Files.write(file, out.array());
        return file;
    }

    /** P6 PPM sequence; frame {@code pulseFrame} is pure white, rest gray. */
    public static Path writePpmSequence(Path dir, int width, int height,
                                        int frames, int pulseFrame) throws IOException {
        Files.createDirectories(dir);
        byte[] gray = new byte[width * height * 3];
        for (int i = 0; i < gray.length; i++) {
            gray[i] = 64;
        }
        byte[] white = new byte[width * height * 3];
        java.util.Arrays.fill(white, (byte) 255);
        String header = "P6\n" + width + " " + height + "\n255\n";
        for (int f = 0; f < frames; f++) {
            Path img = dir.resolve(String.format("img%04d.ppm", f));
            byte[] body = f == pulseFrame ? white : gray;
            byte[] all = new byte[header.length() + body.length];
            System.arraycopy(header.getBytes(), 0, all, 0, header.length());
            System.arraycopy(body, 0, all, header.length(), body.length);
            Files.write(img, all);
        }
        return dir;
    }

    /** NV12 raw (Y plane + interleaved UV); frame {@code pulseFrame} = Y 235. */
    public static Path writeNv12Raw(Path file, int width, int height,
                                    int frames, int pulseFrame) throws IOException {
        int ySize = width * height;
        int frameSize = ySize + ySize / 2;
        byte[] data = new byte[frameSize * frames];
        for (int f = 0; f < frames; f++) {
            int off = f * frameSize;
            java.util.Arrays.fill(data, off, off + ySize,
                    (byte) (f == pulseFrame ? 235 : 16));
            java.util.Arrays.fill(data, off + ySize, off + frameSize, (byte) 128);
        }
        Files.write(file, data);
        return file;
    }
}
