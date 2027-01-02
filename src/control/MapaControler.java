/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package control;

import baseLib.GenericoComboObject;
import business.ArmyPath;
import business.MapaManager;
import business.MovimentoExercito;
import business.MovimentoPersonagem;
import business.facade.ExercitoFacade;
import business.facade.LocalFacade;
import persistence.local.ListFactory;
import control.facade.WorldFacadeCounselor;
import control.services.ThreatReach;
import control.services.LocalConverter;
import control.support.ControlBase;
import control.support.DispatchManager;
import gui.MainMapaGui;
import gui.accessories.DialogHexView;
import gui.components.DialogTextArea;
import business.converter.ColorFactory;
import gui.services.ComponentFactory;
import gui.services.HexRangeOutline;
import gui.services.IPopupTabGui;
import gui.services.ScaledMapIcon;
import gui.services.MoveConvergence;
import gui.services.ScoutFootprint;
import java.awt.Color;
import java.awt.Point;
import java.awt.Shape;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import model.Cenario;
import model.Exercito;
import model.Jogador;
import model.Local;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;
import radialMenu.RadialActions;
import radialMenu.RadialMenu;
import radialMenu.mapmenu.MapMenuManager;
import radialMenu.worldBuilder.WorldBuilderMenuManager;
import radialMenu.worldBuilder.WorldBuilderRadialActions;

/**
 *
 * @author gurgel
 */
public class MapaControler extends ControlBase implements Serializable, ItemListener, MouseListener {

    private static final Log log = LogFactory.getLog(MapaControler.class);
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();
    private final LocalFacade localFacade = new LocalFacade();
    private ExercitoFacade exercitoFacade = null;
    private MapaManager mapaManager; //tem que criar depois para incluir o form
    private ListFactory listFactory = null;
    private MainMapaGui tabGui;
    private DialogTextArea hexInfo;
    private Local localAtual;
    // One-shot "pick a city on the map" callback (armed by CidadeAlvoPicker). Last-wins; cleared after
    // the next left-click consumes it, so a stale picker never keeps intercepting map clicks.
    private Consumer<Local> cityPickCallback;
    private final List<JTable> tables = new ArrayList<>();
    // Hex-range border for the active order parameter, cached on (origem, range) - see showRangeOutline.
    // ComponentFactory passes 9999 for the unbounded Coordenada* controls; that draws nothing.
    private static final int RANGE_UNBOUNDED = 999;
    /** properties.config ColorHexRange default - white, what the feature shipped with. */
    public static final String RANGE_COLOR_DEFAULT_HEX = "FFFFFF";
    private Object rangeOutlineOwner; // the picker that put the border up; identity, see clearRangeOutline
    private Local rangeOutlineOrigem;
    private int rangeOutlineRange;
    private Shape rangeOutlineShape;
    private model.Nacao cityDevelopmentNation;
    private boolean cityDevelopmentPreview;
    private RadialMenu rmActive;
    private MapMenuManager mapMenuManager;
    private DialogHexView hexView;
    private Jogador jogadorAtivo;
    private long interactionRevision;
    private Object previewPicker;
    public long getInteractionRevision() { return interactionRevision; }

    public MapaControler(JPanel form) {
        initialize(form);
    }

    public final void initialize(JPanel form) {
        this.jogadorAtivo = WorldFacadeCounselor.getInstance().getPartida().getJogadorAtivo();
        listFactory = new ListFactory();
        cityDevelopmentNation = null;
        cityDevelopmentPreview = false;
        control.services.CityDevelopment.setCurrent(null);
        if (getTabGui() != null) getTabGui().setCityDevelopment(null);
        clearRangeOutline(); // reused across EGF loads (MainResultWindowGui), so drop the previous world's border
        if (getTabGui() != null) {
            getTabGui().setDistanceRings(List.of());
        }
        // Same reason, and it matters more here: a cached Ring holds Locals, and one Local reaches the
        // whole previous World graph. Leaving it set would pin that graph for every turn opened in one
        // window - the heap problem DispatchManager already guards against with weak receivers.
        ScoutFootprint.setCurrent(null);
        MoveConvergence.setCurrent(null);
        ThreatReach.setCurrent(null);
        threatBands = null;
        threatBandsFor = null;
        exercitoFacade = new ExercitoFacade();
        final Cenario cenario = WorldFacadeCounselor.getInstance().getCenario();
        mapaManager = new MapaManager(cenario, form);
        mapaManager.setTerrainStyle(new gui.services.A1TerrainStyle());
        mapaManager.setLocais(listFactory.listLocais());
        registerDispatchManagerForMsg(DispatchManager.LOCAL_MAP_REDRAW_TAG);
        registerDispatchManagerForMsg(DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES);
        registerDispatchManagerForMsg(DispatchManager.LOCAL_MAP_REDRAW);
        registerDispatchManagerForMsg(DispatchManager.LOCAL_RANGE_CLICK);
        registerDispatchManagerForMsg(DispatchManager.ACTIONS_MAP_REDRAW);
        registerDispatchManagerForMsg(DispatchManager.GUI_STATUS_PERSIST);
        //inicialize locais
        WorldBuilderMenuManager.getInstance().doCanvasReset(mapaManager.getMapMaxSize(listFactory.listLocais().values()));
        WorldBuilderMenuManager.getInstance().setLocais(listFactory.listLocais());
        WorldBuilderMenuManager.getInstance().setNacoes(listFactory.listNacoes());
        WorldBuilderMenuManager.getInstance().setTerrenos(cenario.getTerrenos());
        mapMenuManager = new MapMenuManager();
        mapMenuManager.doCanvasReset(mapaManager.getMapMaxSize(listFactory.listLocais().values()));
        mapMenuManager.setLocais(listFactory.listLocais());
        mapMenuManager.setNacoes(listFactory.listNacoes());
        mapMenuManager.setTerrenos(cenario.getTerrenos());
        rmActive = getMapMenuManager().getMainMenu();

    }

