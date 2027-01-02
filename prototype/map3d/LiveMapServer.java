import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import control.services.map3d.MapSceneSnapshot;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import model.Local;

/** Loopback renderer endpoint. HTTP threads see immutable DTOs; semantic input is validated on the EDT. */
public final class LiveMapServer implements AutoCloseable {
    private static final Set<String> ASSETS = Set.of("/index.html", "/viewer.js", "/scene.js", "/topology.js",
            "/artwork.js", "/tactical.js", "/planning.js", "/live.js", "/interactions.js", "/appearance.js", "/markers.js", "/viewer.css", "/favicon.svg",
            "/vendor/three.module.js", "/vendor/three.core.js", "/vendor/OrbitControls.js");
    private record Frame(long version, long selectionVersion, String selected, String phase,
                         byte[] json, Set<String> ids, String gridKey) { }
    private final String session = UUID.randomUUID().toString();
    private final AtomicReference<Frame> current = new AtomicReference<>(new Frame(0, 0, null, "waiting", null, Set.of(), ""));
    private final HttpServer server;
    private final Path assets;
    private final ThreadPoolExecutor executor;
    private final Semaphore rangeSlot = new Semaphore(1);
    private volatile boolean closed;
    public record Command(long version, long gesture, String action, String id, long deadline) { }
    private record Overlay(long version, long revision, long gesture, String json) { }
    private final AtomicReference<Overlay> overlay = new AtomicReference<>(new Overlay(-1,0,0,"{}"));
    private final String capability = UUID.randomUUID().toString();
    private final String styleNonce = UUID.randomUUID().toString().replace("-","");
    private volatile control.services.map3d.MapAppearance appearance=control.services.map3d.MapAppearance.capture();
    public void appearance(control.services.map3d.MapAppearance value){appearance=java.util.Objects.requireNonNull(value);}
    private volatile java.util.function.ToIntFunction<Command> commands;
    private volatile boolean supportsCommands;
    private final Semaphore commandSlot = new Semaphore(1);
    private final java.util.LinkedHashSet<String> requests = new java.util.LinkedHashSet<>();
    public void commands(java.util.function.ToIntFunction<Command> handler) {
        if(handler!=null)supportsCommands=true;
        commands = handler;
    }
    public synchronized void suspendInput(){commands=null;reset("waiting");}
    public synchronized void overlay(long version, long gesture, String json) {
        if(closed||current.get().version!=version||json.length()>4_000_000)return;
        Overlay old=overlay.get();long revision=old.version==version&&old.json.equals(json)?old.revision:old.revision+1;
        overlay.set(new Overlay(version,revision,gesture,json));
    }

    public LiveMapServer(Path assets, int port) throws IOException {
        this.assets = assets.toRealPath();
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 8);
        executor = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(16), task -> {
            Thread thread = new Thread(task, "map3d-http"); thread.setDaemon(true); return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
        server.setExecutor(executor); server.createContext("/", this::handle); server.start();
    }
    public String address() { return "http://127.0.0.1:" + server.getAddress().getPort() + "/"; }

