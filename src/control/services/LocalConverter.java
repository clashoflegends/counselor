/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control.services;

import baseLib.GenericoTableModel;
import business.facade.CidadeFacade;
import business.facade.ExercitoFacade;
import business.facade.LocalFacade;
import business.facade.PersonagemFacade;
import business.services.ComparatorFactory;
import control.facade.WorldFacadeCounselor;
import java.io.Serializable;
import gui.services.MoveConvergence;
import gui.services.ScoutFootprint;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import model.Artefato;
import model.Cenario;
import model.Exercito;
import model.Habilidade;
import model.Jogador;
import model.Local;
import model.Mercado;
import model.Personagem;
import model.Produto;
import msgs.BaseMsgs;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistence.local.ListFactory;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;
import persistenceCommons.SysApoio;
import utils.StringRet;

/**
 *
 * @author jmoura
 */
public class LocalConverter implements Serializable {

    private static final Log log = LogFactory.getLog(LocalConverter.class);
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();
    private static final ListFactory listFactory = new ListFactory();
    private static final LocalFacade localFacade = new LocalFacade();
    private static final CidadeFacade cidadeFacade = new CidadeFacade();
    private static final ExercitoFacade exercitoFacade = new ExercitoFacade();
    private static final PersonagemFacade personagemFacade = new PersonagemFacade();
    private static final int turn = WorldFacadeCounselor.getInstance().getTurno();
    private static final Cenario scenario = WorldFacadeCounselor.getInstance().getCenario();
    private static final Mercado mercado = WorldFacadeCounselor.getInstance().getMercado();
    private static final boolean hasResourceManagement = WorldFacadeCounselor.getInstance().hasResourceManagement();
    private static final boolean hasCapitals = WorldFacadeCounselor.getInstance().hasCapitals();
    private static final Jogador jAtivo = WorldFacadeCounselor.getInstance().getJogadorAtivo();

    public static String getInfo(Local local) {
        StringRet ret = new StringRet();
        //City
        ret.add(CidadeConverter.getInfo(local.getCidade()));
        String development = CityDevelopmentText.describe(CityDevelopment.getCurrent(), local);
        if (!development.isEmpty()) ret.add(development);
        //"Local : @ 3103 em Planície O Clima é Polar"
        ret.add(String.format(labels.getString("TERRENO.CLIMA"),
                local.getTerreno().getNome(),
                BaseMsgs.localClima[local.getClima()]));
        //landmarks and others
        ret.addLinebreak();
        for (Habilidade hab : local.getHabilidades().values()) {
            if (hab.getCodigo().equals(";-;")) {
                continue;
            }
            ret.add(hab.getNome());
        }
        //City 
        if (localFacade.isCidade(local)) {
            for (Habilidade hab : local.getCidade().getHabilidades().values()) {
                if (hab.getCodigo().equals(";-;")) {
                    continue;
                }
                ret.add(hab.getNome());
            }
        }
        //personagens
        if (local.getPersonagens().values().size() > 0) {
            ret.addLinebreak();
            ret.add(labels.getString("PERSONAGENS.LOCAL"));
            if (SettingsManager.getInstance().getConfig("HexInfoPcSorting", "N").equals("N")) {
                //sort by nation
                final List<Personagem> personagens = new ArrayList<>(local.getPersonagens().values());
                ComparatorFactory.getComparatorNationSorter(personagens);

                for (Personagem personagem : personagens) {
                    ret.add(PersonagemConverter.getInfo(personagem));
                }
            } else {
                //sort alphabetcaly
                for (Personagem personagem : local.getPersonagens().values()) {
                    ret.add(PersonagemConverter.getInfo(personagem));
                }
            }
        }
        //exercitos
        if (local.getExercitos().values().size() > 0) {
            ret.addLinebreak();
            ret.add(labels.getString("EXERCITOS"));
            for (Exercito exercito : local.getExercitos().values()) {
                ret.add(ExercitoConverter.getInfo(exercito));
            }
        }
        //artefatos
        if (local.getArtefatos().values().size() > 0) {
            ret.addLinebreak();
            ret.add(labels.getString("ARTEFATOS"));
            for (Artefato artefato : local.getArtefatos().values()) {
                ret.add(ArtefatoConverter.getInfo(artefato));
            }
        }
        addScoutCoverage(ret, local);
        addConvergingMoves(ret, local);
        return ret.getText();
    }