    private ImageIcon printActionsOnMap() {
        return new ImageIcon(mapaManager.printActionsOnMap(listFactory.listLocais().values(), listFactory.listPersonagens(), getJogadorAtivo()));
    }

    /**
     * Recompute the scout overlay: one outline per queued scout order, plus a wash over any hex two of
     * them both uncover.
     * <p>
     * Vector rather than part of the actions bitmap, because that bitmap is built at 1x and upscaled
     * bicubically - a thin outline in it smears at any zoom above 1, while these stay crisp for the
     * same reason the hex-range border does.
     * <p>
     * Honours the same {@code drawScoutOnMap} switch as the toolbar's scouts toggle, so turning the
     * overlay off turns all of it off.
     */
    private void refreshScoutOverlay() {
        // Computed even when the overlay is switched off: the toggle hides the drawing, but the
        // hex-info panel still answers "who is already scouting this hex?" from the same picture.
        final ScoutFootprint.Coverage coverage = ScoutFootprint.compute(
                listFactory.listPersonagens(), getJogadorAtivo(), listFactory.listLocais());
        ScoutFootprint.setCurrent(coverage);
        // The classic style draws its marker into the actions bitmap over in MapaManager, so the vector
        // footprint has to go - otherwise both appear at once. The coverage above is still computed,
        // because the hex-info line answers from it whatever is on the map.
        if (SettingsManager.getInstance().isConfig(MapaManager.MAP_OVERLAY_STYLE,
                MapaManager.OVERLAY_STYLE_CIRCLE, MapaManager.OVERLAY_STYLE_ANIMATED)) {
            getTabGui().setScoutOverlay(null, null, null);
            return;
        }
        if (SettingsManager.getInstance().isConfig("drawScoutOnMap", "0", "1")) {
            getTabGui().setScoutOverlay(null, null, null);
            return;
        }
        if (coverage.isEmpty()) {
            getTabGui().setScoutOverlay(null, null, null);
            return;
        }
        final List<Shape> mine = new ArrayList<>();
        final List<Shape> ally = new ArrayList<>();
        final List<Shape> overlap = new ArrayList<>();
        // This runs inside the order-save dispatch, which has already mutated the model by the time it
        // gets here. An exception escaping would leave a half-applied save, so the overlay gives up on
        // itself rather than on the save - the same bargain the per-action guard in compute() strikes.
        try {
            for (ScoutFootprint.Ring ring : coverage.getRings()) {
                final Shape outline = HexRangeOutline.build(ring.getHexes());
                if (outline == null) {
                    continue;
                }
                if (ring.isMine()) {
                    mine.add(outline);
                } else {
                    ally.add(outline);
                }
            }
            // one hexagon per shaded hex, never a union - see ScaledMapIcon.paintScouts
            for (Local hex : coverage.getOverlappedHexes()) {
                final Shape one = HexRangeOutline.build(Collections.singletonList(hex));
                if (one != null) {
                    overlap.add(one);
                }
            }
        } catch (RuntimeException ex) {
            log.warn("Scout overlay skipped: " + ex);
            getTabGui().setScoutOverlay(null, null, null);
            return;
        }
        getTabGui().setScoutOverlay(mine, ally, overlap);
    }