    /** Invalidate BEFORE queuing work for a different report or refresh. */
    public synchronized long reset(String phase) {
        if (closed) return -1;
        Frame previous = current.get();
        Frame next = new Frame(previous.version + 1, previous.selectionVersion + 1, null, phase, null, Set.of(), "");
        current.set(next); return next.version;
    }
    public synchronized void select(String id) {
        select(id, false);
    }
    public synchronized void select(String id, boolean force) {
        if (closed) return;
        Frame previous = current.get();
        if (id != null && (!id.matches("[0-9]{4}") || id.startsWith("00") || id.endsWith("00")
                || previous.json != null && !previous.ids.contains(id))) id = null;
        if (!force && java.util.Objects.equals(id, previous.selected)) return;
        current.set(new Frame(previous.version, previous.selectionVersion + 1, id, previous.phase,
                previous.json, previous.ids, previous.gridKey));
    }
    public void publish(long version, MapSceneSnapshot snapshot) {
        byte[] json = snapshot.toJson().getBytes(StandardCharsets.UTF_8);
        if (json.length > 4_000_000) { fail(version); return; }
        Set<String> ids = Set.copyOf(snapshot.tiles().stream().map(MapSceneSnapshot.Tile::id).toList());
        String key;
        try { key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(String.join(",", new java.util.TreeSet<>(ids)).getBytes(StandardCharsets.US_ASCII))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        synchronized (this) {
            Frame previous = current.get();
            if (closed || previous.version != version) return;
            String selected = ids.contains(previous.selected == null ? "" : previous.selected) ? previous.selected : null;
            current.set(new Frame(version, previous.selectionVersion, selected, "ready", json, ids, key));
        }
    }
    public synchronized void fail(long version) {
        Frame previous = current.get();
        if (!closed && previous.version == version) current.set(new Frame(version, previous.selectionVersion + 1,
                null, "unavailable", null, Set.of(), ""));
    }
    private String status(Frame frame) {
        Overlay data=overlay.get();
        return "{\"session\":\"" + session + "\",\"mapVersion\":" + frame.version
                + ",\"selectionVersion\":" + frame.selectionVersion + ",\"selected\":"
                + (frame.selected == null ? "null" : "\"" + frame.selected + "\"") + ",\"phase\":\"" + frame.phase + "\""
                + (commands==null?"":",\"gesture\":"+(data.version==frame.version?data.gesture:0)
                    +",\"overlayVersion\":"+(data.version==frame.version?data.revision:0))+"}";
    }
    private void handle(HttpExchange request) throws IOException {
        try (request) {
            int port = server.getAddress().getPort();
            String host = request.getRequestHeaders().getFirst("Host"), origin = request.getRequestHeaders().getFirst("Origin"),
                    site = request.getRequestHeaders().getFirst("Sec-Fetch-Site");
            if (!Set.of("127.0.0.1:" + port, "localhost:" + port).contains(host == null ? "" : host)
                    || origin != null && !Set.of("http://127.0.0.1:" + port, "http://localhost:" + port).contains(origin)
                    || site != null && !Set.of("none", "same-origin").contains(site)) { send(request, 403, "text/plain", new byte[0]); return; }
            if(request.getRequestMethod().equals("POST")&&request.getRequestURI().toString().equals("/live/command")) {
                send(request,command(request,origin),"text/plain",new byte[0]);return;
            }
            if (!request.getRequestMethod().equals("GET")) { send(request, 405, "text/plain", new byte[0]); return; }
            if (request.getRequestURI().getRawQuery() != null || request.getRequestHeaders().containsKey("Transfer-Encoding")
                    || !"0".equals(request.getRequestHeaders().getFirst("Content-Length") == null ? "0" : request.getRequestHeaders().getFirst("Content-Length"))) {
                send(request, 400, "text/plain", new byte[0]); return;
            }
            String path = request.getRequestURI().getRawPath(); Frame frame = current.get();
            if (path.equals("/live/status")) { send(request, 200, "application/json", status(frame).getBytes(StandardCharsets.UTF_8)); return; }
            if(path.matches("/live/overlay/[0-9]{1,16}/[0-9]{1,16}")) {
                Overlay data=overlay.get();
                if(data.version!=frame.version||!path.equals("/live/overlay/"+data.version+"/"+data.revision)||frame.json==null){send(request,409,"text/plain",new byte[0]);return;}
                send(request,200,"application/json",data.json.getBytes(StandardCharsets.UTF_8));return;
            }
            if (path.matches("/live/scene/[0-9]{1,16}") || path.equals("/local/scene.json")) {
                if (frame.json == null || !path.equals("/local/scene.json") && !path.equals("/live/scene/" + frame.version)) {
                    send(request, 409, "text/plain", new byte[0]); return;
                }
                send(request, 200, "application/json", frame.json); return;
            }
            if (path.matches("/ranges/[0-9a-f]{64}/[0-9]{4}")) {
                String[] parts = path.split("/"); String id = parts[3];
                if (frame.json == null || !parts[2].equals(frame.gridKey) || !frame.ids.contains(id)) { send(request, 409, "text/plain", new byte[0]); return; }
                if (!rangeSlot.tryAcquire()) { send(request, 503, "text/plain", new byte[0]); return; }
                try {
                    TreeMap<String, Local> grid = new TreeMap<>();
                    for (String code : frame.ids) { Local local = new Local(); local.setCodigo(code); local.setCoordenadas(code); grid.put(code, local); }
                    byte[] response = RangeBackend.ranges(id, grid).getBytes(StandardCharsets.US_ASCII);
                    send(request, response.length <= 1_000_000 ? 200 : 503, "application/json", response.length <= 1_000_000 ? response : new byte[0]);
                } finally { rangeSlot.release(); }
                return;
            }
            if (path.equals("/")) path = "/index.html";
            if (!ASSETS.contains(path)) { send(request, 404, "text/plain", new byte[0]); return; }
            Path file = assets.resolve(path.substring(1)).toRealPath();
            if (!file.startsWith(assets) || Files.size(file) > 5_000_000) { send(request, 404, "text/plain", new byte[0]); return; }
            byte[] content = Files.readAllBytes(file);
            if (path.equals("/index.html")) {
                var theme=appearance;StringBuilder css=new StringBuilder();
                for(var pair:java.util.List.of(new String[]{"background",theme.background()},new String[]{"panel",theme.panel()},
                        new String[]{"foreground",theme.foreground()},new String[]{"muted",theme.muted()},new String[]{"accent",theme.accent()},new String[]{"range",theme.range()},new String[]{"coordinate",theme.coordinate()})){
                    if(!pair[1].matches("#[a-fA-F0-9]{6}"))throw new IOException("Invalid display palette");css.append("--map-").append(pair[0]).append(':').append(pair[1]).append(';');
                }
                content=new String(content,StandardCharsets.UTF_8).replace("<html lang=\"en\">","<html lang=\"en\" data-theme=\""+(theme.dark()?"dark":"light")+"\">")
                    .replace("</head>","<style nonce=\""+styleNonce+"\">html[data-theme]{"+css+"}</style></head>")
                    .replace("<head>", "<head><meta name=\"map-live\" content=\"1\"><meta name=\"map-appearance\" content='"+theme.toJson()+"'>"
                    +(supportsCommands?"<meta name=\"map-capability\" content=\""+capability+"\">":"")).getBytes(StandardCharsets.UTF_8);
            }
            String type = path.endsWith(".js") ? "text/javascript" : path.endsWith(".css") ? "text/css"
                    : path.endsWith(".svg") ? "image/svg+xml" : "text/html";
            send(request, 200, type, content);
        } catch (IOException ignored) { /* disconnected request; never log URLs, paths or report data */ }
    }
    private int command(HttpExchange request,String origin) throws IOException {
        String expected="http://"+request.getRequestHeaders().getFirst("Host");
        if(commands==null)return 405;
        if(!expected.equals(origin)||!capability.equals(request.getRequestHeaders().getFirst("X-Map-Capability")))return 403;
        String length=request.getRequestHeaders().getFirst("Content-Length");
        if(request.getRequestHeaders().containsKey("Transfer-Encoding")||length==null||!length.matches("[1-9][0-9]{0,2}")||Integer.parseInt(length)>512)return 413;
        byte[] bytes=request.getRequestBody().readNBytes(Integer.parseInt(length)+1);
        if(bytes.length!=Integer.parseInt(length))return 400;
        String[] parts=new String(bytes,StandardCharsets.US_ASCII).split("\\|",-1);
        if(parts.length!=6||!parts[0].equals(session)||!parts[1].matches("[0-9]{1,16}")||!parts[2].matches("[0-9]{1,16}")
            ||!parts[3].matches("[a-f0-9-]{36}")||!parts[4].matches("SELECT|RETURN_2D|RADIAL_[A-Z_]{1,48}")||!parts[5].matches("[0-9]{4}|none"))return 400;
        Frame frame=current.get();Overlay data=overlay.get();
        long version=Long.parseLong(parts[1]),gesture=Long.parseLong(parts[2]);
        boolean navigation=parts[4].equals("RETURN_2D");
        if(frame.version!=version||!navigation&&(frame.json==null||data.version!=version||data.gesture!=gesture||!frame.ids.contains(parts[5])))return 409;
        if(!commandSlot.tryAcquire())return 503;
        try{
            synchronized(requests){if(!requests.add(parts[3]))return 409;if(requests.size()>256)requests.remove(requests.iterator().next());}
            Command command=new Command(version,gesture,parts[4],parts[5],System.nanoTime()+TimeUnit.SECONDS.toNanos(2));
            var task=new java.util.concurrent.FutureTask<Integer>(() -> {
                if(closed||System.nanoTime()>command.deadline||current.get().version!=version)return 409;
                var handler=commands;if(handler==null)return 409;
                return handler.applyAsInt(command);
            });
            javax.swing.SwingUtilities.invokeLater(task);
            try{return task.get(2,TimeUnit.SECONDS);}catch(java.util.concurrent.TimeoutException timeout){task.cancel(false);return 504;}
            catch(InterruptedException stop){Thread.currentThread().interrupt();task.cancel(false);return 503;}
            catch(java.util.concurrent.ExecutionException failure){return 422;}
        }finally{commandSlot.release();}
    }
    private void send(HttpExchange request, int code, String type, byte[] bytes) throws IOException {
        var headers = request.getResponseHeaders();
        headers.set("Content-Type", type + "; charset=utf-8"); headers.set("Cache-Control", "no-store");
        headers.set("X-Content-Type-Options", "nosniff"); headers.set("Referrer-Policy", "no-referrer");
        headers.set("Content-Security-Policy", "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'nonce-"+styleNonce+"'; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'");
        headers.set("Permissions-Policy", "camera=(), microphone=(), geolocation=(), display-capture=(), usb=(), serial=(), hid=(), payment=()");
        request.sendResponseHeaders(code, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) request.getResponseBody().write(bytes);
    }
    @Override public synchronized void close() {
        if (closed) return; closed = true;
        current.set(new Frame(0, 0, null, "waiting", null, Set.of(), "")); server.stop(0); executor.shutdownNow();
        overlay.set(new Overlay(-1,0,0,"{}"));commands=null;
    }
}
