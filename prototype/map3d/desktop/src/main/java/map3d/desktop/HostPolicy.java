package map3d.desktop;

import java.net.URI;
import java.util.Set;

/** Fixed, read-only development surface. No arbitrary browsing or Java object bridge. */
public final class HostPolicy {
    private static final Set<String> RESOURCES = Set.of("/", "/index.html", "/viewer.js", "/scene.js",
            "/topology.js", "/artwork.js", "/tactical.js", "/planning.js", "/live.js", "/interactions.js", "/appearance.js", "/markers.js", "/viewer.css", "/favicon.svg", "/local/scene.json",
            "/vendor/three.module.js", "/vendor/three.core.js", "/vendor/OrbitControls.js");
    private final URI origin;
    private final boolean live;

    public HostPolicy(String address) {
        this(address,false);
    }
    public HostPolicy(String address,boolean live) {
        this.live=live;
        URI value = URI.create(address);
        if (!"http".equals(value.getScheme()) || !"127.0.0.1".equals(value.getHost())
                || value.getPort() < 1 || value.getPort() > 65535 || value.getUserInfo() != null
                || !"/".equals(value.getRawPath()) || value.getRawQuery() != null || value.getRawFragment() != null) {
            throw new IllegalArgumentException("Expected an explicit IPv4 loopback origin");
        }
        origin = value;
    }

    public String address() { return origin.toASCIIString(); }

    public boolean permitsResource(String address, String method) {
        if (!"GET".equals(method)&&!(live&&"POST".equals(method))) return false;
        try {
            URI value = URI.create(address);
            return origin.getScheme().equals(value.getScheme()) && origin.getHost().equals(value.getHost())
                    && origin.getPort() == value.getPort() && value.getUserInfo() == null
                    && value.getRawQuery() == null && value.getRawFragment() == null
                    && ("POST".equals(method)?"/live/command".equals(value.getRawPath()):
                        RESOURCES.contains(value.getRawPath()) || value.getRawPath().matches("/ranges/[0-9a-f]{64}/[0-9]{4}")
                        || live&&(value.getRawPath().equals("/live/status")||value.getRawPath().matches("/live/(scene/[0-9]{1,16}|overlay/[0-9]{1,16}/[0-9]{1,16})")));
        } catch (IllegalArgumentException ignored) { return false; }
    }

    public boolean permitsDocument(String address) {
        return permitsResource(address, "GET")
                && Set.of("/", "/index.html").contains(URI.create(address).getRawPath());
    }

    public static boolean validHex(String value) {
        return value != null && value.matches("[0-9]{4}") && !value.startsWith("00") && !value.endsWith("00");
    }
}
