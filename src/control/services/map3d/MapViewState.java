package control.services.map3d;

import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.List;

/** Optional EDT-only tap of already calculated map geometry. Contains no game-model references. */
public final class MapViewState {
    public record Point(double x, double z) { }
    public record Cost(double x, double z, int cost, Integer budget, boolean route) { }
    public record Ring(int distance, String color, List<List<Point>> loops, List<Point> corners) { }
    public record Graphic(String kind,List<List<Point>> paths) { }
    public record Snapshot(long revision, List<Cost> costs, List<List<Point>> range, List<Ring> rings,List<Graphic> graphics) { }
    private long revision;
    private final List<Cost> costs = new ArrayList<>();
    private List<List<Point>> range = List.of();
    private List<Ring> rings = List.of();
    private final java.util.Map<String,List<List<Point>>> graphics=new java.util.TreeMap<>();
    public void graphic(String kind,java.util.Collection<? extends Shape> shapes){
        if(!java.util.Set.of("scout-own","scout-ally","scout-overlap","converge","threat").contains(kind))throw new IllegalArgumentException("Unknown map overlay");
        List<List<Point>> paths=new ArrayList<>();if(shapes!=null)for(Shape shape:shapes)for(var path:contours(shape))
            if(path.size()>=(kind.equals("converge")?2:3))paths.add(path);
        var value=List.copyOf(paths);if(!value.equals(graphics.get(kind))){graphics.put(kind,value);revision++;}
    }
    public void cost(int x, int y, int value, Integer budget, boolean route) {
        if (costs.size() < 10000) costs.add(new Cost(x / 30.0, y / 30.0, value, budget, route));
        revision++;
    }
    public void clear() { costs.clear(); rings = List.of(); revision++; }
    public void range(Shape shape) { range = contours(shape); revision++; }
    public void rings(List<gui.services.HexDistanceRings.Ring> source) {
        rings = source.stream().map(r -> new Ring(r.distance(), MapSceneSnapshot.color(r.color()), contours(r.outline()),
                r.corners().stream().map(c -> new Point((c.x()-30)/30.0,(c.y()-30)/30.0)).toList())).toList(); revision++;
    }
    public Snapshot snapshot() { return new Snapshot(revision, List.copyOf(costs), range, rings,graphics.entrySet().stream().filter(e->!e.getValue().isEmpty()).map(e->new Graphic(e.getKey(),e.getValue())).toList()); }
    public static List<List<Point>> contours(Shape shape) {
        if (shape == null) return List.of();
        List<List<Point>> loops = new ArrayList<>(); List<Point> loop = new ArrayList<>(); double[] p = new double[6];
        for (var it = shape.getPathIterator(null,.5); !it.isDone(); it.next()) {
            int type = it.currentSegment(p);
            if (type == PathIterator.SEG_MOVETO) { if (!loop.isEmpty()) loops.add(List.copyOf(loop)); loop = new ArrayList<>(); }
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) loop.add(new Point((p[0]-30)/30,(p[1]-30)/30));
            if (type == PathIterator.SEG_CLOSE) { if (!loop.isEmpty()) loops.add(List.copyOf(loop)); loop = new ArrayList<>(); }
        }
        if (!loop.isEmpty()) loops.add(List.copyOf(loop)); return List.copyOf(loops);
    }
}
