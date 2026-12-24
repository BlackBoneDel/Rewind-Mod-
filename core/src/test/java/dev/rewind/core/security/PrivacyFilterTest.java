package dev.rewind.core.security;

import dev.rewind.core.config.RewindConfig;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** C23/C24 privacy: seed only opt-in singleplayer, name masking, label anonymization. */
public final class PrivacyFilterTest implements Case {
    @Override
    public void run() {
        PrivacyFilter defaults = PrivacyFilter.fromConfig(RewindConfig.defaults());
        Mini.isTrue(!defaults.shouldHidePlayerNames(), "names visible by default");
        Mini.isTrue(!defaults.shouldHidePrivateChat(), "chat visible by default");
        Mini.isTrue(!defaults.shouldHideScoreboard(), "scoreboard visible by default");
        Mini.isTrue(!defaults.shouldIncludeSeed(true), "no seed in multiplayer ever");
        Mini.isTrue(!defaults.shouldIncludeSeed(false), "no seed in SP without opt-in");
        Mini.eq("Steve", defaults.maskName("Steve"), "name passthrough");
        Mini.eq("mc.hypixel.net", defaults.serverLabel("mc.hypixel.net"), "label passthrough");

        // opt-in config
        RewindConfig optIn = RewindConfig.fromJsonMap(java.util.Map.of(
                "privacy", java.util.Map.of(
                        "hidePlayerNamesPreCapture", true,
                        "hidePrivateChatPreCapture", true,
                        "hideScoreboardPreCapture", true,
                        "includeSingleplayerSeed", true,
                        "anonymizeServerLabelOnExport", true)));
        PrivacyFilter strict = PrivacyFilter.fromConfig(optIn);
        Mini.isTrue(strict.shouldHidePlayerNames(), "hide names");
        Mini.isTrue(strict.shouldHidePrivateChat(), "hide chat");
        Mini.isTrue(strict.shouldHideScoreboard(), "hide scoreboard");
        Mini.isTrue(strict.shouldIncludeSeed(false), "SP seed opt-in honored");
        Mini.isTrue(!strict.shouldIncludeSeed(true), "MP still never includes seed (C24)");
        Mini.eq("S***", strict.maskName("Steve"), "name masked");
        Mini.eq("N***", strict.maskName("N"), "single-char name masked too");
        Mini.eq("<SERVER>", strict.serverLabel("mc.hypixel.net"), "label anonymized");
        Mini.eq("", strict.maskName(null), "null name safe");
    }
}