    /**
     * Recompute the converging-moves overlay: the movement paths of characters that two different
     * PLAYERS are both sending into the same empty hex, so a marker can slide along each toward the
     * hex they are about to duplicate work on.
     * <p>
     * Rides the paths the map already draws rather than redrawing them, so it honours the same
     * {@code drawPcPath} setting - a marker on a path that is not on screen would be nonsense. The
     * detection itself still runs when the markers are hidden, because the hex-info panel answers from
     * the same picture.
     */
    private void refreshConvergeOverlay() {
        // A key called "warn..." has to silence the WARNING, markers and hex-info line alike - not just
        // the drawing. So it short-circuits before anything is computed or cached.
        if (!SettingsManager.getInstance().isConfig("warnConvergingMoves", "1", "1")) {
            MoveConvergence.setCurrent(null);
            getTabGui().setConvergeOverlay(null);
            return;
        }
        final MoveConvergence.Result result = MoveConvergence.compute(
                listFactory.listPersonagens(), getJogadorAtivo(), listFactory.listLocais());
        MoveConvergence.setCurrent(result);
        // The classic style is the map as it was before any of these markers existed, so it gets none
        // of them. The detection still runs: the hex-info line and its warning are not drawings.
        if (SettingsManager.getInstance().isConfig(MapaManager.MAP_OVERLAY_STYLE,
                MapaManager.OVERLAY_STYLE_CIRCLE, MapaManager.OVERLAY_STYLE_ANIMATED)) {
            getTabGui().setConvergeOverlay(null);
            return;
        }
        // The markers ride the order paths, so with those hidden there is nothing to ride; the
        // hex-info line still answers, which is why the detection above is not skipped for this.
        final boolean pathsDrawn = SettingsManager.getInstance().isConfig("drawPcPath", "1", "1")
                || SettingsManager.getInstance().isConfig("drawPcPath", "3", "1");
        if (result.isEmpty() || !pathsDrawn) {
            getTabGui().setConvergeOverlay(null);
            return;
        }
        // One list, one colour: the marker is the client's annotation, not part of the order drawing,
        // so it wears the same magenta as a scout footprint. Whose move it is stays readable from the
        // blue or cyan line it rides.
        final List<Shape> paths = new ArrayList<>();
        try {
            for (List<MoveConvergence.Mover> movers : result.getByHex().values()) {
                for (MoveConvergence.Mover mover : movers) {
                    paths.add(mover.getPath());
                }
            }
        } catch (RuntimeException ex) {
            log.warn("Converging-moves overlay skipped: " + ex);
            getTabGui().setConvergeOverlay(null);
            return;
        }
        getTabGui().setConvergeOverlay(paths);
    }

    /**
     * Recompute the threat overlay: the edge of the ground a hostile force can be standing on next
     * turn, and the turn after.
     *
     * <b>Unlike the scout and converge overlays, this does not recompute.</b> Those two answer
     * questions about the player's own orders and go stale the moment he saves one. This answers one
     * about where the enemy is standing, which the EGF fixes for the whole planning session, so
     * {@code ThreatReach.getOrCompute} works it out on the first ask and keeps it until a new game
     * is opened.
     * <p>
     * This method IS on the save path - {@code ACTIONS_MAP_REDRAW} is what {@code OrdemControler}
     * fires on every order save - so the two band outlines are memoised beside the coverage rather
     * than rebuilt each time. Without that, every save paid for two full scans of the hex map, two
     * new sets, and two {@code HexRangeOutline} walks over a region that can be thousands of hexes.
     * <p>
     * The classic map style gets none of it, same as the other two: that style is the map as it was
     * before any of these markers existed.
     */
    private void refreshThreatOverlay() {
        if (!SettingsManager.getInstance().isConfig(THREAT_SETTING, "1", "0")) {
            getTabGui().setThreatOverlay(null, null);
            return;
        }
        if (SettingsManager.getInstance().isConfig(MapaManager.MAP_OVERLAY_STYLE,
                MapaManager.OVERLAY_STYLE_CIRCLE, MapaManager.OVERLAY_STYLE_ANIMATED)) {
            getTabGui().setThreatOverlay(null, null);
            return;
        }
        try {
            final ThreatReach.Coverage coverage = ThreatReach.getOrCompute(
                    listFactory.listExercitos().values(), getJogadorAtivo(),
                    listFactory.listLocais(), WorldFacadeCounselor.getInstance().getPartida(),
                    WorldFacadeCounselor.getInstance().getCenarioArmyMoveMaxPoints());
            if (coverage.isEmpty()) {
                getTabGui().setThreatOverlay(null, null);
                return;
            }
            if (threatBands == null || threatBandsFor != coverage) {
                //ONE BAND on the map, the ground a hostile force reaches NEXT turn.
                //
                //The two-turn band was drawn too and measured 632 to 1,138 hexes of a 3,071-hex map
                //on real 13-player files - up to 37% of the world outlined in amber. Every hex of it
                //is honestly reachable, which is exactly why it was useless: a border that encloses
                //a third of the map tells a player nothing about where to put an army. The two-turn
                //answer is still computed and still shown per city in the Cities tab, where it is
                //attached to something the player can act on.
                //
                //The second slot stays in the API rather than being deleted: ScaledMapIcon already
                //handles a null band, and putting it back is one expression.
                threatBands = new Shape[]{HexRangeOutline.build(coverage.getHexesWithin(1)), null};
                threatBandsFor = coverage;
            }
            getTabGui().setThreatOverlay(threatBands[0], threatBands[1]);
        } catch (RuntimeException ex) {
            log.warn("Threat overlay skipped: " + ex);
            getTabGui().setThreatOverlay(null, null);
        }
    }

