package dev.rewind.core.timeline;

import dev.rewind.core.memory.MemoryBudgets;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;

/** M1.5A ProxySpec: per-profile height, short GOP, cache path. */
public final class ProxySpecTest implements Case {
    @Override
    public void run() throws Exception {
        ProxySpec.Spec low = ProxySpec.forProfile(MemoryBudgets.LOW);
        Mini.eq(360, low.height(), "LOW proxy 360p");
        ProxySpec.Spec bal = ProxySpec.forProfile(MemoryBudgets.BALANCED);
        Mini.eq(540, bal.height(), "default proxy 540p");
        Mini.eq(540, ProxySpec.forProfile(MemoryBudgets.CREATOR).height(),
                "CREATOR also 540p preview");
        Mini.eq(15, low.gop(), "gop 15 for fast random access");
        Mini.eq("ultrafast", low.speedPreset(), "ultrafast preset");
        Mini.eq("proxy_540p.mkv", bal.fileName(), "file name convention");

        Path clip = Files.createTempDirectory("rewa-clip");
        Path proxy = ProxySpec.proxyPath(clip, bal);
        Mini.eq("proxy_540p.mkv", proxy.getFileName().toString(), "cache/proxy_540p.mkv");
        Mini.eq("cache", proxy.getParent().getFileName().toString(), "inside cache/");

        Mini.eqLong(0L, ProxySpec.frameForTimestampUs(-5, 24), "negative clamps");
        Mini.eqLong(240L, ProxySpec.frameForTimestampUs(10_000_000L, 24), "10 s @24fps = 240");
        Mini.eqLong(0L, ProxySpec.frameForTimestampUs(1000, 0), "zero fps safe");
    }
}
