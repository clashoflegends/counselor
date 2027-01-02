package control.services;

import business.facade.LocalFacade;
import java.util.Arrays;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import model.Cenario;
import model.Habilidade;
import model.Local;
import model.Ordem;
import model.Partida;
import model.Personagem;
import model.PersonagemOrdem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderEntryRulesTest {
    private static Ordem order(String code, int number, String type, String parameter) {
        Ordem result = new Ordem(); result.setCodigo(code); result.setNumero(number);
        result.setTipo(type); result.setParametrosIde(new String[]{parameter}); return result;
    }

    private static void flag(baseLib.BaseModel target, int value) {
        Habilidade flag = new Habilidade(); flag.setCodigo(";GAR;"); flag.setValor(value); target.addHabilidade(flag);
    }

    @Test
    void assassinationUsesNaturalSkillAndGameBeforeVariantThreshold() {
        Ordem assassin = order("615", 1615, "Per", "Personagem_Local");
        Ordem diplomat = order("616", 1616, "Per", "Personagem_Local");
        Personagem actor = new Personagem(); actor.setPericiaAgenteNatural(80); actor.setPericiaAgente(150);
        Partida game = new Partida(); game.setCenario(new Cenario()); flag(game.getCenario(), 85);
        assertArrayEquals(new Ordem[]{diplomat}, OrderEntryRules.available(new Ordem[]{assassin, diplomat}, actor, game, false, null));
        flag(game, 80);
        assertArrayEquals(new Ordem[]{assassin, diplomat}, OrderEntryRules.available(new Ordem[]{assassin, diplomat}, actor, game, false, null));
        actor.setPericiaAgenteNatural(79);
        assertArrayEquals(new Ordem[]{diplomat}, OrderEntryRules.available(new Ordem[]{assassin, diplomat}, actor, game, false, null));
    }

    @Test
    void allAndSavedOrdersRemainAccessibleAndMissingRulesLeaveTheListUnchanged() {
        Ordem assassin = order("615", 1615, "Per", "Personagem_Local");
        Personagem actor = new Personagem(); Partida game = new Partida(); flag(game, 85);
        Ordem[] choices = {assassin};
        assertArrayEquals(choices, OrderEntryRules.available(choices, actor, game, true, null));
        PersonagemOrdem saved = new PersonagemOrdem(); saved.setOrdem(assassin);
        assertArrayEquals(choices, OrderEntryRules.available(choices, actor, game, false, saved));
        assertArrayEquals(choices, OrderEntryRules.available(choices, actor, null, false, null));
        assertArrayEquals(choices, OrderEntryRules.available(choices, actor, new Partida(), false, null));
        flag(game, -1);
        assertArrayEquals(choices, OrderEntryRules.available(choices, actor, game, false, null));
    }

    @Test
    void dragonPrerequisiteUsesThePowerAndAnActualLivingAttachedDragon() {
        Ordem flight = order("812", 1812, "Mov", "Coordenada");
        Personagem rider = new Personagem(); rider.setCodigo("RIDER");
        assertEquals(1, OrderEntryRules.available(new Ordem[]{flight}, rider, null, false, null).length);
        Habilidade requirement = new Habilidade(); requirement.setCodigo(OrderEntryRules.DRAGON_REQUIREMENT);
        flight.addHabilidade(requirement);
        assertEquals(0, OrderEntryRules.available(new Ordem[]{flight}, rider, null, false, null).length);
        Personagem companion = new Personagem(); companion.setCodigo("DRAGON"); companion.setLider(rider);
        rider.addLiderados(companion);
        assertFalse(OrderEntryRules.hasAttachedDragon(rider));
        Habilidade race = new Habilidade(); race.setCodigo(";RDR;"); companion.addHabilidade(race);
        assertTrue(OrderEntryRules.hasAttachedDragon(rider));
        assertEquals(1, OrderEntryRules.available(new Ordem[]{flight}, rider, null, false, null).length);
        companion.setVida(0);
        assertFalse(OrderEntryRules.hasAttachedDragon(rider));
        assertEquals(1, OrderEntryRules.available(new Ordem[]{flight}, rider, null, true, null).length);
        PersonagemOrdem entered = new PersonagemOrdem(); entered.setOrdem(flight);
        assertEquals(1, OrderEntryRules.available(new Ordem[]{flight}, rider, null, false, entered).length);
        companion.setVida(100); companion.setLider(new Personagem());
        assertFalse(OrderEntryRules.hasAttachedDragon(rider), "A stale follower map is not attachment");
    }

    private static final class Plan {
        final SortedMap<String, Local> hexes = new TreeMap<>();
        final Personagem pc = new Personagem();
        final Ordem mapping = order("970", 1970, "Per", "Coordenada_8W");
        Plan() {
            pc.setCodigo("PC");
            for (String code : List.of("0101", "0201", "0301", "0401")) {
                Local hex = new Local(); hex.setCodigo(code); hex.setCoordenadas(code); hexes.put(code, hex);
            }
            pc.setLocal(hexes.get("0101"));
        }
        void move(Personagem actor, int slot, int phase, String parameter, String value) {
            PersonagemOrdem action = new PersonagemOrdem();
            action.setOrdem(order("811", phase, "Mov", parameter));
            action.setParametrosId(Arrays.asList(value)); actor.setAcao(slot, action);
        }
        Local origin() { return OrderEntryRules.mapAreaOrigin(pc, mapping, hexes); }
    }

    @Test
    void mappingUsesExecutionNumbersRatherThanSlotsAndDoesNotMutateCharacters() {
        Plan plan = new Plan(); plan.move(plan.pc, 2, 1810, "Coordenada_12", "0201");
        assertSame(plan.hexes.get("0201"), plan.origin());
        assertSame(plan.hexes.get("0101"), plan.pc.getLocal());
        assertEquals("0201", plan.pc.getAcao(2).getParametrosId().get(0));
        plan.mapping.setNumero(1800);
        assertSame(plan.pc.getLocal(), plan.origin());
        plan.mapping.setNumero(1810);
        assertSame(plan.pc.getLocal(), plan.origin());
    }

    @Test
    void otherOrdersAndNonMovementNeverAcquireMappingProjection() {
        Plan plan = new Plan(); plan.move(plan.pc, 0, 1810, "Coordenada_12", "0201");
        assertSame(plan.pc.getLocal(), OrderEntryRules.mapAreaOrigin(plan.pc,
                order("811", 1810, "Mov", "Coordenada_12"), plan.hexes));
        plan.pc.getAcao(0).getOrdem().setParametrosIde(new String[]{"Direcao"});
        assertSame(plan.pc.getLocal(), plan.origin());
    }

    @Test
    void mappingFollowsEarlierLeaderMovementUntilTheCharactersOwnDeparture() {
        Plan plan = new Plan(); Personagem leader = new Personagem(); leader.setCodigo("LEADER"); leader.setLocal(plan.pc.getLocal());
        plan.pc.setLider(leader); plan.move(leader, 0, 1800, "Coordenada_12", "0201");
        assertSame(plan.hexes.get("0201"), plan.origin());
        plan.move(plan.pc, 1, 1810, "Coordenada_12", "0301");
        assertSame(plan.hexes.get("0301"), plan.origin());
        assertSame(plan.hexes.get("0101"), leader.getLocal());
        assertSame(leader, plan.pc.getLider());
    }

    private static PersonagemOrdem action(Personagem actor, int slot, Ordem order, String... parameters) {
        PersonagemOrdem action = new PersonagemOrdem();
        action.setOrdem(order);
        action.setParametrosId(Arrays.asList(parameters));
        actor.setAcao(slot, action);
        return action;
    }

    @Test
    void mappingAfterSelfTransferMeasuresFromTheSplitHex() {
        Plan plan = new Plan();
        for (String code : List.of("1414", "1413", "1313", "1214", "0821")) {
            Local hex = new Local();
            hex.setCodigo(code);
            hex.setCoordenadas(code);
            plan.hexes.put(code, hex);
        }
        Personagem leader = new Personagem();
        leader.setCodigo("LEAD");
        leader.setLocal(plan.hexes.get("1414"));
        plan.pc.setLocal(leader.getLocal());
        plan.pc.setLider(leader);
        action(leader, 1, order("850", 1850, "Mov", "Direcao_Ex"), "nw;w;sw;nr");
        action(plan.pc, 0, plan.mapping, "0821");
        LocalFacade distances = new LocalFacade();
        Local target = plan.hexes.get("0821");
        assertSame(plan.hexes.get("1214"), plan.origin());
        assertEquals(8, distances.getDistancia(plan.origin(), target));

        // Slot order is immaterial. Receiving troops creates an independent command before the march.
        action(plan.pc, 1, order("424", 1424, "Misc", "Personagem_Local"), "PC",
                "<tree-map><entry><string>ar</string><int>452</int></entry></tree-map>");
        assertSame(plan.hexes.get("1414"), plan.origin());
        assertEquals(10, distances.getDistancia(plan.origin(), target));
        assertSame(leader, plan.pc.getLider());
        assertSame(leader.getLocal(), plan.pc.getLocal());
    }

    @Test
    void onlyTheRecipientStopsFollowingAndOnlyBeforeTheRelevantMove() {
        Plan plan = new Plan();
        Personagem leader = new Personagem();
        leader.setCodigo("LEAD");
        leader.setLocal(plan.pc.getLocal());
        plan.pc.setLider(leader);
        plan.move(leader, 1, 1850, "Direcao_Ex", "e;nr");
        Ordem transfer = order("424", 1424, "Misc", "Personagem_Local");
        action(plan.pc, 0, transfer, "OTHER", "troops");
        assertSame(plan.hexes.get("0201"), plan.origin());
        action(leader, 0, transfer, "pc", "troops");
        assertSame(plan.hexes.get("0101"), plan.origin());
        transfer.setNumero(1900);
        assertSame(plan.hexes.get("0201"), plan.origin());
    }

    @Test
    void leavingOrTakingCommandStillAllowsAnIndependentMarch() {
        for (String code : List.of("760", "790", "782")) {
            Plan plan = new Plan();
            Personagem leader = new Personagem();
            leader.setCodigo("LEAD");
            leader.setLocal(plan.pc.getLocal());
            plan.pc.setLider(leader);
            plan.move(leader, 0, 1830, "Direcao_Ex", "e;nr");
            action(plan.pc, 0, order(code, 1700, "Misc", ""));
            plan.move(plan.pc, 1, 1850, "Direcao_Ex", "e;e;nr");
            assertSame(plan.hexes.get("0301"), plan.origin(), code);
        }
    }

    @Test
    void pathsStartAtTheProjectedHexAndMovesAreSortedByExecutionPhase() {
        Plan plan = new Plan();
        plan.move(plan.pc, 0, 1820, "Direcao_Ex", "e;nr");
        plan.move(plan.pc, 2, 1810, "Coordenada_12", "0201");
        assertSame(plan.hexes.get("0301"), plan.origin());
    }

    @Test
    void unknownMovesMissingHexesAndLeaderCyclesFallBackWithoutMutation() {
        Plan plan = new Plan(); plan.move(plan.pc, 0, 1810, "Coordenada_12", "9999");
        assertSame(plan.pc.getLocal(), plan.origin());
        plan.pc.getAcao(0).getOrdem().setParametrosIde(new String[]{"Artefato_Carried"});
        plan.move(plan.pc, 1, 1820, "Coordenada_12", "0201");
        assertSame(plan.pc.getLocal(), plan.origin());
        plan.pc.getAcoes().clear();
        Personagem leader = new Personagem(); leader.setCodigo("LEADER"); leader.setLocal(plan.pc.getLocal());
        plan.pc.setLider(leader); leader.setLider(plan.pc);
        assertSame(plan.pc.getLocal(), plan.origin());
        assertSame(leader, plan.pc.getLider());
    }
}
