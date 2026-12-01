/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control.services;

import baseLib.GenericoComboBoxModel;
import baseLib.GenericoTableModel;
import business.facade.CidadeFacade;
import business.facade.ExercitoFacade;
import business.facade.JogadorFacade;
import business.facade.LocalFacade;
import business.facade.NacaoFacade;
import business.facade.OrdemFacade;
import business.facade.PersonagemFacade;
import control.facade.WorldFacadeCounselor;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import javax.swing.ComboBoxModel;
import model.ActorAction;
import model.Cidade;
import model.Exercito;
import model.Jogador;
import model.Local;
import model.Mercado;
import model.Nacao;
import model.Personagem;
import model.Produto;
import msgs.BaseMsgs;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistence.local.ListFactory;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;
import persistenceCommons.SysApoio;
import utils.OpenSlotCounter;
import utils.StringRet;

/**
 *
 * @author Gurgel
 */
public class CidadeConverter implements Serializable {

    private static final Log log = LogFactory.getLog(CidadeConverter.class);
    private static final CidadeFacade cidadeFacade = new CidadeFacade();
    private static final LocalFacade localFacade = new LocalFacade();
    private static final OrdemFacade ordemFacade = new OrdemFacade();
    private static final NacaoFacade nacaoFacade = new NacaoFacade();
    private static final ExercitoFacade exercitoFacade = new ExercitoFacade();
    private static final PersonagemFacade personagemFacade = new PersonagemFacade();
    private static final JogadorFacade jogadorFacade = new JogadorFacade();
    private static final ListFactory listFactory = new ListFactory();
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();

    public static GenericoTableModel getCidadeModel(List lista) {
        List<Class> classes = new ArrayList<>(30);
        GenericoTableModel cidadeModel = new GenericoTableModel(
                getCidadeColNames(classes),
                getCidadesAsArray(lista),
                classes.toArray(new Class[0]));
        return cidadeModel;
    }

