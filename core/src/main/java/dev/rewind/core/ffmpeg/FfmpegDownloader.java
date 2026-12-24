package dev.rewind.core.ffmpeg;

import dev.rewind.core.config.Json;
import dev.rewind.core.config.RwEnums;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.UnaryOperator;

/**
 * Opt-in FFmpeg fetcher (C03, C05, V4-04, INV-05). NEVER bundles binaries:
 * the download is explicit user consent + channel choice
 * ({@code LGPL_RECOMMENDED} = BtbN lgpl builds; {@code GPL_FULL} = gyan.dev /
 * BtbN gpl; {@code nonfree} is always rejected), driven by an Ed25519-signed
 * {@code ffmpeg_manifest.json} whose entries carry per-file SHA-256.
 *
 * Pure logic + injectable byte fetcher so the whole flow is testable offline
 * and auditable (no hidden network); the production fetcher uses
 * java.net.http.HttpClient.
 */
public final class FfmpegDownloader {

    /** pluggable transport (production: HttpClient; tests: in-memory). */
    public interface ManifestFetcher extends UnaryOperator<String> {
        @Override
        String apply(String url);
    }

    private final Path targetBinDir;
    private final ManifestFetcher fetcher;
    private final Ed25519ManifestVerifier verifier;
    private final OsArch osArch;

    /** Minimal OS/arch pair used to pick a manifest entry. */
    public record OsArch(String os, String arch) {
    }

    public FfmpegDownloader(Path targetBinDir, ManifestFetcher fetcher,
                            Ed25519ManifestVerifier verifier, OsArch osArch) {
        // OsArch is the local record; used to pick the manifest entry
        this.targetBinDir = targetBinDir;
        this.fetcher = fetcher;
        this.verifier = verifier;
        this.osArch = osArch;
    }

    /** One planned download: verified manifest entry + destination. */
    public record DownloadPlan(String url, String mirrorUrl, String sha256,
                               long sizeBytes, Path destination, String channel) {
    }

    /** Fetch + verify (Ed25519 + SHA-256) the manifest and select the channel entry. */
    public DownloadPlan plan(String manifestUrl, String manifestSignature,
                             RwEnums.FfmpegChannel channel) throws IOException {
        if (channel == null || channel.name().equalsIgnoreCase(Ed25519ManifestVerifier.CHANNEL_NONFREE)) {
            throw new SecurityException("nonfree builds are never offered (INV-05)");
        }
        String json = fetcher.apply(manifestUrl);
        if (json == null || json.isBlank()) {
            throw new IOException("manifest fetch failed");
        }
        Ed25519ManifestVerifier.Manifest manifest =
                verifier.verify(json, manifestSignature);
        String channelKey = channel == RwEnums.FfmpegChannel.GPL_FULL
                ? Ed25519ManifestVerifier.CHANNEL_GPL : Ed25519ManifestVerifier.CHANNEL_LGPL;
        Ed25519ManifestVerifier.ManifestEntry entry =
                manifest.find(channelKey, osArch.os(), osArch.arch());
        if (entry == null) {
            throw new IOException("no manifest entry for channel " + channelKey
                    + " " + osArch.os() + "/" + osArch.arch());
        }
        return new DownloadPlan(entry.url(), entry.mirrorUrl(), entry.sha256(),
                entry.sizeBytes(), managedBinDir(entry), channelKey);
    }

    /** Download the artifact, verify its SHA-256, install atomically, mark executable. */
    public Path download(DownloadPlan plan, java.util.function.Function<String, byte[]> fetchBinary)
            throws IOException {
        byte[] artifact = fetchBinary.apply(plan.url());
        if (artifact == null && plan.mirrorUrl() != null && !plan.mirrorUrl().isBlank()) {
            artifact = fetchBinary.apply(plan.mirrorUrl()); // secondary mirror (C03)
        }
        if (artifact == null || artifact.length == 0) {
            throw new IOException("artifact fetch failed from url and mirror");
        }
        return install(plan, artifact);
    }

    /** Install from an already-fetched artifact (offline support, C03). */
    public Path install(DownloadPlan plan, byte[] artifact) throws IOException {
        if (!Ed25519ManifestVerifier.sha256Matches(artifact, plan.sha256())) {
            throw new SecurityException("SHA-256 mismatch for downloaded artifact (INV-05)");
        }
        Files.createDirectories(targetBinDir);
        Path tmp = targetBinDir.resolve("ffmpeg.download.tmp");
        Files.write(tmp, artifact);
        Files.move(tmp, plan.destination(), StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE);
        try {
            java.nio.file.attribute.PosixFileAttributeView posix = Files.getFileAttributeView(
                    plan.destination(), java.nio.file.attribute.PosixFileAttributeView.class);
            if (posix != null) {
                java.util.Set<java.nio.file.attribute.PosixFilePermission> perms =
                        java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x");
                posix.setPermissions(perms);
            }
        } catch (UnsupportedOperationException ignored) {
            // Windows: no POSIX perms; the .exe runs as-is
        }
        return plan.destination();
    }

    private Path managedBinDir(Ed25519ManifestVerifier.ManifestEntry entry) {
        // mirrors FfmpegLocator.managedBinDir: .minecraft/rewindanything/bin/<version>/
        return targetBinDir.resolve(entry.channel().toLowerCase(java.util.Locale.ROOT));
    }
}
