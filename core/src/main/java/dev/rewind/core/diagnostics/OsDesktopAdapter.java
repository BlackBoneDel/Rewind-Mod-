package dev.rewind.core.diagnostics;

import java.util.List;

/**
 * OS desktop adapter with pure command PLANS (C43, TC-F0-M3-04): the client
 * executes these plans through a real process runner; tests assert the plan.
 * Detects Windows, macOS, Linux native, Wayland, Flatpak (FLATPAK_ID) and
 * Steam Deck (SteamDeck=1).
 */
public final class OsDesktopAdapter {

    public enum OsKind {
        WINDOWS,
        MACOS,
        LINUX,
        LINUX_WAYLAND,
        LINUX_FLATPAK,
        LINUX_STEAMDECK,
        UNKNOWN
    }

    /** Environment snapshot used to pick commands. */
    public record Environment(String osName, String osVersion, String sessionType,
                              String flatpakId, String steamDeckEnv, boolean isHeadless) {

        public static Environment detect(String osName, String osVersion, String sessionType,
                                         String flatpakId, String steamDeckEnv, boolean headless) {
            String os = osName == null ? "" : osName.toLowerCase();
            OsKind kind;
            if (os.contains("win")) {
                kind = OsKind.WINDOWS;
            } else if (os.contains("mac") || os.contains("darwin")) {
                kind = OsKind.MACOS;
            } else if (flatpakId != null && !flatpakId.isBlank()) {
                kind = OsKind.LINUX_FLATPAK;
            } else if (steamDeckEnv != null && steamDeckEnv.contains("1")) {
                kind = OsKind.LINUX_STEAMDECK;
            } else if (os.contains("linux")) {
                kind = "wayland".equalsIgnoreCase(sessionType) ? OsKind.LINUX_WAYLAND : OsKind.LINUX;
            } else {
                kind = OsKind.UNKNOWN;
            }
            return new Environment(osName, osVersion, sessionType, flatpakId, steamDeckEnv, headless);
        }

        public OsKind kind() {
            // convenience re-derivation for tests (mirrors detect())
            String os = osName == null ? "" : osName.toLowerCase();
            if (os.contains("win")) {
                return OsKind.WINDOWS;
            }
            if (os.contains("mac") || os.contains("darwin")) {
                return OsKind.MACOS;
            }
            if (flatpakId != null && !flatpakId.isBlank()) {
                return OsKind.LINUX_FLATPAK;
            }
            if (steamDeckEnv != null && steamDeckEnv.contains("1")) {
                return OsKind.LINUX_STEAMDECK;
            }
            if (os.contains("linux")) {
                return "wayland".equalsIgnoreCase(sessionType) ? OsKind.LINUX_WAYLAND : OsKind.LINUX;
            }
            return OsKind.UNKNOWN;
        }
    }

    private OsDesktopAdapter() {
    }

    /** Command plan to open a folder in the system file manager. */
    public static List<String> openFolderCommand(Environment env, String path) {
        return switch (env.kind()) {
            case WINDOWS -> List.of("explorer.exe", "/select,", path);
            case MACOS -> List.of("open", "-R", path);
            case LINUX_FLATPAK -> List.of("flatpak-spawn", "--host", "xdg-open", path);
            default -> List.of("xdg-open", path);
        };
    }

    /** Command plan to open a URL in the default browser. */
    public static List<String> openUrlCommand(Environment env, String url) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            throw new IllegalArgumentException("only http(s) URLs are allowed");
        }
        return switch (env.kind()) {
            case WINDOWS -> List.of("rundll32", "url.dll,FileProtocolHandler", url);
            case MACOS -> List.of("open", url);
            case LINUX_FLATPAK -> List.of("flatpak-spawn", "--host", "xdg-open", url);
            default -> List.of("xdg-open", url);
        };
    }

    /** Command plan to move a path to the trash with a safe fallback chain. */
    public static List<String> trashCommand(OsKind kind, String path) {
        return switch (kind) {
            case WINDOWS -> List.of("powershell.exe", "-NoProfile", "-Command",
                    "Add-Type -AssemblyName Microsoft.VisualBasic; [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile('"
                            + path.replace("'", "") + "', 'OnlyErrorDialogs', 'SendToRecycleBin')");
            case MACOS -> List.of("osascript", "-e",
                    "tell application \"Finder\" to delete POSIX file \"" + path.replace("\"", "") + "\"");
            case LINUX_FLATPAK -> List.of("flatpak-spawn", "--host", "gio", "trash", path);
            default -> List.of("gio", "trash", path);
        };
    }

    /** Permission check plan (Flatpak needs portal access for arbitrary folders). */
    public static boolean requiresPortalFallback(Environment env) {
        return env.kind() == OsKind.LINUX_FLATPAK;
    }
}
