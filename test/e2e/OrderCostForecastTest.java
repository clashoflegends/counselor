package e2e;

import baseLib.BaseModel;
import control.facade.WorldFacadeCounselor;
import control.support.ActorInterfacePersonagem;
import control.support.ControlBase;
import control.support.DispatchManager;
import model.Nacao;
import model.Ordem;
import model.Personagem;
import model.PersonagemOrdem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the next-turn cost forecast, which is a set of pending orders kept ALONGSIDE the actors
 * (fed incrementally as orders are saved, cleared, or loaded from a file) rather than derived from
 * them. That parallel bookkeeping is what shipped a doubled forecast: an orders file read twice
 * registered every order a second time, so players saw twice the real cost.
 * <p>
 * The invariants below are the ones that break when the two sides drift apart.
 */
class OrderCostForecastTest {

    /** 1555 CriarAc - cost 2000 in the fixture scenario. */
    private static final int ORDEM_CUSTO_2000 = 1555;

    private static WorldFacadeCounselor wfc;
    private static BaseModel pc;
    private static Nacao nacao;

    @BeforeAll
    static void openTurnFile() throws Exception {
        wfc = TestWorld.load();
        pc = TestWorld.freshPersonagem(wfc);
        nacao = pc.getNacao();
    }

    @BeforeEach
    void emptyTheForecast() {
        wfc.getMapPersonagemOrdens(nacao).clear();
    }

    @Test
    void twoRecruitmentsReserveOneArmyAndClearingTheFirstMovesTheFee() {
        Nacao nation = new Nacao();
        Personagem commander = new Personagem();
        commander.setCodigo("commander");
        commander.setNome("Commander");
        commander.setNacao(nation);
        Ordem recruit = new Ordem();
        recruit.setCodigo("411");
        recruit.setTipoPersonagem("C");
        var troop = wfc.getCenario().getTipoTropas().values().iterator().next();
        var first = TestWorld.buildOrder(commander, recruit, "1", troop.getCodigo());
        var second = TestWorld.buildOrder(commander, recruit, "2", troop.getCodigo());
        commander.setAcao(0, first);
        commander.setAcao(1, second);
        try {
            wfc.addNacaoPersonagemOrdens(nation, second);
            wfc.addNacaoPersonagemOrdens(nation, first);
            var costs = wfc.getOrderCosts(nation, wfc.getMapPersonagemOrdens(nation));
            int price = troop.getRecruitCostMoney();
            assertEquals(5000 + price, costs.get(first));
            assertEquals(2 * price, costs.get(second));
            assertEquals(5000 + 3 * price, wfc.getNacaoOrderCost(nation));
            wfc.remNacaoPersonagemOrdens(nation, first);
            assertEquals(5000 + 2 * price, wfc.getNacaoOrderCost(nation));
            assertNull(commander.getExercito());
        } finally {
            wfc.getMapPersonagemOrdens().remove(nation);
        }
    }

    @Test
    void liveSlotsAssignTheSameArmyFeeAsReloadEvenWhenEditedInReverse() {
        Nacao nation = new Nacao();
        Personagem commander = new Personagem();
        commander.setCodigo("officer");
        commander.setNome("Officer");
        commander.setNacao(nation);
        ActorInterfacePersonagem actor = new ActorInterfacePersonagem();
        actor.setPersonagem(commander);
        Ordem recruit = new Ordem();
        recruit.setCodigo("411");
        recruit.setTipoPersonagem("C");
        var troop = wfc.getCenario().getTipoTropas().values().iterator().next();
        int price = troop.getRecruitCostMoney();
        var first = TestWorld.buildOrder(commander, recruit, "1", troop.getCodigo());
        var second = TestWorld.buildOrder(commander, recruit, "2", troop.getCodigo());
        var observer = new ControlBase() {
            final java.util.List<Integer> status = new java.util.ArrayList<>();
            @Override public void receiveDispatch(Nacao n, PersonagemOrdem before, PersonagemOrdem after) {
                if (n != nation) return;
                status.add(wfc.getDisplayedOrderCost(after == null ? before : after, n));
            }
        };
        DispatchManager.getInstance().register(observer);
        try {
            actor.doOrderSave(1, second);
            actor.doOrderSave(0, first);
            actor.doOrderSave(1, second);
            var reloaded = wfc.getOrderCosts(nation, java.util.Set.of(second, first));
            assertEquals(5000 + price, reloaded.get(first));
            assertEquals(2 * price, reloaded.get(second));
            assertEquals(java.util.List.of(5000 + 2 * price, reloaded.get(first), reloaded.get(second)), observer.status);
            actor.doOrderClear(0);
            assertEquals(5000 + 2 * price, wfc.getDisplayedOrderCost(second, nation));
        } finally {
            wfc.getMapPersonagemOrdens().remove(nation);
        }
    }

