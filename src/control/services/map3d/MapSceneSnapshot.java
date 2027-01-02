package control.services.map3d;

import business.facade.LocalFacade;
import business.facade.CidadeFacade;
import business.facade.ExercitoFacade;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.IntPredicate;
import model.Cidade;
import model.Local;
import model.Exercito;
import model.Nacao;
import model.World;

/** Display-only reported labels and symbols; excludes player/character data, orders and model graphs. */
public final class MapSceneSnapshot {
    private static final Set<String> TERRAIN = Set.of("?", "E", "C", "L", "F", "P", "M", "H", "S", "D", "W", "K");
    private final List<Tile> tiles;
    private final MapPlanningSnapshot planning;
    private final MapAppearance appearance;

    public record Tile(String id, int col, int row, String terrain, boolean visible,
                       int settlement, int fort, String roads, String rivers,
                       String streams, String bridges, String crossings, City city, List<Force> forces,
                       String landings,List<MapMarkerSnapshot.Marker> markers) {
        public Tile { forces = List.copyOf(forces);markers=List.copyOf(markers); }
    }
    public record City(String name, String nation, String fill, String border, boolean capital, int docks, boolean hidden) { }
    public record Force(String nation, String fill, String border, String kind, int count) { }

    private MapSceneSnapshot(List<Tile> tiles) {
        this(tiles, null);
    }

    private MapSceneSnapshot(List<Tile> tiles, MapPlanningSnapshot planning) {
        this(tiles,planning,MapAppearance.capture());
    }
    private MapSceneSnapshot(List<Tile> tiles, MapPlanningSnapshot planning,MapAppearance appearance) {
        this.tiles = List.copyOf(tiles);
        this.planning = planning;
        this.appearance=appearance;
    }

    public List<Tile> tiles() { return tiles; }
    public MapPlanningSnapshot planning() { return planning; }
    public MapAppearance appearance(){return appearance;}
    public MapSceneSnapshot withPlanning(MapPlanningSnapshot value) { return new MapSceneSnapshot(tiles, value,appearance); }

    public static MapSceneSnapshot from(World world) {
        MapSceneSnapshot display=display(world);
        return display.withPlanning(MapPlanningSnapshot.from(world,display));
    }
    public static MapSceneSnapshot display(World world){
        List<Nacao> observers = new ArrayList<>();
        var player = world.getPartida() == null ? null : world.getPartida().getJogadorAtivo();
        if (player != null) {
            for (Nacao nation : world.getNacoes().values()) {
                if (nation != null && nation.getOwner() == player) observers.add(nation);
            }
        }
        return from(world.getLocais().values(),observers,player,world.getPartida()==null?null:world.getPartida().getCenario());
    }

    public static MapSceneSnapshot from(Collection<Local> locations) {
        return from(locations, List.of());
    }

    public static MapSceneSnapshot from(Collection<Local> locations, Collection<Nacao> observers) {
        return from(locations,observers,null,null);
    }
    private static MapSceneSnapshot from(Collection<Local> locations,Collection<Nacao> observers,model.Jogador player,model.Cenario scenario){
        List<Tile> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        LocalFacade locals = new LocalFacade();
        for (Local location : locations) {
            if (location == null || location.getCodigo() == null
                    || !location.getCodigo().matches("[0-9]{4}")) continue;
            int col = LocalFacade.getCol(location) - 1, row = LocalFacade.getRow(location) - 1;
            if (col < 0 || row < 0 || col > 98 || row > 98) continue;
            if (!seen.add(location.getCodigo())) throw new IllegalArgumentException("Duplicate map coordinate");
            String terrain = location.getTerreno() == null ? "?" : location.getTerreno().getCodigo();
            if (!TERRAIN.contains(terrain == null ? "?" : terrain)) terrain = "?";
            if (terrain == null) terrain = "?";
            boolean visible = !"?".equals(terrain) && location.isVisible();
            Cidade city = location.getCidade();
            // Non-hidden report history is already drawn by 2D before its fog overlay.
            // Never call the observer overload with null: null==null could authorize a hidden city.
            boolean showCity = !"?".equals(terrain) && city != null && (!city.isOculto()
                    || observers.stream().anyMatch(n -> n != null && locals.isCidade(location, n)));
            result.add(new Tile(location.getCodigo(), col, row, terrain, visible,
                    showCity ? level(city.getTamanho()) : 0, showCity ? level(city.getFortificacao()) : 0,
                    directions(terrain, d -> location.getEstrada() != null && location.isEstrada(d)),
                    directions(terrain, d -> location.getRio() != null && location.isRio(d)),
                    directions(terrain, d -> location.getRiacho() != null && location.isRiacho(d)),
                    directions(terrain, d -> location.getPonte() != null && location.isPonte(d)),
                    directions(terrain, d -> location.getVau() != null && location.isVau(d)),
                    showCity ? city(city) : null, visible ? forces(location) : List.of(),
                    directions(terrain,d->location.getLanding()!=null&&location.isLanding(d)),MapMarkerSnapshot.from(location,visible,showCity,player,scenario)));
        }
        if (result.isEmpty()) throw new IllegalArgumentException("No valid map coordinates");
        result.sort(Comparator.comparing(Tile::id));
        return new MapSceneSnapshot(result);
    }

    private static int level(int value) { return Math.max(0, Math.min(5, value)); }

    private static City city(Cidade city) {
        CidadeFacade facade = new CidadeFacade();
        return new City(text(city.getNome()), nationName(city.getNacao()), color(facade.getNacaoColorFill(city)),
                color(facade.getNacaoColorBorder(city)), city.isCapital(), Math.max(0, Math.min(2, city.getDocas())), city.isOculto());
    }

