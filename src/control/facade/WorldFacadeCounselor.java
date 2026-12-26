/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control.facade;

import baseLib.BaseModel;
import business.BusinessException;
import business.facade.AcaoFacade;
import business.facade.CenarioFacade;
import business.facade.NacaoFacade;
import control.MapaControler;
import control.services.StartupFinancialProjection;
import java.io.File;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import model.Cenario;
import model.Cidade;
import model.Comando;
import model.Exercito;
import model.Habilidade;
import model.Jogador;
import model.Local;
import model.Mercado;
import model.Nacao;
import model.Ordem;
import model.Partida;
import model.Personagem;
import model.PersonagemOrdem;
import model.VictoryPointsGame;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistence.local.WorldManager;
import persistenceCommons.PersistenceException;
import persistenceCommons.SysApoio;
import persistenceCommons.XmlManager;

/**
 *
 * @author gurgel
 */
public class WorldFacadeCounselor implements Serializable {

    private static final Log log = LogFactory.getLog(WorldFacadeCounselor.class);
    private static WorldFacadeCounselor instance;
    private final CenarioFacade cf = new CenarioFacade();
    private MapaControler mapaControler;
    private final AcaoFacade acaoFacade = new AcaoFacade();
    private final NacaoFacade nacaoFacade = new NacaoFacade();
//    private final Map<Nacao, List<PersonagemOrdem>> mapPersonagemOrdens = new HashMap<Nacao, List<PersonagemOrdem>>();
    private final Map<Nacao, Set<PersonagemOrdem>> mapPersonagemOrdens = new HashMap<>();

    private WorldFacadeCounselor() {
    }

    public static synchronized WorldFacadeCounselor getInstance() {
        if (WorldFacadeCounselor.instance == null) {
            WorldFacadeCounselor.instance = new WorldFacadeCounselor();
        }
        return WorldFacadeCounselor.instance;
    }


    /*
     * Client Only
     */
    public synchronized void doStart(File file) throws BusinessException {
        try {
            WorldManager.getInstance().doStart(file);
            //feed the crash reporter the loaded game/player so crash reports attribute correctly (any context)
            try {
                var partida = WorldManager.getInstance().getPartida();
                if (partida != null) {
                    var jog = partida.getJogadorAtivo();
                    persistenceCommons.CrashReporter.setSession(partida.getId(), jog != null ? jog.getLogin() : "");
                }
            } catch (RuntimeException ignore) {
                //crash-context setup must never break a load
            }
        } catch (PersistenceException ex) {
            throw new BusinessException(ex);
        }
    }

    public void doSaveOrdens(Comando com, File selectedFile) throws BusinessException {
        try {
            XmlManager.getInstance().save(com, selectedFile);
        } catch (PersistenceException | NullPointerException ex) {
            throw new BusinessException(ex);
        }

    }

    public String getCenarioNome() {
        return WorldManager.getInstance().getPartida().getCenario().getNome();
    }

    public int getCenarioArmyMoveMaxPoints() {
        return cf.getArmyMoveMaxPoints(WorldManager.getInstance().getPartida().getCenario());
    }

    public Cenario getCenario() {
        return WorldManager.getInstance().getPartida().getCenario();
    }

    public Jogador getJogadorAtivo() {
        return WorldManager.getInstance().getPartida().getJogadorAtivo();
    }

    public String getJogadorAtivoNome() {
        return WorldManager.getInstance().getPartida().getJogadorAtivo().getNome();
    }

    public String getNacoesJogadorAtivoNome() {
        String ret = "";
        for (Nacao nacao : WorldManager.getInstance().getNacoes().values()) {
            if (WorldManager.getInstance().getPartida().getJogadorAtivo() == nacao.getOwner()) {
                ret += nacao.getNome() + " ";
            }
        }
        return ret;
    }

    public List<Nacao> getNacoesJogadorAtivo() {
        List<Nacao> ret = new ArrayList<>();
        for (Nacao nacao : WorldManager.getInstance().getNacoes().values()) {
            if (WorldManager.getInstance().getPartida().getJogadorAtivo() == nacao.getOwner()) {
                ret.add(nacao);
            }
        }
        return ret;
    }

