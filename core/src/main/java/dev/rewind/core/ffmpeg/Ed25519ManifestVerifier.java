package dev.rewind.core.ffmpeg;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;

/**
 * Verifies the Ed25519 signature of ffmpeg_manifest.json + the SHA-256 of each
 * artifact (INV-05, TC-F1-M1-01). The public key is embedded in the JAR; the
 * manifest lists per-channel artifacts (LGPL recommended / GPLv3 opt-in, never
 * nonfree) with mirrors. A tampered manifest or file hash is rejected before
 * any byte is executed.
 */
public final class Ed25519ManifestVerifier {

    /** One downloadable artifact entry inside the signed manifest. */
    public record ManifestEntry(String channel, String os, String arch, String url,
                                String mirrorUrl, String sha256, long sizeBytes) {
    }

    /** Parsed + verified manifest. */
    public record Manifest(String ffmpegVersion, List<ManifestEntry> entries, byte[] rawBytes) {
        public ManifestEntry find(String channel, String os, String arch) {
            for (ManifestEntry e : entries) {
                if (e.channel().equalsIgnoreCase(channel) && e.os().equalsIgnoreCase(os)
                        && e.arch().equalsIgnoreCase(arch)) {
                    return e;
                }
            }
            return null;
        }
    }

    public static final String CHANNEL_LGPL = "LGPL_RECOMMENDED";
    public static final String CHANNEL_GPL = "GPL_FULL";
    public static final String CHANNEL_NONFREE = "nonfree"; // always rejected

    private final PublicKey publicKey;

    public Ed25519ManifestVerifier(PublicKey publicKey) {
        this.publicKey = publicKey;
    }

    /** Build a verifier from a Base64-encoded X.509 SubjectPublicKeyInfo (embedded in the JAR). */
    public static Ed25519ManifestVerifier fromBase64PublicKey(String base64Spki) {
        try {
            byte[] der = Base64.getDecoder().decode(base64Spki.replaceAll("\\s", ""));
            KeyFactory kf = KeyFactory.getInstance("Ed25519");
            return new Ed25519VerifierKey(kf.generatePublic(new X509EncodedKeySpec(der))).verifier();
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid Ed25519 public key", e);
        }
    }

    /** Verify raw manifest bytes against a Base64 signature; returns parsed manifest when valid. */
    public Manifest verify(String manifestJson, String base64Signature) {
        if (manifestJson == null || base64Signature == null) {
            throw new SecurityException("manifest or signature missing");
        }
        byte[] data = manifestJson.getBytes(StandardCharsets.UTF_8);
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(publicKey);
            sig.update(data);
            byte[] signature = Base64.getDecoder().decode(base64Signature.replaceAll("\\s", ""));
            if (!sig.verify(signature)) {
                throw new SecurityException("Ed25519 signature mismatch");
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            throw new SecurityException("signature verification failure", e);
        }
        return parseManifest(manifestJson);
    }

    /** Structural validation: version present, entries non-empty, no nonfree channel, sane URLs. */
    public static Manifest parseManifest(String manifestJson) {
        Object root = dev.rewind.core.config.Json.parse(manifestJson, dev.rewind.core.config.Json.MAX_DEPTH);
        java.util.Map<String, Object> map = dev.rewind.core.config.Json.asMap(root);
        String version = dev.rewind.core.config.Json.asString(map.get("ffmpegVersion"), "");
        if (version.isBlank()) {
            throw new SecurityException("manifest missing ffmpegVersion");
        }
        if (manifestJson.toLowerCase(java.util.Locale.ROOT).contains("nonfree")) {
            throw new SecurityException("nonfree manifests are forbidden (INV-05)");
        }
        java.util.List<ManifestEntry> entries = new java.util.ArrayList<>();
        for (Object o : dev.rewind.core.config.Json.asList(map.get("entries"))) {
            java.util.Map<String, Object> e = dev.rewind.core.config.Json.asMap(o);
            String channel = dev.rewind.core.config.Json.asString(e.get("channel"), "");
            String url = dev.rewind.core.config.Json.asString(e.get("url"), "");
            String sha = dev.rewind.core.config.Json.asString(e.get("sha256"), "");
            if (channel.isBlank() || url.isBlank() || sha.isBlank()) {
                throw new SecurityException("manifest entry incomplete");
            }
            if (!channel.equals(CHANNEL_LGPL) && !channel.equals(CHANNEL_GPL)) {
                throw new SecurityException("forbidden channel: " + channel);
            }
            if (!url.startsWith("https://")) {
                throw new SecurityException("manifest URLs must be https");
            }
            entries.add(new ManifestEntry(channel,
                    dev.rewind.core.config.Json.asString(e.get("os"), ""),
                    dev.rewind.core.config.Json.asString(e.get("arch"), ""),
                    url,
                    dev.rewind.core.config.Json.asString(e.get("mirrorUrl"), ""),
                    sha.toLowerCase(java.util.Locale.ROOT),
                    dev.rewind.core.config.Json.asLong(e.get("sizeBytes"), 0L)));
        }
        if (entries.isEmpty()) {
            throw new SecurityException("manifest has no entries");
        }
        return new Manifest(version, List.copyOf(entries), manifestJson.getBytes(StandardCharsets.UTF_8));
    }

    /** SHA-256 hex of a downloaded artifact must equal the manifest hash. */
    public static boolean sha256Matches(byte[] artifact, String expectedHex) {
        String actual = sha256Hex(artifact);
        return actual.equalsIgnoreCase(expectedHex);
    }

    public static String sha256Hex(byte[] data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Sign helper used by tooling/tests to produce manifests (never shipped in client code paths). */
    public static String sign(byte[] data, java.security.PrivateKey privateKey) {
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(privateKey);
            sig.update(data);
            return Base64.getEncoder().encodeToString(sig.sign());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Generate a fresh keypair (release tooling / tests). */
    public static KeyPair generateKeyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record Ed25519VerifierKey(PublicKey key) {
        Ed25519ManifestVerifier verifier() {
            return new Ed25519ManifestVerifier(key);
        }
    }
}
