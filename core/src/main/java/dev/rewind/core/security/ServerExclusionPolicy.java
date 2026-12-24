package dev.rewind.core.security;

import java.util.List;
import java.util.Locale;

/**
 * Competitive-safety domain policy (INV-09, TC-F0-M3-02): servers listed in
 * sceneCache.excludedServerDomains (exact or wildcard *.example.net) force
 * SCREEN_ONLY and block the scene layer entirely.
 */
public final class ServerExclusionPolicy {

    private final List<String> domains;

    public ServerExclusionPolicy(List<String> domains) {
        this.domains = domains == null ? List.of()
                : domains.stream().map(d -> d.trim().toLowerCase(Locale.ROOT)).toList();
    }

    public static ServerExclusionPolicy fromConfig(java.util.List<String> configured) {
        return new ServerExclusionPolicy(configured);
    }

    public List<String> domains() {
        return domains;
    }

    /** True when the server address matches an exclusion (exact or wildcard). */
    public boolean isExcluded(String serverAddress) {
        if (serverAddress == null || serverAddress.isBlank()) {
            return false;
        }
        String host = normalize(serverAddress);
        for (String d : domains) {
            if (d.isEmpty()) {
                continue;
            }
            if (d.startsWith("*.")) {
                String suffix = d.substring(1); // ".example.net"
                if (host.endsWith(suffix) && host.length() > suffix.length()) {
                    return true;
                }
            } else if (host.equals(d) || host.endsWith("." + d)) {
                return true;
            }
        }
        return false;
    }

    /** Should the scene layer be active for this server? */
    public boolean sceneAllowed(String serverAddress) {
        return !isExcluded(serverAddress);
    }

    private static String normalize(String address) {
        String s = address.trim().toLowerCase(Locale.ROOT);
        int colon = s.indexOf(':');
        if (colon > 0 && !s.startsWith("[")) {
            s = s.substring(0, colon); // strip port (but not IPv6 literals)
        }
        if (s.startsWith("[")) {
            s = s.substring(1, s.endsWith("]") ? s.length() - 1 : s.length());
        }
        return s;
    }
}
