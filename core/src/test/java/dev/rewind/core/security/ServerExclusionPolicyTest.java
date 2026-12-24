package dev.rewind.core.security;

import dev.rewind.core.config.RwEnums;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F0-M3-02: exact + wildcard + case-insensitive exclusion (INV-09). */
public final class ServerExclusionPolicyTest implements Case {
    @Override
    public void run() {
        ServerExclusionPolicy policy = ServerExclusionPolicy.fromConfig(
                List.of("hypixel.net", "*.minigames.example.net", "RankedLiga.EU"));

        // exact
        Mini.isTrue(policy.isExcluded("hypixel.net"), "exact match");
        Mini.isTrue(!policy.isExcluded("other.net"), "non-listed allowed");
        // case-insensitive
        Mini.isTrue(policy.isExcluded("HYPIXEL.NET"), "case-insensitive");
        Mini.isTrue(policy.isExcluded("Hypixel.Net"), "mixed case");
        // wildcard
        Mini.isTrue(policy.isExcluded("eu.minigames.example.net"), "wildcard subdomain");
        Mini.isTrue(!policy.isExcluded("minigames.example.net"), "wildcard does not match apex");
        Mini.isTrue(!policy.isExcluded("example.net"), "wildcard does not match parent");
        Mini.isTrue(!policy.isExcluded("notminigames.example.net"), "wildcard is anchored");
        // case-insensitive wildcard
        Mini.isTrue(policy.isExcluded("RANKEDLIGA.eu"), "uppercase listed domain");

        // ports and brackets
        Mini.isTrue(policy.isExcluded("hypixel.net:25565"), "port stripped");
        Mini.isTrue(policy.isExcluded("[hypixel.net]"), "brackets stripped");

        // null/blank safe
        Mini.isTrue(!policy.isExcluded(null), "null safe");
        Mini.isTrue(!policy.isExcluded(""), "blank safe");

        // scene gating
        Mini.isTrue(!policy.sceneAllowed("hypixel.net"), "scene blocked on excluded server");
        Mini.isTrue(policy.sceneAllowed("singleplayer.offline"), "scene allowed elsewhere");

        // competitive policy degradation (TC-F3-M3A-03)
        CompetitiveSafetyPolicy comp = new CompetitiveSafetyPolicy(policy, true);
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                comp.resolve(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "hypixel.net", false),
                "TC-F3-M3A-03: excluded server forces SCREEN_ONLY");
        Mini.eq(RwEnums.CaptureMode.SCREEN_PLUS_SCENE,
                comp.resolve(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly.server", false),
                "non-excluded keeps SCENE");
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                comp.resolve(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly.server", true),
                "Safe Mode forces SCREEN_ONLY");
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                comp.resolve(RwEnums.CaptureMode.SCREEN_ONLY, "hypixel.net", false),
                "SCREEN_ONLY request unchanged");

        // warnings
        Mini.contains(comp.warningText("friendly.server"), "deferred X-Ray",
                "competitive warning text");
        Mini.contains(comp.warningText("hypixel.net"), "exclusion list",
                "excluded server warning");
        CompetitiveSafetyPolicy silent = new CompetitiveSafetyPolicy(policy, false);
        Mini.eq("", silent.warningText("anywhere"), "warning can be disabled");

        // empty policy
        ServerExclusionPolicy empty = ServerExclusionPolicy.fromConfig(List.of());
        Mini.isTrue(!empty.isExcluded("hypixel.net"), "empty policy excludes nothing");
        Mini.isTrue(empty.sceneAllowed("hypixel.net"), "scene allowed everywhere");
    }
}