    public SortedMap<String, Nacao> getNacoes() {
        return WorldManager.getInstance().getNacoes();
    }

    public boolean isJogadorAtivoEliminado(Jogador jogadorAtivo) {
        boolean ret = true;
        for (Nacao nacao : WorldManager.getInstance().getNacoes().values()) {
            if (jogadorAtivo == nacao.getOwner() && nacao.isAtiva()) {
                ret = false;
                break;
            }
        }
        return ret;
    }

    public Partida getPartida() {
        return WorldManager.getInstance().getPartida();
    }

    public String getPartidaNome() {
        return WorldManager.getInstance().getPartida().getNome();
    }

    public Iterator<Personagem> getPersonagens() {
        return WorldManager.getInstance().getPersonagens().values().iterator();
    }

    public Collection<Personagem> getPersonagemAll() {
        return WorldManager.getInstance().getPersonagens().values();
    }

    public Collection<Cidade> getCidades() {
        return WorldManager.getInstance().getCidades().values();
    }

    public Collection<Exercito> getExercitos() {
        return WorldManager.getInstance().getExercitos().values();
    }

    public SortedMap<String, Personagem> listPersonagens() {
        return WorldManager.getInstance().getPersonagens();
    }

    public SortedMap<String, Local> getLocais() {
        return WorldManager.getInstance().getLocais();
    }

    public List<BaseModel> getActors() {
        final int initialCapacity = 25 + WorldManager.getInstance().getPersonagens().size()
                + WorldManager.getInstance().getCidades().size();
        final List<BaseModel> ret = new ArrayList<>(initialCapacity);
        ret.addAll(WorldManager.getInstance().getNacoes().values());
        ret.addAll(WorldManager.getInstance().getCidades().values());
        ret.addAll(WorldManager.getInstance().getPersonagens().values());
        return ret;
    }

    public SortedMap<String, BaseModel> getActorsAll() {
        SortedMap<String, BaseModel> ret = new TreeMap<>();
        for (BaseModel actor : WorldFacadeCounselor.getInstance().getActors()) {
            if (actor.getCodigo() == null) {
                //FIXME: Why cod would be null? Happening in game 88.
                continue;
            }
            ret.put(actor.getCodigo(), actor);
        }
//        ret.putAll(WorldManager.getInstance().getNacoes());
//        ret.putAll(WorldManager.getInstance().getCidades());
//        ret.putAll(WorldManager.getInstance().getPersonagens());
        return ret;
    }

    public SortedMap<String, Ordem> getOrdens() {
        return WorldManager.getInstance().getPartida().getCenario().getOrdens();
    }

    public int getOrdensQt(Personagem personagem) {
        return getCenario().getNumOrdensPers() + personagem.getOrdensExtraQt();
    }

    public int getOrdensQtMax() {
        return getCenario().getNumMaxOrdens();
    }

    public int getTurno() {
        return WorldManager.getInstance().getTurno();
    }

    public int getTurnoMax() {
        return WorldManager.getInstance().getTurnoMax();
    }

    public Ordem getOrdem(String ordemCodigo) {
        return WorldManager.getInstance().getOrdens().get(ordemCodigo);
    }

    public Mercado getMercado() {
        return WorldManager.getInstance().getPartida().getMercado();
    }

    public boolean isGameOver() {
        return WorldManager.getInstance().getPartida().isGameOver();
    }

    public boolean isSpells() {
        return WorldManager.getInstance().getCenario().hasHabilidade(";SLS;");
    }

    public boolean isBattleRoyal() {
        return WorldManager.getInstance().getPartida().isBattleRoyal();
    }

    /** @see model.Partida#isVictoryByCityPoints() */
    public boolean isVictoryByCityPoints() {
        return WorldManager.getInstance().getPartida().isVictoryByCityPoints();
    }

    public boolean isStartupPackages() {
        return WorldManager.getInstance().getPartida().isStartupPackages();
    }

    public boolean isNationPackages() {
        return getTurno() == 0 && WorldManager.getInstance().getPartida().isNationPackages();
    }

    public int getNationPackagesLimit() {
        return WorldManager.getInstance().getPartida().getNationPackagesLimit();
    }

    public boolean hasDiplomat() {
        return cf.hasDiplomat(getCenario());
    }

