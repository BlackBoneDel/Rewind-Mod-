package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.security.KeyPair;
import java.util.Base64;
import java.util.List;

/** TC-F1-M1-01: valid manifests verify; tampered signature or SHA-256 fails; nonfree rejected. */
public final class Ed25519ManifestVerifierTest implements Case {
    @Override
    public void run() {
        KeyPair kp = Ed25519ManifestVerifier.generateKeyPair();
        String manifestJson = """
                {
                  "ffmpegVersion": "9.1",
                  "entries": [
                    {"channel": "LGPL_RECOMMENDED", "os": "WINDOWS", "arch": "amd64",
                     "url": "https://example.org/ffmpeg-9.1-lgpl-win64.zip", "mirrorUrl": "https://mirror.example.org/x",
                     "sha256": "aa11", "sizeBytes": 35000000},
                    {"channel": "GPL_FULL", "os": "WINDOWS", "arch": "amd64",
                     "url": "https://example.org/ffmpeg-9.1-gpl-win64.zip", "mirrorUrl": "",
                     "sha256": "bb22", "sizeBytes": 113000000}
                  ]
                }
                """;
        String sig = Ed25519ManifestVerifier.sign(
                manifestJson.getBytes(java.nio.charset.StandardCharsets.UTF_8), kp.getPrivate());

        Ed25519ManifestVerifier verifier = Ed25519ManifestVerifier.fromBase64PublicKey(
                Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()));

        // valid signature verifies and parses
        Ed25519ManifestVerifier.Manifest m = verifier.verify(manifestJson, sig);
        Mini.eq("9.1", m.ffmpegVersion(), "manifest version parsed (FFmpeg 9.1)");
        Mini.eq(2, m.entries().size(), "two channel entries");
        Mini.isTrue(m.find(Ed25519ManifestVerifier.CHANNEL_LGPL, "WINDOWS", "amd64") != null,
                "LGPL entry found");
        Mini.isTrue(m.find(Ed25519ManifestVerifier.CHANNEL_GPL, "WINDOWS", "amd64") != null,
                "GPLv3 entry found");
        Mini.isTrue(m.find(Ed25519ManifestVerifier.CHANNEL_LGPL, "LINUX", "amd64") == null,
                "wrong platform -> null");

        // tampered manifest bytes
        String tampered = manifestJson.replace("9.1", "9.9");
        Mini.throwsA(() -> verifier.verify(tampered, sig), SecurityException.class,
                "tampered manifest rejected");

        // tampered signature
        byte[] raw = Base64.getDecoder().decode(sig);
        raw[10] ^= 0x1;
        String badSig = Base64.getEncoder().encodeToString(raw);
        Mini.throwsA(() -> verifier.verify(manifestJson, badSig), SecurityException.class,
                "tampered signature rejected");

        // missing values
        Mini.throwsA(() -> verifier.verify(manifestJson, null), SecurityException.class,
                "null signature rejected");

        // structural validation independent of signature
        Mini.throwsA(() -> Ed25519ManifestVerifier.parseManifest(
                        manifestJson.replace("LGPL_RECOMMENDED", "nonfree")),
                SecurityException.class, "nonfree channel forbidden (INV-05)");
        Mini.throwsA(() -> Ed25519ManifestVerifier.parseManifest(
                        manifestJson.replace("https://", "http://")),
                SecurityException.class, "http URLs forbidden");
        Mini.throwsA(() -> Ed25519ManifestVerifier.parseManifest("{\"entries\": []}"),
                SecurityException.class, "empty manifest rejected");
        Mini.throwsA(() -> Ed25519ManifestVerifier.parseManifest(
                        manifestJson.replace("\"sha256\": \"aa11\"", "\"sha256\": \"\"")),
                SecurityException.class, "missing sha256 rejected");

        // SHA-256 file verification
        byte[] fakeArtifact = "ffmpeg-binary-bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String hex = Ed25519ManifestVerifier.sha256Hex(fakeArtifact);
        Mini.isTrue(Ed25519ManifestVerifier.sha256Matches(fakeArtifact, hex), "matching sha256 accepted");
        Mini.isTrue(!Ed25519ManifestVerifier.sha256Matches(fakeArtifact, hex.replace('a', 'b')),
                "corrupted file hash rejected");

        // nonfree encoders never listed
        List<String> lgpl = HardwareEncoderMapper.allowedEncoders(false);
        List<String> gpl = HardwareEncoderMapper.allowedEncoders(true);
        for (String e : lgpl) {
            Mini.notContains(e.toLowerCase(), "fdk", "no fdk-aac in LGPL list");
        }
        for (String e : gpl) {
            Mini.notContains(e.toLowerCase(), "fdk", "no fdk-aac in GPL list");
        }
        Mini.isTrue(gpl.contains("libx264") && !lgpl.contains("libx264"),
                "x264 only in GPL channel");
        Mini.isTrue(lgpl.contains("libopenh264"), "LGPL falls back to openh264");
    }
}
