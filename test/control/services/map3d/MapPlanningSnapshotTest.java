package control.services.map3d;

import control.services.CityDevelopment;
import java.util.List;
import model.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapPlanningSnapshotTest {
    private static final class Fixture {
        final World world = new World();
        final Partida game = new Partida();
        final Jogador player = new Jogador();
        final Nacao own = nation("own"), other = nation("other");
        Fixture() {
            game.setCenario(new Cenario()); game.setJogadorAtivo(player); world.setPartida(game);
            own.setOwner(player); player.addNacao(own);
            world.getNacoes().put("own", own); world.getNacoes().put("other", other);
            ability(game, ";SCC;");
            for (String id : List.of("1010", "1110", "1210", "1310", "1410")) {
                Local hex = new Local(); hex.setCodigo(id); hex.setCoordenadas(id); hex.setVisible(true);
                Terreno terrain = new Terreno(); terrain.setCodigo("P"); hex.setTerreno(terrain);
                world.getLocais().put(id, hex);
            }
        }
        Cidade city(String id, int size, Nacao nation) {
            Cidade city = new Cidade(); city.setCodigo("city" + id); city.setNome("City " + id);
            city.setTamanho(size); city.setNacao(nation); city.setLocal(world.getLocais().get(id)); return city;
        }
        MapPlanningSnapshot run() { return MapSceneSnapshot.from(world).planning(); }
        MapPlanningSnapshot.Entry entry(String id) {
            return run().profiles().getFirst().entries().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
        }
        void move(String key, Nacao nation, String from, String to) {
            Personagem pc = new Personagem(); pc.setCodigo("CANARY_" + key); pc.setNome("PRIVATE_COMMANDER");
            pc.setNacao(nation); pc.setLocalOrigem(world.getLocais().get(from)); pc.setLocal(world.getLocais().get(to));
            world.getPersonagens().put(key, pc);
        }
    }
    private static Nacao nation(String id) { Nacao n = new Nacao(); n.setCodigo(id); n.setNome(id); return n; }
    private static void ability(baseLib.BaseModel target, String code) {
        Habilidade power = new Habilidade(); power.setCodigo(code); power.setValor(1); target.addHabilidade(power);
    }

    @Test void knownBlockersAndPaletteComeFromExistingClientCalculations() {
        Fixture f = new Fixture(); f.city("1010", 3, f.own); f.city("1310", 5, f.other);
        var expected = CityDevelopment.compute(f.game, f.world.getLocais(), f.player, null, false).entries().get("1010");
        var actual = f.entry("1010");
        assertEquals(expected.potential(), actual.potential()); assertEquals(4, actual.potential());
        assertEquals(expected.burgh().status().name(), actual.burgh());
        assertEquals(expected.metropolis().status().name(), actual.metropolis());
        assertEquals("1310", actual.metropolisBlocker()); assertEquals("OWN", actual.relation());
        assertTrue(f.run().toJson().contains("\"colors\""));
        f.game.getHabilidades().clear();
        assertFalse(f.run().proximity()); assertEquals(5, f.entry("1010").potential());
    }

    @Test void unauthorizedHiddenCitiesAreAbsentEvenFromIndirectDevelopmentResults() {
        Fixture f = new Fixture(); f.city("1010", 3, f.own);
        String absent = f.run().toJson();
        Cidade secret = f.city("1110", 5, f.other); secret.setNome("CANARY_HIDDEN"); secret.setOculto(true);
        assertEquals(absent, f.run().toJson(), "filter the calculation input as well as output");
        assertSame(secret, f.world.getLocais().get("1110").getCidade());
        assertEquals(5, secret.getTamanho()); assertTrue(secret.isOculto());
        secret.setOculto(false); assertEquals("BLOCKED", f.entry("1010").burgh());
    }

    @Test void unknownTerrainAndLocalFlagsCannotAddEntriesOrLeakBlockers() {
        Fixture f = new Fixture(); Local unknown = f.world.getLocais().get("1110");
        unknown.setTerreno(null); ability(unknown, ";LKW;");
        String absent = f.run().toJson(); f.city("1110", 5, f.other);
        assertEquals(absent, f.run().toJson());
        assertTrue(f.run().profiles().stream().flatMap(p -> p.entries().stream()).noneMatch(e -> e.id().equals("1110")));
        assertTrue(unknown.getHabilidades().containsKey(";LKW;")); assertNull(unknown.getTerreno());
    }

    @Test void profilesRequireExplicitActivePlayerOwnership() {
        Fixture f = new Fixture(); f.city("1210", 4, f.other); ability(f.own, ";PIC;");
        Nacao foreign = nation("foreign"); ability(foreign, ";PIC;"); f.player.addNacao(foreign);
        foreign.setOwner(new Jogador()); f.world.getNacoes().put("foreign", foreign);
        assertEquals(List.of("Standard Rules", "own"), f.run().profiles().stream().map(MapPlanningSnapshot.Profile::label).toList());
        f.game.setJogadorAtivo(null);
        assertEquals(1, f.run().profiles().size()); assertTrue(f.run().travel().isEmpty());
    }

    @Test void travelIsGroupedOwnReportedDisplacementWithoutCharacterDetails() {
        Fixture f = new Fixture(); f.move("a", f.own, "1010", "1210"); f.move("b", f.own, "1010", "1210");
        f.move("foreign", f.other, "1010", "1210"); f.move("stationary", f.own, "1010", "1010");
        f.move("unknown", f.own, "1010", "1410"); f.world.getLocais().get("1410").setTerreno(null);
        assertEquals(List.of(new MapPlanningSnapshot.Travel("1010", "1210", 2)), f.run().travel());
        assertFalse(f.run().toJson().contains("CANARY")); assertFalse(f.run().toJson().contains("PRIVATE_COMMANDER"));
        assertThrows(UnsupportedOperationException.class, () -> f.run().travel().clear());
    }

    @Test void trailsAreCanonicalVisibleReportedFlagsOnly() {
        Fixture f = new Fixture(); Local a = f.world.getLocais().get("1010"), b = f.world.getLocais().get("1110");
        a.setRastro("66321x0"); b.setRastro("123456"); b.setVisible(false);
        assertEquals(List.of(new MapPlanningSnapshot.Trail("1010", "1236")), f.run().trails());
        a.setRastro(null); assertTrue(f.run().trails().isEmpty());
    }

    @Test void detachedCaptureMatchesDirectRulesAndRetainsNoLiveModelReferences() {
        Fixture f = new Fixture(); Cidade city = f.city("1010", 3, f.own); f.city("1310", 5, f.other);
        ability(f.own, ";PIC;"); f.move("a", f.own, "1010", "1210");
        f.own.addRelacionamento(f.other, -1); f.world.getLocais().get("1110").setRastro("36");
        String expected = MapSceneSnapshot.from(f.world).toJson();
        var captured = MapSceneCapture.from(f.world);
        assertEquals(expected, captured.finish().toJson());
        city.setTamanho(5); f.own.getHabilidades().clear(); f.own.getRelacionamentos().clear();
        f.world.getLocais().get("1110").setRastro(null); f.world.getPersonagens().clear();
        assertEquals(expected, captured.finish().toJson());
        assertThrows(UnsupportedOperationException.class, () -> captured.hexes().clear());
        assertThrows(UnsupportedOperationException.class, () -> captured.nations().getFirst().relationships().clear());
    }

    @Test void detachedCaptureMasksHiddenBlockersAndUnknownFlagsBeforeCrossingThreads() {
        Fixture f = new Fixture(); f.city("1010", 3, f.own);
        String absent = MapSceneCapture.from(f.world).finish().toJson();
        Cidade hidden = f.city("1110", 5, f.other); hidden.setOculto(true);
        assertEquals(absent, MapSceneCapture.from(f.world).finish().toJson());
        Local unknown = f.world.getLocais().get("1410"); unknown.setTerreno(null); ability(unknown, ";LKW;");
        var fact = MapSceneCapture.from(f.world).hexes().stream().filter(h -> h.id().equals("1410")).findFirst().orElseThrow();
        assertFalse(fact.wall()); assertFalse(fact.city());
    }

    @Test void detachedCapitalsAndWallExemptionsPreserveAuthoritativeResults() {
        Fixture f = new Fixture(); Cidade capital = f.city("1010", 3, f.own); f.city("1110", 5, f.other);
        capital.setCapital(true); capital.setNacao(null);
        assertEquals(MapSceneSnapshot.from(f.world).toJson(), MapSceneCapture.from(f.world).finish().toJson());
        Cidade city = f.city("1410", 3, f.own); ability(f.own, ";PKW;"); ability(city.getLocal(), ";LKW;");
        assertEquals(MapSceneSnapshot.from(f.world).toJson(), MapSceneCapture.from(f.world).finish().toJson());
    }

    @Test void enteredCitySizesUseTheSameRulesWithoutChangingCurrentCities() {
        Fixture f=new Fixture();Cidade city=f.city("1010",3,f.own);f.city("1310",4,f.other);
        var input=MapSceneCapture.from(f.world);String preview=input.withProjectedSizes(java.util.Map.of("1010",5)).finish().planning().toJson();
        assertEquals(3,city.getTamanho());city.setTamanho(5);
        assertEquals(MapSceneSnapshot.from(f.world).planning().toJson(),preview);
        city.setTamanho(3);assertEquals(3,input.finish().planning().profiles().getFirst().entries().stream().filter(e->e.id().equals("1010")).findFirst().orElseThrow().size());
    }
}