    /**
     * "BOTH MOVING HERE - ..." when two different players are each sending a character into this empty
     * hex. The map animates it; this is the half that is still here after the animation has been looked
     * away from, and after picking a hex has saved the order and moved focus on.
     * <p>
     * Names carry their nation, because the whole point is that the other one is not yours.
     */
    private static void addConvergingMoves(StringRet ret, Local local) {
        final List<MoveConvergence.Mover> movers = MoveConvergence.getCurrent().getMoversAt(local);
        if (movers.isEmpty()) {
            return;
        }
        // One character can hold two movement orders resolving to the same hex; naming them twice
        // reads as a bug rather than as advice - same guard as addScoutCoverage below.
        final List<String> named = new ArrayList<>();
        for (MoveConvergence.Mover mover : movers) {
            final String entry = String.format("%s (%s)", mover.getActorName(), mover.getNationName());
            if (!named.contains(entry)) {
                named.add(entry);
            }
        }
        final StringBuilder joined = new StringBuilder();
        for (String entry : named) {
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(entry);
        }
        ret.addLinebreak();
        ret.add(String.format(labels.getString("CONVERGE.MOVES"), joined.toString()));
    }

    /**
     * "Scouted this turn by: ..." - which queued scout orders will uncover this hex, named so the
     * player can go and re-aim one.
     * <p>
     * This is the half of the feature that survives the click: choosing a hex on the map saves the
     * parameter and moves focus to the next slot, so anything shown only while the picker is open is
     * gone before it can be read. Clicking any hex afterwards still answers the question.
     * <p>
     * Two or more names on a hex means that ground is being paid for twice. Sometimes that is
     * deliberate - army detection is rolled once per order per nation - so this states the fact and
     * leaves the judgement to the player.
     */
    private static void addScoutCoverage(StringRet ret, Local local) {
        final List<ScoutFootprint.Ring> rings = ScoutFootprint.getCurrent().getRingsAt(local);
        if (rings.isEmpty()) {
            return;
        }
        // One character can hold two orders that land on the same ground (Recon Area where it stops,
        // plus Map Area aimed there); listing the name twice reads as a bug rather than as advice.
        final List<String> names = new ArrayList<>();
        for (ScoutFootprint.Ring ring : rings) {
            if (!names.contains(ring.getActorName())) {
                names.add(ring.getActorName());
            }
        }
        final StringBuilder joined = new StringBuilder();
        for (String name : names) {
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(name);
        }
        ret.addLinebreak();
        ret.add(String.format(
                labels.getString(rings.size() > 1 ? "SCOUT.COVERAGE.OVERLAP" : "SCOUT.COVERAGE"),
                joined.toString()));
    }

    public static GenericoTableModel getProdutoModel(Local hex) {
        GenericoTableModel produtoModel = new GenericoTableModel(
                getProdutoColNames(),
                getProdutosAsArray(hex),
                new Class[]{
                    java.lang.String.class, java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class
                });
        return produtoModel;
    }

    private static String[] getProdutoColNames() {
        //String[] colNames = {"Produto", "Produção", "Estoque", "Total"};
        String[] colNames = {labels.getString("PRODUTO"), labels.getString("PRODUCAO.FINAL"),
            labels.getString("VENDA"),
            labels.getString("PRODUCAO.CLIMA"), labels.getString("PRODUCAO.BASE")
        };
        return (colNames);
    }

    private static Object[][] getProdutosAsArray(Local hex) {
        try {
            int ii = 0;
            Iterator lista = localFacade.getProduction(hex).keySet().iterator();
            Object[][] ret = new Object[localFacade.getProduction(hex).keySet().size()][getProdutoColNames().length];
            while (lista.hasNext()) {
                Produto product = (Produto) lista.next();
                int i = 0;
                ret[ii][i++] = product.getNome();
                ret[ii][i++] = localFacade.getProduction(hex, product, WorldFacadeCounselor.getInstance().getPartida());
                ret[ii][i++] = localFacade.getProductionSell(hex, product, mercado, WorldFacadeCounselor.getInstance().getPartida());
                ret[ii][i++] = localFacade.getProductionClimate(hex, product);
                ret[ii][i++] = localFacade.getProductionNatural(hex, product);
                ii++;
            }
            return (ret);
        } catch (NullPointerException ex) {
            return null;
        }
    }

