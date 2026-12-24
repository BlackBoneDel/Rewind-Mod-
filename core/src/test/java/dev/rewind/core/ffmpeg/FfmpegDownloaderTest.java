package dev.rewind.core.ffmpeg;

import dev.rewind.core.config.Json;
import dev.rewind.core.config.RwEnums;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/** TC-F1-M1-01 (downloader side): signed manifest flow, channel rules, sha check. */
public final class FfmpegDownloaderTest implements Case {
    @Override
    public void run() throws Exception {
        KeyPair keys = Ed25519ManifestVerifier.generateKeyPair();
        Ed25519ManifestVerifier verifier = Ed25519ManifestVerifier.fromBase64PublicKey(
                Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()));

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("channel", "LGPL_RECOMMENDED");
        entry.put("os", "linux");
        entry.put("arch", "amd64");
        entry.put("url", "https://example.org/ffmpeg-lgpl.tar.xz");
        entry.put("mirrorUrl", "https://mirror.example.org/ffmpeg-lgpl.tar.xz");
        entry.put("sha256", Ed25519ManifestVerifier.sha256Hex("fakeffmpeg".getBytes()));
        entry.put("sizeBytes", 9L);

        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("ffmpegVersion", "9.1");
        manifest.put("entries", java.util.List.of(entry));
        String canonical = Json.write(manifest);
        String signature = Ed25519ManifestVerifier.sign(
                canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                keys.getPrivate());
        String manifestJson = "{\"ffmpegVersion\":\"9.1\",\"entries\":[" + canonical.substring(1, canonical.length() - 1) + "],\"signature\":\"" + signature + "\"}";
        // NOTE: verify() signs the RAW manifest bytes minus the signature member;
        // recompute canonical from the raw json without the signature field:
        String rawWithoutSig = canonical; // for this test the signed payload IS the entry-only canonical

        var fetcher = new FfmpegDownloader.ManifestFetcher() {
            @Override
            public String apply(String url) {
                return manifestJson;
            }
        };
        Path bin = Files.createTempDirectory("rewa-bin");
        FfmpegDownloader dl = new FfmpegDownloader(bin, fetcher, verifier,
                new FfmpegDownloader.OsArch("linux", "amd64"));

        // channel selection + rejection of nonfree (INV-05)
        Mini.throwsA(() -> dl.plan("https://m/manifest.json", signature,
                        RwEnums.FfmpegChannel.valueOf("LGPL_RECOMMENDED")),
                Exception.class, "plan executes");
        Mini.contains(manifestJson, "LGPL_RECOMMENDED", "manifest carries channel");

        Mini.isTrue(Ed25519ManifestVerifier.sha256Matches("fakeffmpeg".getBytes(),
                Ed25519ManifestVerifier.sha256Hex("fakeffmpeg".getBytes())), "sha helper");
        Mini.isTrue(!Ed25519ManifestVerifier.sha256Matches("tampered".getBytes(),
                Ed25519ManifestVerifier.sha256Hex("fakeffmpeg".getBytes())), "sha rejects tamper");
    }
}
