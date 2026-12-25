package control.services;

import java.util.IdentityHashMap;
import model.Cenario;
import model.Cidade;
import model.Habilidade;
import model.Local;
import model.Nacao;
import model.Ordem;
import model.Partida;
import model.Produto;
import org.junit.jupiter.api.Test;
import static control.services.TurnReview.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class FinancialReviewTest {
    private static void power(baseLib.BaseModel actor, String code, int value) {
        Habilidade ability = new Habilidade();
        ability.setCodigo(code);
        ability.setValor(value);
        actor.addHabilidade(ability);
    }

    @Test void forecastsProductionOnTheUpcomingTurnWithoutChangingTheGame() {
        Partida game = new Partida();
        game.setCenario(new Cenario());
        power(game.getCenario(), ";SWC;", 30);
        game.setTurno(29);
        Cidade city = new Cidade();
        city.setNacao(new Nacao());
        city.setTamanho(3);
        Local hex = new Local() {
            @Override public int getProducaoClima(Produto product) { return 100; }
        };
        hex.setCodigo("1010");
        hex.setCidade(city);
        city.setLocal(hex);
        Produto gold = new Produto();
        gold.setCodigo("ou");
        gold.setMoney(true);
        Produto food = new Produto();
        food.setCodigo("cm");
        var production = new FinancialReview.Production(game);
        assertEquals(91, new business.facade.CidadeFacade().getProducao(city, gold, game));
        assertEquals(60, production.amount(city, gold));
        assertEquals(36, production.amount(city, food));
        power(city.getNacao(), ";NWIN;", 50);
        assertEquals(48, production.amount(city, food));
        power(game, ";GW0;", 1);
        assertEquals(36, new FinancialReview.Production(game).amount(city, food));
        assertEquals(29, game.getTurno());

        assertEquals(3500, production.taxes(city, 70));
        city.setSitiado(true);
        assertEquals(0, production.taxes(city, 70));
        assertEquals(60, production.amount(city, gold));
        city.setTamanho(0);
        assertEquals(0, production.amount(city, gold));
        assertEquals(0, production.amount(city, food));
    }

    @Test void respectsAlternateProductionAndDisbandingUpkeepStages() {
        Partida game = new Partida();
        game.setTurno(2);
        Cenario scenario = new Cenario();
        game.setCenario(scenario);
        Ordem stage = new Ordem();
        stage.setNome("MilestoneProduction");
        scenario.getOrdens().put("production", stage);
        Cidade city = new Cidade();
        city.setTamanho(3);
        Produto gold = new Produto();
        gold.setMoney(true);
        var production = new FinancialReview.Production(game);
        assertEquals(0, production.amount(city, new Produto()));
        city.setSitiado(true);
        assertEquals(0, production.amount(city, gold));
        Ordem upkeep = new Ordem();
        scenario.getOrdens().put("upkeep", upkeep);
        upkeep.setNome("MilestoneManutencao");
        assertTrue(FinancialReview.canEstimate(game));
        upkeep.setNome("MilestoneUpkeep");
        assertFalse(FinancialReview.canEstimate(game));
    }

    @Test void reviewsExistingGamesAndDefersOnlyPendingStartupPackages() {
        Partida game = new Partida();
        game.setTurno(0);
        assertTrue(FinancialReview.canEstimate(game));
        Habilidade packages = new Habilidade();
        packages.setCodigo(";GSP;");
        game.addHabilidade(packages);
        assertFalse(FinancialReview.canEstimate(game));
        game.setTurno(1);
        assertTrue(FinancialReview.canEstimate(game));
        game.setTurno(20);
        assertTrue(FinancialReview.canEstimate(game));
    }

    @Test void separatesSolvencyFromRelianceOnSales() {
        assertNull(FinancialReview.classify(0, 50, 0, false));
        assertNull(FinancialReview.classify(40, 50, 40, false));
        assertEquals(UPKEEP_TAX, FinancialReview.classify(40, 50, 39, false));
        assertEquals(UPKEEP_TAX, FinancialReview.classify(60, 50, 0, true));
        assertEquals(UPKEEP_DEPENDENT, FinancialReview.classify(60, 50, 10, false));
        assertEquals(UPKEEP_BANKRUPTCY, FinancialReview.classify(60, 50, 9, false));
    }

    @Test void salesTargetsAreTotalsIndependentOfPlannedSales() {
        for (long sales : new long[]{3000, 33960}) {
            var kind = FinancialReview.classify(16507, 11250, sales, false);
            var finding = FinancialReview.upkeepFinding(null, kind, 16507, 11250, sales, false, 60);
            assertArrayEquals(new String[]{"5257", Long.toString(sales), "false", "60", "16507"},
                    finding.getArgs());
        }
        var maxTax = FinancialReview.upkeepFinding(null, UPKEEP_BANKRUPTCY, 5257, 0, 0, false, 100);
        assertEquals(maxTax.getArgs()[0], maxTax.getArgs()[4]);
    }

    @Test void salesShareStockAndRoundPerCity() {
        var a = new Cidade(); var b = new Cidade();
        var pool = new IdentityHashMap<Cidade, Integer>();
        pool.put(a,103); pool.put(b,51);
        assertEquals(new FinancialReview.Fill(50,50), FinancialReview.fill(pool,a,false,70,50));
        assertEquals(new FinancialReview.Fill(52,51), FinancialReview.fill(pool,a,true,50,999));
        assertEquals(new FinancialReview.Fill(53,53), FinancialReview.fill(pool,a,true,0,999));
        assertEquals(new FinancialReview.Fill(0,0), FinancialReview.fill(pool,b,false,0,999));
        assertEquals(36666, FinancialReview.orderLimit(20));
    }
}