    public static GenericoTableModel getPresencasModel(Local local) {
        GenericoTableModel presencasModel = new GenericoTableModel(
                getPresencasColNames(),
                getPresencasAsArray(local),
                new Class[]{
                    java.lang.String.class, java.lang.String.class, java.lang.String.class
                });
        return presencasModel;
    }

    private static String[] getPresencasColNames() {
        //String[] colNames = {"Avistado", "Nação", "Tipo"};
        String[] colNames = {labels.getString("AVISTADO"),
            labels.getString("NACAO"), labels.getString("TIPO")
        };
        return (colNames);
    }

    private static Object[][] getPresencasAsArray(Local local) {
        int ii = 0;
        Iterator lista = localFacade.listaPresencas(local).iterator();
        Object[][] ret = new Object[localFacade.listaPresencas(local).size()][getPresencasColNames().length];
        while (lista.hasNext()) {
            Object elem = lista.next();
            if (elem == null) {
                ret[ii][0] = labels.getString("?");
                ret[ii][1] = labels.getString("?");
                ret[ii][2] = labels.getString("OUTRO");
            } else if (elem.getClass().getSimpleName().equals("Personagem")) {
                Personagem personagem = (Personagem) elem;
                int i = 0;
                ret[ii][i++] = personagemFacade.getNome(personagem);
                ret[ii][i++] = personagemFacade.getNacaoNome(personagem);
                ret[ii][i++] = labels.getString("PERSONAGEM");
                ii++;
            } else if (elem.getClass().getSimpleName().equals("Exercito")) {
                Exercito exercito = (Exercito) elem;
                int i = 0;
                ret[ii][i++] = exercitoFacade.getComandanteTitulo(exercito, scenario);
                ret[ii][i++] = exercitoFacade.getNacaoNome(exercito);
                ret[ii][i++] = exercitoFacade.getDescricaoTamanho(exercito);
                ii++;
            } else {
                ret[ii][0] = labels.getString("?");
                ret[ii][1] = labels.getString("?");
                ret[ii][2] = labels.getString("OUTRO");
            }
        }
        return (ret);
    }

