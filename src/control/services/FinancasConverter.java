/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control.services;

import baseLib.GenericoTableModel;
import business.rules.NavalUpkeepRules;
import business.facade.CenarioFacade;
import business.facade.NacaoFacade;
import control.facade.WorldFacadeCounselor;
import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import model.Cenario;
import model.Exercito;
import model.ExtratoDetail;
import model.Mercado;
import model.Nacao;
import model.PersonagemOrdem;
import model.Produto;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;

/**
 *
 * @author Gurgel
 */
public class FinancasConverter implements Serializable {

    public static final int FILTRO_PROPRIOS = 1;
    public static final int FILTRO_TODOS = 0;
    private static final Log log = LogFactory.getLog(FinancasConverter.class);
    private static final NacaoFacade nacaoFacade = new NacaoFacade();
    private static final CenarioFacade cenarioFacade = new CenarioFacade();
    private static final WorldFacadeCounselor WFC = WorldFacadeCounselor.getInstance();
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();
    public static final int SIZE = 14;

    public static GenericoTableModel getExtratoTableModel(Nacao nacao) {
        String[] colNames = new String[]{labels.getString("NOME"), labels.getString("VALOR"),
            labels.getString("SALDO"), labels.getString("SEQUENCIA")};
        Object[][] resumo = new Object[nacao.getExtratoSize()][colNames.length];
        if (nacao == null) {
            throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
        } else {
            try {
                int ii = 0;
                for (Iterator<ExtratoDetail> it = nacao.getExtrato().getExtratoDetalhes(); it.hasNext();) {
                    ExtratoDetail exDet = it.next();
                    resumo[ii][0] = exDet.getDescricao();
                    resumo[ii][1] = exDet.getValor();
                    resumo[ii][2] = exDet.getSaldoAtual();
                    resumo[ii][3] = exDet.getSequencial() + 1;
                    ii++;
                }
            } catch (IndexOutOfBoundsException ex) {
                throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
            }
        }
        GenericoTableModel model = new GenericoTableModel(colNames, resumo,
                new Class[]{java.lang.String.class, java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class});
        return model;
    }

    /** Percentage credits use gross upkeep. Naval Stores alone uses the remaining ship cost. */
    static int armyCredits(Nacao nation, Collection<Exercito> armies, int paymentTurn) {
        long credits = nacaoFacade.getDescontoExercitoNacao(nation, armies)
                + NavalUpkeepRules.discount(nation, armies, paymentTurn);
        boolean early = paymentTurn <= 5 && nation.hasHabilidade(";PAU;");
        if (!early && !nation.hasHabilidade(";PUT1;") && !nation.hasHabilidade(";PUT;")
                && !nation.hasHabilidade(";PDG;")) return (int) credits;

        long all = 0, towers = 0, castles = 0, garrisons = 0;
        for (Exercito army : armies) {
            if (army.getNacao() != nation) continue;
            long gross = 0;
            for (var platoon : army.getPelotoes().values()) {
                gross += (long) platoon.getQtd() * platoon.getTipoTropa().getUpkeepMoney();
            }
            all += gross;
            var city = army.getLocal() == null ? null : army.getLocal().getCidade();
            if (city == null || city.getTamanho() <= 0 || city.getNacao() != nation) continue;
            if (city.getFortificacao() >= 1) towers += gross;
            if (city.getFortificacao() >= 3) castles += gross;
            if (army.isGarrison()) garrisons += gross;
        }
        // Round once per power across the nation. PDG specifies the portion still payable.
        if (early) credits += all * nation.getHabilidadeValor(";PAU;") / 100;
        credits += towers * nation.getHabilidadeValor(";PUT1;") / 100;
        credits += castles * nation.getHabilidadeValor(";PUT;") / 100;
        if (nation.hasHabilidade(";PDG;")) {
            credits += garrisons - garrisons * nation.getHabilidadeValor(";PDG;") / 100;
        }
        return Math.toIntExact(credits);
    }

    /**
     * The bottom line of the next-turn forecast for a nation: treasury, plus revenue, minus upkeep,
     * minus what this turn's saved orders commit, minus gold decay.
     * <p>
     * Single source for that number, so the nations-table column and the forecast's own final row
     * cannot drift apart - a column showing only "treasury minus orders" was misleading, since upkeep
     * and revenue dwarf the order costs.
     */
    public static int getForecastBalance(Nacao nacao) {
        return budget(nacao).balance();
    }