    public boolean hasRogue() {
        return cf.hasRogue(getCenario());
    }

    public boolean hasWizard() {
        return cf.hasWizard(getCenario());
    }

    public boolean hasCombatCasualtiesTactics() {
        return cf.hasCombatCasualtiesTactics(getCenario());
    }

    public boolean hasResourceManagement() {
        return cf.hasResourceManagement(getCenario());
    }

    public boolean hasOrdensCidade() {
        return cf.hasOrdensCidade(getCenario());
    }

    public boolean hasCapitals() {
        return getCenario().hasHabilidade(";SNC;");
    }

    /**
     * {@code ;SCC;} - a city's size is capped by how close the next big one is. Mirrors PbmJudge
     * {@code PartidaControl.hasHabilidade}: the game OR the scenario carries it, and both the upgrade
     * order and natural loyalty growth read the same gate. Checking the scenario alone would miss it -
     * game 916 carries it on the game.
     */
    public boolean hasCitySizeCap() {
        try {
            final Partida partida = WorldManager.getInstance().getPartida();
            return partida.hasHabilidade(";SCC;") || partida.getCenario().hasHabilidade(";SCC;");
        } catch (NullPointerException ex) {
            return false;
        }
    }

    public SortedMap<String, Habilidade> getHabilidades(String habilidades) {
        SortedMap<String, Habilidade> ret = new TreeMap<>();
        String[] temp = habilidades.trim().split(";");
        for (String cdHab : temp) {
            cdHab = ";" + cdHab.trim() + ";";
            if (!cdHab.equals(";;")) {
                ret.put(cdHab, WorldManager.getInstance().getPackages().get(cdHab));
            }
        }
        return ret;
    }

    public MapaControler getMapaControler() {
        return mapaControler;
    }

    public void setMapaControler(MapaControler mapaControler) {
        this.mapaControler = mapaControler;
    }

    public Map<Nacao, Set<PersonagemOrdem>> getMapPersonagemOrdens() {
        return mapPersonagemOrdens;
    }

    public Set<PersonagemOrdem> getMapPersonagemOrdens(Nacao nation) {
        if (!getMapPersonagemOrdens().containsKey(nation)) {
            getMapPersonagemOrdens().put(nation, new HashSet<>());
        }
        return getMapPersonagemOrdens().get(nation);
    }

    public boolean addNacaoPersonagemOrdens(Nacao nation, PersonagemOrdem order) {
        return getMapPersonagemOrdens(nation).add(order);
    }

    public boolean remNacaoPersonagemOrdens(Nacao nation, PersonagemOrdem order) {
        return getMapPersonagemOrdens(nation).remove(order);
    }

    public int getNacaoOrderCost(Nacao nacao) {
        return forecastCosts(nacao, projection(nacao)).values().stream()
                .mapToInt(Integer::intValue).sum();
    }

    public StartupFinancialProjection projection(Nacao nation) {
        return StartupFinancialProjection.of(getPartida(), nation, getExercitos());
    }

    /** A free order can become chargeable again when a package is removed. Read the actual slots. */
    public Map<PersonagemOrdem, Integer> forecastCosts(Nacao source, StartupFinancialProjection projection) {
        if (!StartupFinancialProjection.enabled(getPartida())) {
            return getOrderCosts(source, getMapPersonagemOrdens(source));
        }
        Set<PersonagemOrdem> slots = new LinkedHashSet<>(source.getAcoes().values());
        source.getPersonagens().stream().filter(p -> p.getNacao() == source)
                .forEach(p -> slots.addAll(p.getAcoes().values()));
        source.getCidades().stream().filter(c -> c.getNacao() == source)
                .forEach(c -> slots.addAll(c.getAcoes().values()));
        var costs = priceSlots(projection, slots);
        costs.values().removeIf(cost -> cost <= 0);
        return costs;
    }