    private static String[] getLocalColNames(List<Class> classes) {
        List<String> colNames = new ArrayList<>(30);
        colNames.add(labels.getString("LOCAL"));
        classes.add(Local.class);
        colNames.add(labels.getString("CIDADE"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("TERRENO"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("PRESENCAS"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("CIDADE.DOCAS"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("TAMANHO"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("FORTIFICACOES"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("NACAO"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("CLIMA"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("VENDA.BEST"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("VENDA.BEST"));
        classes.add(java.lang.Integer.class);
        if (hasResourceManagement) {
            for (Produto product : scenario.getProdutos().values()) {
                colNames.add(product.getNome());
                classes.add(java.lang.Integer.class);
            }
        }
        colNames.add(labels.getString("INFORMATION.TITLE"));
        classes.add(java.lang.String.class);

        return (colNames.toArray(new String[0]));
    }

    private static Object[] toArray(Local local) {
        int ii = 0;
        Object[] cArray = new Object[getLocalColNames(new ArrayList<>(30)).length];
        //start data structure definition
        cArray[ii++] = local;
        cArray[ii++] = cidadeFacade.getNome(local);
        cArray[ii++] = localFacade.getTerrenoNome(local);
        cArray[ii++] = localFacade.getPersonagens(local).size();
        cArray[ii++] = localFacade.getDocasNome(local);
        cArray[ii++] = localFacade.getTamanhoNome(local);
        cArray[ii++] = localFacade.getFortificacaoNome(local);
        cArray[ii++] = localFacade.getNacaoNome(local);
        cArray[ii++] = localFacade.getClima(local);
        cArray[ii++] = cidadeFacade.getResourceBestSell(local, mercado, WorldFacadeCounselor.getInstance().getPartida());
        cArray[ii++] = localFacade.getProductionBestSell(local, mercado, WorldFacadeCounselor.getInstance().getPartida());
        if (hasResourceManagement) {
            for (Produto product : scenario.getProdutos().values()) {
                cArray[ii++] = localFacade.getProductionBase(local, product, WorldFacadeCounselor.getInstance().getPartida());
                //cArray[ii++] = localFacade.getProduction(local, product, WorldFacadeCounselor.getInstance().getPartida());
            }
        }
        cArray[ii++] = LocalConverter.getInfoBaseHex(local);
        return cArray;
    }

    private static Object[][] getLocalAsArray(List listaExibir) {
        if (listaExibir.isEmpty()) {
            Object[][] ret = {{"", "", "", false, false, "", "", "", "", "", "", "", "", ""}};
            return (ret);
        } else {
            int ii = 0;
            Object[][] ret = new Object[listaExibir.size()][getLocalColNames(new ArrayList<>(30)).length];
            Iterator lista = listaExibir.iterator();
            while (lista.hasNext()) {
                Local local = (Local) lista.next();
                ret[ii++] = LocalConverter.toArray(local);
            }
            return (ret);
        }
    }

    public static List listaByFiltro(String filtro) {
        List<Local> ret = new ArrayList();
        if (filtro.equalsIgnoreCase("all")) {
            ret.addAll(listFactory.listLocais().values());
        }
        return ret;
    }

    public static GenericoTableModel getLocalModel(List lista) {
        List<Class> classes = new ArrayList<>(30);
        GenericoTableModel cidadeModel = new GenericoTableModel(
                getLocalColNames(classes),
                getLocalAsArray(lista),
                classes.toArray(new Class[0]));
        return cidadeModel;
    }

    public static String getInfoBaseHex(Local local) {
        StringRet ret = new StringRet();
        //"Local : @ 3103 em Planície O Clima é Polar. Winter is here."
        ret.add(String.format(labels.getString("LOCAL.INFO.HEADER"),
                local.getCoordenadas(),
                local.getTerreno().getNome(),
                BaseMsgs.localClima[local.getClima()]));
        ret.addLinebreak();
        getInfoResources(ret, local);
        ret.addLinebreak();
        ret.add(LocalConverter.getInfo(local));
        return ret.getText();
    }

    private static void getInfoResources(StringRet ret, Local local) {
        if (!WorldFacadeCounselor.getInstance().hasResourceManagement()) {
            //no resources
            return;
        }
        if (local.getCoordenadas().equals("1943")) {
            log.debug("AKI!");
        }
        for (Produto product : local.getProducao().keySet()) {
            final int productionNatural = localFacade.getProductionNatural(local, product);
            if (productionNatural <= 0) {
                continue;
            }
            ret.add(product.getNome());
            ret.add(String.format("\t%s\t:%s", SysApoio.getFormatedNumber(productionNatural), labels.getString("LOCAL.RESOURCEINFO.BASE")));
            ret.add(String.format("\t%s\t:%s", SysApoio.getFormatedNumber(localFacade.getProductionClimate(local, product)), labels.getString("LOCAL.RESOURCEINFO.CLIMATE")));
            ret.add(String.format("\t%s\t:%s", SysApoio.getFormatedNumber(localFacade.getProductionBase(local, product, WorldFacadeCounselor.getInstance().getPartida())), labels.getString("LOCAL.RESOURCEINFO.WINTER")));
            ret.add(String.format("\t%s\t:%s", SysApoio.getFormatedNumber(localFacade.getProductionBonusWihtout(local, product, WorldFacadeCounselor.getInstance().getPartida())), labels.getString("LOCAL.RESOURCEINFO.CITYSIZE")));
            ret.add(String.format("\t%s\t:%s", SysApoio.getFormatedNumber(localFacade.getProduction(local, product, WorldFacadeCounselor.getInstance().getPartida())), labels.getString("LOCAL.RESOURCEINFO.POWERS")));
        }
    }
}
