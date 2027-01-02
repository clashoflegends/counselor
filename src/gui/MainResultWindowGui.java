/*
 * MainResultWindowGui.java
 *
 * Created on April 23, 2008, 10:38 AM
 */
package gui;

import business.ImageManager;
import control.MapaControler;
import control.WorldControler;
import control.facade.WorldFacadeCounselor;
import control.support.DispatchManager;
import gui.components.JLabelGradient;
import gui.services.ComponentFactory;
import gui.services.EgfDropHandler;
import gui.tabs.TabPersonagensGui;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.io.File;
import java.io.Serializable;
import javax.swing.GroupLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JToggleButton;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;
import persistenceCommons.SysApoio;

/**
 *
 * @author gurgel
 */
public class MainResultWindowGui extends javax.swing.JPanel implements Serializable {

    private static final Log LOG = LogFactory.getLog(MainResultWindowGui.class);
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();
    private final WorldControler wc = new WorldControler(this);
    private TabPersonagensGui tabPersonagem;
    private MainDadosGui dadosGui; // held so quick search can index + select across the data tabs
    boolean isCurrentDataPane(MainDadosGui pane) { return dadosGui == pane; }
    private JLabelGradient jlActionCounter;
    private javax.swing.JButton jbRecent; // recent-files dropdown, built in code (not the .form)
    private javax.swing.JButton jbFind;   // quick-search entry point, built in code (not the .form)
    private javax.swing.JButton jbOverlayStyle; // map overlay style menu, built in code (not the .form)
    private javax.swing.JButton jbReview; // turn review, built in code (not the .form)
    private java.util.List<model.Nacao> cityDevelopmentNations = java.util.List.of();
    private boolean cityDevelopmentControlsLoading;
    private gui.accessories.DidYouKnowDialog hintsDialog;
    private gui.accessories.DidYouKnowDialog whatsNewDialog;
    private java.awt.Component mapFallback;
    private java.awt.Component alternateMapRenderer;