    /** Toolbar toggle, persisted like {@code drawScoutOnMap}. Default OFF: it is a specialist view. */
    public static final String THREAT_SETTING = "drawThreatReach";

    /**
     * The two band outlines, kept for as long as the coverage they were built from.
     *
     * Identity-compared against that coverage rather than cached behind a boolean: a new game
     * installs a new Coverage and these have to go with it, and a Shape built from the previous
     * world's hexes is the same leak the snapshots themselves are cleared for.
     */
    private Shape[] threatBands = null;
    private ThreatReach.Coverage threatBandsFor = null;

    public ImageIcon printMapaGeral() {
        return new ImageIcon(mapaManager.printMapaGeral(listFactory.listLocais().values(), listFactory.listPersonagens(), getJogadorAtivo()));
    }

    private ImageIcon refreshMapaGeral() {
        return new ImageIcon(mapaManager.redrawMapaGeral(listFactory.listLocais().values(), listFactory.listPersonagens(), getJogadorAtivo()));
    }

    public BufferedImage getMap() {
        BufferedImage image = mapaManager.printMapaGeral(listFactory.listLocais().values(), listFactory.listPersonagens(), getJogadorAtivo());
        var coverage = control.services.CityDevelopment.getCurrent();
        if (coverage != null) {
            var graphics = image.createGraphics();
            new gui.services.CityDevelopmentOverlay(coverage).paint(graphics, 1);
            graphics.dispose();
            return gui.services.CityDevelopmentOverlay.withLegend(image, coverage);
        }
        return image;
    }

    public void setCityDevelopmentProfile(model.Nacao nation, boolean preview) {
        cityDevelopmentNation = nation;
        cityDevelopmentPreview = preview;
        refreshCityDevelopment();
    }

    public java.util.List<model.Nacao> cityDevelopmentPlanningNations(boolean preview) {
        return control.services.CityDevelopment.planningNations(WorldFacadeCounselor.getInstance().getPartida(),
                listFactory.listLocais(), getJogadorAtivo(), preview);
    }

    public void refreshCityDevelopment() {
        if (getTabGui() == null) return;
        var coverage = SettingsManager.getInstance().isConfig("showCityCap", "1", "0")
                ? control.services.CityDevelopment.compute(WorldFacadeCounselor.getInstance().getPartida(),
                        listFactory.listLocais(), getJogadorAtivo(), cityDevelopmentNation, cityDevelopmentPreview)
                : null;
        control.services.CityDevelopment.setCurrent(coverage);
        getTabGui().setCityDevelopment(coverage);
    }

    /** Retains the original entry point for existing map-tooltip callers. */
    public String cityDevelopmentTooltip(Point displayPoint) {
        return mapTooltip(displayPoint);
    }

    public String mapTooltip(Point displayPoint) {
        var coverage = control.services.CityDevelopment.getCurrent();
        Local hex = mapaManager.doPositionToCoord(scaleClick(displayPoint));
        String text = coverage == null ? "" : control.services.CityDevelopmentText.describe(coverage, hex);
        return control.services.ArmyOverflowText.tooltip(hex, text);
    }

    public MainMapaGui getTabGui() {
        return tabGui;
    }

    public void setTabGui(MainMapaGui tabGui) {
        this.tabGui = tabGui;
    }

    /*
     * Define posicao para a tag de localizacao no mapa. (Hex duplo e vermelho...)
     */
    public void printTag(Local local) {
        if (local != null && listFactory.listLocais().get(local.getCodigo()) != local) return;
        this.getTabGui().clearMovementTags();
        focusTag(local);
    }

    /** Reassert a tab's selected hex without erasing its unsaved movement annotations. */
    public void focusTag(Local local) {
        if (local != null && listFactory.listLocais().get(local.getCodigo()) != local) return;
        hideRadialMenu();
        if (local == null) {
            this.getTabGui().hidefocusTag();
            updateLocal(null);
        } else {
            int[] pos = mapaManager.doCoordToPosition(local);
            this.getTabGui().setFocusTag(pos[0], pos[1]);
            updateLocal(local);
        }
    }

