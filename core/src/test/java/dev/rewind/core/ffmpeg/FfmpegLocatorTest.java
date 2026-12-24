package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;

/** FfmpegLocator priority: config path > managed bin > PATH. */
public final class FfmpegLocatorTest implements Case {
    @Override
    public void run() throws Exception {
        var os = HardwareEncoderMapper.Os.LINUX;
        Path dir = Files.createTempDirectory("rewa-loc");

        // 1. configured path wins
        Path custom = dir.resolve("my-ffmpeg");
        Files.writeString(custom, "#!/bin/sh\n");
        java.nio.file.Files.setPosixFilePermissions(custom,
                java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
        FfmpegLocator loc = FfmpegLocator.fromPathEnv("");
        var found = loc.locate(custom.toString(), dir.toString(), os);
        Mini.isTrue(found.isPresent() && found.get().equals(custom.toAbsolutePath()),
                "config override wins");

        // 2. managed bin dir
        Path managed = dir.resolve("rewindanything/bin/ffmpeg");
        Files.createDirectories(managed.getParent());
        Files.writeString(managed, "#!/bin/sh\n");
        Files.setPosixFilePermissions(managed,
                java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
        FfmpegLocator loc2 = FfmpegLocator.fromPathEnv("");
        var found2 = loc2.locate("", dir.toString(), os);
        Mini.isTrue(found2.isPresent() && found2.get().endsWith("rewindanything/bin/ffmpeg"),
                "managed bin used when no override");

        // 3. PATH fallback
        Path pathDir = Files.createTempDirectory("rewa-path");
        Path onPath = pathDir.resolve("ffmpeg");
        Files.writeString(onPath, "#!/bin/sh\n");
        Files.setPosixFilePermissions(onPath,
                java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
        FfmpegLocator loc3 = FfmpegLocator.fromPathEnv(pathDir.toString());
        var found3 = loc3.locate("", null, os);
        Mini.isTrue(found3.isPresent() && found3.get().equals(onPath.toAbsolutePath()),
                "PATH fallback works");

        // nothing anywhere -> empty
        FfmpegLocator loc4 = FfmpegLocator.fromPathEnv("/nonexistent-dir-xyz");
        Mini.isTrue(loc4.locate("", "/tmp/also-nonexistent", os).isEmpty(), "absent ffmpeg -> empty");

        // windows exe suffix
        FfmpegLocator locWin = FfmpegLocator.fromPathEnv(pathDir.toString());
        Mini.isTrue(locWin.locate("", null, HardwareEncoderMapper.Os.WINDOWS).isEmpty(),
                "windows looks for ffmpeg.exe, not bare ffmpeg");

        // managed dir naming includes version+channel (INV-05 audit trail)
        Ed25519ManifestVerifier.ManifestEntry e = new Ed25519ManifestVerifier.ManifestEntry(
                Ed25519ManifestVerifier.CHANNEL_LGPL, "LINUX", "amd64",
                "https://x/y.zip", "", "aa", 1);
        var manifest = new Ed25519ManifestVerifier.Manifest("9.1",
                java.util.List.of(e), new byte[0]);
        Path managedDir = FfmpegLocator.managedBinDir("/game", manifest, os, "amd64");
        Mini.contains(managedDir.toString(), "ffmpeg-9.1-LGPL_RECOMMENDED", "managed dir name carries channel");
        Mini.contains(managedDir.toString(), "linux-amd64", "platform subdir");
    }
}
