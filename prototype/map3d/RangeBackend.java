import gui.services.HexDistanceRings;
import java.awt.geom.PathIterator;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import model.Local;

/** Geometry-only bounded line protocol. Receives coordinate IDs, never a World or orders. */
public final class RangeBackend {
    public static void main(String[] args) throws Exception {
        org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.OFF);
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII));
        String grid = input.readLine();
        if (grid == null || grid.length() > 49004) return;
        TreeMap<String, Local> locals = new TreeMap<>();
        for (String id : grid.split(",", -1)) {
            if (!id.matches("[0-9]{4}") || id.startsWith("00") || id.endsWith("00") || locals.containsKey(id)) return;
            Local local = new Local(); local.setCodigo(id); local.setCoordenadas(id); locals.put(id, local);
        }
        if (locals.isEmpty() || locals.size() > 9801) return;
        Map<String, String> cache = new LinkedHashMap<>(16, .75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, String> entry) { return size() > 16; }
        };
        System.out.println("READY"); System.out.flush();
        String id;
        while ((id = input.readLine()) != null) {
            if (!id.matches("[0-9]{4}") || !locals.containsKey(id)) { System.out.println("ERROR"); System.out.flush(); continue; }
            String value = cache.get(id);
            if (value == null) { value = ranges(id, locals); cache.put(id, value); }
            System.out.println(value); System.out.flush();
        }
    }

    static String ranges(String id, TreeMap<String, Local> locals) {
        StringBuilder out = new StringBuilder("{\"origin\":\"").append(id).append("\",\"rings\":[");
        boolean firstRing = true;
        for (var ring : HexDistanceRings.build(locals.get(id), locals)) {
            if (!firstRing) out.append(','); firstRing = false;
            out.append("{\"distance\":").append(ring.distance()).append(",\"color\":\"")
                    .append(String.format(java.util.Locale.ROOT, "#%06x", ring.color().getRGB() & 0xffffff)).append("\",\"loops\":[");
            PathIterator iterator = ring.outline().getPathIterator(null);
            double[] point = new double[6]; boolean loop = false, firstLoop = true, firstPoint = true;
            while (!iterator.isDone()) {
                int type = iterator.currentSegment(point);
                if (type == PathIterator.SEG_MOVETO) {
                    if (loop) out.append(']');
                    if (!firstLoop) out.append(','); firstLoop = false; out.append('['); loop = true; firstPoint = true;
                }
                if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
                    if (!firstPoint) out.append(','); firstPoint = false;
                    out.append('[').append((point[0] - 30) / 30).append(',').append((point[1] - 30) / 30).append(']');
                } else if (type == PathIterator.SEG_CLOSE) { out.append(']'); loop = false; }
                else throw new IllegalStateException("Unexpected contour geometry");
                iterator.next();
            }
            if (loop) out.append(']');
            out.append("],\"corners\":["); boolean firstCorner = true;
            for (var corner : ring.corners()) {
                if (!firstCorner) out.append(','); firstCorner = false;
                out.append("{\"id\":\"").append(corner.coordinate()).append("\",\"x\":").append((corner.x() - 30) / 30.0)
                        .append(",\"z\":").append((corner.y() - 30) / 30.0).append('}');
            }
            out.append("]}");
        }
        return out.append("]}").toString();
    }
}