    private static String[] getCidadeColNames(List<Class> classes) {
        List<String> colNames = new ArrayList<>(30);
        colNames.add(labels.getString("NOME"));
        classes.add(java.lang.String.class);
        if (WorldFacadeCounselor.getInstance().hasOrdensCidade()) {
            colNames.add(labels.getString("OPEN.SLOTS"));
            classes.add(OpenSlotCounter.class);
        }
        colNames.add(labels.getString("TAMANHO"));
        classes.add(CitySizeCap.class);
        colNames.add(labels.getString("LOCAL"));
        classes.add(Local.class);
        colNames.add(labels.getString("THREAT.COLUMN"));
        classes.add(CityThreat.class);
        colNames.add(labels.getString("IMPOSTOS"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("ZONA.ECONOMICA"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("CUSTO.MANUTENCAO"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("LEALDADE"));
        classes.add(CityLoyalty.class);
        colNames.add(labels.getString("LEALDADE.VARIACAO"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("PRESENCAS"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("RACA"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("CIDADE.DOCAS"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("FORTIFICACOES"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("CIDADE.DEFESA"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("COMIDA.GIVEN"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("OCULTO"));
        classes.add(java.lang.String.class);
        if (WorldFacadeCounselor.getInstance().hasCapitals()) {
            colNames.add(labels.getString("CIDADE.CAPITAL"));
            classes.add(java.lang.String.class);
        }
        colNames.add(labels.getString("SITIADO"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("PONTOS.DOMINATION"));
        classes.add(java.lang.Integer.class);
        colNames.add(labels.getString("NACAO"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("TERRENO"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("CLIMA"));
        classes.add(java.lang.String.class);
        colNames.add(labels.getString("VENDA.BEST"));
        classes.add(java.lang.Integer.class);
        if (WorldFacadeCounselor.getInstance().hasResourceManagement()) {
            for (Produto produto : getResourceList()) {
                colNames.add(produto.getNome());
                classes.add(java.lang.Integer.class);
            }
        }

//        String[] colNames = {
//            labels.getString("IMPOSTOS"), labels.getString("ZONA.ECONOMICA"),
//            labels.getString("LEALDADE"), labels.getString("LEALDADE.VARIACAO"),
//            labels.getString("PRESENCAS"),
//            labels.getString("RACA"), labels.getString("CIDADE.DOCAS"),
//            labels.getString("FORTIFICACOES"),
//            labels.getString("CIDADE.DEFESA"),
//            labels.getString("OCULTO"), labels.getString("CIDADE.CAPITAL"), labels.getString("SITIADO"),
//            labels.getString("NACAO"),
//            labels.getString("TERRENO"), labels.getString("CLIMA")
//        };
        return (colNames.toArray(new String[0]));
    }

    private static Object[] toArray(Cidade cidade, SortedMap<String, Local> locais) {
        final Mercado mercado = WorldFacadeCounselor.getInstance().getMercado();
        final Local local = cidadeFacade.getLocal(cidade);
        final int presencasQt = localFacade.getPersonagens(local).size();
        int ii = 0;
        Object[] cArray = new Object[getCidadeColNames(new ArrayList<>(30)).length];
        cArray[ii++] = cidadeFacade.getNome(cidade);
        if (WorldFacadeCounselor.getInstance().hasOrdensCidade()) {
            //default to can receive orders
            final OpenSlotCounter openSlot = new OpenSlotCounter(ordemFacade.getOrdensOpenSlots(cidade));
            if (jogadorFacade.isMine(cidade, WorldFacadeCounselor.getInstance().getJogadorAtivo())
                    && cidadeFacade.isAtivo(cidade)) {
                //can receive orders
                openSlot.setStatus(ActorAction.STATUS_BLANK);
            } else {
                //can receive orders, but not from active player (enemy/team mate)
                openSlot.setStatus(ActorAction.STATUS_READONLY);
            }

            cArray[ii++] = openSlot;
        }
        cArray[ii++] = buildCitySizeCap(cidade, locais);
        cArray[ii++] = local;
        cArray[ii++] = buildCityThreat(cidade);

        cArray[ii++] = cidadeFacade.getArrecadacaoImpostos(cidade);
        cArray[ii++] = cidadeFacade.getProducao(cidade, WorldFacadeCounselor.getInstance().getCenario().getMoney(), WorldFacadeCounselor.getInstance().getPartida());
        cArray[ii++] = cidadeFacade.getUpkeepMoney(cidade, WorldFacadeCounselor.getInstance().getCenario());
        cArray[ii++] = buildCityLoyalty(cidade, presencasQt);
        cArray[ii++] = cidadeFacade.getLealdadeDelta(cidade);
        cArray[ii++] = presencasQt;
        cArray[ii++] = cidadeFacade.getRacaNome(cidade);
        cArray[ii++] = cidadeFacade.getDocasNome(cidade);
        cArray[ii++] = cidadeFacade.getFortificacaoNome(cidade);
        cArray[ii++] = cidadeFacade.getDefesa(cidade);
        cArray[ii++] = cidadeFacade.getFoodGiven(cidade);
        cArray[ii++] = cidadeFacade.getOculto(cidade);
        if (WorldFacadeCounselor.getInstance().hasCapitals()) {
            cArray[ii++] = cidadeFacade.getCapital(cidade);
        }
        cArray[ii++] = cidadeFacade.getSitiado(cidade);
        cArray[ii++] = cidadeFacade.getPointsDomination(cidade);
        cArray[ii++] = cidadeFacade.getNacaoNome(cidade);
        cArray[ii++] = localFacade.getTerrenoNome(local);
        cArray[ii++] = localFacade.getClima(local);
        cArray[ii++] = cidadeFacade.getResourceBestSell(cidade, mercado, WorldFacadeCounselor.getInstance().getPartida());
        if (WorldFacadeCounselor.getInstance().hasResourceManagement()) {
            for (Produto produto : getResourceList()) {
                int estoque = cidadeFacade.getEstoque(cidade, produto);
                estoque += cidadeFacade.getProducao(cidade, produto, WorldFacadeCounselor.getInstance().getPartida());
                cArray[ii++] = estoque;
            }
        }
        return cArray;
    }

    /**
     * A city's loyalty + reduction threshold, shared by the table cell (coloring) and the cities-tab
     * decay-risk filters. Presence is the fog-limited count of visible characters on the city's hex.
     */
    public static CityLoyalty getCityLoyalty(Cidade cidade) {
        return buildCityLoyalty(cidade, localFacade.getPersonagens(cidadeFacade.getLocal(cidade)).size());
    }

    /**
     * Builds the loyalty cell with its size-reduction threshold pre-computed (via the shared
     * {@code CidadeFacade} rule), so the renderer can flag at-risk cities. Capitals never flip and
     * loyalty &lt;= 0 (unknown, e.g. enemy cities) is not flagged. Presence is fog-limited on the client.
     */
    private static CityLoyalty buildCityLoyalty(Cidade cidade, int presencasQt) {
        final int loyalty = cidadeFacade.getLealdade(cidade);
        final int threshold = cidadeFacade.getLoyaltyReductionThreshold(cidade, presencasQt > 0);
        final boolean eligible = loyalty > 0 && !cidadeFacade.isCapital(cidade);
        return new CityLoyalty(loyalty, threshold, eligible);
    }

    private static Object[][] getCidadesAsArray(List listaExibir) {
        if (listaExibir.isEmpty()) {
            //all strings: the two booleans used to land on the Local and Threat columns, which
            //render a value they do not understand as the literal text "false"
            Object[][] ret = {{"", "", "", "", "", "", "", "", "", "", "", "", "", ""}};
            return (ret);
        } else {
            int ii = 0;
            //resolved once per table build rather than per row - the map itself is cheap (the loaded
            //world's own map), the per-city radius-3 neighbour walk is not.
            final SortedMap<String, Local> locais = sizeCapLocais();
            Object[][] ret = new Object[listaExibir.size()][getCidadeColNames(new ArrayList<>(30)).length];
            Iterator lista = listaExibir.iterator();
            while (lista.hasNext()) {
                Cidade cidade = (Cidade) lista.next();
                ret[ii++] = CidadeConverter.toArray(cidade, locais);
            }
            return (ret);
        }
    }

    /**
     * How soon a hostile force could be standing on this city.
     *
     * Goes through {@code ThreatReach.getOrCompute}, so the column and the map layer always read one
     * picture and can never disagree. <b>This is the call that usually builds it</b>: the column is
     * unconditional and {@code TabCidadesGui} builds its model in its constructor, so the first table
     * build after an EGF opens is what pays for the flood - measured at 71ms on a 13-player game with
     * 3,071 hexes and 9 hostile armies, and it is not gated on the map layer's own setting.
     *
     * Own cities only - see {@link CityThreat}.
     */
    private static CityThreat buildCityThreat(Cidade cidade) {
        if (!jogadorFacade.isMine(cidade, WorldFacadeCounselor.getInstance().getJogadorAtivo())) {
            return new CityThreat(0, null);
        }
        try {
            final ThreatReach.Coverage coverage = ThreatReach.getOrCompute(
                    listFactory.listExercitos().values(),
                    WorldFacadeCounselor.getInstance().getJogadorAtivo(),
                    listFactory.listLocais(), WorldFacadeCounselor.getInstance().getPartida(),
                    WorldFacadeCounselor.getInstance().getCenarioArmyMoveMaxPoints());
            final Local hex = cidade.getLocal();
            return new CityThreat(coverage.getSoonest(hex), coverage.getThreats(hex));
        } catch (RuntimeException ex) {
            //one unreadable world must not cost the whole cities table
            log.warn("Threat column skipped for " + cidade.getNome() + ": " + ex);
            return new CityThreat(0, null);
        }
    }

    /**
     * The tooltip behind the Threat cell: who can be here, when, and what had to be assumed.
     *
     * Every assumed force says so by name. The reach of an army nobody has scouted is computed from
     * the fastest troop its owner could field, which is a WORST CASE and not a sighting - a row that
     * did not say so would read as counted intelligence.
     */
    public static String getThreatMessage(CityThreat threat) {
        if (threat == null || !threat.isThreatened()) {
            return null;
        }
        final List<ThreatReach.Threat> forces = soonestPerArmy(threat.getThreats());
        final StringBuilder ret = new StringBuilder("<html>");
        ret.append(String.format(labels.getString("THREAT.TOOLTIP.TITLE"), threat.getTurns()));
        int shown = 0;
        for (ThreatReach.Threat one : forces) {
            if (shown++ >= THREAT_TOOLTIP_MAX) {
                ret.append("<br>").append(String.format(labels.getString("THREAT.TOOLTIP.MORE"),
                        forces.size() - THREAT_TOOLTIP_MAX));
                break;
            }
            ret.append("<br>").append(String.format(labels.getString(one.isAssumed()
                    ? "THREAT.TOOLTIP.ASSUMED" : "THREAT.TOOLTIP.SEEN"),
                    esc(threatArmyLabel(one)), esc(one.getNationName()), one.getTurns(),
                    esc(one.getAssumedTroop())));
        }
        //the absence of a mark is not a promise, and the one place to say so is where the mark is
        ret.append("<br><i>").append(labels.getString("THREAT.TOOLTIP.CAVEAT")).append("</i>");
        return ret.append("</html>").toString();
    }

    private static String threatArmyLabel(ThreatReach.Threat threat) {
        final Exercito army = threat.getArmy();
        String name = threat.getArmyName();
        // Older reports store this Portuguese placeholder as the army name, not a bundle key.
        if (name == null || name.isBlank()
                || ("Desconhecido".equals(name) && army.getComandante() == null)) {
            name = labels.getString("THREAT.TOOLTIP.UNKNOWN_ARMY");
        }
        final Local location = army == null ? null : army.getLocal();
        final String hex = location == null ? null : location.getCoordenadas();
        return hex == null || hex.isBlank() ? name
                : String.format(labels.getString("THREAT.TOOLTIP.ARMY_AT"), name, hex);
    }

    /**
     * One line per ARMY, carrying its soonest arrival.
     *
     * {@code ThreatReach} records a finding per FLOOD, and one army is flooded more than once in two
     * ordinary cases: an unscouted one whose owner's roster leaves two or three non-dominated troop
     * types, and a visible one holding both land troops and ships. Printed raw, a single stack became
     * two lines with different turn counts - a player counting lines would read two forces converging
     * on his city - and the six-line cap filled up with copies while the "and N more" count counted
     * floods rather than armies.
     */
    private static List<ThreatReach.Threat> soonestPerArmy(List<ThreatReach.Threat> raw) {
        final Map<Exercito, ThreatReach.Threat> byArmy = new LinkedHashMap<>();
        for (ThreatReach.Threat one : raw) {
            final ThreatReach.Threat seen = byArmy.get(one.getArmy());
            if (seen == null || one.getTurns() < seen.getTurns()) {
                byArmy.put(one.getArmy(), one);
            }
        }
        return new ArrayList<>(byArmy.values());
    }

    /**
     * Swing renders these tooltips as HTML and a nation name is whatever a player typed at signup, so
     * "Dagger &amp; Crown" would lose everything after the ampersand and a name holding a {@code <}
     * would swallow the rest of the tooltip.
     */
    private static String esc(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static final int THREAT_TOOLTIP_MAX = 6;

    /** The hex map the {@code ;SCC;} proximity rule walks, or null when the rule is off for this game. */
    private static SortedMap<String, Local> sizeCapLocais() {
        if (!WorldFacadeCounselor.getInstance().hasCitySizeCap()) {
            return null;
        }
        return listFactory.listLocais();
    }

    /**
     * The city-size cell: the size name the column has always shown, plus the hex of the neighbour
     * capping its growth when {@code ;SCC;} is on and the city is the active player's own.
     *
     * Own cities only - the rule reads nation flags ({@code ;PKW;}, {@code ;PIC;}) that the EGF
     * carries only for the nations the player owns, so on a foreign city it would answer with the
     * exemptions missing. See {@link CitySizeCap}.
     */
    private static CitySizeCap buildCitySizeCap(Cidade cidade, SortedMap<String, Local> locais) {
        final String sizeName = cidadeFacade.getTamanhoNome(cidade);
        final int size = cidade.getTamanho();
        if (locais == null
                || !jogadorFacade.isMine(cidade, WorldFacadeCounselor.getInstance().getJogadorAtivo())) {
            return new CitySizeCap(size, sizeName, null);
        }
        return new CitySizeCap(size, sizeName, cidadeFacade.isCheckCitySizeCapToUpgrade(cidade, locais));
    }

    /**
     * Why this city cannot grow, naming the blocking city and its hex - the same two facts the Judge
     * puts in the turn result, minus the range in hexes, which {@code ;PIC;} changes per nation.
     * Single formatting site, shared by the table tooltip and the city detail pane.
     */
    public static String getSizeCapMessage(CitySizeCap cap) {
        if (cap == null || !cap.isBlocked()) {
            return null;
        }
        final Local blocker = cap.getBlocker();
        final Cidade blockerCity = blocker.getCidade();
        return String.format(labels.getString("CIDADE.SIZECAP.BLOCKED"),
                cidadeFacade.getTamanhoNome(cap.getSize() + 1),
                blockerCity == null ? labels.getString("?") : cidadeFacade.getNome(blockerCity),
                LocalFacade.getCoordenadas(blocker));
    }

    public static GenericoTableModel getPresencasModel(Cidade cidade) {
        GenericoTableModel presencasModel = new GenericoTableModel(
                getPresencasColNames(),
                getPresencasAsArray(cidade),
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

    private static Object[][] getPresencasAsArray(Cidade cidade) {
        int ii = 0;
        Iterator lista = cidadeFacade.listaPresencas(cidade).iterator();
        Object[][] ret = new Object[cidadeFacade.listaPresencas(cidade).size()][getPresencasColNames().length];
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
                ret[ii][i++] = exercitoFacade.getComandanteTitulo(exercito, WorldFacadeCounselor.getInstance().getCenario());
                ret[ii][i++] = exercitoFacade.getNacaoNome(exercito);
                ret[ii][i++] = exercitoFacade.getDescricaoTamanho(exercito);
                ii++;
            } else {
                ret[ii][0] = labels.getString("?");
                ret[ii][1] = labels.getString("?");
                ret[ii][2] = labels.getString("OUTRO");
            }
        }
//        if (ii == 0) {
//            ret = new Object[1][getPresencasColNames().length];
//            int i = 0;
//            ret[ii][i++] = "-";
//            ret[ii][i++] = "-";
//            ret[ii][i++] = "-";
//            ii++;
//        }
        return (ret);
    }

    public static GenericoTableModel getProdutoModel(Cidade cidade) {
        GenericoTableModel produtoModel = new GenericoTableModel(
                getProdutoColNames(),
                getProdutosAsArray(cidade),
                new Class[]{
                    java.lang.String.class, java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class, java.lang.Integer.class
                });
        return produtoModel;
    }

    private static String[] getProdutoColNames() {
        //String[] colNames = {"Produto", "Produção", "Estoque", "Total"};
        String[] colNames = {labels.getString("PRODUTO"), labels.getString("TOTAL"),
            labels.getString("PRODUCAO"),
            labels.getString("ESTOQUE"), labels.getString("VENDA")
        };
        return (colNames);
    }

    private static Object[][] getProdutosAsArray(Cidade cidade) {
        try {
            int ii = 0;
            Iterator lista = cidadeFacade.getEstoques(cidade).keySet().iterator();
            Object[][] ret = new Object[cidade.getEstoques().keySet().size()][getProdutoColNames().length];
            while (lista.hasNext()) {
                Produto produto = (Produto) lista.next();
                int i = 0;
                final int estoque = cidadeFacade.getEstoque(cidade, produto);
                final int producao = cidadeFacade.getProducao(cidade, produto, WorldFacadeCounselor.getInstance().getPartida());
                final Mercado mercado = WorldFacadeCounselor.getInstance().getMercado();
                ret[ii][i++] = produto.getNome();
                ret[ii][i++] = estoque + producao;
                ret[ii][i++] = producao;
                ret[ii][i++] = estoque;
                ret[ii][i++] = cidadeFacade.getResourceSell(cidade, produto, mercado, WorldFacadeCounselor.getInstance().getPartida());
                ii++;
                //PENDING adicionar o clima
            }
            return (ret);

        } catch (NullPointerException ex) {
            return null;
        }
    }

    public static List<Cidade> listaByNacao(Nacao filtro) {
        List<Cidade> ret = new ArrayList();
        for (Cidade cidade : listFactory.listCidades().values()) {
            if (filtro == null) {
                ret.add(cidade);
            } else if (filtro == cidadeFacade.getNacao(cidade)) {
                ret.add(cidade);
            }
        }
        return ret;
    }

    public static List listaByFiltro(String filtro) {
        final Jogador jAtivo = WorldFacadeCounselor.getInstance().getJogadorAtivo();
        List<Cidade> ret = new ArrayList();
        if (filtro.equalsIgnoreCase("all")) {
            ret.addAll(listFactory.listCidades().values());
        } else if (filtro.equalsIgnoreCase("own") && jAtivo != null) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (jAtivo.isNacao(cidadeFacade.getNacao(cidade))) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("bigcitymy") && jAtivo != null) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (jAtivo.isNacao(cidadeFacade.getNacao(cidade)) && cidadeFacade.isBigCity(cidade)) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("bigcityall")) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (cidadeFacade.isBigCity(cidade)) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("team") && jAtivo != null) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (jAtivo.isJogadorAliado(cidadeFacade.getNacao(cidade)) || jAtivo.isNacao(cidadeFacade.getNacao(cidade))) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("allies") && jAtivo != null) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (jAtivo.isJogadorAliado(cidadeFacade.getNacao(cidade)) && !jAtivo.isNacao(cidadeFacade.getNacao(cidade))) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("enemies") && jAtivo != null) {
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (!jAtivo.isJogadorAliado(cidadeFacade.getNacao(cidade)) && !jAtivo.isNacao(cidadeFacade.getNacao(cidade))) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("decayred")) {
            //cities at imminent risk of a loyalty-driven size reduction (red loyalty)
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (getCityLoyalty(cidade).isImminentDecay()) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("sizecap")) {
            //own cities whose growth is capped by a neighbouring big city (;SCC;)
            final SortedMap<String, Local> locais = sizeCapLocais();
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (buildCitySizeCap(cidade, locais).isBlocked()) {
                    ret.add(cidade);
                }
            }
        } else if (filtro.equalsIgnoreCase("decayamber")) {
            //cities at some risk of a loyalty-driven size reduction (amber loyalty)
            for (Cidade cidade : listFactory.listCidades().values()) {
                if (getCityLoyalty(cidade).isAtDecayRisk()) {
                    ret.add(cidade);
                }
            }
        }
        return ret;
    }

    public static List listaProdutoByCidade(Cidade cidade) {
        List ret = new ArrayList();
        ret.add(labels.getString("Estoques") + ":");
        for (Integer valor : cidade.getEstoques().values()) {
            ret.add(valor);
        }
        return ret;
    }

    /**
     *
     * @param tipo 0=todos, 1=nacao, 2=outras nacoes
     * @param nacao
     * @return
     */
    public static ComboBoxModel getCidadeComboModel(int tipo, Nacao nacao) {
        Cidade[] items = null;
        switch (tipo) {
            case 0: //all
                items = listaCidadesAll();
                break;
            case 1: //all from one nation
                items = listaCidadesNacao(nacao);
                break;
            case 2: //Big Cities from one nation
                final List bigCities = CidadeConverter.listaByFiltro("bigcitymy");
                items = (Cidade[]) bigCities.toArray(new Cidade[0]);
                break;
            default:
                break;
        }
        GenericoComboBoxModel model = new GenericoComboBoxModel(items);
        return model;

    }

    private static Cidade[] listaCidadesNacao(Nacao nacao) {
        List ret = new ArrayList();
        ret.addAll(nacao.getCidades());
        return (Cidade[]) ret.toArray(new Cidade[0]);
    }

    private static Cidade[] listaCidadesNaoNacao(Nacao nacao) {
        List ret = new ArrayList();
        ret.addAll(listFactory.listCidades().values());
        ret.removeAll(nacao.getCidades());
        return (Cidade[]) ret.toArray(new Cidade[0]);
    }

    private static Cidade[] listaCidadesAll() {
        List ret = new ArrayList();
        ret.addAll(listFactory.listCidades().values());
        return (Cidade[]) ret.toArray(new Cidade[0]);
    }

    public static List<String> getInfo(Cidade cidade) {
        return getInfo(cidade, WorldFacadeCounselor.getInstance().getJogadorAtivo().getNacoes().values());
    }

    private static List<String> getInfo(Cidade cidade, Collection<Nacao> nations) {
        StringRet ret = new StringRet();
        if (cidade == null) {
            return ret.getList();
        }
        ret = getInfoDetailed(cidade);
        for (Nacao nation : nations) {
            final Nacao targetNation = cidadeFacade.getNacao(cidade);
            if (targetNation == null || targetNation == nation) {
                continue;
            }
            //print diplomacy
            ret.addTab(String.format("%s: %s", nation.getNome(), nacaoFacade.getRelacionamento(nation, targetNation)));
            //print if inactive
            if (!nacaoFacade.isAtiva(targetNation)) {
                ret.addTab(String.format("%s: %s", nation.getNome(), labels.getString("INATIVA")));
            }
        }
        return ret.getList();
    }

    private static StringRet getInfoDetailed(Cidade cidade) {
        StringRet ret = new StringRet();
        ret.add(String.format(labels.getString("CIDADE.CAPITAL.DA.NACAO"),
                cidade.getComboDisplay(),
                SysApoio.iif(cidade.isCapital(), labels.getString("(CAPITAL)"), ""),
                nacaoFacade.getNome(cidade.getNacao())));
        ret.addTab(String.format("%s: %s", labels.getString("TAMANHO"), BaseMsgs.cidadeTamanho[cidade.getTamanho()]));
        //a tooltip on the size column is easy to miss, so the cap is spelled out here too
        final String sizeCap = getSizeCapMessage(buildCitySizeCap(cidade, sizeCapLocais()));
        if (sizeCap != null) {
            ret.addTab(sizeCap);
        }
        ret.addTab(String.format("%s: %s", labels.getString("FORTIFICACOES"), BaseMsgs.cidadeFortificacao[cidade.getFortificacao()]));
        if (cidade.getLealdade() > 0) {
            ret.addTab(String.format("%s: %s (%s)",
                    labels.getString("LEALDADE"),
                    cidade.getLealdade(),
                    cidade.getLealdade() - cidade.getLealdadeAnterior()));
        } else {
            ret.addTab(String.format("%s: %s", labels.getString("LEALDADE"), "?"));
        }
        final String cityDefense;
        if (cidade.getLealdade() > 0) {
            cityDefense = SysApoio.getFormatedNumber(cidadeFacade.getDefesa(cidade));
        } else {
            String cityDefenseLow = SysApoio.getFormatedNumber(cidadeFacade.getDefesa(cidade.getTamanho(), cidade.getFortificacao(), 1));
            String cityDefenseHigh = SysApoio.getFormatedNumber(cidadeFacade.getDefesa(cidade.getTamanho(), cidade.getFortificacao(), 100));
            cityDefense = String.format("%s - %s", cityDefenseLow, cityDefenseHigh);
        }
        ret.addTab(String.format("%s: %s", labels.getString("CIDADE.DEFESA"), cityDefense));
        ret.addTab(String.format("%s: %s", labels.getString("RACA"), cidadeFacade.getRacaNome(cidade)));
        ret.addTab(String.format("%s: %s", labels.getString("CIDADE.DOCAS"), BaseMsgs.cidadeDocas[cidade.getDocas()]));
        ret.addTab(String.format("%s: %s", labels.getString("OCULTO"), cidadeFacade.getOculto(cidade)));
        ret.addTab(String.format("%s: %s", labels.getString("SITIADO"), cidadeFacade.getSitiado(cidade)));
        getInfoResources(ret, cidade);
        return ret;
    }

    private static void getInfoResources(StringRet ret, Cidade cidade) {
        if (!WorldFacadeCounselor.getInstance().hasResourceManagement()) {
            //no resources
            return;
        }
        ret.add(String.format("%s %s %s %s %s", (Object[]) getProdutoColNames()));
        Object[][] resources = getProdutosAsArray(cidade);
        int qtRes = 0;
        for (Object[] resource : resources) {
            if ((Integer) resource[4] <= 0) {
                continue;
            }
            Object[] resLabels = new String[5];
            int ii = 0;
            resLabels[ii] = (String) resource[ii++];
            resLabels[ii] = SysApoio.getFormatedNumber((int) resource[ii++]);
            resLabels[ii] = SysApoio.getFormatedNumber((int) resource[ii++]);
            resLabels[ii] = SysApoio.getFormatedNumber((int) resource[ii++]);
            resLabels[ii] = SysApoio.getFormatedNumber((int) resource[ii++]);
            ret.addTab(String.format("%s: %s %s %s %s", resLabels));
            qtRes++;
        }
        if (qtRes == 0) {
            ret.add(String.format(labels.getString("NENHUM")));
        }
    }

    private static List<Produto> getResourceList() {
        List<Produto> list = new ArrayList<>();
        list.addAll(WorldFacadeCounselor.getInstance().getCenario().getProdutos().values());
        list.remove(WorldFacadeCounselor.getInstance().getCenario().getMoney());
        return list;
    }

    public static String getResultados(Cidade cidade) {
        final String info = LocalConverter.getInfo(cidadeFacade.getLocal(cidade));
//        if (!WorldFacadeCounselor.getInstance().hasOrdensCidade()) {
//            return info;
//        } else {
        return ordemFacade.getResultado(cidade) + "\n\n" + info;
//        }
    }
}
