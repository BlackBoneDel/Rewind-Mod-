package dev.rewind.core.ffmpeg;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Locates the external FFmpeg binary (M1.1). Priority:
 *  1. config.encoding.ffmpegPath (user override)
 *  2. .minecraft/rewindanything/bin/<os>/
 *  3. PATH
 * Never bundles or auto-extracts binaries into the JAR (INV-05).
 */
public final class FfmpegLocator {

    private final List<String> pathDirs;

    public FfmpegLocator(List<String> pathDirs) {
        this.pathDirs = pathDirs == null ? List.of() : List.copyOf(pathDirs);
    }

    public static FfmpegLocator fromPathEnv(String pathEnv) {
        if (pathEnv == null || pathEnv.isBlank()) {
            return new FfmpegLocator(List.of());
        }
        return new FfmpegLocator(List.of(pathEnv.split(java.io.File.pathSeparator)));
    }

    /** Resolve in strict priority order; returns an executable file path. */
    public Optional<Path> locate(String configuredPath, String gameDir, HardwareEncoderMapper.Os os) {
        // 1. explicit config override
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path p = Path.of(configuredPath);
            if (Files.isRegularFile(p) && isExecutable(p, os)) {
                return Optional.of(p.toAbsolutePath());
            }
        }
        // 2. managed bin directory
        if (gameDir != null) {
            String exe = os == HardwareEncoderMapper.Os.WINDOWS ? "ffmpeg.exe" : "ffmpeg";
            Path p = Path.of(gameDir, "rewindanything", "bin", exe);
            if (Files.isRegularFile(p) && isExecutable(p, os)) {
                return Optional.of(p.toAbsolutePath());
            }
        }
        // 3. PATH
        String exe = os == HardwareEncoderMapper.Os.WINDOWS ? "ffmpeg.exe" : "ffmpeg";
        for (String dir : pathDirs) {
            if (dir == null || dir.isBlank()) {
                continue;
            }
            Path p = Path.of(dir, exe);
            try {
                if (Files.isRegularFile(p) && isExecutable(p, os)) {
                    return Optional.of(p.toAbsolutePath());
                }
            } catch (SecurityException ignored) {
                // unreadable dir on PATH: skip
            }
        }
        return Optional.empty();
    }

    private static boolean isExecutable(Path p, HardwareEncoderMapper.Os os) {
        if (os == HardwareEncoderMapper.Os.WINDOWS) {
            return Files.isReadable(p);
        }
        try {
            return Files.isReadable(p) && Files.isExecutable(p);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Managed install directory for a chosen channel (kept OUTSIDE the mod JAR). */
    public static Path managedBinDir(String gameDir, Ed25519ManifestVerifier.Manifest manifest,
                                     HardwareEncoderMapper.Os os, String arch) {
        Ed25519ManifestVerifier.ManifestEntry e = manifest.find(Ed25519ManifestVerifier.CHANNEL_LGPL,
                os.name(), arch);
        if (e == null) {
            e = manifest.find(Ed25519ManifestVerifier.CHANNEL_GPL, os.name(), arch);
        }
        String suffix = e == null ? "" : "-" + e.channel();
        return Path.of(gameDir, "rewindanything", "bin",
                "ffmpeg-" + manifest.ffmpegVersion() + suffix, os.name().toLowerCase() + "-" + arch);
    }
}