    private record Budget(int army, int credits, int cities, int characters, int taxes, int gold,
            List<StartupFinancialProjection.Entry> troops, List<StartupFinancialProjection.Entry> adjustments, int reserve,
            Map<PersonagemOrdem, Integer> costs, int decay, int balance) {}

    private static Budget budget(Nacao source) {
        var projection = WFC.projection(source);
        Nacao nation = projection.nation;
        Cenario scenario = WFC.getCenario();
        int turn = WFC.getTurno() + 1;
        int army = -nacaoFacade.getCustoExercitoNacao(nation, projection.armies);
        int credits = armyCredits(nation, projection.armies, turn);
        int cities = -nacaoFacade.getCustoCidades(nation, scenario);
        int characters = -projection.characterUpkeep(WFC.getPartida());
        int taxes = nacaoFacade.getTollIncome(nation, WFC.getLocais());
        int gold = 0;
        var adjustments = new java.util.ArrayList<>(projection.cash);
        if (StartupFinancialProjection.enabled(WFC.getPartida())) {
            var production = new FinancialReview.Production(WFC.getPartida());
            for (var city : nation.getCidades()) {
                if (city.getNacao() != nation) continue;
                taxes += production.taxes(city, nation.getImpostos());
                gold += production.amount(city, scenario.getMoney());
            }
            adjustments.addAll(projection.recurring(turn));
        } else {
            taxes += nacaoFacade.getArrecadacao(nation);
            gold = nacaoFacade.getProducao(nation, scenario.getMoney(), WFC.getPartida());
        }
        int reserve = nacaoFacade.getMoney(source) + taxes + gold + army + credits + cities + characters
                + adjustments.stream().mapToInt(StartupFinancialProjection.Entry::amount).sum();
        var costs = WFC.forecastCosts(source, projection);
        int remaining = reserve - costs.values().stream().mapToInt(Integer::intValue).sum();
        int decay = -nacaoFacade.getGoldDecay(nation, remaining, scenario);
        return new Budget(army, credits, cities, characters, taxes, gold, projection.troopUpkeep, adjustments, reserve,
                costs, decay, remaining + decay);
    }

    public GenericoTableModel getProjecaoTableModel(Nacao nacao) {
        if (nacao == null) throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
        String[] colNames = new String[]{labels.getString("NOME"), labels.getString("VALOR")};
        Budget budget = budget(nacao);
        int tableSize = SIZE + 4 + budget.troops.size() + budget.adjustments.size() + (budget.costs.isEmpty() ? 0 : budget.costs.size() + 2);
        Object[][] dados = new Object[tableSize][colNames.length];
        int ii = 0;
        int valorAcoes = 0;
        int exercitos = budget.army;
        int exeBonus = budget.credits;
        int cidadesUpkeep = budget.cities;
        int personagens = budget.characters;
        int arrecadacao = budget.taxes;
        int ouroProd = budget.gold;
        int custos = exercitos + cidadesUpkeep + personagens + exeBonus;
        if (exeBonus != 0) {
            dados[ii][0] = labels.getString("FINANCAS.CURRENT.DISCOUNT.ARMIES");
            dados[ii++][1] = exeBonus;
        }
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.ARMIES");
        dados[ii++][1] = exercitos - budget.troops.stream().mapToInt(StartupFinancialProjection.Entry::amount).sum();
        for (var entry : budget.troops) {
            dados[ii][0] = entry.name();
            dados[ii++][1] = entry.amount();
        }
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.CHARS");
        dados[ii++][1] = personagens;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.CITIES");
        dados[ii++][1] = cidadesUpkeep;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.COSTS");
        dados[ii++][1] = (custos);
        dados[ii][0] = " ";
        dados[ii++][1] = null;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.TAXES.PERCENT");
        dados[ii++][1] = nacaoFacade.getImpostos(nacao);
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.TAXES.GATHER");
        dados[ii++][1] = arrecadacao;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.GOLD.GATHER");
        dados[ii++][1] = ouroProd;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.REVENUE");
        dados[ii++][1] = arrecadacao + ouroProd;
        dados[ii][0] = " ";
        dados[ii++][1] = null;
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.TREASURY");
        dados[ii++][1] = nacaoFacade.getMoney(nacao);
        for (var entry : budget.adjustments) {
            dados[ii][0] = entry.name();
            dados[ii++][1] = entry.amount();
        }
        dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.DEFICT");
        dados[ii++][1] = budget.reserve - nacaoFacade.getMoney(nacao);
        dados[ii][0] = labels.getString("FINANCAS.FORECAST.RESERVE");
        dados[ii++][1] = budget.reserve;
        if (!budget.costs.isEmpty()) {
            dados[ii][0] = " ";
            dados[ii++][1] = null;

            for (var entry : budget.costs.entrySet()) {
                PersonagemOrdem po = entry.getKey();
                dados[ii][0] = String.format("%s - %s", po.getNome(), po.getOrdem().getDescricao());
                dados[ii++][1] = -entry.getValue();
                valorAcoes -= entry.getValue();
            }
            dados[ii][0] = labels.getString("FINANCAS.COST.ACTIONS");
            dados[ii++][1] = valorAcoes;
        }
        //gold decay and the final total apply whether or not there are pending orders: gating them on pending
        //orders left the reserve row above as the last line, silently omitting decay.
        //skip one row
        dados[ii][0] = " ";
        dados[ii++][1] = null;
        final int decay = budget.decay;
        if (decay != 0) {
            dados[ii][0] = labels.getString("FINANCAS.FORECAST.DECAY");
            dados[ii++][1] = decay;
        }
        dados[ii][0] = labels.getString("FINANCAS.FORECAST.FINAL");
        //same source as the nations-table column, so the two always agree
        dados[ii++][1] = budget.balance;
        GenericoTableModel model = new GenericoTableModel(colNames, java.util.Arrays.copyOf(dados, ii),
                new Class[]{java.lang.String.class, java.lang.Integer.class});
        return model;
    }

