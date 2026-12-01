package control.services;

import java.util.List;
import model.Exercito;
import model.Local;
import model.Nacao;
import model.Personagem;
import org.junit.jupiter.api.Test;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;

class ThreatTooltipTest {
    private Exercito army(String name, String hex) {
        Exercito army = new Exercito();
        army.setCodigo("army-1");
        army.setNome(name);
        Nacao nation = new Nacao();
        nation.setNome("House <Black> & Gold");
        army.setNacao(nation);
        if (hex != null) {
            Local location = new Local();
            location.setCoordenadas(hex);
            army.setLocal(location);
        }
        return army;
    }

    private String tooltip(Exercito army, String assumed) {
        return CidadeConverter.getThreatMessage(new CityThreat(1,
                List.of(new ThreatReach.Threat(army, 1, assumed))));
    }

    @Test
    void legacyPlaceholderIsLocalizedWithoutChangingTheArmy() {
        Exercito army = army("Desconhecido", "0117");
        String text = tooltip(army, "Infantry");
        var labels = SettingsManager.getInstance().getBundleManager();
        assertTrue(text.contains(String.format(labels.getString("THREAT.TOOLTIP.ARMY_AT"),
                labels.getString("THREAT.TOOLTIP.UNKNOWN_ARMY"), "0117")));
        assertTrue(text.contains("Infantry"));
        assertEquals("Desconhecido", army.getNome());
        assertEquals("0117", army.getLocal().getCoordenadas());
    }

    @Test
    void knownNamesAndNationNamesRemainHtmlEscaped() {
        String text = tooltip(army("Captain <A> & B", "0714"), null);
        assertTrue(text.contains("Captain &lt;A&gt; &amp; B"));
        assertTrue(text.contains("House &lt;Black&gt; &amp; Gold"));
        assertTrue(text.contains("0714"));
        assertFalse(text.contains("null"));
    }

    @Test
    void missingLocationsAndBlankNamesDoNotInventAHex() {
        var labels = SettingsManager.getInstance().getBundleManager();
        for (String name : new String[]{null, "", " "}) {
            for (String hex : new String[]{null, ""}) {
                String text = tooltip(army(name, hex), null);
                assertTrue(text.contains(labels.getString("THREAT.TOOLTIP.UNKNOWN_ARMY")));
                assertFalse(text.contains("null"));
                assertFalse(text.contains("0000"));
            }
        }
        assertDoesNotThrow(() -> tooltip(null, null));
    }

    @Test
    void anActualCommanderNamedDesconhecidoKeepsTheirName() {
        Exercito army = army("Desconhecido", "0117");
        Personagem commander = new Personagem();
        commander.setNome("Desconhecido");
        army.setComandante(commander);
        assertTrue(tooltip(army, null).contains("Desconhecido"));
    }
}
