package dev.rewind.core.scene;

import dev.rewind.core.config.RwEnums;
import dev.rewind.core.security.CompetitiveSafetyPolicy;
import dev.rewind.core.security.ServerExclusionPolicy;
import dev.rewind.fabric.scene.SceneCaptureGate;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** INV-09 end-to-end: PoC verdict + exclusion policy + safe mode all gate the scene layer. */
public final class SceneCaptureGateTest implements Case {
    @Override
    public void run() {
        ServerExclusionPolicy excl = ServerExclusionPolicy.fromConfig(java.util.List.of("ranked.eu"));
        CompetitiveSafetyPolicy policy = new CompetitiveSafetyPolicy(excl, true);

        SceneCaptureGate noGo = new SceneCaptureGate(policy, SceneCaptureGate.PoCVerdict.NO_GO);
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                noGo.effectiveMode(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly", false),
                "NO_GO verdict forces SCREEN_ONLY");

        SceneCaptureGate pending = new SceneCaptureGate(policy, SceneCaptureGate.PoCVerdict.PENDING);
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                pending.effectiveMode(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly", false),
                "PENDING verdict forces SCREEN_ONLY");

        SceneCaptureGate go = new SceneCaptureGate(policy, SceneCaptureGate.PoCVerdict.GO);
        Mini.eq(RwEnums.CaptureMode.SCREEN_PLUS_SCENE,
                go.effectiveMode(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly", false),
                "GO + allowed server -> SCENE");
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                go.effectiveMode(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "ranked.eu", false),
                "GO + excluded server -> SCREEN_ONLY");
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                go.effectiveMode(RwEnums.CaptureMode.SCREEN_PLUS_SCENE, "friendly", true),
                "GO + Safe Mode -> SCREEN_ONLY");
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY,
                go.effectiveMode(RwEnums.CaptureMode.SCREEN_ONLY, "friendly", false),
                "SCREEN_ONLY request stays");

        Mini.eq(512, SceneCaptureGate.maxEntities(), "512 entities max");
        Mini.eq(2000, SceneCaptureGate.maxParticles(), "2000 particles max");
        Mini.eq(64.0d, SceneCaptureGate.maxEntityDistance(), "64 block distance");
    }
}