    @Test
    void transfersRequireAnActiveRecipientByNationNumber() {
        Nacao sender = new Nacao();
        sender.setCodigo("99998");
        sender.setMoney(2000);
        Ordem transfer = new Ordem();
        transfer.setCodigo("946");
        transfer.setTipoPersonagem("F");
        Nacao target = new Nacao();
        target.setId(99996);
        target.setCodigo("99997");
        target.setAtiva(true);
        assertNull(wfc.getNacoes().putIfAbsent("99996", target));
        var payment = TestWorld.buildOrder(sender, transfer, target.getCodigo(), "1000");
        try {
            assertEquals(1100, wfc.getOrderCost(payment, sender));
            assertEquals(0, wfc.getOrderCost(TestWorld.buildOrder(sender, transfer, "99996", "1000"), sender));
            target.setAtiva(false);
            assertEquals(0, wfc.getOrderCost(payment, sender));
            assertEquals(0, wfc.getOrderCosts(sender, java.util.Set.of(payment)).get(payment));
        } finally {
            wfc.getNacoes().remove("99996", target);
        }
    }

    @Test
    void theFixtureOrderActuallyCostsSomething() {
        // If this ever returns 0 the rest of the class silently stops asserting anything.
        assertTrue(wfc.getOrderCost(TestWorld.buildOrder(pc, order(), "Kingsguard"), nacao) > 0,
                "order " + ORDEM_CUSTO_2000 + " must have a cost for this test to mean anything");
    }

    @Test
    void aPendingOrderIsCountedOnce() {
        PersonagemOrdem po = TestWorld.buildOrder(pc, order(), "Kingsguard");
        int cost = wfc.getOrderCost(po, nacao);

        assertTrue(wfc.addNacaoPersonagemOrdens(nacao, po));
        assertEquals(cost, wfc.getNacaoOrderCost(nacao));
    }

    @Test
    void registeringTheSameOrderTwiceDoesNotDoubleItsCost() {
        PersonagemOrdem po = TestWorld.buildOrder(pc, order(), "Kingsguard");
        int cost = wfc.getOrderCost(po, nacao);

        wfc.addNacaoPersonagemOrdens(nacao, po);
        assertFalse(wfc.addNacaoPersonagemOrdens(nacao, po), "re-registering must be a no-op");

        assertEquals(cost, wfc.getNacaoOrderCost(nacao), "the same order was charged twice");
    }

    @Test
    void clearingAnOrderRemovesItsCost() {
        PersonagemOrdem po = TestWorld.buildOrder(pc, order(), "Kingsguard");
        wfc.addNacaoPersonagemOrdens(nacao, po);

        assertTrue(wfc.remNacaoPersonagemOrdens(nacao, po));
        assertEquals(0, wfc.getNacaoOrderCost(nacao));
    }

    /**
     * The doubling bug in one assertion. Re-reading an orders file builds NEW order objects, and the
     * forecast set holds them by identity, so a reload registers the same order all over again unless
     * the previous copies are dropped first - which is what the load path now does before it wipes the
     * actor. Two equal-but-distinct copies in the set must be treated as the accident they are.
     */
    @Test
    void twoDistinctCopiesOfTheSameOrderAreTheAccidentThatDoubledTheForecast() {
        PersonagemOrdem first = TestWorld.buildOrder(pc, order(), "Kingsguard");
        PersonagemOrdem reloaded = TestWorld.buildOrder(pc, order(), "Kingsguard");
        int cost = wfc.getOrderCost(first, nacao);

        wfc.addNacaoPersonagemOrdens(nacao, first);
        wfc.addNacaoPersonagemOrdens(nacao, reloaded);
        assertEquals(cost * 2, wfc.getNacaoOrderCost(nacao),
                "distinct instances are counted separately - this is why the load path must drop the "
                + "actor's registered orders before re-registering them");

        // Dropping the stale copy, as the order-file load does, restores the true cost.
        assertTrue(wfc.remNacaoPersonagemOrdens(nacao, first));
        assertEquals(cost, wfc.getNacaoOrderCost(nacao));
    }

    @Test
    void anEmptyForecastCostsNothing() {
        assertEquals(0, wfc.getNacaoOrderCost(nacao));
    }

    private static Ordem order() {
        return TestWorld.ordem(wfc, ORDEM_CUSTO_2000);
    }
}