    public void remMovementTag() {
        this.getTabGui().clearMovementTags();
    }

    /** Map a click in the (zoomed) display space back to 1x map coords for hex lookup. Drag-to-scroll
     *  stays in display space and must NOT use this. */
    private Point scaleClick(Point p) {
        double z = getTabGui() == null ? 1.0 : getTabGui().getZoom();
        if (z == 1.0) {
            return p;
        }
        // Round (not truncate) the zoom-divided point: doPositionToCoord truncates again on the 60/45
        // grid pitch, so a second truncation here biased boundary clicks toward the up-left neighbour
        // at fractional zoom (KI-002). Rounding centres the error so the hit matches what was clicked.
        return new Point((int) Math.round(p.x / z), (int) Math.round(p.y / z));
    }

    public void addMovementTag(MovimentoExercito movimento) {
        //calcula posicao no grafico a partir da coordenada do local
        int[] pos = mapaManager.doCoordToPosition(movimento.getDestino());
        //desenha a movimentacao
        this.getTabGui().addMovementTagCumulative(pos[0], pos[1], movimento.getCustoMovimento(), movimento.getLimiteMovimento());
    }

    public void addMovementTag(Map<Local, ArmyPath> movimentos) {
        for (Local local : movimentos.keySet()) {
            //calcula posicao no grafico a partir da coordenada do local
            int[] pos = mapaManager.doCoordToPosition(local);
            //desenha a movimentacao
            this.getTabGui().addMovementTagNonCumulative(pos[0], pos[1], movimentos.get(local), 12);
        }
    }

    public void addMovementTagRange(HashMap<Local, Integer> movimentos) {
        for (Local local : movimentos.keySet()) {
            //calcula posicao no grafico a partir da coordenada do local
            int[] pos = mapaManager.doCoordToPosition(local);
            //desenha a movimentacao
            this.getTabGui().addMovementTagNonCumulative(pos[0], pos[1], movimentos.get(local), 12);
        }
    }

    /*
     * Define posicao para a tag de movimento de personagem. (???)
     */
    public void addMovementTag(MovimentoPersonagem movimento) {
        //calcula posicao no grafico a partir da coordenada do local
        int[] pos = mapaManager.doCoordToPosition(movimento.getDestino());
        //limpa tags existentes
        this.getTabGui().clearMovementTags();
        //desenha a movimentacao
        this.getTabGui().addMovementTagCumulative(pos[0], pos[1], movimento.getDistancia(), movimento.getLimiteMovimento());
    }

    @Override
    public void itemStateChanged(ItemEvent event) {
        GenericoComboObject par;
        if (event.getSource() instanceof JComboBox && event.getStateChange() == ItemEvent.SELECTED) {
            JComboBox cb = (JComboBox) event.getSource();
            try {
                if ("Coordenadas".equals(cb.getActionCommand())) {
                    par = (GenericoComboObject) cb.getModel().getSelectedItem();
                    addMovementTag((MovimentoPersonagem) par.getObject());
                }
            } catch (ClassCastException ex) {
            }
        }
    }

    /**
     * Shows a new popup for each mouse right click.
     *
     * @param local
     */
    private void showLocalInfo(Local local) {
        this.printTag(local);
        final String title = String.format(labels.getString("LOCAL.TITLE"), local.getCoordenadas());
        String text = LocalConverter.getInfo(local);
        if (SettingsManager.getInstance().getConfig("KeepPopupOpen", "0").equals("0") && hexInfo != null) {
            hexInfo.setText(text);
            hexInfo.setTitle(title);
            hexInfo.setVisible(true);
        } else {
            hexInfo = ComponentFactory.showDialogPopup(title, text, this.getTabGui());
        }
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        try {
            final Local local = mapaManager.doPositionToCoord(scaleClick(event.getPoint()));
            acceptMapClick(local, SwingUtilities.isRightMouseButton(event));
        } catch (NullPointerException ex) {
            System.out.println(event.getPoint() + " => null");
        }
    }

    /** Shared semantic input for the existing map and optional views; pickers retain all validation. */
    public void acceptMapClick(Local local, boolean rightClick) {
            if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("EDT required");
            if (local == null || listFactory.listLocais().get(local.getCodigo()) != local) return;
            if (cityPickCallback != null && !rightClick) {
                //"pick city on map" mode: consume this left-click, hand the hex to the picker, disarm.
                final Consumer<Local> cb = cityPickCallback;
                cityPickCallback = null;
                interactionRevision++;
                cb.accept(local);
                return;
            }
            if (rightClick && !SettingsManager.getInstance().isRadialMenu()) {
                showLocalInfo(local);
            } else if (rightClick && SettingsManager.getInstance().isRadialMenu()) {
                showActiveRadialMenu(local);
            } else {
                //volta o menu ao padrao
                if (SettingsManager.getInstance().isWorldBuilder()) {
                    WorldBuilderMenuManager.getInstance().getListener().setCurrentAction(RadialActions.NONE);
                    hideRadialMenu();
                    rmActive = WorldBuilderMenuManager.getInstance().getRmWorldBuilder();
                } else if (rmActive == null) {
                    rmActive = getMapMenuManager().getMainMenu();
                }
                this.printTag(local);
            }
    }

