package control.services;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import model.*;
import org.junit.jupiter.api.Test;
import static control.services.CityDevelopment.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class CityDevelopmentTest {
    static final class Fixture {
        final Partida game = new Partida();
        final Jogador observer = new Jogador();
        final Nacao nation = nation("own");
        final SortedMap<String, Local> hexes = new TreeMap<>();
        Fixture() {
            game.setCenario(new Cenario());
            observer.addNacao(nation);
            for (int x = 5; x < 20; x++) for (int y = 5; y < 20; y++) {
                Local hex = new Local(); hex.setCodigo(String.format("%02d%02d", x, y));
                Terreno terrain = new Terreno(); terrain.setCodigo("P"); hex.setTerreno(terrain);
                hexes.put(hex.getCodigo(), hex);
            }
        }
        Cidade city(String code, int size) { return city(code, size, nation); }
        Cidade city(String code, int size, Nacao owner) {
            Cidade city = new Cidade(); city.setCodigo("city" + code); city.setNome("City " + code);
            city.setTamanho(size); city.setNacao(owner); city.setLocal(hexes.get(code));
            return city;
        }
        void cap() { ability(game, ";SCC;", 1); }
        CityDevelopment.Coverage run(boolean preview) { return CityDevelopment.compute(game, hexes, observer, null, preview); }
        CityDevelopment.Entry at(String code) { return run(false).entries().get(code); }
        void boost(int count, String... codes) {
            Habilidade pack = ability(null, ";SP017;", 1); pack.setTipo("PACKAGE");
            Habilidade power = ability(pack, ";PCU;", count); power.setTipo("NATION");
            Ordem order = new Ordem(); order.setCodigo("105"); order.setTipoPersonagem("N"); order.addHabilidade(pack);
            PersonagemOrdem action = new PersonagemOrdem(); action.setOrdem(order);
            action.setParametrosId(new ArrayList<>(List.of(codes))); nation.setAcao(nation.getAcaoSize(), action);
        }
    }
    static Nacao nation(String code) {
        Nacao nation = new Nacao(); nation.setCodigo(code); nation.setNome(code); return nation;
    }
    static Habilidade ability(baseLib.BaseModel model, String code, int value) {
        Habilidade power = new Habilidade(); power.setCodigo(code); power.setValor(value);
        if (model != null) model.addHabilidade(power);
        return power;
    }

    @Test void proximityOffNeverUsesTheLegacyMaskEvenWithAdjacentMetropolises() {
        Fixture f = new Fixture(); f.city("1010", 3); f.city("1110", 5);
        assertFalse(f.run(false).proximity());
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").burgh().status());
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").metropolis().status());
        ability(f.game.getCenario(), ";SCG;", 1);
        assertFalse(f.run(false).proximity(), "do not invent an execution rule for the historical flag");
    }

    @Test void gameAndScenarioSccBothEnableTheSameChecks() {
        Fixture f = new Fixture(); f.city("1010", 3); f.city("1210", 4);
        f.cap(); assertEquals(BLOCKED, f.at("1010").burgh().status());
        f.game.getHabilidades().clear(); ability(f.game.getCenario(), ";SCC;", 1);
        assertEquals(BLOCKED, f.at("1010").burgh().status());
    }

    @Test void metropolisAtDistanceThreeDoesNotBlockBurghAtDistanceTwo() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3); f.city("1310", 5);
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").burgh().status());
        assertEquals(BLOCKED, f.at("1010").metropolis().status());
        assertEquals(4, f.at("1010").potential());
        assertEquals("1310", f.at("1010").metropolis().blocker().getCodigo());
    }

    @Test void burghBlockedAtDistanceTwoAlsoBlocksAnEventualMetropolis() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3); f.city("1210", 4);
        assertEquals(BLOCKED, f.at("1010").burgh().status());
        assertEquals(BLOCKED, f.at("1010").metropolis().status());
        assertEquals(0, f.at("1010").potential());
    }

    @Test void distanceFourMetropolisDoesNotBlockEitherTarget() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3); f.city("1410", 5);
        assertEquals(5, f.at("1010").potential());
    }

    @Test void existingMetropolisIsAlreadyAtMaximumRatherThanBlockedByItself() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 5);
        assertEquals(ALREADY, f.at("1010").burgh().status());
        assertEquals(ALREADY, f.at("1010").metropolis().status());
    }

    @Test void aSmallSettlementCanStillGrowTowardTownWhenLargeCityTargetsAreBlocked() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 1); f.city("1110", 5);
        assertEquals(BLOCKED, f.at("1010").burgh().status());
        assertEquals(BLOCKED, f.at("1010").metropolis().status());
        assertEquals(3, f.at("1010").potential(), "do not mark a camp as unable to grow at all");
    }

    @Test void capitalsAndWallExceptionsRemainExempt() {
        Fixture f = new Fixture(); f.cap(); Cidade city = f.city("1010", 3); f.city("1110", 5);
        city.setCapital(true); assertEquals(5, f.at("1010").potential());
        city.setCapital(false); ability(f.nation, ";PKW;", 1);
        assertEquals(0, f.at("1010").potential(), "Wall nation alone is not enough");
        ability(f.hexes.get("1010"), ";LKW;", 1);
        assertEquals(5, f.at("1010").potential());
    }

    @Test void picChangesInclusiveRadiiForBothTargets() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3); f.city("1210", 4);
        ability(f.nation, ";PIC;", 1);
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").burgh().status());
        f.city("1310", 5);
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").metropolis().status());
        f.city("1210", 5);
        assertEquals(BLOCKED, f.at("1010").metropolis().status());
    }

    @Test void missingForeignPowersDoNotMakeVisibleBlockersUncertain() {
        Fixture f = new Fixture(); f.cap(); Nacao enemy = nation("enemy");
        f.nation.addRelacionamento(enemy, -1); f.city("1010", 3, enemy); f.city("1110", 5);
        assertEquals(CityDevelopment.Relation.ENEMY, f.at("1010").relation());
        assertEquals(BLOCKED, f.at("1010").burgh().status());
        assertNotNull(f.at("1010").burgh().blocker());
    }

    @Test void relationsUseKnownOwnedRowsWithoutTreatingMissingAsNeutral() {
        Fixture f = new Fixture(); Nacao other = nation("other");
        assertEquals(CityDevelopment.Relation.OWN, CityDevelopment.relation(f.nation, f.observer));
        assertEquals(CityDevelopment.Relation.UNKNOWN, CityDevelopment.relation(other, f.observer));
        f.nation.addRelacionamento(other, 0);
        assertEquals(CityDevelopment.Relation.NEUTRAL, CityDevelopment.relation(other, f.observer));
        f.nation.addRelacionamento(other, 2);
        assertEquals(CityDevelopment.Relation.ALLY, CityDevelopment.relation(other, f.observer));
        f.nation.addRelacionamento(other, -1);
        assertEquals(CityDevelopment.Relation.ENEMY, CityDevelopment.relation(other, f.observer));
    }

    @Test void emptyHexProfileDoesNotChangeExistingOwnersOrAssignOwnership() {
        Fixture f = new Fixture(); f.cap(); f.city("1210", 4);
        assertEquals(0, f.at("1010").potential());
        ability(f.nation, ";PIC;", 1);
        var planned = CityDevelopment.compute(f.game, f.hexes, f.observer, f.nation, false);
        assertEquals(5, planned.entries().get("1010").potential());
        assertEquals(CityDevelopment.Relation.EMPTY, planned.entries().get("1010").relation());
        assertNull(f.hexes.get("1010").getCidade());
        Nacao foreign = nation("foreign"); f.city("1010", 3, foreign);
        assertEquals(BLOCKED, CityDevelopment.compute(f.game, f.hexes, f.observer, f.nation, false)
                .entries().get("1010").burgh().status());
    }

    @Test void explicitlyKnownForeignExemptionsStillApply() {
        Fixture f = new Fixture(); f.cap(); Nacao other = nation("foreign");
        f.city("1010", 3, other); f.city("1210", 4);
        assertEquals(BLOCKED, f.at("1010").burgh().status());
        ability(other, ";PIC;", 1);
        assertEquals(NO_KNOWN_BLOCKER, f.at("1010").burgh().status());
    }

    @Test void unknownOwnershipDoesNotChangeTheVisibleProximityCheck() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3).setNacao(null); f.city("1110", 5);
        assertEquals(BLOCKED, f.at("1010").burgh().status());
        assertEquals(BLOCKED, f.at("1010").metropolis().status());
    }

    @Test void profileChoicesOnlyIncludeNationsThatChangeEmptyHexPotential() {
        Fixture f = new Fixture(); f.cap(); f.city("1210", 4);
        assertTrue(CityDevelopment.planningNations(f.game, f.hexes, f.observer, false).isEmpty());
        ability(f.nation, ";PIC;", 1);
        assertEquals(List.of(f.nation), CityDevelopment.planningNations(f.game, f.hexes, f.observer, false));
        f.game.getHabilidades().clear();
        assertTrue(CityDevelopment.planningNations(f.game, f.hexes, f.observer, false).isEmpty());
    }

    @Test void waterAndUnknownTerrainNeverBecomePlanningLocations() {
        Fixture f = new Fixture();
        f.hexes.get("1010").getTerreno().setAgua(true);
        f.hexes.get("1110").getTerreno().setCodigo("?");
        f.hexes.get("1210").setTerreno(null);
        var result = f.run(false);
        assertFalse(result.entries().containsKey("1010"));
        assertFalse(result.entries().containsKey("1110"));
        assertFalse(result.entries().containsKey("1210"));
    }

    @Test void shoreLandAndExistingCoastalCitiesAreIncludedWithoutOpeningEmptyWaterSites() {
        Fixture f = new Fixture();
        f.hexes.get("1010").getTerreno().setCodigo("L");
        f.hexes.get("1110").getTerreno().setCodigo("C");
        f.hexes.get("1110").getTerreno().setAgua(true);
        f.city("1110", 3);
        f.hexes.get("1210").getTerreno().setCodigo("C");
        f.hexes.get("1210").getTerreno().setAgua(true);
        var result = f.run(false);
        assertNotNull(result.entries().get("1010"), "empty shore land is a planning site");
        assertNotNull(result.entries().get("1110"), "an existing coastal city still has growth potential");
        assertNull(result.entries().get("1210"), "empty coastal water is not assigned a hypothetical city");
    }

    @Test void explicitBoostChangesNeighborPotentialWithoutChangingAnyLiveObjects() {
        Fixture f = new Fixture(); f.cap(); Cidade city = f.city("1010", 3); f.city("1210", 3);
        f.boost(1, "1010");
        int originalCities = f.nation.getCidades().size();
        assertEquals(5, f.at("1210").potential());
        var preview = f.run(true);
        assertEquals(4, preview.entries().get("1010").size());
        assertTrue(preview.entries().get("1010").projected());
        assertEquals(BLOCKED, preview.entries().get("1210").burgh().status());
        assertEquals("City 1010", preview.entries().get("1210").burgh().blocker().getCidade().getNome());
        assertEquals(3, city.getTamanho());
        assertSame(city, f.hexes.get("1010").getCidade());
        assertSame(f.hexes.get("1010"), city.getLocal());
        assertEquals(originalCities, f.nation.getCidades().size());
        assertEquals(List.of("1010"), f.nation.getAcao(0).getParametrosId());
        assertEquals(5, f.at("1210").potential(), "switching back uses the original world");
    }

    @Test void boostCanBypassProximityButSubsequentGrowthStillUsesTheRule() {
        Fixture f = new Fixture(); f.cap(); f.city("1010", 3); f.city("1210", 4);
        f.boost(1, "1010");
        assertEquals(0, f.at("1010").potential());
        assertEquals(5, f.run(true).entries().get("1010").potential());
    }

    @Test void incompleteSelectionDoesNotGuessCapitalOrRandomTargets() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(2, "1010");
        var result = f.run(true);
        assertEquals(3, result.entries().get("1010").size());
        assertTrue(result.notices().contains("CITYDEV.PREVIEW.RANDOM"));
    }

    @Test void emptyOrZeroCountPreviewClearlyReportsNoChanges() {
        Fixture f = new Fixture(); f.city("1010", 3);
        assertTrue(f.run(true).notices().contains("CITYDEV.PREVIEW.NOCHANGE"));
        f.boost(0);
        assertTrue(f.run(true).notices().contains("CITYDEV.PREVIEW.NOCHANGE"));
        assertEquals(3, f.run(true).entries().get("1010").size());
    }

    @Test void completeSelectionCanIncludeUnresolvedRandomTargetsWithoutInventingThem() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(2, "1010", "9999");
        var result = f.run(true);
        assertEquals(4, result.entries().get("1010").size());
        assertTrue(result.notices().contains("CITYDEV.PREVIEW.RANDOM"));
    }

    @Test void duplicateSelectedTargetsFollowActualOneLevelIncrementsCappedAtFive() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(3, "1010", "1010", "1010");
        assertEquals(5, f.run(true).entries().get("1010").size());
    }

    @Test void setupPreviewDoesNotReapplyPowerAfterSetup() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(1, "1010"); f.game.setTurno(1);
        assertEquals(3, f.run(true).entries().get("1010").size());
        assertTrue(f.run(true).notices().contains("CITYDEV.PREVIEW.SETUPONLY"));
    }

    @Test void ineligiblePackageDoesNotChangeTheProjection() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(1, "1010");
        var pack = f.nation.getAcao(0).getOrdem().getHabilidades().values().iterator().next();
        ability(pack, ";FN999;", 1).setTipo("FILTER");
        assertEquals(3, f.run(true).entries().get("1010").size());
        assertTrue(f.run(true).notices().contains("CITYDEV.PREVIEW.INELIGIBLE"));
    }

    @Test void aCatalogDescriptionIsNotAnExecutableSizePower() {
        Fixture f = new Fixture(); f.city("1010", 3); f.boost(1, "1010");
        var pack = f.nation.getAcao(0).getOrdem().getHabilidades().values().iterator().next();
        pack.getHabilidades().clear(); ability(pack, ";NSU;", 1).setTipo("NATION");
        assertEquals(3, f.run(true).entries().get("1010").size());
        assertTrue(f.run(true).notices().contains("CITYDEV.PREVIEW.UNSUPPORTED"));
    }
}