    /** Rebuild reservations on every edit or reload. The first recruitment pays for a new army. */
    public Map<PersonagemOrdem, Integer> getOrderCosts(Nacao nation, Set<PersonagemOrdem> orders) {

        // Saved and reloaded orders keep the slot in the actor's map, not in the order itself.
        Set<PersonagemOrdem> ordered = new LinkedHashSet<>();
        if (orders.size() > 1) {
            for (Personagem pc : nation.getPersonagens()) {
                for (PersonagemOrdem order : pc.getAcoes().values()) {
                    if (orders.contains(order)) ordered.add(order);
                }
            }
        }
        // Imports can reach the finance controller before the actor's slot is updated.
        ordered.addAll(orders);
        return priceSlots(projection(nation), ordered);
    }

    private Map<PersonagemOrdem, Integer> priceSlots(StartupFinancialProjection preview, Set<PersonagemOrdem> ordered) {
        Set<Personagem> newArmies = new HashSet<>();
        Map<PersonagemOrdem, Integer> costs = new LinkedHashMap<>();
        for (PersonagemOrdem order : ordered) {
            costs.put(order, preview.startupCost(order, quote(order, preview.nation(), newArmies)));
        }
        return costs;
    }

    /**
     * The nation whose saved orders commit the most gold this turn, among the ones the active player
     * actually owns; null when they own none.
     * <p>
     * Ownership is tested by OWNER identity, like the Team Actions filter - {@code Jogador.isNacao}
     * leaks once allies' turn files merge into the shared world through team-order autoload, which is
     * precisely how the status-bar cost label came to name an ally's nation instead of the player's.
     * With one nation this is simply that nation; with several, the costliest is the one at risk of
     * overspending.
     */
    public Nacao getNacaoTopOrderCost() {
        Nacao ret = null;
        int top = 0;
        for (Nacao mine : getNacoesJogadorAtivo()) {
            final int cost = getNacaoOrderCost(mine);
            if (ret == null || cost > top) {
                ret = mine;
                top = cost;
            }
        }
        return ret;
    }

    public int getOrderCost(PersonagemOrdem po, Nacao nacao) {
        // Standalone quotes also keep zero-price troops that require a new army in the saved set.
        if (po == null) return 0;
        var preview = projection(nacao);
        return preview.startupCost(po, quote(po, preview.nation(), null));
    }

    private int quote(PersonagemOrdem order, Nacao nation, Set<Personagem> newArmies) {
        if (order == null || order.getOrdem() == null) return 0;
        if ("946".equals(order.getOrdem().getCodigo()) && !getNacoes().isEmpty()) {
            if (order.getParametrosId() == null || order.getParametrosId().size() < 2) return 0;
            int recipient = SysApoio.parseInt(order.getParametrosId().get(0));
            if (getNacoes().values().stream().noneMatch(n -> n.isAtiva()
                    && SysApoio.parseInt(n.getCodigo()) == recipient)) return 0;
        }
        return acaoFacade.forecastCost(order, nation, getCenario(), getMercado(), getPartida(), newArmies);
    }

    /** Price the changed slot independently of the order in which UI observers receive the edit. */
    public int getDisplayedOrderCost(PersonagemOrdem order, Nacao nation) {
        if (isRecruitment(order) && nation != null) {
            for (Personagem pc : nation.getPersonagens()) {
                if (!java.util.Objects.equals(pc.getNome(), order.getNome())) continue;
                Nacao projected = projection(nation).nation();
                Set<Personagem> reserved = new HashSet<>();
                for (PersonagemOrdem slot : pc.getAcoes().values()) {
                    if (slot == order) break;
                    if (isRecruitment(slot)) quote(slot, projected, reserved);
                }
                return quote(order, projected, reserved);
            }
        }
        return getOrderCost(order, nation);
    }

    private static boolean isRecruitment(PersonagemOrdem order) {
        if (order == null || order.getOrdem() == null) return false;
        String code = order.getOrdem().getCodigo();
        return "411".equals(code) || "413".equals(code);
    }

    public Nacao getNacao(String idNacao) {
        return WorldManager.getInstance().getNacao(idNacao);
    }

    public Nacao getNacaoNeutra() {
        for (Nacao nation : WorldManager.getInstance().getNacoes().values()) {
            if (nacaoFacade.isNacaoBarbarian(nation)) {
                return nation;
            }
        }
        //FIXME: vai dar m...
        return null;
    }

    public VictoryPointsGame getVictoryPoints() {
        return WorldManager.getInstance().getVictoryPoints();
    }

}