    @Override
    public void mousePressed(MouseEvent e) {
    }

    @Override
    public void mouseReleased(MouseEvent e) {
    }

    @Override
    public void mouseEntered(MouseEvent e) {
    }

    @Override
    public void mouseExited(MouseEvent e) {
    }

    /** Arm one-shot "pick a city on the map": the next left-click on the map calls back with the hex. */
    public void armCityPick(Consumer<Local> callback) {
        interactionRevision++;
        this.cityPickCallback = callback;
    }

    public boolean isCityPickArmed(Consumer<Local> callback) {
        return this.cityPickCallback == callback;
    }

    /** Cancel an armed city pick (e.g. the picker's map toggle was switched off). */
    public void cancelCityPick() {
        if(cityPickCallback!=null)interactionRevision++;
        this.cityPickCallback = null;
    }

    /** A closing accessory must not cancel a newer picker belonging to another window. */
    public void cancelCityPick(Consumer<Local> callback) {
        if (cityPickCallback == callback) interactionRevision++;
        if (this.cityPickCallback == callback) {
            this.cityPickCallback = null;
        }
    }

    /**
     * @return the local
     */
    public Local getLocal() {
        return localAtual;
    }

    /**
     * @param local the local to set
     */
    private void setLocal(Local local) {
        this.localAtual = local;
    }

