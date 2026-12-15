package control.services.inspection;

import java.util.List;
import java.util.Locale;
import model.Artefato;
import model.Habilidade;
import model.Nacao;
import model.Jogador;
import model.Partida;
import model.Cenario;
import model.Personagem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CharacterInspectionTest {
    private final CharacterInspection inspector = new CharacterInspection(Locale.ENGLISH);

    private Personagem character(int commander, int rogue, int bonus) {
        Personagem person = new Personagem();
        person.setNome("Character");
        person.setPericiaComandanteNatural(commander);
        person.setPericiaAgenteNatural(rogue);
        person.setDueloBonus(bonus);
        person.doCalculaDuelo();
        return person;
    }

    private Artefato item(int id, String name, int value, boolean combat) {
        Artefato item = new Artefato();
        item.setId(id);
        item.setNome(name);
        item.setAlinhamento("NEUTRO");
        item.setValor(value);
        item.setCombate(combat);
        return item;
    }

    private Inspection.Entry row(Inspection inspection, String key) {
        return find(inspection.entries(), key);
    }

    private Inspection.Entry find(List<Inspection.Entry> entries, String key) {
        for (var entry : entries) {
            if (entry.key().equals(key)) return entry;
            Inspection.Entry child = find(entry.children(), key);
            if (child != null) return child;
        }
        return null;
    }

    @Test void vanillaSkillsStartCollapsed() {
        Personagem person = character(40, 0, 0);
        Inspection result = inspector.describe(person, true);
        assertFalse(row(result, "commander").initiallyExpanded());
        assertFalse(row(result, "challenge").initiallyExpanded());
        assertEquals("40", row(result, "commander.natural").value());
    }

    @Test void itemModifiedSkillStartsOpenWithoutMutatingModel() {
        Personagem person = character(40, 0, 0);
        Artefato banner = item(1, "Banner", 20, false);
        banner.setComandante(true);
        person.addArtefato(banner);
        int before = person.getDuelo();
        Inspection result = inspector.describe(person, true);
        assertEquals("60", row(result, "commander").value());
        assertEquals("+20", row(result, "commander.item.1").value());
        assertTrue(row(result, "commander").initiallyExpanded());
        assertEquals(40, person.getPericiaComandanteNatural());
        assertEquals(60, person.getPericiaComandante());
        assertEquals(before, person.getDuelo());
        assertSame(banner, person.getArtefatos().get("Banner"));
    }

    @Test void geroldExplainsSelectedWeaponAndFractionWithoutInventingBonusHistory() {
        Personagem person = character(40, 30, 30);
        Artefato dawn = item(785, "Dawn", 2000, true);
        dawn.setValorPoder(60);
        Habilidade none = power(";-;", "None", 0);
        dawn.addHabilidade(none);
        person.addArtefato(dawn);
        Inspection result = inspector.describe(person, true);
        assertEquals("115", row(result, "challenge").value());
        assertEquals("5.625", row(result, "challenge.rogue").value());
        assertEquals("+40", row(result, "challenge.weapon").value());
        assertEquals("+30", row(result, "challenge.bonus").value());
        assertTrue(row(result, "challenge").initiallyExpanded());
        assertNull(row(result, "conditional"));
        assertNull(row(result, "challenge.unattributed"));
    }

    @Test void oberynPermanentBonusIsPartOfNaturalChallenge() {
        Personagem person = character(62, 0, 40);
        person.setOrdensExtraQt(1);
        Inspection result = inspector.describe(person, true);
        assertEquals("102", row(result, "challenge").value());
        assertFalse(row(result, "challenge").initiallyExpanded());
        assertEquals("+40", row(result, "challenge.bonus").value());
        assertEquals("+1", row(result, "extraOrders").value());
        assertNull(row(result, "challenge.weapon"));
    }

    @Test void onlyTheSelectedCombatItemContributes() {
        Personagem person = character(40, 0, 0);
        Artefato first = item(1, "First", 500, true);
        Artefato second = item(2, "Second", 2000, true);
        person.addArtefato(first);
        person.addArtefato(second);
        person.setArtefatoCombateAtivo(second);
        Inspection result = inspector.describe(person, true);
        assertEquals("80", row(result, "challenge").value());
        assertEquals("Second", row(result, "challenge.weapon").label());
        assertEquals("+40", row(result, "challenge.weapon").value());
    }

    @Test void foreignInformationDoesNotClaimMissingValuesOrExplainRoundedSkills() {
        Personagem person = character(40, 0, 0);
        Inspection result = inspector.describe(person, false);
        assertFalse(result.notice().isBlank());
        assertTrue(row(result, "commander").children().isEmpty());
        assertNull(row(result, "challenge"), "partial skills cannot establish a Challenge total");
        assertNull(row(result, "vitality"));
        assertNull(row(result, "rogue"));
    }

    @Test void publicTurnZeroFlagDoesNotPromoteAnUnknownForeignRecordToComplete() {
        Personagem person = character(40, 0, 0);
        Nacao foreign = new Nacao();
        foreign.setNome("Foreign");
        person.setNacao(foreign);
        Partida game = new Partida();
        game.setJogadorAtivo(new Jogador());
        game.setTurno(0);
        Cenario scenario = new Cenario();
        scenario.addHabilidade(power(";T0;", "Public turn zero", 1));
        game.setCenario(scenario);
        assertFalse(inspector.describe(person, game).notice().isEmpty());
    }

    @Test void inconsistentReportedTotalIsPreservedAndIdentified() {
        Personagem person = character(40, 0, 0);
        person.setDuelo(87);
        Inspection result = inspector.describe(person, true);
        assertEquals("87", row(result, "challenge").value());
        assertEquals("+47", row(result, "challenge.unattributed").value());
        assertEquals(87, person.getDuelo());
    }

    @Test void fractionalLargestWeightedSkillUsesActualCalculation() {
        Personagem person = character(0, 31, 7);
        Inspection result = inspector.describe(person, true);
        assertEquals("30", row(result, "challenge").value());
        assertEquals("23.0625", row(result, "challenge.rogue").value());
        assertNull(row(result, "challenge.unattributed"));
    }

    @Test void nationPowersAreConditionalAndPackageDefinitionsDoNotDuplicateThem() {
        Personagem person = character(40, 0, 0);
        Nacao nation = new Nacao();
        nation.setNome("House");
        person.setNacao(nation);
        Habilidade bodyguards = power(";PBG;", "Bodyguards", 20);
        nation.addHabilidade(bodyguards);
        Habilidade pack = power(";SP021;", "Package", 0);
        pack.setTipo("PACKAGE");
        pack.addHabilidade(bodyguards);
        nation.addHabilidade(pack);
        Inspection result = inspector.describe(person, true);
        assertEquals("40", row(result, "commander").value());
        assertEquals(1, row(result, "conditional").children().size());
        assertFalse(row(result, "conditional").initiallyExpanded());
        assertTrue(row(result, "nation.;PBG;").detail().contains("+20"));
    }

    @Test void powerCyclesDoNotHangTheInspector() {
        Personagem person = character(40, 0, 0);
        Habilidade one = power(";ONE;", "One", 0);
        Habilidade two = power(";TWO;", "Two", 0);
        one.addHabilidade(two);
        two.addHabilidade(one);
        person.addHabilidade(one);
        assertNotNull(inspector.describe(person, true));
    }

    @Test void manualCollapsePersistsWithoutSuppressingDefaultsForOtherRows() {
        InspectionExpansion state = new InspectionExpansion();
        var changed = new Inspection.Entry("commander", "Commander", "60", "", List.of(), true);
        assertTrue(state.isExpanded(changed));
        state.choose("commander", false);
        assertFalse(state.isExpanded(changed));
        assertTrue(state.isExpanded(new Inspection.Entry("rogue", "Rogue", "50", "", List.of(), true)));
        state.choose("commander", true);
        assertTrue(state.isExpanded(new Inspection.Entry("commander", "Commander", "40", "", List.of(), false)));
    }

    private Habilidade power(String code, String name, int value) {
        Habilidade power = new Habilidade();
        power.setCodigo(code);
        power.setNome(name);
        power.setTipo("NATION");
        power.setValor(value);
        return power;
    }
}
