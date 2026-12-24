package dev.rewind.core.diagnostics;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F0-M3-04: correct command plans for Windows/macOS/Linux/Wayland/Flatpak/SteamDeck. */
public final class OsDesktopAdapterTest implements Case {
    @Override
    public void run() {
        var win = OsDesktopAdapter.Environment.detect("Windows 11", "11.0", "x11", "", "", false);
        Mini.eq(OsDesktopAdapter.OsKind.WINDOWS, win.kind(), "windows detect");
        var mac = OsDesktopAdapter.Environment.detect("Mac OS X", "15.2", "x11", "", "", false);
        Mini.eq(OsDesktopAdapter.OsKind.MACOS, mac.kind(), "mac detect");
        var linux = OsDesktopAdapter.Environment.detect("Linux", "6.6", "x11", "", "", false);
        Mini.eq(OsDesktopAdapter.OsKind.LINUX, linux.kind(), "linux x11");
        var wayland = OsDesktopAdapter.Environment.detect("Linux", "6.6", "wayland", "", "", false);
        Mini.eq(OsDesktopAdapter.OsKind.LINUX_WAYLAND, wayland.kind(), "linux wayland");
        var flatpak = OsDesktopAdapter.Environment.detect("Linux", "6.6", "x11", "com.prismlauncher.PrismLauncher",
                "", false);
        Mini.eq(OsDesktopAdapter.OsKind.LINUX_FLATPAK, flatpak.kind(), "flatpak detect");
        var deck = OsDesktopAdapter.Environment.detect("Linux", "6.6", "gamescope", "", "SteamDeck=1", false);
        Mini.eq(OsDesktopAdapter.OsKind.LINUX_STEAMDECK, deck.kind(), "steam deck detect");
        var unknown = OsDesktopAdapter.Environment.detect("Plan9", "", "", "", "", false);
        Mini.eq(OsDesktopAdapter.OsKind.UNKNOWN, unknown.kind(), "unknown os");

        // open folder plans
        Mini.contains(String.join(" ", OsDesktopAdapter.openFolderCommand(win, "/x/y")),
                "explorer.exe", "windows explorer");
        Mini.contains(String.join(" ", OsDesktopAdapter.openFolderCommand(mac, "/x/y")),
                "open -R", "mac reveal");
        Mini.contains(String.join(" ", OsDesktopAdapter.openFolderCommand(linux, "/x/y")),
                "xdg-open", "linux xdg-open");
        Mini.contains(String.join(" ", OsDesktopAdapter.openFolderCommand(flatpak, "/x/y")),
                "flatpak-spawn --host", "flatpak escape to host");
        Mini.contains(String.join(" ", OsDesktopAdapter.openFolderCommand(wayland, "/x/y")),
                "xdg-open", "wayland uses xdg-open");

        // url plans reject non-http(s)
        Mini.throwsA(() -> OsDesktopAdapter.openUrlCommand(linux, "file:///etc/passwd"),
                IllegalArgumentException.class, "file:// URL rejected");
        Mini.throwsA(() -> OsDesktopAdapter.openUrlCommand(linux, "javascript:alert(1)"),
                IllegalArgumentException.class, "javascript: rejected");
        Mini.contains(String.join(" ", OsDesktopAdapter.openUrlCommand(mac, "https://modrinth.com/mod/rewindanything")),
                "open", "mac url ok");

        // trash plans with fallback chains
        Mini.contains(String.join(" ", OsDesktopAdapter.trashCommand(OsDesktopAdapter.OsKind.LINUX, "/f")),
                "gio trash", "gio trash");
        Mini.contains(String.join(" ", OsDesktopAdapter.trashCommand(OsDesktopAdapter.OsKind.LINUX_FLATPAK, "/f")),
                "gio trash", "flatpak trash escapes sandbox");
        Mini.contains(String.join(" ", OsDesktopAdapter.trashCommand(OsDesktopAdapter.OsKind.MACOS, "/f")),
                "osascript", "mac finder trash");
        Mini.contains(String.join(" ", OsDesktopAdapter.trashCommand(OsDesktopAdapter.OsKind.WINDOWS, "C:\\f")),
                "SendToRecycleBin", "windows recycle bin");

        // portal fallback flag
        Mini.isTrue(OsDesktopAdapter.requiresPortalFallback(flatpak), "flatpak needs portal");
        Mini.isTrue(!OsDesktopAdapter.requiresPortalFallback(linux), "native linux needs no portal");
        Mini.isTrue(!OsDesktopAdapter.requiresPortalFallback(win), "windows needs no portal");

        // headless flag round trip
        Mini.isTrue(win.isHeadless() == false, "headless flag preserved");

        // quote injection safety in trash plan
        List<String> evil = OsDesktopAdapter.trashCommand(OsDesktopAdapter.OsKind.MACOS,
                "/tmp/it's a test\"x");
        Mini.notContains(String.join(" ", evil), "it's a test\"x", "quotes neutralized in mac plan");
    }
}