    private void updateLocal(Local local) {
        setLocal(local);
        for (JTable table : tables) {
            table.repaint();
        }
        doHexViewUpdate();
        DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.LOCAL_MAP_CLICK, local);
    }

    public void addTableLocal(JTable table) {
        tables.add(table);
    }

    /**
     * Shade every hex the selected army could move to this turn.
     *
     * <b>Goes through {@code ThreatReach.rangeOf} rather than building the movement itself.</b> The
     * Armies tab's filter combo offers All first and Enemies further down, so this can be pointed at
     * an army with no visible composition - and an unscouted army carries an EMPTY troop map, which
     * {@code MovimentoExercito.getCustoMovimentacaoTerra} short-circuits to 1 point a hex ABOVE its
     * own water, river and mountain checks. The reach then came back as a perfect circle of the full
     * budget that crossed oceans. {@code ThreatReach} substitutes a roster the owner could actually
     * field, and sharing the call is what stops this and the threat overlay disagreeing.
     * <p>
     * The BUDGET stays the plain-move allowance. Forced March and Move Navy would buy two more
     * points, but this answers "where can it move", which for the player's own army is the move he is
     * about to order; the worst case belongs to the threat picture, which asks a different question.
     * <p>
     * <b>Evasive movement is still ignored here, exactly as it always was.</b> The old code passed
     * {@code setEvasivo(false)} and so does {@code ThreatReach.flood}. That is deliberate and not an
     * oversight: the flag records the move the army was ORDERED to make last turn, not a standing
     * property, so honouring it would halve the drawn range of an army that only has to order a
     * normal move to go at full speed.
     * <p>
     * <b>One thing did change for the player's own armies.</b> The old code picked ONE medium from
     * whether the army was standing on water. An army holding both land troops and ships now gets
     * both floods unioned, so a fleet in a port shows where it could sail as well as where it could
     * march. It cannot do both in one turn, so for a single order that over-states - deliberately,
     * because the same call answers "how far could that reach me" for the threat layer, where
     * under-stating is the costly error.
     */
    public void printTagArmyRange(Exercito exercito) {
        final Local local = exercitoFacade.getLocal(exercito);
        final Map<Local, ArmyPath> range = ThreatReach.rangeOf(exercito, listFactory.listLocais(),
                WorldFacadeCounselor.getInstance().getCenario(),
                WorldFacadeCounselor.getInstance().getCenarioArmyMoveMaxPoints());
        range.remove(local);
        addMovementTag(range);
    }

    public void printDistanceRanges(Local local) {
        getTabGui().clearMovementTags();
        getTabGui().setDistanceRings(gui.services.HexDistanceRings.build(local, listFactory.listLocais()));
    }

    /**
     * Draw a thick border around every hex within {@code range} of {@code origem}, so a player filling a
     * hex parameter can see how far the order reaches without reading the combo. Unbounded ranges
     * (COORDENADA*, or the ALL checkbox) draw nothing - the whole map is in range and a border round the
     * map edge tells nobody anything.
     * <p>
     * The hex set comes from {@code getLocalRange}, i.e. the SAME distance function
     * {@code SubTabCoordenadas} filters its combo with, so the border can never disagree with the
     * picker's own idea of what is in range. It is a pure DISTANCE ring: a hex inside the border may
     * still be rejected on terrain grounds (water, cities-only), exactly as the combo already rejects it.
     * <p>
     * Cached on (origem, range): the union is a few hundred polygon merges and the parameter panel is
     * rebuilt on every actor/order click.
     */
    public void showRangeOutline(Object owner, Local origem, int range) {
        if (previewPicker != owner) { previewPicker = owner; interactionRevision++; }
        if (origem == null || range <= 0 || range >= RANGE_UNBOUNDED || getTabGui() == null) {
            // an unbounded picker owns no border, so it must not take down somebody else's: an order
            // carrying both a bounded and an unbounded coordinate would otherwise blank the map
            clearRangeOutline(owner);
            return;
        }
        rangeOutlineOwner = owner;
        if (origem.equals(rangeOutlineOrigem) && range == rangeOutlineRange && rangeOutlineShape != null) {
            getTabGui().setRangeOutlineColor(getRangeOutlineColor());
            getTabGui().setRangeOutline(rangeOutlineShape); // same ask, reuse the built shape
            return;
        }
        final Collection<Local> inRange
                = localFacade.getLocalRange(origem, range, false, listFactory.listLocais()).keySet();
        rangeOutlineShape = HexRangeOutline.build(inRange);
        rangeOutlineOrigem = origem;
        rangeOutlineRange = range;
        getTabGui().setRangeOutlineColor(getRangeOutlineColor());
        getTabGui().setRangeOutline(rangeOutlineShape);
    }

    /**
     * Border colour from properties.config {@code ColorHexRange} (6-hex, no '#'), defaulting to the white
     * the feature shipped with. The hex is validated here rather than leaning on ColorFactory, which
     * answers null for an empty string but DARK_GRAY for anything unparseable - a typo in a hand-edited
     * config would otherwise silently hand the player a grey border and no clue why.
     * <p>
     * Public and static because the Settings swatch and its colour picker must resolve it the SAME way:
     * reading the raw config in those two places instead showed a hand-edited {@code #FFAA00} as dark
     * grey in the dialog while the map drew white.
     */
    public static Color getRangeOutlineColor() {
        final String hex = SettingsManager.getInstance().getConfig("ColorHexRange", RANGE_COLOR_DEFAULT_HEX);
        if (hex == null || !hex.matches("(?i)[0-9a-f]{6}")) {
            return ScaledMapIcon.RANGE_COLOR_DEFAULT;
        }
        return ColorFactory.getColorBd(hex);
    }

    /**
     * Clear the border only if {@code owner} is still the picker that put it up.
     * <p>
     * Ownership is by IDENTITY, not by (origem, range). A rebuilt parameter panel can add the incoming
     * picker before Swing tears the outgoing one down - measured, both orders happen: {@code removeAll()}
     * then {@code add()} gives {@code -old +new}, while {@code add()} then {@code remove()} gives
     * {@code +new -old}. In that second order a (origem, range) test MATCHES whenever the two pickers
     * share them, which is the ordinary case of swapping between two range-8 orders on the same actor,
     * so the outgoing widget would wipe the border the incoming one just drew.
     */
    public void clearRangeOutline(Object owner) {
        if (owner != null && owner == previewPicker) { previewPicker = null; interactionRevision++; }
        if (owner != null && owner == rangeOutlineOwner) {
            clearRangeOutline();
        }
    }

    /** Remove the hex-range border (order/actor changed, picker gone, map cleared). */
    public void clearRangeOutline() {
        previewPicker = null; interactionRevision++;
        rangeOutlineOwner = null;
        rangeOutlineOrigem = null;
        rangeOutlineRange = 0;
        rangeOutlineShape = null;
        if (getTabGui() != null) {
            getTabGui().setRangeOutline(null);
        }
    }

    @Override
    public void receiveDispatch(int msgName, Local local) {
        if (msgName == DispatchManager.LOCAL_MAP_REDRAW) {
            tabGui.doMapa(this.printMapaGeral());
        }
    }

    @Override
    public void receiveDispatch(int msgName) {
        switch (msgName) {
            case DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES:
                tabGui.doMapa(this.refreshMapaGeral());
                // the map colour buttons in Settings all fire this; re-read ours so a colour change
                // applies at once instead of waiting for the next parameter-panel rebuild
                tabGui.setRangeOutlineColor(getRangeOutlineColor());
                refreshCityDevelopment();
                break;
            case DispatchManager.ACTIONS_MAP_REDRAW:
                tabGui.doActionsOnMap(this.printActionsOnMap());
                refreshScoutOverlay();
                refreshConvergeOverlay();
                refreshThreatOverlay();
                refreshCityDevelopment();
//                if (SettingsManager.getInstance().isConfig("drawPcPath", "1", "1") || SettingsManager.getInstance().isConfig("drawPcPath", "3", "1")) {
//                    tabGui.doActionsOnMap(this.printActionsOnMap());
//                } else {
//                    tabGui.doActionsOnMapHide();
//                }
                break;
            case DispatchManager.LOCAL_MAP_REDRAW_TAG:
                tabGui.setTag();
                break;
            case DispatchManager.GUI_STATUS_PERSIST:
                doConfigHexView();
                break;
            default:
                break;
        }
    }

    @Override
    public void receiveDispatch(int msgName, Local local, int range) {
        if (msgName == DispatchManager.LOCAL_RANGE_CLICK) {
            printDistanceRanges(local);
        }
    }

    private void hideRadialMenu() {
        try {
            rmActive.doHide();
        } catch (NullPointerException ex) {
        }
    }

    public void showActiveRadialMenu(Local local) {
        if (rmActive == null && SettingsManager.getInstance().isWorldBuilder()) {
            rmActive = WorldBuilderMenuManager.getInstance().getRmWorldBuilder();
        } else if (rmActive == null) {
            rmActive = getMapMenuManager().getMainMenu();
        }
        rmActive.setHierarchyAncestor(this);

        this.printTag(local);
        tabGui.addRadialMenu(rmActive);
        rmActive.setLocalMenu(local);
        int[] pos = mapaManager.doCoordToPosition(local);
        double z = getTabGui().getZoom(); // place the menu over the hex in the zoomed display space
        rmActive.doActivate(new Point((int) Math.round(pos[0] * z), (int) Math.round(pos[1] * z)));
    }

    public void showDirectionsCentreMenu(Local local, WorldBuilderRadialActions action) {
        rmActive.doHide();
        rmActive = WorldBuilderMenuManager.getInstance().getRmDirectionsCentre(action);
        showActiveRadialMenu(local);
    }

    private void doConfigHexView() {
        //check status of popups
        if (SettingsManager.getInstance().isConfig("GuiHexViewDetachedStatus", IPopupTabGui.POPUP_FLOATING, IPopupTabGui.POPUP_HIDDEN)) {
            doCreateHexView();
        }
    }

    public void doHexViewToggle() {
        if (hexView == null) {
            doCreateHexView();
            SettingsManager.getInstance().setConfigAndSaveToFile("GuiHexViewDetachedStatus", IPopupTabGui.POPUP_FLOATING);
        } else if (hexView.isVisible()) {
            //hide
            hexView.setVisible(!hexView.isVisible());
            SettingsManager.getInstance().setConfigAndSaveToFile("GuiHexViewDetachedStatus", IPopupTabGui.POPUP_HIDDEN);
        } else {
            //display
            hexView.setVisible(!hexView.isVisible());
            SettingsManager.getInstance().setConfigAndSaveToFile("GuiHexViewDetachedStatus", IPopupTabGui.POPUP_FLOATING);
        }
    }

    private void doCreateHexView() {
        //create on first time
        if (hexView == null) {
            hexView = ComponentFactory.showDialogHexView(this.getTabGui());
        }
        doHexViewUpdate();
    }

    private void doHexViewUpdate() {
        if (hexView == null) {
            return;
        }
        if (getLocal() == null) {
            hexView.setText("");
            hexView.setTitle("");
            return;
        }
        final String title = String.format(labels.getString("LOCAL.TITLE"), getLocal().getCoordenadas());
        final String text = LocalConverter.getInfo(getLocal());
        hexView.setText(text);
        hexView.setTitle(title);
    }

    public MapaManager getMapaManager() {
        return mapaManager;
    }

    public void setMapaManager(MapaManager mapaManager) {
        this.mapaManager = mapaManager;
    }

    /**
     * @return the mapMenuManager
     */
    public MapMenuManager getMapMenuManager() {
        return mapMenuManager;
    }

    /**
     * @param mapMenuManager the mapMenuManager to set
     */
    public void setMapMenuManager(MapMenuManager mapMenuManager) {
        this.mapMenuManager = mapMenuManager;
    }

    /**
     * @return the jogadorAtivo
     */
    public Jogador getJogadorAtivo() {
        return jogadorAtivo;
    }

    /**
     * @param jogadorAtivo the jogadorAtivo to set
     */
    public void setJogadorAtivo(Jogador jogadorAtivo) {
        this.jogadorAtivo = jogadorAtivo;
    }

}