    private static List<Force> forces(Local location) {
        Map<Nacao, Map<String, Integer>> groups = new IdentityHashMap<>();
        ExercitoFacade armies = new ExercitoFacade();
        for (Exercito army : location.getExercitos().values()) {
            if (army == null) continue;
            String kind;
            try { kind = army.getTamanhoEsquadra() > 0 || armies.isEsquadra(army) ? "navy" : "army"; }
            catch (RuntimeException incompleteReport) { kind = "unknown"; }
            groups.computeIfAbsent(army.getNacao(), n -> new java.util.TreeMap<>())
                    .merge(kind, 1, Math::addExact);
        }
        List<Force> result = new ArrayList<>();
        CidadeFacade colors = new CidadeFacade();
        boolean individual=persistenceCommons.SettingsManager.getInstance().isConfig("DrawAllArmyIcons","1","1")&&location.getExercitos().size()<9;
        groups.forEach((nation,kinds)->{
            String fill=color(colors.getNationColorFill(nation)),border=color(colors.getNationColorBorder(nation));
            int total=kinds.values().stream().mapToInt(Integer::intValue).sum();
            if(total>9999)throw new IllegalArgumentException("Too many reported forces");
            if(individual)kinds.forEach((kind,count)->{for(int i=0;i<count;i++)result.add(new Force(nationName(nation),fill,border,kind,1));});
            else result.add(new Force(nationName(nation),fill,border,kinds.containsKey("navy")?"navy":kinds.containsKey("unknown")?"unknown":"army",total));
        });
        if (result.size() > 256) throw new IllegalArgumentException("Too many reported force groups");
        result.sort(Comparator.comparing(Force::nation).thenComparing(Force::kind).thenComparing(Force::fill)
                .thenComparing(Force::border).thenComparingInt(Force::count));
        return List.copyOf(result);
    }

    private static String nationName(Nacao nation) { return nation == null ? "Unknown nation" : text(nation.getNome()); }
    static String color(Color color) { return String.format(java.util.Locale.ROOT, "#%06x", color.getRGB() & 0xffffff); }

    static String text(String raw) {
        if (raw == null) return "";
        StringBuilder value = new StringBuilder();
        raw.codePoints().limit(96).forEach(c -> {
            if (c >= 0xd800 && c <= 0xdfff) return;
            value.appendCodePoint(Character.isISOControl(c) || Character.getType(c) == Character.FORMAT
                    || c == 0x2028 || c == 0x2029 ? ' ' : c);
        });
        return value.toString().strip();
    }

    static String quoted(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '"') out.append('\\');
            if (c < 32) out.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    private static String directions(String terrain, IntPredicate present) {
        StringBuilder out = new StringBuilder(6);
        if (!"?".equals(terrain)) {
            for (int direction = 1; direction <= 6; direction++) {
                if (present.test(direction)) out.append(direction);
            }
        }
        return out.toString();
    }

    /** Explicit schema only. Text is bounded, cleaned and JSON-escaped; no reflective serialization. */
    public String toJson() {
        StringBuilder out = new StringBuilder("{\"schema\":5,\"layout\":\"counselor-odd-r\",\"appearance\":"+appearance.toJson()+",\"tiles\":[");
        boolean first = true;
        for (Tile tile : tiles) {
            if (!first) out.append(',');
            first = false;
            out.append("{\"id\":\"").append(tile.id()).append("\",\"col\":").append(tile.col())
                    .append(",\"row\":").append(tile.row()).append(",\"terrain\":\"").append(tile.terrain())
                    .append("\",\"visible\":").append(tile.visible()).append(",\"settlement\":")
                    .append(tile.settlement()).append(",\"fort\":").append(tile.fort())
                    .append(",\"roads\":\"").append(tile.roads()).append("\",\"rivers\":\"").append(tile.rivers())
                    .append("\",\"streams\":\"").append(tile.streams()).append("\",\"bridges\":\"").append(tile.bridges())
                    .append("\",\"crossings\":\"").append(tile.crossings()).append("\",\"city\":");
            City city = tile.city();
            if (city == null) out.append("null");
            else out.append("{\"name\":").append(quoted(city.name())).append(",\"nation\":").append(quoted(city.nation()))
                    .append(",\"fill\":").append(quoted(city.fill())).append(",\"border\":").append(quoted(city.border()))
                    .append(",\"capital\":").append(city.capital()).append(",\"docks\":").append(city.docks())
                    .append(",\"hidden\":").append(city.hidden()).append('}');
            out.append(",\"forces\":[");
            boolean firstForce = true;
            for (Force force : tile.forces()) {
                if (!firstForce) out.append(',');
                firstForce = false;
                out.append("{\"nation\":").append(quoted(force.nation())).append(",\"fill\":").append(quoted(force.fill()))
                        .append(",\"border\":").append(quoted(force.border())).append(",\"kind\":").append(quoted(force.kind()))
                        .append(",\"count\":").append(force.count()).append('}');
            }
            out.append("],\"landings\":").append(quoted(tile.landings())).append(",\"markers\":[");
            boolean firstMarker=true;for(var marker:tile.markers()){
                if(!firstMarker)out.append(',');firstMarker=false;
                out.append("{\"kind\":").append(quoted(marker.kind())).append(",\"spent\":").append(marker.spent()).append('}');
            }
            out.append("]}");
        }
        return out.append("],\"planning\":").append(planning == null ? "null" : planning.toJson()).append('}').toString();
    }
}