    public static GenericoTableModel getMercadoModel(Nacao nacao) {
        GenericoTableModel model = new GenericoTableModel(
                getMercadoColNames(),
                getMercadoAsArray(nacao),
                new Class[]{java.lang.String.class, java.lang.Integer.class,
                    java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class,
                    java.lang.Integer.class, java.lang.Integer.class
                });
        return model;
    }

    private static Object[][] getMercadoAsArray(Nacao nacao) {
        if (nacao == null) {
            Object[][] ret = {{"", ""}};
            return (ret);
        } else {
            try {
                final Cenario cenario = WFC.getCenario();
                Produto[] produtos = cenarioFacade.listProdutos(cenario, 1);
                int ii = 0, nn = 0;
                Mercado mercado = WFC.getMercado();
                Object[][] ret = new Object[produtos.length][getMercadoColNames().length];
                for (Produto produto : produtos) {
                    int prod = nacaoFacade.getProducao(nacao, produto, WFC.getPartida());
                    int est = nacaoFacade.getEstoque(nacao, produto);
                    int unit = mercado.getProdutoVlVenda(produto);
                    ret[ii][nn++] = produto.getNome();
                    ret[ii][nn++] = est;
                    ret[ii][nn++] = prod;
                    ret[ii][nn++] = (prod + est) * unit;
                    ret[ii][nn++] = unit;
                    ret[ii][nn++] = mercado.getProdutoVlCompra(produto);
                    ret[ii][nn++] = mercado.getProdutoQtDisponivel(produto);
                    ii++;
                    nn = 0;
                }
                return (ret);
            } catch (IndexOutOfBoundsException ex) {
                throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
            }
        }
    }

    public static String[] getMercadoColNames() {
        /*
         * Unidades disponíveis no mercado
         * Preço de compra por unidade
         * Preço de venda por unidade
         * Estoques atuais
         * Produção esperada
         * Preço de venda esperado
         */
        String[] ret = new String[7];
        int ii = 0;
        ret[ii++] = labels.getString("PRODUTO");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.ESTOQUES.ATUAIS");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.PRODUCTION.EXPECTED");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.TOTAL.GOLD");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.VENDA.UNITARIA");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.COMPRA.UNITARIA");
        ret[ii++] = labels.getString("FINANCAS.MERCADO.AVAILABLE.UNITS");
        return ret;
    }
}
