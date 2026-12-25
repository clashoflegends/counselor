package control.services;

import business.MapaManager;
import java.util.ArrayList;
import java.util.List;
import model.Exercito;
import model.Local;
import model.Nacao;
import model.Personagem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArmyOverflowTextTest {

    private Local fixture(int armies, int nations) {
        Local hex = new Local(); List<Nacao> owners = new ArrayList<>();
        for (int index = 0; index < nations; index++) {
            Nacao nation = new Nacao(); nation.setCodigo("N" + index); nation.setNome("Nation<" + index + "&>"); owners.add(nation);
        }
        for (int index = 0; index < armies; index++) {
            Exercito army = new Exercito(); army.setCodigo(String.format("A%03d", index)); army.setNacao(owners.get(index % nations));
            Personagem commander = new Personagem(); commander.setCodigo("P" + index); commander.setNome("Captain<" + index + "&>");
            army.setComandante(commander); army.setLocal(hex);
        }
        return hex;
    }

    @Test
    void noOverflowPreservesTheExistingCityTooltip() {
        assertNull(ArmyOverflowText.tooltip(null, ""));
        assertNull(ArmyOverflowText.tooltip(fixture(8,8), null));
        assertNull(ArmyOverflowText.tooltip(fixture(30,2), ""));
        String city = "City development\nKnown <city>";
        assertEquals(CityDevelopmentText.html(city), ArmyOverflowText.tooltip(fixture(8,8), city));
    }

    @Test
    void overflowWorksWithoutCityCoverageAndEscapesAllNames() {
        Local hex = fixture(20,9); var before = new ArrayList<>(hex.getExercitos().values());
        assertEquals(2, MapaManager.getArmyOverflowCount(hex));
        String tooltip = ArmyOverflowText.tooltip(hex, null);
        assertNotNull(tooltip);
        for (int index = 0; index < 20; index++) assertTrue(tooltip.contains("Captain&lt;" + index + "&amp;&gt;"));
        for (int index = 0; index < 9; index++) assertTrue(tooltip.contains("Nation&lt;" + index + "&amp;&gt;"));
        assertFalse(tooltip.contains("Captain<"));
        assertTrue(tooltip.contains(": 9")); assertTrue(tooltip.contains(": 20"));
        assertEquals(before, new ArrayList<>(hex.getExercitos().values()));
    }

    @Test
    void cityAndArmyInformationCoexistAndGarrisonsAreIncluded() {
        Local hex = fixture(9,9); hex.getExercitos().values().iterator().next().setComandante(null);
        String tooltip = ArmyOverflowText.tooltip(hex, "City <plan>");
        assertTrue(tooltip.contains("City &lt;plan&gt;"));
        assertTrue(tooltip.contains("Captain&lt;8&amp;&gt;"));
        assertEquals(9, hex.getExercitos().size());
        assertTrue(tooltip.contains(persistenceCommons.SettingsManager.getInstance().getBundleManager().getString("GUARNICAO")));
    }

    @Test
    void missingNamesDoNotInventAnOwnerOrGarrison() {
        Local hex = fixture(9,9);
        var armies = new ArrayList<>(hex.getExercitos().values());
        armies.getFirst().getComandante().setNome(null);
        armies.get(1).getNacao().setNome(null);
        String text = ArmyOverflowText.describe(hex);
        assertTrue(text.contains("Nation<0&> / -"));
        assertTrue(text.contains("N1 / Captain<1&>"));
        assertFalse(text.contains(persistenceCommons.SettingsManager.getInstance().getBundleManager().getString("GUARNICAO")));
    }
}
