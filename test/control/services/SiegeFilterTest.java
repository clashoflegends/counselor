package control.services;

import business.facade.ExercitoFacade;
import java.nio.file.Path;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import model.Cenario;
import model.Exercito;
import model.Habilidade;
import model.Partida;
import model.Pelotao;
import model.TipoTropa;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistence.local.WorldManager;
import persistenceCommons.BundleManager;
import persistenceCommons.SysApoio;
import persistenceCommons.XmlManager;
import static org.junit.jupiter.api.Assertions.*;

class SiegeFilterTest {
    private static TipoTropa troop(Cenario scenario, String name, String... codes) {
        TipoTropa type = new TipoTropa();
        type.setCodigo(name);
        type.setNome(name);
        for (String code : codes) {
            Habilidade ability = new Habilidade();
            ability.setCodigo(code);
            ability.setValor(code.equals(";TYTS;") ? 1 : 200);
            type.addHabilidade(ability);
        }
        scenario.addTipoTropa(type);
        return type;
    }

    @Test void siegeValuesSurviveCompressedResults(@TempDir Path temp) throws Exception {
        Cenario scenario = new Cenario();
        troop(scenario, "scorpion", ";TYTS2;");
        troop(scenario, "legacy", ";TYTS;", ";TTS;");
        troop(scenario, "normal", ";TYTS;").getHabilidades().get(";TYTS;").setValor(100);
        troop(scenario, "oldScorpion", ";TTS;");
        var file = temp.resolve("siege.rr.egf").toFile();
        XmlManager.getInstance().save(scenario, file);
        var types = ((Cenario) XmlManager.getInstance().get(file)).getTipoTropas();
        assertEquals(200, types.get("scorpion").getSiegeAttackPercent());
        assertFalse(types.get("scorpion").isSiege());
        assertEquals(100, types.get("legacy").getSiegeAttackPercent());
        assertTrue(types.get("legacy").isSiege());
        assertEquals(100, types.get("normal").getSiegeAttackPercent());
        assertEquals(0, types.get("oldScorpion").getSiegeAttackPercent());
        assertTrue(types.get("oldScorpion").isSiege());
    }

    @Test void siegeLabelsRenderConfiguredPercentages() {
        for (String language : Set.of("en", "pt", "es", "it", "ca")) {
            var labels = ResourceBundle.getBundle("rulesandhelpothers", Locale.forLanguageTag(language));
            BundleManager renderer = new BundleManager() {
                @Override public String getString(String key) {
                    return labels.getString(key);
                }
            };
            for (int value : new int[]{100, 200}) {
                String description = SysApoio.stringParse("@DB.POWER.SIEGE.ATTACK#@;" + value, renderer);
                assertTrue(description.contains(value + "%"), description);
                assertFalse(description.contains("%%") || description.contains("%s"), description);
            }
        }
    }

    @Test void siegeFilterAndArmyColumnIncludeBothKindsOnlyOnce() throws Exception {
        e2e.TestWorld.load();
        var world = WorldManager.getInstance().getWorld();
        var previous = world.getPartida();
        Partida game = new Partida();
        Cenario scenario = new Cenario();
        game.setCenario(scenario);
        TipoTropa fixed = troop(scenario, "wm", ";TTS;");
        TipoTropa scaled = troop(scenario, "scorpion", ";TYTS2;");
        TipoTropa mixed = troop(scenario, "1agian", ";TYTS;", ";TTS;");
        TipoTropa old = troop(scenario, "tower", ";TYTS;");
        troop(scenario, "giants", ";TTR;");
        try {
            world.setPartida(game);
            var selected = TipoTropaConverter.listaByFiltro("siege");
            assertEquals(4, selected.size());
            assertEquals(Set.of(fixed, scaled, mixed, old), Set.copyOf(selected));
            Exercito army = new Exercito();
            for (TipoTropa type : scenario.getTipoTropas().values()) {
                Pelotao platoon = new Pelotao();
                platoon.setTipoTropa(type);
                platoon.setQtd(10);
                army.getPelotoes().put(type.getCodigo(), platoon);
            }
            assertEquals(40, new ExercitoFacade().getSiege(army));
        } finally {
            world.setPartida(previous);
        }
    }
}
