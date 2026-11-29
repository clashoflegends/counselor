/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control.services;

import baseLib.GenericoTableModel;
import business.facade.AcaoFacade;
import business.facade.CenarioFacade;
import business.facade.NacaoFacade;
import control.facade.WorldFacadeCounselor;
import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.Set;
import model.Cenario;
import model.Exercito;
import model.ExtratoDetail;
import model.Mercado;
import model.Nacao;
import model.PersonagemOrdem;
import model.Produto;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistence.local.ListFactory;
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
    private static final AcaoFacade acaoFacade = new AcaoFacade();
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

    /*
     Exércitos/Esquadras 	3.600
     Centros Pop. 	3.750
     Personagens 	9.000
     Total 	16.350
     Nível atual de Impostos 	40%
     Arrecadação esperada para o próximo turno 	15.850
     Resultado esperado para o próximo turno 	-500
     Reservas de Ouro 	49.500
     */
    /**
     * The bottom line of the next-turn forecast for a nation: treasury, plus revenue, minus upkeep,
     * minus what this turn's saved orders commit, minus gold decay.
     * <p>
     * Single source for that number, so the nations-table column and the forecast's own final row
     * cannot drift apart - a column showing only "treasury minus orders" was misleading, since upkeep
     * and revenue dwarf the order costs.
     */
    public static int getForecastBalance(Nacao nacao) {
        final Cenario cenario = WFC.getCenario();
        final ListFactory lf = new ListFactory();
        final Collection<Exercito> exercitosAll = lf.listExercitos().values();
        final int exercitos = nacaoFacade.getCustoExercitoNacao(nacao, exercitosAll) * -1;
        final int exeBonus = nacaoFacade.getDescontoExercitoNacao(nacao, exercitosAll)
                + business.rules.NavalUpkeepRules.discount(nacao,exercitosAll,WFC.getTurno());
        final int cidadesUpkeep = nacaoFacade.getCustoCidades(nacao, cenario) * -1;
        final int personagens = nacaoFacade.getCustoPersonagens(nacao, cenario) * -1;
        final int arrecadacao = nacaoFacade.getArrecadacao(nacao)+nacaoFacade.getTollIncome(nacao,WFC.getLocais());
        final int ouroProd = nacaoFacade.getProducao(nacao, cenario.getMoney(), WFC.getPartida());
        final int custos = exercitos + cidadesUpkeep + personagens + exeBonus;
        final int moneyFinal = (arrecadacao + ouroProd) + custos + nacaoFacade.getMoney(nacao);
        final int valorAcoes = WFC.getNacaoOrderCost(nacao) * -1;
        final int decay = nacaoFacade.getGoldDecay(nacao, moneyFinal + valorAcoes, cenario) * -1;
        return moneyFinal + valorAcoes + decay;
    }

    public GenericoTableModel getProjecaoTableModel(Nacao nacao, Set<PersonagemOrdem> listPo) {
        String[] colNames = new String[]{labels.getString("NOME"), labels.getString("VALOR")};
        //SIZE covers the fixed rows, +4 the decay/final block (always shown, one row of slack), +listPo.size()+2 the
        //pending-orders block. Any new row added below must be counted here or the model overflows.
        final int tableSize = SIZE + 4 + (listPo.isEmpty() ? 0 : listPo.size() + 2);
        Object[][] dados = new Object[tableSize][colNames.length];
        if (nacao == null) {
            throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
        } else {
            final Cenario cenario = WFC.getCenario();
            ListFactory lf = new ListFactory();
            int ii = 0;
            int valorAcoes = 0;
            int exercitos = nacaoFacade.getCustoExercitoNacao(nacao, lf.listExercitos().values()) * -1;
            int exeBonus = nacaoFacade.getDescontoExercitoNacao(nacao, lf.listExercitos().values())
                    + business.rules.NavalUpkeepRules.discount(nacao,lf.listExercitos().values(),WFC.getTurno());
            int cidadesUpkeep = nacaoFacade.getCustoCidades(nacao, cenario) * -1;
            int personagens = nacaoFacade.getCustoPersonagens(nacao, cenario) * -1;
            int arrecadacao = nacaoFacade.getArrecadacao(nacao)+nacaoFacade.getTollIncome(nacao,WFC.getLocais());
            int ouroProd = nacaoFacade.getProducao(nacao, cenario.getMoney(), WFC.getPartida());
            final int custos = exercitos + cidadesUpkeep + personagens + exeBonus;
            if (exeBonus != 0) {
                dados[ii][0] = labels.getString("FINANCAS.CURRENT.DISCOUNT.ARMIES");
                dados[ii++][1] = exeBonus;
            }
            dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.ARMIES");
            dados[ii++][1] = exercitos;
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
            dados[ii][0] = labels.getString("FINANCAS.CURRENT.UPKEEP.DEFICT");
            dados[ii++][1] = (arrecadacao + ouroProd) + (custos);
            dados[ii][0] = labels.getString("FINANCAS.FORECAST.RESERVE");
            final int moneyFinal = (arrecadacao + ouroProd) + (custos) + nacaoFacade.getMoney(nacao);
            dados[ii++][1] = moneyFinal;
            if (!listPo.isEmpty()) {
                dados[ii][0] = " ";
                dados[ii++][1] = null;

                for (PersonagemOrdem po : listPo) {
                    dados[ii][0] = String.format("%s - %s", po.getNome(), po.getOrdem().getDescricao());
                    dados[ii++][1] = WFC.getOrderCost(po, nacao) * -1;
                    valorAcoes -= WFC.getOrderCost(po, nacao);
                    //dados[ii++][1] = acaoFacade.getCusto(po, nacao) * -1;
                    //valorAcoes -= acaoFacade.getCusto(po, nacao);
                }
                dados[ii][0] = labels.getString("FINANCAS.COST.ACTIONS");
                dados[ii++][1] = valorAcoes;
            }
            //gold decay and the final total apply whether or not there are pending orders: gating them on pending
            //orders left the reserve row above as the last line, silently omitting decay.
            //skip one row
            dados[ii][0] = " ";
            dados[ii++][1] = null;
            final int decay = nacaoFacade.getGoldDecay(nacao, moneyFinal + valorAcoes, cenario) * -1;
            if (decay != 0) {
                dados[ii][0] = labels.getString("FINANCAS.FORECAST.DECAY");
                dados[ii++][1] = decay;
            }
            dados[ii][0] = labels.getString("FINANCAS.FORECAST.FINAL");
            //same source as the nations-table column, so the two always agree
            dados[ii++][1] = getForecastBalance(nacao);
        }
        GenericoTableModel model = new GenericoTableModel(colNames, dados,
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
