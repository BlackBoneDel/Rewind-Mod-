package dev.rewind.core.security;

/**
 * Pre-capture privacy helpers (C23/C24): name masking and chat/scoreboard
 * suppression flags are OFF by default; seed inclusion is singleplayer-only
 * opt-in. Export-side anonymization of server labels is centralized here so
 * tests can verify the manifest content.
 */
public final class PrivacyFilter {

    private final boolean hidePlayerNames;
    private final boolean hidePrivateChat;
    private final boolean hideScoreboard;
    private final boolean includeSingleplayerSeed;
    private final boolean anonymizeServerLabel;

    public PrivacyFilter(boolean hidePlayerNames, boolean hidePrivateChat, boolean hideScoreboard,
                         boolean includeSingleplayerSeed, boolean anonymizeServerLabel) {
        this.hidePlayerNames = hidePlayerNames;
        this.hidePrivateChat = hidePrivateChat;
        this.hideScoreboard = hideScoreboard;
        this.includeSingleplayerSeed = includeSingleplayerSeed;
        this.anonymizeServerLabel = anonymizeServerLabel;
    }

    public static PrivacyFilter fromConfig(dev.rewind.core.config.RewindConfig config) {
        dev.rewind.core.config.RewindConfig.Privacy p = config.privacy();
        return new PrivacyFilter(p.hidePlayerNamesPreCapture(), p.hidePrivateChatPreCapture(),
                p.hideScoreboardPreCapture(), p.includeSingleplayerSeed(),
                p.anonymizeServerLabelOnExport());
    }

    public boolean shouldHidePlayerNames() {
        return hidePlayerNames;
    }

    public boolean shouldHidePrivateChat() {
        return hidePrivateChat;
    }

    public boolean shouldHideScoreboard() {
        return hideScoreboard;
    }

    /** Seed goes into the manifest only when explicitly opted in. */
    public boolean shouldIncludeSeed(boolean multiplayer) {
        return !multiplayer && includeSingleplayerSeed;
    }

    /** Mask a player name for overlays/exports. */
    public String maskName(String name) {
        if (!hidePlayerNames || name == null || name.isEmpty()) {
            return name == null ? "" : name;
        }
        return name.charAt(0) + "***";
    }

    /** Server label for manifest/export. */
    public String serverLabel(String raw) {
        if (!anonymizeServerLabel) {
            return raw == null ? "" : raw;
        }
        return "<SERVER>";
    }
}