    /** Experimental renderer content in the existing designer-owned map slot; EDT only. */
    public void setMapRenderer(java.awt.Component renderer) {
        if (!javax.swing.SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("EDT required");
        if (alternateMapRenderer == renderer) return;
        if (alternateMapRenderer == null) mapFallback = splitMainPanel.getRightComponent();
        if (renderer != null && (renderer.getWidth() <= 0 || renderer.getHeight() <= 0)) {
            // Give a heavyweight native renderer its real initial viewport before addNotify
            // can create its browser. Hidden/early layouts must not create a tiny native view.
            java.awt.Dimension size = splitMainPanel.getRightComponent().getSize();
            if (size.width > 0 && size.height > 0) {
                renderer.setSize(size);
                if (renderer instanceof java.awt.Container container) container.doLayout();
            }
        }
        alternateMapRenderer = renderer;
        int divider = splitMainPanel.getDividerLocation();
        splitMainPanel.setRightComponent(renderer == null ? mapFallback : renderer);
        splitMainPanel.setDividerLocation(divider);
        revalidate(); repaint();
    }
    public void removeMapRenderer(java.awt.Component expected) {
        if (!javax.swing.SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("EDT required");
        if (alternateMapRenderer == expected) setMapRenderer(null);
    }

    private final SettingsManager settingsManager;

    /**
     * Creates new form MainResultWindowGui
     *
     * @param autoLoad
     */
    public MainResultWindowGui(String autoLoad) {
        this.settingsManager = SettingsManager.getInstance();
        initComponents();
        applyToolbarIcons(); // swap the .form raster toolbar icons for crisp, theme-aware SVG icons
        initCityDevelopmentControls();
        doConfigStatusBar();
        statusLabel.setToolTipText(gui.services.Feedback.text("status"));
        statusLabel.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        statusLabel.setFocusable(true);
        statusLabel.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "messages");
        statusLabel.getActionMap().put("messages", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                gui.services.Feedback.open(MainResultWindowGui.this);
            }
        });
        statusLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                gui.services.Feedback.open(MainResultWindowGui.this);
            }
        });
        // Repaint the lavender info/status surfaces theme-aware: dark on a FlatLaf dark theme so they
        // are not light islands (the .form sets lavender at design time; this overrides at runtime).
        // The deadline state later re-sets infoPanel per urgency (lavender/orange via infoNormalBg()).
        infoPanel.setBackground(infoNormalBg());
        statusBar.setBackground(infoNormalBg());
        jlActionCountPlaceholder.setBackground(infoNormalBg());
        //load teaser
        doLoadTeaser();

        //   SettingsControler settingsControler = new SettingsControler(this);
        //adiciona listeners
        jbOpen.addActionListener(wc);
        jbLoad.addActionListener(wc);
        jbSave.addActionListener(wc);
        jbSaveWorld.addActionListener(wc);
        jbMap.addActionListener(wc);
        jbCopy.addActionListener(wc);
        jbCopyTeam.addActionListener(wc);
        jbEmailList.addActionListener(wc);
        jbSend.addActionListener(wc);
        initHelpMenu();
        jbScoreGraph.addActionListener(wc);
        jbScoreGraph1.addActionListener(wc);
        jbScoreGraph2.addActionListener(wc);
        jbScoreGraph3.addActionListener(wc);
        jbScoreGraph4.addActionListener(wc);
        jbScoreGraph5.addActionListener(wc);
        jbScoreGraph6.addActionListener(wc);
        jbHexview.addActionListener(wc);
        jbConfigs.addActionListener(wc);
        togglePathPj.addActionListener(wc);
        togglePathPjFuture.addActionListener(wc);
        toggleFogWar.addActionListener(wc);
        toggleShowCityCap.addActionListener(wc);
        toggleScouts.addActionListener(wc);
        togglePathArmy.addActionListener(wc);
        togglePathResources.addActionListener(wc);
        toggleDisplayPortrait.addActionListener(wc);

        // Recent-files dropdown, inserted right after "Open Results" (index 1 of jToolBar1).
        // Built in code rather than the Matisse .form because its menu is populated at runtime.
        jbRecent = new javax.swing.JButton();
        jbRecent.setIcon(svgIcon("history"));
        jbRecent.setText(labels.getString("RECENT.TURNO"));
        jbRecent.setToolTipText(labels.getString("RECENT.TURNO.TOOLTIP"));
        jbRecent.setFocusable(false);
        jbRecent.addActionListener(e -> showRecentMenu());
        jToolBar1.add(jbRecent, 1);
        jToolBar1.revalidate();
        jToolBar1.repaint();

        // Find button, next to Recent on the main toolbar. A keyboard-only feature nobody knows about
        // is a feature nobody uses, so quick search gets a visible entry point; the tooltip teaches
        // the shortcut. Same handler as Ctrl+P.
        jbFind = new javax.swing.JButton();
        jbFind.setIcon(svgIcon("search"));
        jbFind.setText(labels.getString("SEARCH.QUICK.TITLE"));
        jbFind.setToolTipText(String.format("%s (%s)",
                labels.getString("SEARCH.QUICK.HINT"), quickSearchShortcutName()));
        jbFind.setFocusable(false);
        jbFind.addActionListener(e -> gui.services.QuickSearchDialog.show(this, dadosGui, labels));
        jToolBar1.add(jbFind, 2);
        jToolBar1.revalidate();
        jToolBar1.repaint();

        // Review turn, beside Save orders. The client already warned about most of what it lists, but
        // each warning fired once, somewhere else, and then was gone; with twenty actors there was
        // nowhere to stand back and look at the turn as a whole. Read-only - it never blocks a save.
        jbReview = new javax.swing.JButton();
        jbReview.setIcon(svgIcon("check"));
        jbReview.setText(labels.getString("REVIEW.TOOLBAR"));
        jbReview.setToolTipText(labels.getString("REVIEW.TOOLTIP"));
        jbReview.setFocusable(false);
        jbReview.addActionListener(e -> gui.services.TurnReviewDialog.show(this, dadosGui, labels));
        jToolBar1.add(jbReview, jToolBar1.getComponentZOrder(jbSave) + 1);
        jToolBar1.revalidate();
        jToolBar1.repaint();

        // Map legend button, placed right after the display-portrait toggle on the map-toggles toolbar
        // (jToolBar2). Icon-only to match the toggles; positioned by toggleDisplayPortrait's index so it
        // survives toolbar reordering. Opens the non-modal legend.
        javax.swing.JButton jbLegend = new javax.swing.JButton(svgIcon("help"));
        jbLegend.setToolTipText(labels.getString("MAPLEGEND.TOOLBAR.TOOLTIP"));
        jbLegend.setFocusable(false);
        jbLegend.addActionListener(e -> gui.services.MapLegendDialog.show(this, labels));
        jToolBar2.add(jbLegend, jToolBar2.getComponentZOrder(toggleDisplayPortrait) + 1);
        jToolBar2.revalidate();
        jToolBar2.repaint();

        // Overlay style, next to the scouts toggle it governs. A visible button rather than a key in
        // properties.config: the animation already HAD a hidden switch (animateMapOverlays=0) and a
        // player still had to write in and ask for one, which is the whole argument against hiding it.
        jbOverlayStyle = new javax.swing.JButton(svgIcon("circle-dashed"));
        jbOverlayStyle.setToolTipText(labels.getString("MAP.OVERLAY.STYLE.TOOLTIP"));
        jbOverlayStyle.setFocusable(false);
        jbOverlayStyle.addActionListener(e -> showOverlayStyleMenu());
        jToolBar2.add(jbOverlayStyle, jToolBar2.getComponentZOrder(toggleScouts) + 1);
        jToolBar2.revalidate();
        jToolBar2.repaint();

        installQuickSearch();

        wc.doAutoLoad(autoLoad);
        EgfDropHandler.install(this, this);
    }

    /**
     * Ctrl+P (Cmd+P on macOS) opens the quick-search box: type any part of a name, a hex coordinate or
     * an order and jump straight to that row in its tab. Uses the platform menu-shortcut mask for the
     * same reason the map zoom does (KI-005), and a WHEN_IN_FOCUSED_WINDOW binding so it fires wherever
     * focus happens to be. Registered once, at construction; it no-ops until a turn is open.
     */
    /** "Ctrl+P" / "Cmd+P" - what to actually tell this player to press. */
    private static String quickSearchShortcutName() {
        return (java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()
                == java.awt.event.InputEvent.META_DOWN_MASK) ? "Cmd+P" : "Ctrl+P";
    }

    private void installQuickSearch() {
        final int shortcut = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_P, shortcut), "quickSearch");
        getActionMap().put("quickSearch", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                gui.services.QuickSearchDialog.show(MainResultWindowGui.this, dadosGui, labels);
            }
        });
    }

    private static final int TOOLBAR_ICON_SIZE = 20;

    /**
     * Load a crisp, theme-aware toolbar icon from the bundled Tabler (MIT) SVG
     * set. The monochrome stroke icon is painted in the current theme's button
     * text colour, so it adapts light/dark (icons are built once at startup;
     * the theme is fixed per session).
     */
    private static javax.swing.Icon svgIcon(String name) {
        return gui.services.SvgIcon.themed(name, TOOLBAR_ICON_SIZE);
    }

    /**
     * Replace the Matisse-generated raster toolbar icons with vector SVG icons
     * (called after initComponents so it doesn't fight the .form). Score-graph
     * buttons keep the bar/area/pie split.
     */
    private void applyToolbarIcons() {
        toggleShowCityCap.setIcon(svgIcon("building-castle"));
        jbOpen.setIcon(svgIcon("folder-open"));
        jbLoad.setIcon(svgIcon("file-import"));
        jbSave.setIcon(svgIcon("device-floppy"));
        jbSend.setIcon(svgIcon("cloud-upload"));
        jbSaveWorld.setIcon(svgIcon("world-download"));
        jbCopy.setIcon(svgIcon("copy"));
        // jbCopyTeam: Matisse cloned it from jbCopy (same labels + actionCommand "jbCopy"); override here
        // so it dispatches to its own handler and reads its own team-specific labels/icon.
        jbCopyTeam.setIcon(svgIcon("users"));
        jbCopyTeam.setActionCommand("jbCopyTeam");
        jbCopyTeam.setText(labels.getString("COPIAR.ACOES.TEAM"));
        jbCopyTeam.setToolTipText(labels.getString("COPIAR.ACOES.TEAM.TOOLTIP"));
        jbEmailList.setIcon(svgIcon("mail"));
        jbMap.setIcon(svgIcon("map"));
        jbScoreGraph.setIcon(svgIcon("chart-bar"));
        jbScoreGraph1.setIcon(svgIcon("target"));
        jbScoreGraph2.setIcon(svgIcon("chart-area"));
        jbScoreGraph3.setIcon(svgIcon("chart-bar"));
        jbScoreGraph4.setIcon(svgIcon("chart-bar"));
        jbScoreGraph5.setIcon(svgIcon("chart-pie"));
        jbScoreGraph6.setIcon(svgIcon("chart-bar"));
        jbHexview.setIcon(svgIcon("hexagon"));
        jbConfigs.setIcon(svgIcon("settings"));
        jbAbout.setIcon(svgIcon("info-circle"));
        // Pass 1 graphs rework: repurpose the dead "single-turn" button as the Victory Dashboard, and
        // hide the other dead button (key-city-per-team). Done here (post-initComponents) so no .form edit.
        jbScoreGraph1.setActionCommand("jbVictoryDashboard");
        jbScoreGraph1.setToolTipText(labels.getString("VDASH.TITLE"));
        jbScoreGraph5.setVisible(false);
        // Pass 2 graphs rework: the dashboard is now the graphs hub. Only the "target" button (jbScoreGraph1)
        // stays on the main toolbar to open it; the detailed-chart launchers and the retired Overview chart
        // move into the dashboard's own toolbar, so hide their main-window buttons to avoid duplication.
        jbScoreGraph.setVisible(false);   // VP per nation
        jbScoreGraph2.setVisible(false);  // VP history (all turns)
        jbScoreGraph3.setVisible(false);  // Battle Royale (domination)
        jbScoreGraph4.setVisible(false);  // key cities per nation
        jbScoreGraph6.setVisible(false);  // retired Victory Overview chart storm
    }

    /**
     * Build and show the recently-opened-files popup below the Recent toolbar
     * button.
     */
    private void initHelpMenu() {
        jbAbout.setText(gui.services.HintText.text("help") + " \u25be");
        jbAbout.setToolTipText(gui.services.HintText.text("help"));
        jbAbout.getAccessibleContext().setAccessibleName(gui.services.HintText.text("help"));
        jbAbout.setEnabled(true);
        didYouKnowMenuItem.setText(gui.services.HintText.text("title"));
        whatsNewMenuItem.setText(gui.services.HintText.text("whatsNew"));
        aboutMenuItem.setText(gui.services.HintText.text("about"));
        jbAbout.addActionListener(e -> helpPopup.show(jbAbout, 0, jbAbout.getHeight()));
        didYouKnowMenuItem.addActionListener(e -> openLearningHints(false));
        whatsNewMenuItem.addActionListener(e -> openLearningHints(true));
        aboutMenuItem.addActionListener(e -> wc.doAbout());
    }

    public void openLearningHints(boolean whatsNew) {
        gui.accessories.DidYouKnowDialog dialog = prepareLearningHints(whatsNew);
        dialog.setVisible(true);
        dialog.toFront(); // explicit Help gesture only
    }

    private gui.accessories.DidYouKnowDialog prepareLearningHints(boolean whatsNew) {
        gui.accessories.DidYouKnowDialog dialog = whatsNew ? whatsNewDialog : hintsDialog;
        if (dialog == null || !dialog.isDisplayable()) {
            dialog = new gui.accessories.DidYouKnowDialog(gui.services.Feedback.owner(this), whatsNew,
                    control.services.hints.HintContexts::current, this::navigateHint);
            if (whatsNew) whatsNewDialog = dialog; else hintsDialog = dialog;
        }
        dialog.refreshContext();
        return dialog;
    }

    public void refreshLearningHints() {
        if (hintsDialog != null && hintsDialog.isDisplayable()) hintsDialog.refreshContext();
    }

    private void navigateHint(control.services.hints.HintCatalog.Destination target) {
        if (!target.available(control.services.hints.HintContexts.current())) return;
        switch (target) {
            case REVIEW -> jbReview.doClick();
            case FIND -> jbFind.doClick();
            case RECENT -> showRecentMenu();
            case HISTORY -> gui.services.Feedback.open(this);
            case MAP -> splitMainPanel.getRightComponent().requestFocusInWindow();
            case NATIONS -> {
                if (dadosGui == null) return;
                var tabs = dadosGui.getTabbedPane();
                for (int i = 0; i < tabs.getTabCount(); i++) {
                    if (tabs.getComponentAt(i) instanceof gui.tabs.TabNacoesGui) {
                        tabs.setSelectedIndex(i); break;
                    }
                }
            }
            default -> { }
        }
    }

    private void showRecentMenu() {
        javax.swing.JPopupMenu popup = new javax.swing.JPopupMenu();
        java.util.List<java.io.File> files = client.RecentFiles.list();
        if (files.isEmpty()) {
            javax.swing.JMenuItem empty = new javax.swing.JMenuItem(labels.getString("RECENT.EMPTY"));
            empty.setEnabled(false);
            popup.add(empty);
        } else {
            for (final java.io.File f : files) {
                javax.swing.JMenuItem item = new javax.swing.JMenuItem(f.getName());
                item.setToolTipText(f.getAbsolutePath());
                item.addActionListener(e -> {
                    persistenceCommons.SysApoio.setLoadMode("recent");
                    wc.doOpenFile(f);
                });
                popup.add(item);
            }
            popup.addSeparator();
            javax.swing.JMenuItem clear = new javax.swing.JMenuItem(labels.getString("RECENT.CLEAR"));
            clear.addActionListener(e -> client.RecentFiles.clear());
            popup.add(clear);
        }
        popup.show(jbRecent, 0, jbRecent.getHeight());
    }

    /**
     * The three ways the map can draw the order-composition overlays: the animated footprints, the same
     * footprints standing still, and the classic dashed circle the game marked scout targets with from
     * 2022 until the footprints replaced it.
     * <p>
     * Radio items rather than a cycling button, because the player has to be able to SEE which of the
     * three is on without clicking through the other two to find out.
     */
    private void showOverlayStyleMenu() {
        final javax.swing.JPopupMenu popup = new javax.swing.JPopupMenu();
        final javax.swing.ButtonGroup group = new javax.swing.ButtonGroup();
        final String current = settingsManager.getConfig(
                business.MapaManager.MAP_OVERLAY_STYLE, business.MapaManager.OVERLAY_STYLE_ANIMATED);
        final String[][] choices = {
            {business.MapaManager.OVERLAY_STYLE_ANIMATED, "MAP.OVERLAY.STYLE.ANIMATED"},
            {business.MapaManager.OVERLAY_STYLE_STATIC, "MAP.OVERLAY.STYLE.STATIC"},
            {business.MapaManager.OVERLAY_STYLE_CIRCLE, "MAP.OVERLAY.STYLE.CIRCLE"}};
        for (final String[] choice : choices) {
            final javax.swing.JRadioButtonMenuItem item
                    = new javax.swing.JRadioButtonMenuItem(labels.getString(choice[1]));
            item.setToolTipText(labels.getString(choice[1] + ".HINT"));
            item.setSelected(choice[0].equals(current));
            item.addActionListener(e -> wc.doMapOverlayStyle(choice[0]));
            group.add(item);
            popup.add(item);
        }
        // Threat reach lives here rather than on a toolbar button of its own: this menu is already
        // "what the map draws", and a standing layer the player turns on while planning a defence
        // and off again does not earn permanent toolbar space. It is a checkbox, not one of the
        // three styles - it is an extra layer, not a different way of drawing the same one.
        popup.addSeparator();
        final javax.swing.JCheckBoxMenuItem threat = new javax.swing.JCheckBoxMenuItem(
                labels.getString("MAP.THREAT.REACH"));
        threat.setToolTipText(labels.getString("MAP.THREAT.REACH.HINT"));
        threat.setSelected(settingsManager.getConfig(
                control.MapaControler.THREAT_SETTING, "0").equals("1"));
        // Left ENABLED under the classic style rather than greyed. Greying it while it still
        // showed ticked told the player the layer was on, gave him no way to untick it and no
        // reason why; refreshThreatOverlay suppresses the drawing under that style anyway, so the
        // tick keeps meaning "I want this" and switching back to a vector style brings it straight
        // back.
        threat.addActionListener(e -> wc.doThreatReach(threat.isSelected()));
        popup.add(threat);
        popup.show(jbOverlayStyle, 0, jbOverlayStyle.getHeight());
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        helpPopup = new javax.swing.JPopupMenu();
        didYouKnowMenuItem = new javax.swing.JMenuItem();
        whatsNewMenuItem = new javax.swing.JMenuItem();
        aboutMenuItem = new javax.swing.JMenuItem();
        infoPanel = new javax.swing.JPanel();
        labelNacao = new javax.swing.JLabel();
        labelMoney = new javax.swing.JLabel();
        labelJogador = new javax.swing.JLabel();
        labelCenario = new javax.swing.JLabel();
        labelTurno = new javax.swing.JLabel();
        labelDeadline = new javax.swing.JLabel();
        labelJogo = new javax.swing.JLabel();
        jToolBar1 = new javax.swing.JToolBar();
        jbOpen = new javax.swing.JButton();
        jbLoad = new javax.swing.JButton();
        jbSave = new javax.swing.JButton();
        jbSend = new javax.swing.JButton();
        filler2 = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        jbSaveWorld = new javax.swing.JButton();
        jbCopy = new javax.swing.JButton();
        jbCopyTeam = new javax.swing.JButton();
        jbEmailList = new javax.swing.JButton();
        jbMap = new javax.swing.JButton();
        filler4 = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        jToolBar3 = new javax.swing.JToolBar();
        jbScoreGraph = new javax.swing.JButton();
        jbScoreGraph4 = new javax.swing.JButton();
        jbScoreGraph6 = new javax.swing.JButton();
        jbScoreGraph2 = new javax.swing.JButton();
        jbScoreGraph3 = new javax.swing.JButton();
        jbScoreGraph1 = new javax.swing.JButton();
        jbScoreGraph5 = new javax.swing.JButton();
        filler1 = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        jToolBar2 = new javax.swing.JToolBar();
        togglePathPj = new javax.swing.JToggleButton();
        togglePathPjFuture = new javax.swing.JToggleButton();
        togglePathArmy = new javax.swing.JToggleButton();
        togglePathResources = new javax.swing.JToggleButton();
        toggleShowCityCap = new javax.swing.JToggleButton();
        toggleFogWar = new javax.swing.JToggleButton();
        toggleScouts = new javax.swing.JToggleButton();
        toggleDisplayPortrait = new javax.swing.JToggleButton();
        cityDevelopmentNationCombo = new javax.swing.JComboBox<>();
        cityDevelopmentStateCombo = new javax.swing.JComboBox<>();
        filler3 = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        jbHexview = new javax.swing.JButton();
        jbConfigs = new javax.swing.JButton();
        jbAbout = new javax.swing.JButton();
        splitMainPanel = new javax.swing.JSplitPane();
        jlLeft = new javax.swing.JLabel();
        jlRight = new javax.swing.JLabel();
        statusBar = new javax.swing.JPanel();
        statusLabel = new javax.swing.JLabel();
        jlActionCountPlaceholder = new javax.swing.JLabel();
        orderSyncIndicator = new javax.swing.JLabel();

        didYouKnowMenuItem.setText("jMenuItem1");
        helpPopup.add(didYouKnowMenuItem);

        whatsNewMenuItem.setText("jMenuItem2");
        helpPopup.add(whatsNewMenuItem);

        aboutMenuItem.setText("jMenuItem3");
        helpPopup.add(aboutMenuItem);

        setPreferredSize(new java.awt.Dimension(1024, 768));

        infoPanel.setBackground(new java.awt.Color(204, 204, 255));

        labelNacao.setText(labels.getString("NACAO")); // NOI18N

        labelMoney.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("labels"); // NOI18N
        labelMoney.setText(bundle.getString("MONEY")); // NOI18N
        labelMoney.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);

        labelJogador.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        labelJogador.setText(labels.getString("JOGADOR")); // NOI18N
        labelJogador.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);

        labelCenario.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        labelCenario.setText(labels.getString("CENARIO")); // NOI18N
        labelCenario.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);

        labelTurno.setText(labels.getString("TURNO")); // NOI18N
        labelTurno.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        labelDeadline.setText(labels.getString("TURNO")); // NOI18N
        labelDeadline.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        labelJogo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        labelJogo.setText(labels.getString("JOGO")); // NOI18N
        labelJogo.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);

        jToolBar1.setRollover(true);

        jbOpen.setText(labels.getString("ABRIR.TURNO")); // NOI18N
        jbOpen.setToolTipText(labels.getString("ABRIR.TURNO.TOOLTIP")); // NOI18N
        jbOpen.setActionCommand("jbOpen");
        jbOpen.setFocusable(false);
        jbOpen.setName("jbOpen"); // NOI18N
        jToolBar1.add(jbOpen);

        jbLoad.setText(labels.getString("CARREGAR.ACOES")); // NOI18N
        jbLoad.setToolTipText(labels.getString("CARREGAR.ACOES.TOOLTIP")); // NOI18N
        jbLoad.setActionCommand("jbLoad");
        jbLoad.setEnabled(false);
        jbLoad.setFocusable(false);
        jbLoad.setName("jbLoad"); // NOI18N
        jToolBar1.add(jbLoad);

        jbSave.setText(labels.getString("SALVAR.ACOES")); // NOI18N
        jbSave.setToolTipText(labels.getString("SALVAR.ACOES.TOOLTIP")); // NOI18N
        jbSave.setActionCommand("jbSave");
        jbSave.setEnabled(false);
        jbSave.setFocusable(false);
        jbSave.setName("jbSave"); // NOI18N
        jToolBar1.add(jbSave);

        jbSend.setText(labels.getString("ENVIAR.ACOES")); // NOI18N
        jbSend.setToolTipText(labels.getString("ENVIAR.ACOES.TOOLTIP")); // NOI18N
        jbSend.setActionCommand("jbSend");
        jbSend.setEnabled(false);
        jbSend.setFocusable(false);
        jbSend.setName("jbSend"); // NOI18N
        jToolBar1.add(jbSend);
        jToolBar1.add(filler2);

        jbSaveWorld.setText(labels.getString("SALVAR.WORLD")); // NOI18N
        jbSaveWorld.setToolTipText(labels.getString("SALVAR.WORLD.TOOLTIP")); // NOI18N
        jbSaveWorld.setActionCommand("jbSaveWorld");
        jbSaveWorld.setEnabled(false);
        jbSaveWorld.setFocusable(false);
        jbSaveWorld.setName("jbSaveWorld"); // NOI18N
        jToolBar1.add(jbSaveWorld);

        jbCopy.setText(labels.getString("COPIAR.ACOES")); // NOI18N
        jbCopy.setToolTipText(labels.getString("COPIAR.ACOES.TOOLTIP")); // NOI18N
        jbCopy.setActionCommand("jbCopy");
        jbCopy.setEnabled(false);
        jbCopy.setFocusable(false);
        jbCopy.setName("jbCopy"); // NOI18N
        jToolBar1.add(jbCopy);

        jbCopyTeam.setText(labels.getString("COPIAR.ACOES")); // NOI18N
        jbCopyTeam.setToolTipText(labels.getString("COPIAR.ACOES.TOOLTIP")); // NOI18N
        jbCopyTeam.setActionCommand("jbCopyTeam");
        jbCopyTeam.setEnabled(false);
        jbCopyTeam.setFocusable(false);
        jbCopyTeam.setName("jbCopy"); // NOI18N
        jToolBar1.add(jbCopyTeam);

        jbEmailList.setToolTipText(labels.getString("COPIAR.EMAILS.TOOLTIP")); // NOI18N
        jbEmailList.setActionCommand("jbEmailList");
        jbEmailList.setEnabled(false);
        jbEmailList.setFocusable(false);
        jbEmailList.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbEmailList.setName("jbEmailList"); // NOI18N
        jbEmailList.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar1.add(jbEmailList);

        jbMap.setText(labels.getString("SALVAR.MAPA")); // NOI18N
        jbMap.setToolTipText(labels.getString("SALVAR.MAPA.TOOLTIP")); // NOI18N
        jbMap.setActionCommand("jbExportMap");
        jbMap.setEnabled(false);
        jbMap.setFocusable(false);
        jbMap.setName("jbExportMap"); // NOI18N
        jToolBar1.add(jbMap);
        jToolBar1.add(filler4);

        jToolBar3.setRollover(true);

        jbScoreGraph.setToolTipText(labels.getString("PONTOS.VITORIA")); // NOI18N
        jbScoreGraph.setActionCommand("jbScoreGraph");
        jbScoreGraph.setFocusable(false);
        jbScoreGraph.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph.setName("jbScoreGraph"); // NOI18N
        jbScoreGraph.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph);

        jbScoreGraph4.setToolTipText(labels.getString("PONTOS.KEYCITY")); // NOI18N
        jbScoreGraph4.setActionCommand("jbGraphKeyCityPerNation");
        jbScoreGraph4.setEnabled(false);
        jbScoreGraph4.setFocusable(false);
        jbScoreGraph4.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph4.setName("jbGraphKeyCityPerNation"); // NOI18N
        jbScoreGraph4.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph4);

        jbScoreGraph6.setToolTipText(labels.getString("PONTOS.VITORIA.OVERVIEW")); // NOI18N
        jbScoreGraph6.setActionCommand("jbGraphVictoryOverview");
        jbScoreGraph6.setEnabled(false);
        jbScoreGraph6.setFocusable(false);
        jbScoreGraph6.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph6.setName("jbGraphKeyCityPerNation"); // NOI18N
        jbScoreGraph6.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph6);

        jbScoreGraph2.setToolTipText(labels.getString("PONTOS.VITORIA.GAME")); // NOI18N
        jbScoreGraph2.setActionCommand("jbGraphAllTurns");
        jbScoreGraph2.setEnabled(false);
        jbScoreGraph2.setFocusable(false);
        jbScoreGraph2.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph2.setName("jbGraphAllTurns"); // NOI18N
        jbScoreGraph2.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph2);

        jbScoreGraph3.setToolTipText(labels.getString("PONTOS.DOMINATION.BATTLEROYAL.TEAM")); // NOI18N
        jbScoreGraph3.setActionCommand("jbGraphDomination");
        jbScoreGraph3.setEnabled(false);
        jbScoreGraph3.setFocusable(false);
        jbScoreGraph3.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph3.setName("jbGraphDomination"); // NOI18N
        jbScoreGraph3.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph3);

        jbScoreGraph1.setToolTipText(labels.getString("PONTOS.VITORIA.TEAM")); // NOI18N
        jbScoreGraph1.setActionCommand("jbGraphSingleTurn");
        jbScoreGraph1.setEnabled(false);
        jbScoreGraph1.setFocusable(false);
        jbScoreGraph1.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph1.setName("jbGraphSingleTurn"); // NOI18N
        jbScoreGraph1.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph1);

        jbScoreGraph5.setToolTipText(labels.getString("PONTOS.KEYCITY.TEAM")); // NOI18N
        jbScoreGraph5.setActionCommand("jbGraphKeyCityPerTeam");
        jbScoreGraph5.setEnabled(false);
        jbScoreGraph5.setFocusable(false);
        jbScoreGraph5.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jbScoreGraph5.setName("jbGraphKeyCityPerTeam"); // NOI18N
        jbScoreGraph5.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar3.add(jbScoreGraph5);

        jToolBar1.add(jToolBar3);
        jToolBar1.add(filler1);

        jToolBar2.setRollover(true);

        togglePathPj.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_path_pj.png"))); // NOI18N
        togglePathPj.setSelected(isPcPathSelected());
        togglePathPj.setToolTipText(bundle.getString("SETTINGS.MAP.PCPATH")); // NOI18N
        togglePathPj.setActionCommand("pcPathDraw");
        togglePathPj.setEnabled(false);
        togglePathPj.setFocusable(false);
        togglePathPj.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        togglePathPj.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(togglePathPj);

        togglePathPjFuture.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_path_pj_2.png"))); // NOI18N
        togglePathPjFuture.setSelected(isPcPathFutureSelected());
        togglePathPjFuture.setToolTipText(bundle.getString("SETTINGS.MAP.PCPATH.FUTURE")); // NOI18N
        togglePathPjFuture.setActionCommand("pcPathDraw");
        togglePathPjFuture.setEnabled(false);
        togglePathPjFuture.setFocusable(false);
        togglePathPjFuture.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        togglePathPjFuture.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(togglePathPjFuture);

        togglePathArmy.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_path_army.png"))); // NOI18N
        togglePathArmy.setSelected(true);
        togglePathArmy.setToolTipText(bundle.getString("SETTINGS.MAP.ARMYPATHORDER.TOOLTIP")); // NOI18N
        togglePathArmy.setActionCommand("drawPathArmy");
        togglePathArmy.setEnabled(false);
        togglePathArmy.setFocusable(false);
        togglePathArmy.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        togglePathArmy.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(togglePathArmy);

        togglePathResources.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/write-document-20x20.png"))); // NOI18N
        togglePathResources.setSelected(isResourcePathSelected());
        togglePathResources.setToolTipText(bundle.getString("SETTINGS.MAP.PCPATH.TOOLTIP")); // NOI18N
        togglePathResources.setActionCommand("drawPathResources");
        togglePathResources.setEnabled(false);
        togglePathResources.setFocusable(false);
        togglePathResources.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        togglePathResources.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(togglePathResources);

        toggleShowCityCap.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_redfog.png"))); // NOI18N
        toggleShowCityCap.setSelected(isShowCityCapSelected());
        toggleShowCityCap.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.SHOWCITYCAP")); // NOI18N
        toggleShowCityCap.setActionCommand("drawShowCityCap");
        toggleShowCityCap.setEnabled(false);
        toggleShowCityCap.setFocusable(false);
        toggleShowCityCap.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        toggleShowCityCap.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(toggleShowCityCap);

        toggleFogWar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_fog.png"))); // NOI18N
        toggleFogWar.setSelected(isFogOfWarSelected());
        toggleFogWar.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.FOGOFWAR")); // NOI18N
        toggleFogWar.setActionCommand("drawFogWar");
        toggleFogWar.setEnabled(false);
        toggleFogWar.setFocusable(false);
        toggleFogWar.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        toggleFogWar.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(toggleFogWar);

        toggleScouts.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/hex_scout.png"))); // NOI18N
        toggleScouts.setSelected(isScoutsSelected());
        toggleScouts.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.SCOUT.TOOLTIP")); // NOI18N
        toggleScouts.setActionCommand("drawScoutTargets");
        toggleScouts.setEnabled(false);
        toggleScouts.setFocusable(false);
        toggleScouts.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        toggleScouts.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(toggleScouts);
        toggleScouts.getAccessibleContext().setAccessibleDescription("Enable scouts on map");

        toggleDisplayPortrait.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/display_portrait.png"))); // NOI18N
        toggleDisplayPortrait.setSelected(isDisplayPortraitsSelected());
        toggleDisplayPortrait.setToolTipText(bundle.getString("SETTINGS.DISPLAY.SHOWPORTRAITS")); // NOI18N
        toggleDisplayPortrait.setActionCommand("drawDisplayPortraits");
        toggleDisplayPortrait.setEnabled(false);
        toggleDisplayPortrait.setFocusable(false);
        toggleDisplayPortrait.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        toggleDisplayPortrait.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jToolBar2.add(toggleDisplayPortrait);

        cityDevelopmentNationCombo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));
        jToolBar2.add(cityDevelopmentNationCombo);

        cityDevelopmentStateCombo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));
        jToolBar2.add(cityDevelopmentStateCombo);

        jToolBar1.add(jToolBar2);
        jToolBar1.add(filler3);

        jbHexview.setText(bundle.getString("MENU.HEXVIEW")); // NOI18N
        jbHexview.setToolTipText(bundle.getString("MENU.HEXVIEW.TOOLTIP")); // NOI18N
        jbHexview.setActionCommand("jbHexview");
        jbHexview.setEnabled(false);
        jbHexview.setFocusable(false);
        jbHexview.setName("jbConfig"); // NOI18N
        jToolBar1.add(jbHexview);

        jbConfigs.setText(bundle.getString("MENU.CONFIG")); // NOI18N
        jbConfigs.setToolTipText(bundle.getString("MENU.CONFIG.TOOLTIP")); // NOI18N
        jbConfigs.setActionCommand("jbConfig");
        jbConfigs.setFocusable(false);
        jbConfigs.setName("jbConfig"); // NOI18N
        jToolBar1.add(jbConfigs);

        jbAbout.setText(labels.getString("MENU.ABOUT")); // NOI18N
        jbAbout.setToolTipText(labels.getString("MENU.ABOUT.TOOLTIP")); // NOI18N
        jbAbout.setActionCommand("jbAbout");
        jbAbout.setFocusable(false);
        jbAbout.setName("jbAbout"); // NOI18N
        jToolBar1.add(jbAbout);

        javax.swing.GroupLayout infoPanelLayout = new javax.swing.GroupLayout(infoPanel);
        infoPanel.setLayout(infoPanelLayout);
        infoPanelLayout.setHorizontalGroup(
            infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(infoPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(infoPanelLayout.createSequentialGroup()
                        .addComponent(labelTurno, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(15, 15, 15)
                        .addComponent(labelDeadline, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(infoPanelLayout.createSequentialGroup()
                        .addComponent(labelNacao, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(3, 3, 3)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(labelJogo, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelCenario, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(labelMoney, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelJogador, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
            .addComponent(jToolBar1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        infoPanelLayout.setVerticalGroup(
            infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(infoPanelLayout.createSequentialGroup()
                .addComponent(jToolBar1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(labelJogo, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(labelNacao, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addComponent(labelJogador, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(infoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(labelCenario, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelMoney, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelTurno, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelDeadline, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );

        splitMainPanel.setDividerSize(8);
        splitMainPanel.setAutoscrolls(true);
        splitMainPanel.setMinimumSize(new java.awt.Dimension(0, 0));
        splitMainPanel.setOneTouchExpandable(true);
        splitMainPanel.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                splitMainPanelPropertyChange(evt);
            }
        });

        jlLeft.setToolTipText("Open.");
        splitMainPanel.setLeftComponent(jlLeft);

        jlRight.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        splitMainPanel.setRightComponent(jlRight);

        statusBar.setBackground(new java.awt.Color(204, 204, 255));

        statusLabel.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        statusLabel.setText(labels.getString("STATUS.MESSAGES")); // NOI18N

        jlActionCountPlaceholder.setBackground(new java.awt.Color(204, 204, 255));
        jlActionCountPlaceholder.setText(String.format("%s: 0 / 0 ", labels.getString("ACOES")));

        orderSyncIndicator.setText("orderSyncIndicator");

        javax.swing.GroupLayout statusBarLayout = new javax.swing.GroupLayout(statusBar);
        statusBar.setLayout(statusBarLayout);
        statusBarLayout.setHorizontalGroup(
            statusBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(statusBarLayout.createSequentialGroup()
                .addComponent(statusLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jlActionCountPlaceholder)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(orderSyncIndicator))
        );
        statusBarLayout.setVerticalGroup(
            statusBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(statusBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                .addComponent(statusLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jlActionCountPlaceholder, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(orderSyncIndicator))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(infoPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(splitMainPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(statusBar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(infoPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(splitMainPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 648, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(statusBar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void splitMainPanelPropertyChange(java.beans.PropertyChangeEvent evt) {//GEN-FIRST:event_splitMainPanelPropertyChange
        if (dadosGui != null && evt.getPropertyName().equals(javax.swing.JSplitPane.DIVIDER_LOCATION_PROPERTY)) {
            String splitWidth = evt.getNewValue().toString();
            LOG.debug("Split pane divisor modified to " + splitWidth + " px.");
            if (Integer.parseInt(splitWidth) > 0) {
                SettingsManager.getInstance().setConfig("splitSize", splitWidth);
            }
        }
    }//GEN-LAST:event_splitMainPanelPropertyChange

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JMenuItem aboutMenuItem;
    private javax.swing.JComboBox<String> cityDevelopmentNationCombo;
    private javax.swing.JComboBox<String> cityDevelopmentStateCombo;
    private javax.swing.JMenuItem didYouKnowMenuItem;
    private javax.swing.Box.Filler filler1;
    private javax.swing.Box.Filler filler2;
    private javax.swing.Box.Filler filler3;
    private javax.swing.Box.Filler filler4;
    private javax.swing.JPopupMenu helpPopup;
    private javax.swing.JPanel infoPanel;
    private javax.swing.JToolBar jToolBar1;
    private javax.swing.JToolBar jToolBar2;
    private javax.swing.JToolBar jToolBar3;
    private javax.swing.JButton jbAbout;
    private javax.swing.JButton jbConfigs;
    private javax.swing.JButton jbCopy;
    private javax.swing.JButton jbCopyTeam;
    private javax.swing.JButton jbEmailList;
    private javax.swing.JButton jbHexview;
    private javax.swing.JButton jbLoad;
    private javax.swing.JButton jbMap;
    private javax.swing.JButton jbOpen;
    private javax.swing.JButton jbSave;
    private javax.swing.JButton jbSaveWorld;
    private javax.swing.JButton jbScoreGraph;
    private javax.swing.JButton jbScoreGraph1;
    private javax.swing.JButton jbScoreGraph2;
    private javax.swing.JButton jbScoreGraph3;
    private javax.swing.JButton jbScoreGraph4;
    private javax.swing.JButton jbScoreGraph5;
    private javax.swing.JButton jbScoreGraph6;
    private javax.swing.JButton jbSend;
    private javax.swing.JLabel jlActionCountPlaceholder;
    private javax.swing.JLabel jlLeft;
    private javax.swing.JLabel jlRight;
    private javax.swing.JLabel labelCenario;
    private javax.swing.JLabel labelDeadline;
    private javax.swing.JLabel labelJogador;
    private javax.swing.JLabel labelJogo;
    private javax.swing.JLabel labelMoney;
    private javax.swing.JLabel labelNacao;
    private javax.swing.JLabel labelTurno;
    private javax.swing.JLabel orderSyncIndicator;
    private javax.swing.JSplitPane splitMainPanel;
    private javax.swing.JPanel statusBar;
    private javax.swing.JLabel statusLabel;
    private javax.swing.JToggleButton toggleDisplayPortrait;
    private javax.swing.JToggleButton toggleFogWar;
    private javax.swing.JToggleButton togglePathArmy;
    private javax.swing.JToggleButton togglePathPj;
    private javax.swing.JToggleButton togglePathPjFuture;
    private javax.swing.JToggleButton togglePathResources;
    private javax.swing.JToggleButton toggleScouts;
    private javax.swing.JToggleButton toggleShowCityCap;
    private javax.swing.JMenuItem whatsNewMenuItem;
    // End of variables declaration//GEN-END:variables

    public void iniciaConfig() {
        LOG.info(labels.getString("INICIALIZANDO.GUI"));
        //infopanel
        this.labelCenario.setText(String.format("%s: %s", labels.getString("CENARIO"), wc.getCenarioNome()));
        if (wc.isGameOver()) {
            this.labelDeadline.setText(String.format(labels.getString("GAMEOVER"), wc.getTurno()));
            applyInfoBar(true);
        } else if (wc.isJogadorAtivoEliminado()) {
            this.labelDeadline.setText(String.format(labels.getString("GAMEOVER.PLAYER"), wc.getTurno()));
            applyInfoBar(true);
        } else if (wc.getDeadlineDaysRemaining() > 0) {
            this.labelDeadline.setText(String.format(labels.getString("PARTIDA.LABEL.DEADLINE"), wc.getDeadlineDaysRemaining(), wc.getDeadline()));
            applyInfoBar(false);
        } else {
            this.labelDeadline.setText(String.format(labels.getString("PARTIDA.LABEL.DEADLINE.NOW"), wc.getDeadline()));
            applyInfoBar(true);
        }
        this.labelTurno.setText(String.format("%s: %s / %s", labels.getString("TURNO"), wc.getTurno(), wc.getTurnoMax()));
        this.labelJogador.setText(String.format("%s: %s", labels.getString("JOGADOR"), wc.getJogadorAtivoNome()));
        //just pre-load with some dummy data. Will be replaced later.
        final String labelActionsCost = String.format(labels.getString("MENU.ACTION.COST"), wc.getJogadorAtivoNome(), 0);
        this.setLabelMoney(labelActionsCost);
        this.labelJogo.setText(String.format("%s: %s", labels.getString("JOGO"), wc.getPartidaNome()));
        if (wc.getNacoesJogadorAtivoQtd() < 4) {
            this.labelNacao.setText(String.format("%s: %s", labels.getString("NACAO"), wc.getNacoesJogadorAtivoNome()));
        } else {
            //too many names to display
            this.labelNacao.setText(String.format("%s: %s", labels.getString("NACAO"), wc.getNacoesJogadorAtivoQtd() + " ... "));
        }

        MapaControler mapaControl = WorldFacadeCounselor.getInstance().getMapaControler();//new MapaControler(this); //
        if (mapaControl == null) {
            mapaControl = new MapaControler(this);
        } else {
            mapaControl.initialize(this);
        }

        //   MapaControler mapaControl = new MapaControler(this);
        WorldFacadeCounselor.getInstance().setMapaControler(mapaControl);
        MainMapaGui mapaGui = new MainMapaGui();
        resetCityDevelopmentControls();
        //Monta área do mapa
        mapFallback = mapaGui;
        this.splitMainPanel.setRightComponent(alternateMapRenderer == null ? mapaGui : alternateMapRenderer);
        // Monta tabbed panel para dados
        this.dadosGui = new MainDadosGui();
        this.splitMainPanel.setLeftComponent(this.dadosGui);
        this.tabPersonagem = this.dadosGui.getTabPersonagem();

        //habilita o toolbar
        jbLoad.setEnabled(true);
        jbSave.setEnabled(true);
        jbSave.setVisible(!SettingsManager.getInstance().isAutoSaveActions());

        if (SettingsManager.getInstance().isWorldBuilder()) {
            jbSaveWorld.setEnabled(true);
        } else {
            jbSaveWorld.setEnabled(false);
            jbSaveWorld.setVisible(false);
        }
        jbMap.setEnabled(true);
        jbScoreGraph.setEnabled(true);
        jbScoreGraph1.setEnabled(true); // repurposed: Victory Dashboard
        jbScoreGraph2.setEnabled(true);
        //the domination chart is about the SCORING, so a locked-team game on ;VCP; gets it too
        jbScoreGraph3.setEnabled(wc.isVictoryByCityPoints());
        jbScoreGraph4.setEnabled(true);
        jbScoreGraph5.setEnabled(false);
        jbScoreGraph6.setEnabled(true);
        jbHexview.setEnabled(true);
        jbCopy.setEnabled(true);
        jbCopyTeam.setEnabled(true);
        jbEmailList.setEnabled(true);
        jbSend.setEnabled(true);
        jbAbout.setEnabled(true);
        jbHexview.setEnabled(true);
        jbConfigs.setEnabled(true);

        togglePathPj.setEnabled(true);
        togglePathPjFuture.setEnabled(true);
        togglePathArmy.setEnabled(true);
        togglePathResources.setEnabled(true);
        toggleFogWar.setEnabled(true);
        toggleShowCityCap.setEnabled(true);
        toggleScouts.setEnabled(true);
        toggleDisplayPortrait.setEnabled(true);

        // Joga a janela toda para a esquerda = 0
        // divide a janela ao meio = -1
        //        this.splitMainPanel.setDividerLocation(55555);
        int splitWid = SysApoio.parseInt(SettingsManager.getInstance().getConfig("splitSize", "660"));
        this.splitMainPanel.setDividerLocation(splitWid);
        doMinimizeMap();
        // Build the vector overlays for the turn that was just opened.
        //
        // They are refreshed on ACTIONS_MAP_REDRAW, and NOTHING sends that at load - every sender is
        // an order action or a map toggle. That was invisible while the only overlays were the scout
        // footprints and the converging-move markers, because both are drawn from the player's OWN
        // orders and a freshly opened turn has none. Threat reach is drawn from where the ENEMY is
        // standing, so it is the first overlay with something to say the moment the file opens, and
        // without this it stayed blank - with its menu item ticked - until the player happened to
        // save an order or flip another map toggle.
        //
        // Last in iniciaConfig on purpose: MainMapaGui's constructor is what calls setTabGui, so the
        // map controller has no tab to draw into before that line above.
        //
        // Guarded. iniciaConfig runs INSIDE doOpenFile's try, before currentResultsFile is set and
        // before the saved orders are reloaded, so an exception escaping here would be caught far
        // away as "unexpected error" with the new world already painted and the client still
        // pointing at the previous file. The overlays are a drawing; they give up on themselves
        // rather than on the open.
        try {
            DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.ACTIONS_MAP_REDRAW);
        } catch (RuntimeException ex) {
            LOG.warn("Load-time overlay refresh failed: " + ex);
        }
    }

    public void doMinimizeMap() {
        if (SettingsManager.getInstance().getConfig("minimizeMapOnStart", "0").equals("1")) {
            //configuracoes para o autoloader
            this.splitMainPanel.addComponentListener(new ComponentListener() {
                @Override
                public void componentHidden(ComponentEvent e) {
                }

                @Override
                public void componentMoved(ComponentEvent e) {
                }

                @Override
                public void componentResized(ComponentEvent e) {
                    splitMainPanel.setDividerLocation(1.0);
                }

                @Override
                public void componentShown(ComponentEvent e) {
                    splitMainPanel.setDividerLocation(1.0);
                }
            });
            //configuracoes caso esteja abvrindo outro turno com a interface ja exibida.
            //forcando atualizacao das labels para nao alterar oe stado do splitpanel
            this.validate();
            this.setVisible(true);
            BasicSplitPaneUI uiTest = (BasicSplitPaneUI) this.splitMainPanel.getUI();
            Container divider = uiTest.getDivider();
            JButton max = (JButton) divider.getComponent(1);
            max.doClick();
        }
    }

    public TabPersonagensGui getTabPersonagem() {
        return this.tabPersonagem;
    }

    public void setStatusMsg(String txt) {
        statusLabel.setText(txt);
    }

    public void cancelPendingSettings() { wc.cancelPendingSettings(); }

    private String openFileName = "";
    private String updateVersion = "";

    /**
     * Sets the currently open game file shown in the window title.
     */
    public void setOpenFileName(String fileName) {
        this.openFileName = (fileName == null) ? "" : fileName;
        refreshWindowTitle();
    }

    /**
     * The currently open game file name (e.g. "game_884_13.gurgel.rr.egf"), or
     * "" if none.
     */
    public String getOpenFileName() {
        return openFileName;
    }

    /**
     * Flags that a newer Counselor release is available (version like "2.865");
     * shown in title + status bar.
     */
    public void setUpdateAvailable(String version) {
        setUpdateAvailable(version, true);
    }

    /**
     * As above, with the toast suppressed. The About box's "check for updates" button already
     * shows the result and its own download action, and its dialog sits over this window - a toast
     * underneath it would be both redundant and half hidden. The title and status bar still update,
     * so the main window agrees with what the dialog says.
     */
    public void setUpdateAvailable(String version, boolean toast) {
        this.updateVersion = (version == null) ? "" : version;
        if (!this.updateVersion.isEmpty()) {
            String msg = String.format(labels.getString("UPDATE.AVAILABLE"), this.updateVersion);
            setStatusMsg(msg);
            if (toast) {
                String toastMsg = String.format(labels.getString("UPDATE.AVAILABLE.CLICK"), this.updateVersion);
                gui.services.Toast.show(javax.swing.SwingUtilities.getWindowAncestor(this), toastMsg, null,
                        () -> control.services.UpdateDownloader.start(this, labels));
            }
        }
        refreshWindowTitle();
    }

    private void refreshWindowTitle() {
        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(this);
        if (!(w instanceof java.awt.Frame)) {
            return;
        }
        String base = updateVersion.isEmpty()
                ? "Counselor"
                : String.format(labels.getString("UPDATE.AVAILABLE"), updateVersion);
        ((java.awt.Frame) w).setTitle(openFileName.isEmpty() ? base : base + " - " + openFileName);
    }

    /**
     * Re-apply the window title once this panel is attached to its frame.
     * Autoload (file-association / properties.config) opens the EGF inside the
     * constructor, before PbmApplication calls setContentPane()/setVisible(),
     * so refreshWindowTitle() there finds no frame ancestor and no-ops.
     * addNotify() fires during frame.pack(), when getWindowAncestor() resolves,
     * so the stored openFileName is applied then.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        refreshWindowTitle();
    }

    /**
     * Re-apply the window title after the frame is fully realized and visible.
     * addNotify() during frame.pack() proved unreliable for the autoload /
     * file-association (double-click) path: the title set re-entrantly while
     * the frame's native peer is still being created did not stick, so a
     * double-clicked EGF stayed "Counselor" instead of "Counselor - filename".
     * PbmApplication calls this once after frame.setVisible(true), where the
     * ancestor resolves and nothing re-titles after.
     */
    public void applyWindowTitle() {
        refreshWindowTitle();
    }

    // The info bar uses lavender on light themes and dark slate on a FlatLaf dark theme; the urgent
    // (deadline-due / game-over) state uses orange on light and dark amber on dark. Whatever the
    // background, applyInfoBar() sets EVERY bar label's foreground to match, so nothing turns
    // invisible - the previous bug was FlatDark's light default text on the bright orange urgent bar.
    private static final Color INFO_BG_LIGHT = new Color(204, 204, 255);
    private static final Color INFO_BG_DARK = new Color(0x2b3a55);
    private static final Color INFO_URGENT_LIGHT = Color.orange;
    private static final Color INFO_URGENT_DARK = new Color(0x7a4a12);
    private static final Color INFO_MONEY_NEG_DARK = new Color(0xFF6B6B); // brighter red, legible on dark bars

    private Color infoBarFg = Color.black; // current info-bar text color, kept in sync by applyInfoBar

    static Color infoNormalBg() {
        return com.formdev.flatlaf.FlatLaf.isLafDark() ? INFO_BG_DARK : INFO_BG_LIGHT;
    }

    static Color infoNormalFg() {
        return com.formdev.flatlaf.FlatLaf.isLafDark() ? Color.WHITE : Color.black;
    }

    /**
     * Set the info-bar background and every label's foreground together so the
     * bar stays readable on any theme. urgent=true for the deadline-due /
     * game-over warning colors.
     */
    private void applyInfoBar(boolean urgent) {
        boolean dark = com.formdev.flatlaf.FlatLaf.isLafDark();
        Color bg = urgent ? (dark ? INFO_URGENT_DARK : INFO_URGENT_LIGHT) : infoNormalBg();
        infoBarFg = urgent ? (dark ? Color.WHITE : Color.black) : infoNormalFg();
        infoPanel.setBackground(bg);
        labelNacao.setForeground(infoBarFg);
        labelTurno.setForeground(infoBarFg);
        labelCenario.setForeground(infoBarFg);
        labelJogador.setForeground(infoBarFg);
        labelJogo.setForeground(infoBarFg);
        labelDeadline.setForeground(infoBarFg);
        setLabelMoney(labelMoney.getText()); // re-apply money color against the new bar foreground
        infoPanel.repaint();
    }

    public void setLabelMoney(String txt) {
        // Positive cost in the bar's normal text color; negative (over budget) in red - brightened on
        // dark themes so it stays legible over the dark slate / amber bar instead of muddy deep red.
        Color neg = com.formdev.flatlaf.FlatLaf.isLafDark() ? INFO_MONEY_NEG_DARK : Color.red;
        this.labelMoney.setForeground(SysApoio.parseInt(txt) > 0 ? infoBarFg : neg);
        this.labelMoney.setText(txt);
    }

    private void doLoadTeaser() {
        final ImageIcon teaser = ImageManager.getInstance().getTeaser();
        //Gera o mapa
        Dimension tamanho = new Dimension(teaser.getIconWidth(), teaser.getIconHeight());
        this.splitMainPanel.setPreferredSize(tamanho);
        this.jlRight.setSize(tamanho);
        this.jlRight.setIcon(teaser);
    }

    public void setActionsCount(float actionCount, float slotCount) {
        jlActionCounter.setPercent(actionCount, slotCount);
        jlActionCounter.setText(String.format("%s: %s / %s ", labels.getString("ACOES"), (int) actionCount, (int) slotCount));
    }

    /**
     * Order-sync indicator (loaded orders vs. what the server holds). The
     * controller drives this on load / edit / send. Rendered on the far-right
     * status-bar label: a state-coloured dot plus the localized state word (the
     * text follows the theme foreground, so it stays legible white-on-dark /
     * black-on-light) plus a tooltip - never colour-only.
     */
    public void setOrderSyncState(control.services.OrdersHashService.OrderSyncState state) {
        this.orderSyncState = state;
        if (orderSyncIndicator == null) {
            return;
        }
        javax.swing.SwingUtilities.invokeLater(() -> renderOrderSync(state));
    }

    private control.services.OrdersHashService.OrderSyncState orderSyncState
            = control.services.OrdersHashService.OrderSyncState.UNKNOWN;

    private void renderOrderSync(control.services.OrdersHashService.OrderSyncState state) {
        String key;
        Color dot;
        switch (state) {
            case SENT:
                key = "ORDERSYNC.SENT";
                dot = new Color(0x2E9E44);
                break; // green
            case PENDING:
                key = "ORDERSYNC.PENDING";
                dot = new Color(0xD9920A);
                break; // amber
            case NO_TOKEN:
                key = "ORDERSYNC.NOTOKEN";
                dot = new Color(0xC62828);
                break; // red
            default:
                key = "ORDERSYNC.UNKNOWN";
                dot = new Color(0x9E9E9E);
                break; // grey
        }
        orderSyncIndicator.setIcon(makeDot(dot));
        orderSyncIndicator.setText(labels.getString(key) + " ");
        orderSyncIndicator.setToolTipText(labels.getString(key + ".TOOLTIP"));
        // Submit button (jbSend) at-rest tint follows the same order-sync colour as this indicator.
        // While a "ready" blink is running it owns the icon, so just remember the target and let the
        // blink settle onto it when it ends (avoids a stale/racing tint).
        submitSyncColor = dot;
        if (submitBlinkTimer == null || !submitBlinkTimer.isRunning()) {
            recolorSubmit(dot);
        }
    }

    // --- Submit button (jbSend) feedback -------------------------------------------------------------
    // (code-only; no .form change) At rest, the cloud-upload glyph is tinted to the current order-sync
    // colour (#2). When orders become ready, it blinks blue<->grey in lock-step with the ready toast (#1),
    // then settles back to the at-rest colour.
    private java.awt.Color submitSyncColor = new java.awt.Color(0x9E9E9E); // grey until the first sync render
    private javax.swing.Timer submitBlinkTimer;

    private void recolorSubmit(java.awt.Color c) {
        if (jbSend != null) {
            if (gui.services.SvgIcon.recolor(jbSend.getIcon(), c)) jbSend.repaint();
            else jbSend.setIcon(gui.services.SvgIcon.colored("cloud-upload", TOOLBAR_ICON_SIZE, c));
        }
    }

    /**
     * Blink jbSend blue&lt;-&gt;grey using the ready toast's exact palette +
     * cadence (Toast.FLASH_*), so the button and the toast pulse together, then
     * settle on the current order-sync colour. Called by the controller at the
     * "orders ready" moment (once per turn).
     */
    public void blinkSubmitReady() {
        if (jbSend == null) {
            return;
        }
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (submitBlinkTimer != null && submitBlinkTimer.isRunning()) {
                submitBlinkTimer.stop(); // never stack blinks
            }
            final int[] ticks = {gui.services.Toast.FLASH_TICKS};
            submitBlinkTimer = new javax.swing.Timer(gui.services.Toast.FLASH_INTERVAL_MS, null);
            submitBlinkTimer.addActionListener(e -> {
                if (ticks[0] <= 0) {
                    submitBlinkTimer.stop();
                    recolorSubmit(submitSyncColor); // settle to the at-rest sync colour (#2)
                    return;
                }
                recolorSubmit((ticks[0] % 2 == 0) ? gui.services.Toast.FLASH_BG : gui.services.Toast.REST_BG);
                ticks[0]--;
            });
            submitBlinkTimer.start();
        });
    }

    /**
     * Stop any running submit blink (e.g. on turn reset) and settle the icon to
     * the at-rest colour.
     */
    public void stopSubmitBlink() {
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (submitBlinkTimer != null && submitBlinkTimer.isRunning()) {
                submitBlinkTimer.stop();
            }
            recolorSubmit(submitSyncColor);
        });
    }

    /**
     * A small filled status dot with a darker ring, so it reads on either a
     * light or dark status bar.
     */
    private static javax.swing.Icon makeDot(Color c) {
        int d = 10;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(d + 2, d + 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c);
        g.fillOval(1, 1, d, d);
        g.setColor(c.darker());
        g.drawOval(1, 1, d - 1, d - 1);
        g.dispose();
        return new javax.swing.ImageIcon(img);
    }

    private void doConfigStatusBar() {
        final ComponentFactory cf = new ComponentFactory();
        jlActionCounter = cf.getLabelGradient();
        jlActionCounter.setBackground(jlActionCountPlaceholder.getBackground());
        jlActionCounter.setForeground(jlActionCountPlaceholder.getForeground());
        jlActionCounter.setMinBarSize(SettingsManager.getInstance().getConfigAsInt("LookAndFeelFontSize", "12"));
        jlActionCounter.setText(String.format("%s: 0 / 0 ", labels.getString("ACOES")));
        jlActionCounter.setPercent(0, 0);
        //replace component in UI
        GroupLayout parLayout = (GroupLayout) statusBar.getLayout();
        parLayout.replace(jlActionCountPlaceholder, jlActionCounter);
        renderOrderSync(orderSyncState); // replace the Matisse placeholder text with the initial state
    }

    public boolean isPcPathSelected() {
        int drawPcPath = settingsManager.getConfigAsInt("drawPcPath", "1");
        return drawPcPath == 1 || drawPcPath == 2;
    }

    public boolean isResourcePathSelected() {
        int drawPath = settingsManager.getConfigAsInt("drawResourcePath", "1");
        return drawPath > 0;
    }

    /**
     * Army-movement-path overlay toggle state, persisted by doDrawArmyPaths as
     * "drawArmyMovPath" (1/0; default on). Was hardcoded to true at init, so
     * the saved choice was ignored on restart.
     */
    public boolean isArmyPathSelected() {
        return settingsManager.getConfigAsInt("drawArmyMovPath", "1") > 0;
    }

    public JToggleButton getPcPath() {
        return this.togglePathPj;
    }

    public JToggleButton getResourcePath() {
        return this.togglePathResources;
    }

    public boolean isPcPathFutureSelected() {
        int drawPcPath = settingsManager.getConfigAsInt("drawPcPath", "1");
        return drawPcPath == 1 || drawPcPath == 3;
    }

    public JToggleButton getPcPathFuture() {
        return this.togglePathPjFuture;
    }

    public boolean isFogOfWarSelected() {
        return settingsManager.getConfig("fogOfWarType", "1").equals("1");
    }

    /**
     * Scouts overlay toggle state, persisted by doScoutTargets as "drawScoutOnMap" (1/0).
     * <p>
     * The default must be "1" to match the draw side ({@code MapaControler.refreshScoutOverlay} asks
     * {@code isConfig("drawScoutOnMap", "0", "1")}, i.e. unset means draw). With "0" here the button
     * read OFF while the overlay was drawing, so the first press appeared to do nothing.
     * <p>
     * The button was also initialised from {@link #isFogOfWarSelected()} (copy-paste), which made it
     * follow the fog setting and ignore the saved choice entirely; that is fixed in the .form as well
     * as here, otherwise NetBeans regenerates the wrong call the next time the form is opened.
     */
    public boolean isScoutsSelected() {
        return settingsManager.getConfig("drawScoutOnMap", "1").equals("1");
    }

    public boolean isShowCityCapSelected() {
        return settingsManager.getConfig("showCityCap", "0").equals("1");
    }

    private void initCityDevelopmentControls() {
        toggleShowCityCap.getAccessibleContext().setAccessibleName(labels.getString("CITYDEV.TITLE"));
        cityDevelopmentNationCombo.setToolTipText(labels.getString("CITYDEV.PROFILE.HINT"));
        cityDevelopmentStateCombo.setToolTipText(labels.getString("CITYDEV.STATE.HINT"));
        cityDevelopmentNationCombo.getAccessibleContext().setAccessibleName(labels.getString("CITYDEV.PROFILE.HINT"));
        cityDevelopmentStateCombo.getAccessibleContext().setAccessibleName(labels.getString("CITYDEV.STATE.HINT"));
        cityDevelopmentNationCombo.setMaximumSize(new java.awt.Dimension(180,
                cityDevelopmentNationCombo.getPreferredSize().height));
        cityDevelopmentStateCombo.setMaximumSize(new java.awt.Dimension(240,
                cityDevelopmentStateCombo.getPreferredSize().height));
        cityDevelopmentNationCombo.addActionListener(e -> applyCityDevelopmentProfile());
        cityDevelopmentStateCombo.addActionListener(e -> {
            if (cityDevelopmentControlsLoading) return;
            String includeTowns = cityDevelopmentStateCombo.getSelectedIndex() % 2 == 1 ? "1" : "0";
            settingsManager.setConfig(gui.services.CityDevelopmentOverlay.SHOW_TOWNS, includeTowns);
            settingsManager.doConfigSave(gui.services.CityDevelopmentOverlay.SHOW_TOWNS);
            refreshCityDevelopmentProfiles(true);
            applyCityDevelopmentProfile();
        });
        toggleShowCityCap.addActionListener(e -> {
            if (toggleShowCityCap.isSelected()) {
                refreshCityDevelopmentProfiles(true);
                applyCityDevelopmentProfile();
            }
            updateCityDevelopmentControlsVisibility();
        });
        cityDevelopmentNationCombo.setVisible(false);
        cityDevelopmentStateCombo.setVisible(false);
    }

    private void resetCityDevelopmentControls() {
        cityDevelopmentControlsLoading = true;
        try {
            boolean setup = WorldFacadeCounselor.getInstance().getPartida().getTurno() == 0;
            String[] choices = setup ? new String[]{
                labels.getString("CITYDEV.CURRENT"), labels.getString("CITYDEV.CURRENT.TOWNS"),
                labels.getString("CITYDEV.PREVIEW"), labels.getString("CITYDEV.PREVIEW.TOWNS")
            } : new String[]{labels.getString("CITYDEV.CURRENT"), labels.getString("CITYDEV.CURRENT.TOWNS")};
            cityDevelopmentStateCombo.setModel(new javax.swing.DefaultComboBoxModel<>(choices));
            cityDevelopmentStateCombo.setSelectedIndex(gui.services.CityDevelopmentOverlay.showTowns() ? 1 : 0);
            cityDevelopmentStateCombo.setEnabled(true);
        } finally { cityDevelopmentControlsLoading = false; }
        refreshCityDevelopmentProfiles(false);
        updateCityDevelopmentControlsVisibility();
        applyCityDevelopmentProfile();
    }

    private void updateCityDevelopmentControlsVisibility() {
        boolean visible = toggleShowCityCap.isSelected() && WorldFacadeCounselor.getInstance().getMapaControler() != null;
        cityDevelopmentNationCombo.setVisible(visible && !cityDevelopmentNations.isEmpty());
        cityDevelopmentStateCombo.setVisible(visible);
        jToolBar2.revalidate();
        jToolBar2.repaint();
    }

    private void refreshCityDevelopmentProfiles(boolean preserveSelection) {
        var map = WorldFacadeCounselor.getInstance().getMapaControler();
        if (map == null) return;
        int oldIndex = cityDevelopmentNationCombo.getSelectedIndex() - 1;
        model.Nacao selected = preserveSelection && oldIndex >= 0 && oldIndex < cityDevelopmentNations.size()
                ? cityDevelopmentNations.get(oldIndex) : null;
        cityDevelopmentControlsLoading = true;
        try {
            cityDevelopmentNations = map.cityDevelopmentPlanningNations(cityDevelopmentStateCombo.getSelectedIndex() >= 2);
            cityDevelopmentNationCombo.removeAllItems();
            cityDevelopmentNationCombo.addItem(labels.getString("CITYDEV.ORDINARY"));
            for (var nation : cityDevelopmentNations) cityDevelopmentNationCombo.addItem(nation.getNome());
            cityDevelopmentNationCombo.setSelectedIndex(selected == null ? 0 : cityDevelopmentNations.indexOf(selected) + 1);
        } finally { cityDevelopmentControlsLoading = false; }
        updateCityDevelopmentControlsVisibility();
    }

    private void applyCityDevelopmentProfile() {
        if (cityDevelopmentControlsLoading) return;
        var map = WorldFacadeCounselor.getInstance().getMapaControler();
        if (map == null) return;
        int index = cityDevelopmentNationCombo.getSelectedIndex() - 1;
        model.Nacao nation = index >= 0 && index < cityDevelopmentNations.size() ? cityDevelopmentNations.get(index) : null;
        map.setCityDevelopmentProfile(nation, cityDevelopmentStateCombo.getSelectedIndex() >= 2);
    }

    public JToggleButton getFogOfWar() {
        return this.toggleFogWar;
    }

    public JToggleButton getShowCityCap() {
        return this.toggleShowCityCap;
    }

    public boolean isDisplayPortraitsSelected() {
        return settingsManager.getConfig("ShowCharacterPortraits", "0").equals("1");
    }

    public JToggleButton getDisplayPortraits() {
        return this.toggleDisplayPortrait;
    }

    public void setSplitPaneValue(int value) {
        this.splitMainPanel.setDividerLocation(value);
    }

    public void openEgfFile(File f) {
        persistenceCommons.SysApoio.setLoadMode("dragdrop");
        wc.doOpenFile(f);
    }

}
