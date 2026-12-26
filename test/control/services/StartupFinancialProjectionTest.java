package control.services;

import business.facade.AcaoFacade;
import business.facade.NacaoFacade;
import java.util.List;
import model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StartupFinancialProjectionTest {
    private final Partida game = new Partida();
    private final Cenario scenario = new Cenario();
    private final Nacao nation = new Nacao();
    private final NacaoFacade finances = new NacaoFacade();
    private final Cidade capital = new Cidade();
    private final Local home = new Local();
    private final Personagem pc = new Personagem();

    @BeforeEach void setup() {
        game.setCenario(scenario);
        game.addHabilidade(ability(";GSP;", 90));
        scenario.setCodigo("GOT");
        nation.setMoney(30000);
        nation.setImpostos(50);
        nation.setNome("House");
        nation.setRaca(new Raca());
        home.setCoordenadas("1234");
        capital.setNacao(nation);
        capital.setLocal(home);
        capital.setTamanho(4);
        capital.setCapital(true);
        capital.setNome("Capital");
        pc.setCodigo("leader");
        pc.setNome("Leader");
        pc.setNacao(nation);
        pc.setLocal(home);
        pc.setPericiaComandanteNatural(50);
        pc.setPericiaComandante(50);
        pc.setOrdensExtraQt(1);
    }

    private Habilidade ability(String code, int value) {
        Habilidade h = new Habilidade();
        h.setCodigo(code);
        h.setNome(code);
        h.setTipo("NATION");
        h.setValor(value);
        return h;
    }

    private PersonagemOrdem select(int slot, String code, String id, int points, Habilidade... powers) {
        Ordem order = new Ordem();
        order.setCodigo(code);
        order.setNumero(Integer.parseInt(code));
        order.setTipoPersonagem("N");
        Habilidade pack = ability(id, 1);
        pack.setTipo("PACKAGE");
        pack.setCost(points);
        for (var power : powers) pack.addHabilidade(power);
        order.addHabilidade(pack);
        scenario.getOrdens().put(code, order);
        var action = new PersonagemOrdem();
        action.setOrdem(order);
        action.setNome(nation.getNome());
        nation.setAcao(slot, action);
        return action;
    }

    private Habilidade gate(String code) {
        Habilidade filter = ability(code, 1);
        filter.setTipo("FILTER");
        return filter;
    }

    private StartupFinancialProjection preview(Exercito... armies) {
        return StartupFinancialProjection.of(game, nation, List.of(armies));
    }

    @Test void creditAndRepaymentAreSeparateAndReversible() {
        var loan = select(0, "9036", ";SP016;", 30, ability(";PG50;", 50000), ability(";PPG2;", 2000));
        loan.getOrdem().setCusto(500);
        var p = preview();
        assertEquals(79500, p.nation.getMoney());
        assertEquals(500, p.startupCost(loan, 0));
        assertEquals(50000, p.cash.getFirst().amount());
        assertEquals(-2000, p.recurring(1).getFirst().amount());
        assertTrue(p.recurring(31).isEmpty());
        assertEquals(30000, nation.getMoney());
        assertFalse(nation.hasHabilidade(";PPG2;"));
        nation.setAcao(0, null);
        assertSame(nation, preview().nation);
        nation.setAcao(3, loan);
        assertEquals(79500, preview().nation.getMoney());
        nation.setMoney(400);
        assertEquals(400, preview().nation.getMoney());
        assertEquals(0, preview().startupCost(loan, 500));
        game.setTurno(1);
        assertSame(nation, preview().nation);
        assertTrue(preview().cash.isEmpty());
    }

    @Test void useCatalogueSequenceAndEffectiveLimitEvenForUnmodelledOrRepeatedGrants() {
        game.addHabilidade(ability(";GCS;", 45));
        var late = select(0, "9029", ";SP006;", 45, ability(";PG50;", 50000));
        var first = select(1, "9035", ";SP004;", 15, ability(";PSB;", 1));
        first.getOrdem().setNumero(1001);
        assertEquals(30000, preview().nation.getMoney());
        late.getOrdem().setNumero(1001);
        assertTrue(preview().cash.isEmpty());
        nation.remAcoes();
        select(0, "9016", ";SP009;", 15, ability(";PG10;", 10000));
        select(1, "9016", ";SP009;", 15, ability(";PG10;", 10000));
        assertEquals(50000, preview().nation.getMoney());
        scenario.getOrdens().clear();
        assertSame(nation, preview().nation);
    }

    @Test void rejectMissingFiltersNoWinterAndInvalidOrDuplicateThematicOrders() {
        select(0, "9131", ";SP131;", 30, gate(";FN131;"), ability(";NWIN;", 50));
        assertFalse(preview().nation.hasHabilidade(";NWIN;"));
        nation.addHabilidade(gate(";FN131;"));
        assertTrue(preview().nation.hasHabilidade(";NWIN;"));
        scenario.addHabilidade(ability(";GW0;", 1));
        assertFalse(preview().nation.hasHabilidade(";NWIN;"));
        nation.addHabilidade(gate(";FN119;"));
        var walls = select(1, "9119", ";SP119;", 15, gate(";FN119;"), ability(";PCF4;", 4));
        nation.setAcao(2, walls);
        assertEquals(1, preview().city(capital).getFortificacao());
        capital.setTamanho(3);
        assertEquals(0, preview().city(capital).getFortificacao());
        select(3, "9115", ";SP009;", 15, ability(";PG10;", 10000));
        assertTrue(preview().cash.isEmpty());
    }

    private TipoTropa cavalry(String code, int gold) {
        TipoTropa troop = new TipoTropa();
        troop.setCodigo(code);
        troop.setNome(code);
        troop.setUpkeepMoney(gold);
        troop.addHabilidade(ability(";TTF;", 1));
        scenario.getTipoTropas().put(code, troop);
        return troop;
    }

    @Test void knightsAndFreeFastAllowanceUseWholeArmyWithoutTouchingOriginals() {
        var army = new Exercito();
        army.setCodigo("army");
        army.setNacao(nation);
        army.setComandante(pc);
        army.setLocal(home);
        var riders = new Pelotao();
        riders.setTipoTropa(cavalry("cpblood3", 3));
        riders.setQtd(4000);
        army.getPelotoes().put("cpblood3", riders);
        cavalry("cpk", 6);
        nation.addHabilidade(ability(";NMF;", 5000));
        select(0, "9028", ";SP019;", 60, ability(";PMK;", 1500));
        var p = preview(army);
        assertEquals(21000, finances.getCustoExercitoNacao(p.nation, p.armies));
        assertEquals(18000, FinancasConverter.armyCredits(p.nation, p.armies, 1));
        assertEquals(-9000, p.troopUpkeep.getFirst().amount());
        assertEquals(1, army.getPelotoes().size());
        assertSame(army, pc.getExercito());
        assertSame(army, home.getExercitos().get("army"));
        assertSame(pc, home.getPersonagens().get("leader"));
        assertSame(capital, home.getCidade());
        assertSame(nation, capital.getNacao());
        select(0, "9024", ";SP023;", 45, ability(";PCR;", 1));
        var recruitmentOnly = preview(army);
        assertEquals(12000, finances.getCustoExercitoNacao(recruitmentOnly.nation, recruitmentOnly.armies));
        assertTrue(preview(army).troopUpkeep.isEmpty());
    }

    @Test void explicitUpgradesUseIndependentTargetsAndChangeFortCreditsAndQuotes() {
        var boost = select(0, "9030", ";SP005;", 90, ability(";PCU;", 3), ability(";PFU;", 3));
        boost.setParametrosId(List.of("1234", "1234", "9999"));
        capital.setFortificacao(1);
        nation.addHabilidade(ability(";PUT;", 25));
        var army = new Exercito();
        army.setCodigo("guards");
        army.setLocal(home);
        army.setNacao(nation);
        var guards = new Pelotao();
        guards.setTipoTropa(cavalry("cp", 3));
        guards.setQtd(1000);
        army.getPelotoes().put("cp", guards);
        var p = preview(army);
        assertEquals(5, p.city(capital).getTamanho());
        assertEquals(3, p.city(capital).getFortificacao());
        assertEquals(750, FinancasConverter.armyCredits(p.nation, p.armies, 1));
        assertEquals(1500, finances.getCustoCidades(p.nation, scenario));
        assertEquals(5000, finances.getArrecadacao(p.nation));
        assertEquals(8000, fortify(p.nation));
        assertEquals(3000, fortify(nation));
        assertEquals(4, capital.getTamanho());
        assertEquals(1, capital.getFortificacao());
        boost.setParametrosId(List.of("1234", "1234"));
        assertEquals(2, preview().city(capital).getFortificacao());
        assertEquals(2, boost.getParametrosId().size());
    }

    private int fortify(Nacao projected) {
        var action = new PersonagemOrdem();
        action.setNome(pc.getNome());
        Ordem order = new Ordem();
        order.setCodigo("494");
        order.setTipoPersonagem("C");
        action.setOrdem(order);
        return new AcaoFacade().forecastCost(action, projected, scenario, null, game, null);
    }

    @Test void preserveForeignCultureAndCostPowersWithoutWritingThroughHostLinks() {
        capital.setRaca(new Raca());
        capital.setLealdade(70);
        nation.addHabilidade(gate(";FN130;"));
        nation.addHabilidade(gate(";FN138;"));
        select(0, "9130", ";SP130;", 30, gate(";FN130;"), ability(";NTHR;", 50));
        assertEquals(500, fortify(preview().nation));
        select(1, "9138", ";SP138;", 45, gate(";FN138;"), ability(";NFOR;", 2));
        assertEquals(2000, fortify(preview().nation));
        assertEquals(1000, fortify(nation));
        var foreign = new Cidade();
        var other = new Local();
        other.setCoordenadas("5678");
        foreign.setNacao(new Nacao());
        foreign.setLocal(other);
        pc.setLocal(other);
        assertSame(foreign, preview().nation.getPersonagens().getFirst().getLocal().getCidade());
        assertSame(pc, other.getPersonagens().get("leader"));
        assertSame(foreign, other.getCidade());
    }

    @Test void preservePartialPlagueHeroesAndExistingDiscounts() {
        home.addHabilidade(ability(";LIP;", 1));
        home.setHabilidadeParametro(";LIP;", "20");
        select(0, "9022", ";SP012;", 30, ability(";PUC;", 25));
        select(1, "9040", ";SP079;", 60, ability(";NTG;", 10000), ability(";NST;", 20));
        var p = preview();
        assertEquals("20", p.city(capital).getLocal().getHabilidadeParametro(";LIP;"));
        assertTrue(new business.facade.CidadeFacade().isHeroPresent(p.city(capital)));
        assertEquals(750, finances.getCustoPersonagens(p.nation, scenario));
        assertEquals(4500, finances.getArrecadacao(p.nation));
        assertEquals(10000, p.recurring(1).getFirst().amount());
        assertTrue(p.recurring(6).isEmpty());
    }

    @Test void fixedCharacterCostsIncludeNewClassOnlyOnceAndIgnoreDelayedReinforcements() {
        select(0, "9026", ";SP024;", 30, ability(";PMC;", 20));
        select(1, "9038", ";SP020;", 60, ability(";PAC;", 4000));
        assertEquals(1400, preview().characterUpkeep(game));
        assertTrue(preview().armies.isEmpty());
        select(1, "9026", ";SP024;", 30, ability(";PMC;", 20));
        assertEquals(1400, preview().characterUpkeep(game));
        pc.setPericiaAgenteNatural(10);
        assertEquals(1200, preview().characterUpkeep(game));
    }

    @Test void initialBonusHasPredictableUpkeepAndRespectsSkillLimitsAndDiscounts() {
        scenario.addHabilidade(ability(";SPB;", 2));
        assertEquals(1300, preview().characterUpkeep(game));
        select(0, "9022", ";SP012;", 30, ability(";PUC;", 25));
        assertEquals(975, preview().characterUpkeep(game));
        pc.setPericiaComandanteNatural(99);
        assertEquals(1500, preview().characterUpkeep(game));
        pc.setPericiaComandanteNatural(100);
        assertEquals(1500, preview().characterUpkeep(game));
        select(1, "9035", ";SP004;", 45, ability(";PSB;", 70));
        assertEquals(1500, preview().characterUpkeep(game));
        pc.setPericiaComandanteNatural(101);
        assertEquals(1515, preview().characterUpkeep(game));
        assertEquals(101, pc.getPericiaComandanteNatural());
    }

    @Test void shipsWithoutAnIdentifiableBerthStillCostGold() {
        var type = cavalry("tr", 50);
        type.addHabilidade(ability(";TTN;", 1));
        select(0, "9007", ";SP027;", 60, ability(";PCC;", 20));
        var p = preview();
        assertEquals(1000, finances.getCustoExercitoNacao(p.nation, p.armies));
        assertNull(p.armies.iterator().next().getLocal());
        assertTrue(home.getExercitos().isEmpty());
    }

    @Test void onlyAnOwnedLargeCityCanBecomeTheProjectedCapital() {
        var second = new Cidade();
        Local other = new Local();
        other.setCoordenadas("2345");
        second.setLocal(other);
        second.setNacao(nation);
        second.setTamanho(3);
        var move = select(0, "9051", ";SP102;", 15, ability(";PCO;", 1));
        move.setParametrosId(List.of("2345"));
        var p = preview();
        assertSame(p.city(capital), p.nation.getCapital());
        second.setTamanho(4);
        p = preview();
        assertSame(p.city(second), p.nation.getCapital());
        assertFalse(p.city(capital).isCapital());
        assertTrue(capital.isCapital());
        assertFalse(second.isCapital());
        assertSame(capital, nation.getCapital());
    }

    @Test void liveEditsRepriceEvenFreeOrdersAndReviewUsesOriginalActor() throws Exception {
        var world = e2e.TestWorld.load();
        var loaded = persistence.local.WorldManager.getInstance().getWorld();
        var previous = loaded.getPartida();
        nation.setCodigo("forecast-test");
        nation.setOwner(new Jogador());
        game.setJogadorAtivo(nation.getOwner());
        var gold = new Produto();
        gold.setCodigo("ou");
        gold.setNome("Gold");
        gold.setMoney(true);
        scenario.setMoney(gold);
        home.setCodigo("1234");
        home.setProducao(gold, 0);
        var fee = new Ordem();
        fee.setCodigo("999");
        fee.setTipoPersonagem("E");
        fee.setCusto(2000);
        var action = e2e.TestWorld.buildOrder(pc, fee);
        pc.setAcao(0, action);
        try {
            loaded.setPartida(game);
            loaded.getNacoes().put(nation.getCodigo(), nation);
            assertEquals(2000, world.getNacaoOrderCost(nation));
            var toggle = select(0, "9018", ";SP007;", 15, ability(";PED;", 100));
            assertEquals(0, world.getNacaoOrderCost(nation));
            assertEquals(0, world.getDisplayedOrderCost(action, nation));
            nation.setAcao(0, null);
            assertEquals(2000, world.getNacaoOrderCost(nation));
            nation.setAcao(2, toggle);
            assertEquals(0, world.getNacaoOrderCost(nation));
            var model = new FinancasConverter().getProjecaoTableModel(nation);
            assertEquals(FinancasConverter.getForecastBalance(nation), model.getValueAt(model.getRowCount() - 1, 1));
            assertFalse(world.getMapPersonagemOrdens().containsKey(nation));
            capital.setTamanho(1);
            nation.setMoney(1500);
            cavalry("cpk", 6);
            var skipped = new java.util.concurrent.atomic.AtomicInteger();
            assertTrue(FinancialReview.compute(world, List.of(nation), skipped).isEmpty());
            select(1, "9028", ";SP019;", 60, ability(";PMK;", 1500));
            var findings = FinancialReview.compute(world, List.of(nation), skipped);
            assertEquals(0, skipped.get());
            assertEquals(1, findings.size());
            assertSame(nation, findings.getFirst().getActor());
            assertEquals("8500", findings.getFirst().getArgs()[0]);
            nation.setAcao(1, null);
            assertTrue(FinancialReview.compute(world, List.of(nation), skipped).isEmpty());
            assertNull(pc.getExercito());
        } finally {
            loaded.getNacoes().remove(nation.getCodigo());
            loaded.setPartida(previous);
            world.getMapPersonagemOrdens().remove(nation);
        }
    }
}
