package control.services.map3d;

import control.services.CityDevelopment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import model.Local;
import model.Nacao;
import model.World;
import static control.services.map3d.MapSceneSnapshot.quoted;
import static control.services.map3d.MapSceneSnapshot.text;

/** Read-only planning facts calculated by the existing client services on gated report data. */
public record MapPlanningSnapshot(boolean proximity, List<Profile> profiles, List<Travel> travel, List<Trail> trails) {
    public record Entry(String id, int size, int potential, String relation, String burgh, String burghBlocker,
                        String metropolis, String metropolisBlocker) { }
    public record Profile(String label, List<Entry> entries) { public Profile { entries = List.copyOf(entries); } }
    public record Travel(String from, String to, int count) { }
    public record Trail(String id, String directions) { }
    public MapPlanningSnapshot { profiles = List.copyOf(profiles); travel = List.copyOf(travel); trails = List.copyOf(trails); }

    public static MapPlanningSnapshot from(World world, MapSceneSnapshot display) {
        if (world.getPartida() == null) return null;
        var player = world.getPartida().getJogadorAtivo();
        Set<Nacao> owned = Collections.newSetFromMap(new IdentityHashMap<>());
        if (player != null) for (Nacao nation : world.getNacoes().values()) {
            if (nation != null && nation.getOwner() == player) owned.add(nation);
        }
        SortedMap<String, Local> masked = new TreeMap<>();
        Set<String> known = new java.util.HashSet<>(), knownCities = new java.util.HashSet<>();
        List<Trail> trails = new ArrayList<>();
        for (var tile : display.tiles()) {
            Local source = world.getLocais().get(tile.id());
            if (source == null) continue;
            try {
                Local copy = source.clone();
                if (tile.city() == null) copy.setCidade(null);
                else knownCities.add(tile.id());
                if (tile.terrain().equals("?")) {
                    copy.setTerreno(null); copy.setCidade(null); copy.setHabilidades(new TreeMap<>());
                } else known.add(tile.id());
                masked.put(tile.id(), copy);
            } catch (CloneNotSupportedException failure) { throw new IllegalStateException("Cannot detach report hex", failure); }
            if (tile.visible()) {
                StringBuilder flags = new StringBuilder();
                try { for (int direction = 1; direction <= 6; direction++) if (source.isRastro(direction)) flags.append(direction); }
                catch (NullPointerException absentLegacyTrail) { flags.setLength(0); }
                if (!flags.isEmpty()) trails.add(new Trail(tile.id(), flags.toString()));
            }
        }
        List<Profile> profiles = new ArrayList<>();
        profiles.add(profile("Standard Rules", CityDevelopment.compute(world.getPartida(), masked, player, null, false), known, knownCities));
        for (Nacao nation : CityDevelopment.planningNations(world.getPartida(), masked, player, false)) {
            if (nation != null && owned.contains(nation)) profiles.add(profile(text(nation.getNome()),
                    CityDevelopment.compute(world.getPartida(), masked, player, nation, false), known, knownCities));
        }
        if (profiles.size() > 128) throw new IllegalArgumentException("Too many planning profiles");
        SortedMap<String, Integer> movements = new TreeMap<>();
        if (player != null) for (var pc : world.getPersonagens().values()) {
            if (pc == null || pc.getNacao() == null || !owned.contains(pc.getNacao()) || pc.getNacao().getOwner() != player
                    || pc.getLocalOrigem() == null || pc.getLocal() == null) continue;
            String from = pc.getLocalOrigem().getCodigo(), to = pc.getLocal().getCodigo();
            if (from == null || to == null || from.equals(to) || !known.contains(from) || !known.contains(to)) continue;
            movements.merge(from + to, 1, Math::addExact);
        }
        List<Travel> travel = new ArrayList<>();
        movements.forEach((key, count) -> {
            if (count > 9999) throw new IllegalArgumentException("Too many reported movements");
            travel.add(new Travel(key.substring(0, 4), key.substring(4), count));
        });
        if (travel.size() > 10000) throw new IllegalArgumentException("Too many movement groups");
        return new MapPlanningSnapshot(CityDevelopment.hasProximity(world.getPartida()), profiles, travel, trails);
    }

    private static Profile profile(String label, CityDevelopment.Coverage coverage, Set<String> known, Set<String> knownCities) {
        List<Entry> entries = new ArrayList<>();
        coverage.entries().forEach((id, entry) -> {
            if (!known.contains(id)) return;
            String burgh = blocker(entry.burgh(), knownCities), metro = blocker(entry.metropolis(), knownCities);
            entries.add(new Entry(id, Math.max(0, Math.min(5, entry.size())), entry.potential(), entry.relation().name(),
                    entry.burgh().status().name(), burgh, entry.metropolis().status().name(), metro));
        });
        entries.sort(java.util.Comparator.comparing(Entry::id));
        return new Profile(label, entries);
    }

    private static String blocker(CityDevelopment.Target target, Set<String> allowed) {
        if (target.blocker() == null) return "";
        String id = target.blocker().getCodigo();
        if (!allowed.contains(id)) throw new IllegalStateException("Unreported city reached planning output");
        return id;
    }

    public String toJson() {
        StringBuilder out = new StringBuilder("{\"proximity\":").append(proximity).append(",\"colors\":{\"town\":")
                .append(quoted(MapSceneSnapshot.color(gui.services.CityDevelopmentOverlay.TOWN))).append(",\"burgh\":")
                .append(quoted(MapSceneSnapshot.color(gui.services.CityDevelopmentOverlay.BURGH))).append(",\"metropolis\":")
                .append(quoted(MapSceneSnapshot.color(gui.services.CityDevelopmentOverlay.METROPOLIS))).append("},\"profiles\":[");
        boolean first = true;
        for (Profile profile : profiles) {
            if (!first) out.append(','); first = false;
            out.append("{\"label\":").append(quoted(profile.label())).append(",\"entries\":[");
            boolean firstEntry = true;
            for (Entry entry : profile.entries()) {
                if (!firstEntry) out.append(','); firstEntry = false;
                out.append("{\"id\":").append(quoted(entry.id())).append(",\"size\":").append(entry.size())
                        .append(",\"potential\":").append(entry.potential()).append(",\"relation\":").append(quoted(entry.relation()))
                        .append(",\"burgh\":").append(quoted(entry.burgh())).append(",\"burghBlocker\":").append(quoted(entry.burghBlocker()))
                        .append(",\"metropolis\":").append(quoted(entry.metropolis())).append(",\"metropolisBlocker\":")
                        .append(quoted(entry.metropolisBlocker())).append('}');
            }
            out.append("]}");
        }
        out.append("],\"travel\":["); first = true;
        for (Travel path : travel) {
            if (!first) out.append(','); first = false;
            out.append("{\"from\":").append(quoted(path.from())).append(",\"to\":").append(quoted(path.to()))
                    .append(",\"count\":").append(path.count()).append('}');
        }
        out.append("],\"trails\":["); first = true;
        for (Trail trail : trails) {
            if (!first) out.append(','); first = false;
            out.append("{\"id\":").append(quoted(trail.id())).append(",\"directions\":").append(quoted(trail.directions())).append('}');
        }
        return out.append("]}").toString();
    }
}
