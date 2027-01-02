package map3d.desktop;

/** Dependency-free background contract checks; throws on failure. */
public final class HostPolicyCheck {
    public static void main(String[] args) {
        HostPolicy policy = new HostPolicy("http://127.0.0.1:8765/");
        int checks = 0;
        for (String path : new String[] {"/", "/index.html", "/viewer.js", "/scene.js", "/artwork.js",
                "/topology.js", "/tactical.js", "/planning.js", "/live.js", "/local/scene.json", "/vendor/three.core.js",
                "/ranges/" + "a".repeat(64) + "/1552"}) {
            require(policy.permitsResource("http://127.0.0.1:8765" + path, "GET")); checks++;
        }
        for (String address : new String[] {"https://example.com/", "file:///private.egf", "about:blank",
                "javascript:alert(1)", "http://127.0.0.1:8766/", "http://localhost:8765/",
                "http://127.0.0.1:8765/../properties.config", "http://127.0.0.1:8765/%2e%2e/viewer.js",
                "http://127.0.0.1:8765/local/other.json", "http://127.0.0.1:8765/?x=1",
                "http://127.0.0.1:8765/#fragment", "http://user@127.0.0.1:8765/", "not a URI",
                "http://127.0.0.1:8765/ranges/" + "a".repeat(63) + "/1552",
                "http://127.0.0.1:8765/ranges/" + "a".repeat(64) + "/1552?x=1"}) {
            require(!policy.permitsResource(address, "GET")); checks++;
        }
        require(!policy.permitsResource(policy.address(), "POST")); checks++;
        require(!policy.permitsDocument("http://127.0.0.1:8765/viewer.js")); checks++;
        for (String id : new String[] {"0101", "1552", "9999"}) { require(HostPolicy.validHex(id)); checks++; }
        for (String id : new String[] {"0001", "0100", "1552\n", "12345", "<x>"}) { require(!HostPolicy.validHex(id)); checks++; }
        HostPolicy live = new HostPolicy(policy.address(), true);
        for(String path:new String[]{"/live/status","/live/scene/1","/live/overlay/1/2","/interactions.js","/appearance.js","/markers.js"}){require(live.permitsResource(policy.address().substring(0,policy.address().length()-1)+path,"GET"));checks++;}
        require(live.permitsResource("http://127.0.0.1:8765/live/command","POST"));checks++;
        require(!policy.permitsResource("http://127.0.0.1:8765/live/command","POST"));checks++;
        for(String path:new String[]{"/live/status","/live/command?x=1","/arbitrary"}){require(!live.permitsResource("http://127.0.0.1:8765"+path,"POST"));checks++;}
        System.out.println("Host policy checks passed: " + checks);
    }

    private static void require(boolean condition) { if (!condition) throw new AssertionError("Host policy check failed"); }
}
