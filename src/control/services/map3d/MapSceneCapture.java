package control.services.map3d;

import control.services.CityDevelopment;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import model.*;

/** Immutable, allowlisted planning inputs. Capture on EDT; finish without touching the live model. */
public record MapSceneCapture(MapSceneSnapshot display, boolean game, boolean proximity, boolean observer,
        List<Nation> nations, List<Hex> hexes, List<Travel> travel) {
    public record Nation(int key, String code, String name, boolean inWorld, boolean owned, boolean observed,
                         Integer pic, boolean wall, Map<Integer, Integer> relationships) {
        public Nation { relationships = Map.copyOf(relationships); }
    }
    public record Hex(String id, boolean water, boolean wall, boolean city, int size, boolean capital,
                      int nation, String trails) { }
    public record Travel(int nation, String from, String to) { }
    public MapSceneCapture { nations = List.copyOf(nations); hexes = List.copyOf(hexes); travel = List.copyOf(travel); }

    public static MapSceneCapture from(World world) {
        Jogador player = world.getPartida() == null ? null : world.getPartida().getJogadorAtivo();
        List<Nacao> owners = new ArrayList<>();
        if (player != null) for (Nacao nation : world.getNacoes().values()) if (nation != null && nation.getOwner() == player) owners.add(nation);
        MapSceneSnapshot display = MapSceneSnapshot.display(world);
        Map<Nacao, Integer> keys = new IdentityHashMap<>(); List<Nacao> sources = new ArrayList<>();
        java.util.function.ToIntFunction<Nacao> key = nation -> {
            if (nation == null) return -1;
            if (!keys.containsKey(nation)) { keys.put(nation, sources.size()); sources.add(nation); }
            return keys.get(nation);
        };
        for (Nacao nation : world.getNacoes().values()) if (nation != null) key.applyAsInt(nation);
        if (player != null) for (Nacao nation : player.getNacoes().values()) if (nation != null) key.applyAsInt(nation);
        List<Hex> hexes = new ArrayList<>();
        for (var tile : display.tiles()) {
            Local local = world.getLocais().get(tile.id()); boolean known = !tile.terrain().equals("?");
            Cidade city = tile.city() == null ? null : local.getCidade(); StringBuilder trails = new StringBuilder();
            if (tile.visible()) try { for (int d = 1; d <= 6; d++) if (local.isRastro(d)) trails.append(d); }
            catch (NullPointerException absentLegacyTrail) { trails.setLength(0); }
            hexes.add(new Hex(tile.id(), known && local.getTerreno().isAgua(), known && local.hasHabilidade(";LKW;"),
                    city != null, city == null ? 0 : city.getTamanho(), city != null && city.isCapital(),
                    key.applyAsInt(city == null ? null : city.getNacao()), trails.toString()));
        }
        List<Nation> nations = new ArrayList<>();
        for (Nacao nation : sources) {
            Map<Integer, Integer> relationships = new java.util.HashMap<>();
            if (player != null && player.isNacao(nation)) for (var entry : nation.getRelacionamentos().entrySet()) {
                Integer target = keys.get(entry.getKey()); if (target != null && entry.getValue() != null) relationships.put(target, entry.getValue());
            }
            nations.add(new Nation(keys.get(nation), nation.getCodigo(), MapSceneSnapshot.text(nation.getNome()),
                    world.getNacoes().values().stream().anyMatch(n -> n == nation), player != null && nation.getOwner() == player,
                    player != null && player.isNacao(nation), nation.hasHabilidade(";PIC;") ? nation.getHabilidadeValor(";PIC;") : null,
                    nation.hasHabilidade(";PKW;"), relationships));
        }
        List<Travel> travel = new ArrayList<>(); var known = new java.util.HashSet<String>();
        for (var tile : display.tiles()) if (!tile.terrain().equals("?")) known.add(tile.id());
        if (player != null) for (Personagem pc : world.getPersonagens().values()) {
            if (pc == null || owners.stream().noneMatch(n -> n == pc.getNacao()) || pc.getLocalOrigem() == null || pc.getLocal() == null) continue;
            String from = pc.getLocalOrigem().getCodigo(), to = pc.getLocal().getCodigo();
            if (from != null && to != null && !from.equals(to) && known.contains(from) && known.contains(to)) travel.add(new Travel(keys.get(pc.getNacao()), from, to));
        }
        return new MapSceneCapture(display, world.getPartida() != null, CityDevelopment.hasProximity(world.getPartida()),
                player != null, nations, hexes, travel);
    }

    /** Rebuild only the minimal detached rule inputs; all algorithms remain in the existing services. */
    public MapSceneCapture withProjectedSizes(Map<String, Integer> sizes) {
        return new MapSceneCapture(display, game, proximity, observer, nations, hexes.stream().map(h ->
                h.city && sizes.containsKey(h.id) ? new Hex(h.id,h.water,h.wall,true,Math.max(0,Math.min(5,sizes.get(h.id))),h.capital,h.nation,h.trails) : h).toList(), travel);
    }

    public MapSceneSnapshot finish() {
        if (!game) return display;
        World detached = new World(); Partida partida = new Partida(); detached.setPartida(partida);
        Jogador player = observer ? new Jogador() : null; partida.setJogadorAtivo(player);
        if (proximity) ability(partida, ";SCC;", 1);
        Map<Integer, Nacao> copies = new java.util.HashMap<>();
        for (Nation fact : nations) {
            Nacao copy = new Nacao(); copy.setCodigo(fact.code == null ? "anonymous" + fact.key : fact.code); copy.setNome(fact.name);
            if (fact.owned) copy.setOwner(player);
            if (fact.observed && player != null) player.addNacao(copy);
            if (fact.pic != null) ability(copy, ";PIC;", fact.pic);
            if (fact.wall) ability(copy, ";PKW;", 1);
            copies.put(fact.key, copy); if (fact.inWorld) detached.getNacoes().put(String.valueOf(fact.key), copy);
        }
        for (Nation fact : nations) fact.relationships.forEach((key, value) -> copies.get(fact.key).addRelacionamento(copies.get(key), value));
        Map<String, MapSceneSnapshot.Tile> tiles = new java.util.HashMap<>(); for (var tile : display.tiles()) tiles.put(tile.id(), tile);
        for (Hex fact : hexes) {
            var tile = tiles.get(fact.id); Local copy = new Local(); copy.setCodigo(fact.id); copy.setCoordenadas(fact.id); copy.setVisible(tile.visible());
            if (!tile.terrain().equals("?")) { Terreno type = new Terreno(); type.setCodigo(tile.terrain()); type.setAgua(fact.water); copy.setTerreno(type); }
            if (fact.wall) ability(copy, ";LKW;", 1); copy.setRastro(fact.trails);
            detached.getLocais().put(fact.id, copy);
            if (fact.city) {
                Cidade city = new Cidade() { @Override public boolean isCapital() { return fact.capital; } };
                city.setNome(tile.city().name()); city.setTamanho(fact.size);
                city.setNacao(copies.get(fact.nation)); city.setLocal(copy);
            }
        }
        int index = 0; for (Travel fact : travel) {
            Personagem pc = new Personagem(); pc.setCodigo("display" + index); pc.setNacao(copies.get(fact.nation));
            pc.setLocalOrigem(detached.getLocais().get(fact.from)); pc.setLocal(detached.getLocais().get(fact.to));
            detached.getPersonagens().put(String.valueOf(index++), pc);
        }
        return display.withPlanning(MapPlanningSnapshot.from(detached, display));
    }
    private static void ability(baseLib.BaseModel model, String code, int value) {
        Habilidade power = new Habilidade(); power.setCodigo(code); power.setValor(value); model.addHabilidade(power);
    }
}
