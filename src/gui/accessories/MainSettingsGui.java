/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package gui.accessories;

import control.MapaControler;
import control.SettingsControler;
import java.io.File;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;

/**
 *
 * @author serguei
 */
public class MainSettingsGui extends JPanel {

    /**
     * Creates neFw form MainSettingsGui
     */
    private static final BundleManager LABELS = SettingsManager.getInstance().getBundleManager();

    private void refreshHintPreference() {
        jCheckBox1.setSelected(!"0".equals(settingsManager.getConfig(control.services.hints.HintHistory.SHOW_ON_LOAD, "1")));
    }

    private final SettingsControler settingsControler;
    private control.support.ControlBase hintPreferenceEvents;
    private final SettingsManager settingsManager;
    private final File currentResultsFile;
    private java.util.function.Supplier<File> currentFileSupplier;

    public MainSettingsGui(File currentResultsFile) {

        this.currentResultsFile = currentResultsFile;
        this.settingsManager = SettingsManager.getInstance();
        settingsControler = new SettingsControler(this);
        initComponents();
        control.services.map3d.OptionalMap3D.bind(mapTilesComboBox);
        control.services.map3d.Map3DRuntimeActions.bind(this, map3DRuntimeButton, map3DRuntimeStatusLabel);
        jCheckBox1.setText(gui.services.HintText.text("showOnLoad"));
        jCheckBox1.setActionCommand("showLoadingHints");
        refreshHintPreference();
        jCheckBox1.addActionListener(settingsControler);
        hintPreferenceEvents = gui.services.HintUiEvents.listen(this::refreshHintPreference,
                settingsControler::acceptExternalHintPreference, false);
        openSaveDir.addActionListener(settingsControler);
        saveDirButton.addActionListener(settingsControler);
        languageComboBox.addActionListener(settingsControler);
        themeLabel.setText(LABELS.getString("SETTINGS.LABEL.THEME")); // i18n (overrides the .form placeholder text)
        // Per-player Counselor token: show the stored value, persist edits on focus-lost (constructor
        // runs once, so this listener is added once). Lets a player paste/replace their token here as an
        // alternative to the first-upload dialog and to recover a regenerated token.
        playerTokenLabel.setText(LABELS.getString("SETTINGS.PLAYER.TOKEN")); // overrides the .form placeholder
        playerTokenTextField.setText(settingsManager.getConfig("playerToken", ""));
        playerTokenTextField.addFocusListener(new java.awt.event.FocusAdapter() {
            private String tokenBeforeEditing;
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                tokenBeforeEditing = settingsManager.getConfig("playerToken", "");
                playerTokenTextField.setText(tokenBeforeEditing);
            }
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                String stored = settingsManager.getConfig("playerToken", "");
                if (tokenBeforeEditing != null && !stored.equals(tokenBeforeEditing)) {
                    playerTokenTextField.setText(stored); // another modeless setup saved a newer token
                } else {
                    settingsManager.setConfigAndSaveToFile("playerToken", playerTokenTextField.getText().trim());
                }
            }
        });
        // "Fetch from website..." button: reuse the same first-upload dialog (fetch by login+password or
        // paste). TokenSetupDialog.show already persists playerToken on Save; we just sync the visible field.
        fetchTokenButton.setText(LABELS.getString("SETTINGS.PLAYER.TOKEN.FETCH")); // overrides the .form placeholder
        fetchTokenButton.addActionListener(e -> {
            gui.services.TokenSetupDialog.show(this, LABELS, tok -> {
                playerTokenTextField.setText(tok);
                refreshPlayerLogin(); // the fetch also captured + stored the canonical login
            });
        });
        // Website login (the plogin) captured by the token fetch and stored in properties.config;
        // shown read-only beside the token so a player can confirm which account this Counselor is tied to.
        refreshPlayerLogin();
        themeComboBox.setModel(getThemeModel());
        themeComboBox.setActionCommand("themeCombo");
        themeComboBox.addActionListener(settingsControler);
        autoLoadButton.addActionListener(settingsControler);
        autoLoadActionButton.addActionListener(settingsControler);
        // "Set autoload to the currently open file" - icon-only button (Matisse) that skips the file browser.
        setAutoLoadCurrentButton.setIcon(gui.services.SvgIcon.themed("target", 16));
        setAutoLoadCurrentButton.setToolTipText(LABELS.getString("SETTINGS.GAME.AUTOLOAD.SETCURRENT.TOOLTIP"));
        setAutoLoadCurrentButton.setActionCommand("setAutoLoadCurrent");
        setAutoLoadCurrentButton.addActionListener(settingsControler);
        autoSaveOrdersCheck.addActionListener(settingsControler);
        saveOrdersNoPromptCheck.addActionListener(settingsControler);
        overEliminCheckBox.addActionListener(settingsControler);
        overEliminCheckBox1.addActionListener(settingsControler);
        overEliminCheckBox2.addActionListener(settingsControler);
        sendConfirmPopUpCheckBox.addActionListener(settingsControler);
        sendOrderRequestCheckBox.addActionListener(settingsControler);
        AutoSaveOnMapPick.addActionListener(settingsControler);
        AutoSaveOnMapPick.setSelected(isAutoSaveOnMapPickSelected());

        initFilterRadiobutton();
        initSortOrdersRadiobutton();
        allFiltroRadioButton.addActionListener(settingsControler);
        ownFiltroRadioButton.addActionListener(settingsControler);
        alphabeticOrderButton.addActionListener(settingsControler);
        sequenceRadioButton.addActionListener(settingsControler);
        splitSizeSpinner.addChangeListener(settingsControler);
        maximizeWindowCheckBox.addActionListener(settingsControler);
        tableColumnCheckBox.addActionListener(settingsControler);
        copyActionsPopUpCheckBox.addActionListener(settingsControler);
        copyActionsPopUpCheckBox.setText(gui.services.Feedback.text("copyDetails"));
        copyActionsPopUpCheckBox.setSelected(true);
        copyActionsPopUpCheckBox.setEnabled(false);
        copyActionsPopUpCheckBox.setToolTipText(gui.services.Feedback.text("details"));
        copyOrdersCheckBox.setText(gui.services.Feedback.text("copyByActor"));
        copyOrdersCheckBox.setToolTipText(gui.services.Feedback.text("copyByActor"));
        sendConfirmPopUpCheckBox.setText(gui.services.Feedback.text("submissionToast"));
        sendConfirmPopUpCheckBox.setToolTipText(gui.services.Feedback.text("submissionToast"));
        copyOrdersCheckBox.addActionListener(settingsControler);
        keepPopUpCheckBox.addActionListener(settingsControler);
        fogOfWarCheckBox.addActionListener(settingsControler);
        autoMoveCheckBox.addActionListener(settingsControler);
        mapTilesComboBox.addActionListener(settingsControler);
        hexTagStyleComboBox.addActionListener(settingsControler);
        hexTagFrameCheckBox.addActionListener(settingsControler);
        armyPathComboBox.addActionListener(settingsControler);
        pcPathComboBox.addActionListener(settingsControler);
        autoLoadCheck.addActionListener(settingsControler);
        autoLoadActionCheck.addActionListener(settingsControler);
        displayPortraitCheckBox.addActionListener(settingsControler);
        downloadPortraitsButton.addActionListener(settingsControler);
        autoDownloadPortraitsCheck.setText(settingsManager.getBundleManager().getString("SETTINGS.PORTRAITS.AUTODOWNLOAD"));
        autoDownloadPortraitsCheck.setToolTipText(settingsManager.getBundleManager().getString("SETTINGS.PORTRAITS.AUTODOWNLOAD.TOOLTIP"));
        autoDownloadPortraitsCheck.setActionCommand("autoDownloadPortraits");
        autoDownloadPortraitsCheck.setSelected(isAutoDownloadPortraitsSelected());
        autoDownloadPortraitsCheck.setEnabled(isShowPortraitCheckEnabled());
        autoDownloadPortraitsCheck.addActionListener(settingsControler);
        mountainColorButton.addActionListener(settingsControler);
        barbarianColorButton.addActionListener(settingsControler);
        unknownColorButton.addActionListener(settingsControler);
        rangeColorButton.addActionListener(settingsControler);
        //show the colour it is currently set to, so reopening Settings tells you what you picked.
        //Same resolver the map uses, so a malformed config cannot show one colour here and another there.
        rangeColorButton.setBackground(MapaControler.getRangeOutlineColor());
        colorDifficultyCheckBox.setText(settingsManager.getBundleManager().getString("SETTINGS.DISPLAY.COLORDIFFICULTY"));
        colorDifficultyCheckBox.setToolTipText(settingsManager.getBundleManager().getString("SETTINGS.DISPLAY.COLORDIFFICULTY.TOOLTIP"));
        colorDifficultyCheckBox.setActionCommand("colorDifficulty");
        colorDifficultyCheckBox.setSelected(isColorDifficultySelected());
        colorDifficultyCheckBox.addActionListener(settingsControler);

        //Hiding controls here until they are tested. Set ShowCharacterPortraitsBeta=1 to test.
        if (SettingsManager.getInstance().isConfig("ShowCharacterPortraitsBeta", "1", "1")) {
            displayPortraitCheckBox.setVisible(true);
            portraitsFolderLabel.setVisible(true);
            downloadPortraitsButton.setVisible(true);
            autoDownloadPortraitsCheck.setVisible(true);
        } else {
            displayPortraitCheckBox.setVisible(false);
            portraitsFolderLabel.setVisible(false);
            downloadPortraitsButton.setVisible(false);
            autoDownloadPortraitsCheck.setVisible(false);
        }
    }

    // Show the player's website login (read from properties.config "playerLogin", written by the
    // token fetch). Blank/unfetched -> a hint. Not editable: it is derived from the site, not typed here.
    private void refreshPlayerLogin() {
        final String login = SettingsManager.getInstance().getConfig("playerLogin", "").trim();
        jlPlayerLogin.setText(login.isEmpty()
                ? LABELS.getString("SETTINGS.PLAYER.LOGIN.NONE")
                : String.format(LABELS.getString("SETTINGS.PLAYER.LOGIN"), login));
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        filtroButtonGroup = new javax.swing.ButtonGroup();
        ordersSortButtonGroup = new javax.swing.ButtonGroup();
        gamePanel = new javax.swing.JPanel();
        saveDirLabel = new javax.swing.JLabel();
        autoLoadDirLabel = new javax.swing.JLabel();
        autoLoadActionLabel = new javax.swing.JLabel();
        loadDirLabel = new javax.swing.JLabel();
        overEliminCheckBox = new javax.swing.JCheckBox();
        overEliminCheckBox1 = new javax.swing.JCheckBox();
        overEliminCheckBox2 = new javax.swing.JCheckBox();
        openSaveDir = new javax.swing.JButton();
        saveDirTextField = new javax.swing.JTextField();
        loadDirTextField = new javax.swing.JTextField();
        saveDirButton = new javax.swing.JButton();
        autoLoadTextField = new javax.swing.JTextField();
        autoLoadButton = new javax.swing.JButton();
        autoLoadActionTextField = new javax.swing.JTextField();
        autoLoadActionButton = new javax.swing.JButton();
        autoLoadCheck = new javax.swing.JCheckBox();
        autoLoadActionCheck = new javax.swing.JCheckBox();
        autoSaveOrdersCheck = new javax.swing.JCheckBox();
        saveOrdersNoPromptCheck = new javax.swing.JCheckBox();
        sendConfirmPopUpCheckBox = new javax.swing.JCheckBox();
        sendOrderRequestCheckBox = new javax.swing.JCheckBox();
        setAutoLoadCurrentButton = new javax.swing.JButton();
        playerPanel = new javax.swing.JPanel();
        languageLabel = new javax.swing.JLabel();
        languageComboBox = new javax.swing.JComboBox();
        themeLabel = new javax.swing.JLabel();
        themeComboBox = new javax.swing.JComboBox<>();
        playerTokenLabel = new javax.swing.JLabel();
        playerTokenTextField = new javax.swing.JTextField();
        fetchTokenButton = new javax.swing.JButton();
        jlPlayerLogin = new javax.swing.JLabel();
        displayPanel = new javax.swing.JPanel();
        filtroLabel = new javax.swing.JLabel();
        allFiltroRadioButton = new javax.swing.JRadioButton();
        ownFiltroRadioButton = new javax.swing.JRadioButton();
        splitSizeLabel = new javax.swing.JLabel();
        minimizeWindowCheckBox = new javax.swing.JCheckBox();
        splitSizeSpinner = new javax.swing.JSpinner();
        tableColumnCheckBox = new javax.swing.JCheckBox();
        copyActionsPopUpCheckBox = new javax.swing.JCheckBox();
        copyOrdersCheckBox = new javax.swing.JCheckBox();
        keepPopUpCheckBox = new javax.swing.JCheckBox();
        fogOfWarCheckBox = new javax.swing.JCheckBox();
        autoMoveCheckBox = new javax.swing.JCheckBox();
        maximizeWindowCheckBox = new javax.swing.JCheckBox();
        sortOrdersLabel = new javax.swing.JLabel();
        alphabeticOrderButton = new javax.swing.JRadioButton();
        sequenceRadioButton = new javax.swing.JRadioButton();
        displayPortraitCheckBox = new javax.swing.JCheckBox();
        portraitsFolderLabel = new javax.swing.JLabel();
        downloadPortraitsButton = new javax.swing.JButton();
        portraitFolderNameTextField = new javax.swing.JTextField();
        colorDifficultyCheckBox = new javax.swing.JCheckBox();
        autoDownloadPortraitsCheck = new javax.swing.JCheckBox();
        AutoSaveOnMapPick = new javax.swing.JCheckBox();
        jCheckBox1 = new javax.swing.JCheckBox();
        mapPanel = new javax.swing.JPanel();
        hexTagStyleLabel = new javax.swing.JLabel();
        armyPathLabel = new javax.swing.JLabel();
        mapTilesLabel = new javax.swing.JLabel();
        hexTagStyleComboBox = new javax.swing.JComboBox();
        hexTagFrameCheckBox = new javax.swing.JCheckBox();
        armyPathComboBox = new javax.swing.JComboBox();
        mapTilesComboBox = new javax.swing.JComboBox();
        pcPathLabel = new javax.swing.JLabel();
        pcPathComboBox = new javax.swing.JComboBox();
        mountainColorButton = new javax.swing.JButton();
        barbarianColorButton = new javax.swing.JButton();
        unknownColorButton = new javax.swing.JButton();
        rangeColorButton = new javax.swing.JButton();
        map3DRuntimeButton = new javax.swing.JButton();
        map3DRuntimeStatusLabel = new javax.swing.JLabel();

        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("labels"); // NOI18N
        gamePanel.setBorder(javax.swing.BorderFactory.createTitledBorder(bundle.getString("SETTINGS.TITLE.GAME"))); // NOI18N
        gamePanel.setPreferredSize(new java.awt.Dimension(470, 350));

        saveDirLabel.setText(bundle.getString("SETTINGS.GAME.SAVEDIR")); // NOI18N

        autoLoadDirLabel.setText(bundle.getString("SETTINGS.GAME.AUTOLOAD")); // NOI18N

        autoLoadActionLabel.setText(bundle.getString("SETTINGS.GAME.AUTOLOADACTION")); // NOI18N

        loadDirLabel.setText(bundle.getString("SETTINGS.GAME.LOADDIR")); // NOI18N

        overEliminCheckBox.setSelected(isLoadActionsOtherNationsSelected());
        overEliminCheckBox.setText(bundle.getString("SETTINGS.GAME.LOADACTIONSOTHERNATIONS")); // NOI18N
        overEliminCheckBox.setToolTipText(bundle.getString("SETTINGS.GAME.LOADACTIONSOTHERNATIONS.TOOLTIP")); // NOI18N
        overEliminCheckBox.setActionCommand("LoadActionsOtherNations");

        overEliminCheckBox1.setSelected(isOverrideSelected());
        overEliminCheckBox1.setText(bundle.getString("SETTINGS.GAME.OVERRIDE")); // NOI18N
        overEliminCheckBox1.setToolTipText(bundle.getString("SETTINGS.GAME.OVERRIDE.TOOLTIP")); // NOI18N
        overEliminCheckBox1.setActionCommand("overrideAction");

        overEliminCheckBox2.setSelected(isLoadActionsBehaviorSelected());
        overEliminCheckBox2.setText(bundle.getString("SETTINGS.GAME.LOADACTIONSBEHAVIOR")); // NOI18N
        overEliminCheckBox2.setToolTipText(bundle.getString("SETTINGS.GAME.LOADACTIONSBEHAVIOR.TOOLTIP")); // NOI18N
        overEliminCheckBox2.setActionCommand("LoadActionsBehavior");

        openSaveDir.setText("...");
        openSaveDir.setActionCommand("fSaves");

        saveDirTextField.setEditable(false);
        saveDirTextField.setHorizontalAlignment(javax.swing.JTextField.LEFT);
        saveDirTextField.setText(settingsManager.getConfig("saveDir"));

        loadDirTextField.setEditable(false);
        loadDirTextField.setHorizontalAlignment(javax.swing.JTextField.LEFT);
        loadDirTextField.setText(settingsManager.getConfig("loadDir")
        );

        saveDirButton.setText("...");
        saveDirButton.setActionCommand("fLoad");

        autoLoadTextField.setEditable(false);
        autoLoadTextField.setHorizontalAlignment(javax.swing.JTextField.LEFT);
        autoLoadTextField.setText(settingsManager.getConfig("autoLoad"));
        autoLoadTextField.setEnabled(isAutoLoadFilled());

        autoLoadButton.setText("...");
        autoLoadButton.setActionCommand("fLoadAuto");
        autoLoadButton.setEnabled(isAutoLoadFilled());

        autoLoadActionTextField.setEditable(false);
        autoLoadActionTextField.setHorizontalAlignment(javax.swing.JTextField.LEFT);
        autoLoadActionTextField.setText(settingsManager.getConfig("autoLoadActions"));
        autoLoadActionTextField.setEnabled(isAutoLoadActionFilled());

        autoLoadActionButton.setText("...");
        autoLoadActionButton.setActionCommand("fLoadAutoAction");
        autoLoadActionButton.setEnabled(isAutoLoadActionFilled());

        autoLoadCheck.setSelected(isAutoLoadFilled());
        autoLoadCheck.setActionCommand("autoLoadCheck");
        autoLoadCheck.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                autoLoadCheckActionPerformed(evt);
            }
        });

        autoLoadActionCheck.setSelected(isAutoLoadActionFilled());
        autoLoadActionCheck.setActionCommand("autoLoadActionCheck");

        autoSaveOrdersCheck.setSelected(isAutoSaveActionsSelected());
        autoSaveOrdersCheck.setText(bundle.getString("SETTINGS.GAME.AUTOSAVEORDERS")); // NOI18N
        autoSaveOrdersCheck.setToolTipText(bundle.getString("SETTINGS.GAME.AUTOSAVEORDERS.TOOLTIP")); // NOI18N
        autoSaveOrdersCheck.setActionCommand("autoSaveOrders");

        saveOrdersNoPromptCheck.setSelected(isSaveOrdersNoPromptSelected());
        saveOrdersNoPromptCheck.setText(bundle.getString("SETTINGS.GAME.SAVEORDERSNOPROMPT")); // NOI18N
        saveOrdersNoPromptCheck.setToolTipText(bundle.getString("SETTINGS.GAME.SAVEORDERSNOPROMPT.TOOLTIP")); // NOI18N
        saveOrdersNoPromptCheck.setActionCommand("saveOrdersNoPrompt");

        sendConfirmPopUpCheckBox.setSelected(isConfirmOrderSelected());
        sendConfirmPopUpCheckBox.setText(bundle.getString("SETTINGS.PLAYER.SENDORDERCONFIRM")); // NOI18N
        sendConfirmPopUpCheckBox.setToolTipText(bundle.getString("SETTINGS.PLAYER.SENDORDERCONFIRM.TOOLTIP")); // NOI18N
        sendConfirmPopUpCheckBox.setActionCommand("showPopUp");

        sendOrderRequestCheckBox.setSelected(isRecieveConfirmSelected());
        sendOrderRequestCheckBox.setText(bundle.getString("SETTINGS.PLAYER.SENDORDERRECEIPT")); // NOI18N
        sendOrderRequestCheckBox.setToolTipText(bundle.getString("SETTINGS.PLAYER.SENDORDERRECEIPT.TOOLTIP")); // NOI18N
        sendOrderRequestCheckBox.setActionCommand("recieveConfirm");

        setAutoLoadCurrentButton.setMaximumSize(new java.awt.Dimension(27, 27));
        setAutoLoadCurrentButton.setMinimumSize(new java.awt.Dimension(27, 27));
        setAutoLoadCurrentButton.setPreferredSize(new java.awt.Dimension(27, 27));

        javax.swing.GroupLayout gamePanelLayout = new javax.swing.GroupLayout(gamePanel);
        gamePanel.setLayout(gamePanelLayout);
        gamePanelLayout.setHorizontalGroup(
            gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(gamePanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(gamePanelLayout.createSequentialGroup()
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(saveDirTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 213, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                .addGroup(gamePanelLayout.createSequentialGroup()
                                    .addComponent(loadDirLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 135, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(loadDirTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 213, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGroup(gamePanelLayout.createSequentialGroup()
                                    .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(autoLoadActionLabel)
                                        .addComponent(autoLoadDirLabel))
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                        .addComponent(autoLoadActionTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 213, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(autoLoadTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 213, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(gamePanelLayout.createSequentialGroup()
                                .addComponent(autoLoadButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(autoLoadCheck)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(setAutoLoadCurrentButton, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(gamePanelLayout.createSequentialGroup()
                                .addComponent(autoLoadActionButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(autoLoadActionCheck))
                            .addComponent(saveDirButton)
                            .addComponent(openSaveDir))
                        .addGap(0, 40, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, gamePanelLayout.createSequentialGroup()
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(overEliminCheckBox1)
                            .addComponent(autoSaveOrdersCheck))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(overEliminCheckBox2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(overEliminCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, 232, Short.MAX_VALUE)))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, gamePanelLayout.createSequentialGroup()
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(saveDirLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 135, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(saveOrdersNoPromptCheck))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(sendOrderRequestCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(sendConfirmPopUpCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, 232, Short.MAX_VALUE))))
                .addContainerGap())
        );
        gamePanelLayout.setVerticalGroup(
            gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(gamePanelLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(saveDirLabel)
                    .addComponent(saveDirTextField, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(openSaveDir))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(loadDirTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(loadDirLabel)
                    .addComponent(saveDirButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(autoLoadButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(autoLoadDirLabel)
                        .addComponent(autoLoadTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(autoLoadCheck)
                    .addComponent(setAutoLoadCurrentButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(autoLoadActionTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(autoLoadActionLabel))
                    .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(autoLoadActionCheck)
                        .addComponent(autoLoadActionButton)))
                .addGap(18, 18, 18)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(overEliminCheckBox)
                    .addComponent(overEliminCheckBox1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(overEliminCheckBox2)
                    .addComponent(autoSaveOrdersCheck))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(gamePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(saveOrdersNoPromptCheck)
                    .addComponent(sendConfirmPopUpCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(sendOrderRequestCheckBox)
                .addGap(0, 39, Short.MAX_VALUE))
        );

        playerPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(bundle.getString("SETTINGS.TITLE.PLAYER"))); // NOI18N
        playerPanel.setPreferredSize(new java.awt.Dimension(500, 351));

        languageLabel.setText(bundle.getString("SETTINGS.LABEL.LANGUAGE")); // NOI18N

        languageComboBox.setModel(getLanguageModel());
        languageComboBox.setActionCommand("languageCombo");

        themeLabel.setText("Theme (restart to apply):");

        playerTokenLabel.setText("playerTokenTextField");

        playerTokenTextField.setText("playerTokenTextField");

        fetchTokenButton.setText("jButton1");

        jlPlayerLogin.setText("jLabel1");

        javax.swing.GroupLayout playerPanelLayout = new javax.swing.GroupLayout(playerPanel);
        playerPanel.setLayout(playerPanelLayout);
        playerPanelLayout.setHorizontalGroup(
            playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(playerPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(languageLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 146, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(themeLabel)
                    .addComponent(playerTokenLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(playerTokenTextField)
                    .addGroup(playerPanelLayout.createSequentialGroup()
                        .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(themeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(languageComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 211, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(playerPanelLayout.createSequentialGroup()
                        .addComponent(fetchTokenButton)
                        .addGap(18, 18, 18)
                        .addComponent(jlPlayerLogin, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
        playerPanelLayout.setVerticalGroup(
            playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(playerPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(languageLabel)
                    .addComponent(languageComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(themeLabel)
                    .addComponent(themeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(playerTokenLabel)
                    .addComponent(playerTokenTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(playerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(fetchTokenButton)
                    .addComponent(jlPlayerLogin))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        displayPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(bundle.getString("SETTINGS.TITLE.DISPLAY"))); // NOI18N
        displayPanel.setPreferredSize(new java.awt.Dimension(470, 300));

        filtroLabel.setText(bundle.getString("SETTINGS.DISPLAY.FILTER")); // NOI18N

        filtroButtonGroup.add(allFiltroRadioButton);
        allFiltroRadioButton.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.ALL")); // NOI18N
        allFiltroRadioButton.setActionCommand("allFilter");

        filtroButtonGroup.add(ownFiltroRadioButton);
        ownFiltroRadioButton.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.OWN")); // NOI18N
        ownFiltroRadioButton.setActionCommand("ownFilter");

        splitSizeLabel.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.SPLITSIZE")); // NOI18N
        splitSizeLabel.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.SPLITSIZE.TOOLTIP")); // NOI18N

        minimizeWindowCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.MINIMIZEMAP")); // NOI18N
        minimizeWindowCheckBox.setEnabled(false);

        splitSizeSpinner.setModel(new javax.swing.SpinnerNumberModel(0, null, null, 5));
        splitSizeSpinner.setValue(Integer.parseInt(settingsManager.getConfig("splitSize", "0")));

        tableColumnCheckBox.setSelected(isTableColumnAdjustSelected());
        tableColumnCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.COLUMNADJUST")); // NOI18N
        tableColumnCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.COLUMNADJUST.TOOLTIP")); // NOI18N
        tableColumnCheckBox.setActionCommand("columnAdjust");

        copyActionsPopUpCheckBox.setSelected(isCopyActionsPopUpSelected());
        copyActionsPopUpCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.COPYACTIONSPOPUP")); // NOI18N
        copyActionsPopUpCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.COPYACTIONSPOPUP.TOOLTIP")); // NOI18N
        copyActionsPopUpCheckBox.setActionCommand("copyActions");

        copyOrdersCheckBox.setSelected(isCopyOrdersPopUpSelected());
        copyOrdersCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.COPYORDERSPOPUP")); // NOI18N
        copyOrdersCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.COPYORDERSPOPUP.TOOLTIP")); // NOI18N
        copyOrdersCheckBox.setActionCommand("copyOrders");

        keepPopUpCheckBox.setSelected(isKeepPopUpSelected());
        keepPopUpCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.KEEPPOPUP")); // NOI18N
        keepPopUpCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.KEEPPOPUP.TOOLTIP")); // NOI18N
        keepPopUpCheckBox.setActionCommand("keepPopUp");

        fogOfWarCheckBox.setSelected(isFogOfWarSelected());
        fogOfWarCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.FOGOFWAR")); // NOI18N
        fogOfWarCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.FOGOFWAR.TOOLTIP")); // NOI18N
        fogOfWarCheckBox.setActionCommand("FogOfWar");

        autoMoveCheckBox.setSelected(isAutoMoveNextSelected());
        autoMoveCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.MOVENEXT")); // NOI18N
        autoMoveCheckBox.setToolTipText(bundle.getString("SETTINGS.DISPLAY.FILTER.MOVENEXT.TOOLTIP")); // NOI18N
        autoMoveCheckBox.setActionCommand("autoMoveAction");

        maximizeWindowCheckBox.setSelected(isMaximizeWindowSelected());
        maximizeWindowCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.MAXIMIZEWIN")); // NOI18N
        maximizeWindowCheckBox.setActionCommand("maxWindow");

        sortOrdersLabel.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.SORTORDERS")); // NOI18N

        ordersSortButtonGroup.add(alphabeticOrderButton);
        alphabeticOrderButton.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.SORTORDERS.ALPHABETIC")); // NOI18N
        alphabeticOrderButton.setActionCommand("alphaSort");

        ordersSortButtonGroup.add(sequenceRadioButton);
        sequenceRadioButton.setText(bundle.getString("SETTINGS.DISPLAY.FILTER.SORTORDERS.SEQUENCE")); // NOI18N
        sequenceRadioButton.setActionCommand("seqSort");

        displayPortraitCheckBox.setSelected(isShowPortraitChecked());
        displayPortraitCheckBox.setText(bundle.getString("SETTINGS.DISPLAY.SHOWPORTRAITS")); // NOI18N
        displayPortraitCheckBox.setActionCommand("showPortraits");
        displayPortraitCheckBox.setEnabled(isShowPortraitCheckEnabled());

        portraitsFolderLabel.setText(bundle.getString("SETTINGS.DISPLAY.PORTRAITSFOLDER")); // NOI18N
        portraitsFolderLabel.setToolTipText(bundle.getString("SETTINGS.DISPLAY.PORTRAITSFOLDER.TOOLTIP")); // NOI18N

        downloadPortraitsButton.setText(bundle.getString("SETTINGS.DISPLAY.PORTRAITS.BUTTON.DOWNLOAD")); // NOI18N
        downloadPortraitsButton.setToolTipText(bundle.getString("SETTINGS.DISPLAY.PORTRAITS.BUTTON.DOWNLOAD.TOOLTIP")); // NOI18N
        downloadPortraitsButton.setActionCommand("downloadPortraits");
        downloadPortraitsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                downloadPortraitsButtonActionPerformed(evt);
            }
        });

        portraitFolderNameTextField.setEditable(false);
        portraitFolderNameTextField.setText(settingsManager.getConfig("PortraitsFolder"));
        portraitFolderNameTextField.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                portraitFolderNameTextFieldActionPerformed(evt);
            }
        });

        colorDifficultyCheckBox.setText("Collor dificulty");

        autoDownloadPortraitsCheck.setText("autoDownloadPortraits");

        AutoSaveOnMapPick.setText(bundle.getString("SETTINGS.GAME.AUTOSAVEONMAPPICK")); // NOI18N
        AutoSaveOnMapPick.setToolTipText(bundle.getString("SETTINGS.GAME.AUTOSAVEONMAPPICK.TOOLTIP")); // NOI18N
        AutoSaveOnMapPick.setActionCommand("autoSaveOnMapPick");

        jCheckBox1.setText("Show hints while loading");

        javax.swing.GroupLayout displayPanelLayout = new javax.swing.GroupLayout(displayPanel);
        displayPanel.setLayout(displayPanelLayout);
        displayPanelLayout.setHorizontalGroup(
            displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(displayPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, displayPanelLayout.createSequentialGroup()
                        .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(maximizeWindowCheckBox)
                            .addComponent(tableColumnCheckBox)
                            .addComponent(copyOrdersCheckBox)
                            .addComponent(autoMoveCheckBox))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(displayPanelLayout.createSequentialGroup()
                                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(copyActionsPopUpCheckBox)
                                    .addComponent(keepPopUpCheckBox))
                                .addGap(25, 25, 25)
                                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(fogOfWarCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(jCheckBox1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                            .addGroup(displayPanelLayout.createSequentialGroup()
                                .addComponent(AutoSaveOnMapPick)
                                .addGap(0, 0, Short.MAX_VALUE))
                            .addGroup(displayPanelLayout.createSequentialGroup()
                                .addComponent(minimizeWindowCheckBox)
                                .addGap(18, 18, 18)
                                .addComponent(colorDifficultyCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                        .addContainerGap())
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, displayPanelLayout.createSequentialGroup()
                        .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(sortOrdersLabel)
                            .addComponent(splitSizeLabel)
                            .addComponent(filtroLabel)
                            .addComponent(portraitsFolderLabel))
                        .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(displayPanelLayout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(splitSizeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 72, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addGroup(displayPanelLayout.createSequentialGroup()
                                .addGap(26, 26, 26)
                                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(alphabeticOrderButton)
                                    .addComponent(allFiltroRadioButton)
                                    .addComponent(downloadPortraitsButton)
                                    .addComponent(autoDownloadPortraitsCheck))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(ownFiltroRadioButton)
                                    .addComponent(sequenceRadioButton)
                                    .addComponent(portraitFolderNameTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 213, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                    .addGroup(displayPanelLayout.createSequentialGroup()
                        .addComponent(displayPortraitCheckBox, javax.swing.GroupLayout.PREFERRED_SIZE, 254, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))))
        );
        displayPanelLayout.setVerticalGroup(
            displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(displayPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(filtroLabel)
                    .addComponent(allFiltroRadioButton)
                    .addComponent(ownFiltroRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(sortOrdersLabel)
                    .addComponent(alphabeticOrderButton)
                    .addComponent(sequenceRadioButton))
                .addGap(9, 9, 9)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(splitSizeLabel)
                    .addComponent(splitSizeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(maximizeWindowCheckBox)
                    .addComponent(minimizeWindowCheckBox)
                    .addComponent(colorDifficultyCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(tableColumnCheckBox)
                    .addComponent(copyActionsPopUpCheckBox)
                    .addComponent(fogOfWarCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(copyOrdersCheckBox)
                    .addComponent(keepPopUpCheckBox)
                    .addComponent(jCheckBox1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(autoMoveCheckBox)
                    .addComponent(AutoSaveOnMapPick))
                .addGap(12, 12, 12)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(portraitsFolderLabel)
                    .addComponent(downloadPortraitsButton)
                    .addComponent(portraitFolderNameTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(displayPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(displayPortraitCheckBox)
                    .addComponent(autoDownloadPortraitsCheck))
                .addContainerGap(26, Short.MAX_VALUE))
        );

        mapPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(bundle.getString("SETTINGS.TITLE.MAP"))); // NOI18N
        mapPanel.setPreferredSize(new java.awt.Dimension(500, 300));

        hexTagStyleLabel.setText(bundle.getString("SETTINGS.MAP.HEXTAGSTYLE")); // NOI18N

        armyPathLabel.setText(bundle.getString("SETTINGS.MAP.ARMYPATH")); // NOI18N
        armyPathLabel.setToolTipText(bundle.getString("SETTINGS.MAP.ARMYPATH.TOOLTIP")); // NOI18N

        mapTilesLabel.setText(bundle.getString("SETTINGS.MAP.MAPTILES")); // NOI18N
        mapTilesLabel.setToolTipText(bundle.getString("SETTINGS.MAP.MAPTILES.TOOLTIP")); // NOI18N

        hexTagStyleComboBox.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "0", "1", "2" }));
        hexTagStyleComboBox.setSelectedItem(settingsManager.getConfig("HexTagStyle"));
        hexTagStyleComboBox.setActionCommand("tagStyle");

        hexTagFrameCheckBox.setSelected(isTagFrameSelected());
        hexTagFrameCheckBox.setText(bundle.getString("SETTINGS.MAP.HEXTAGFRAME")); // NOI18N
        hexTagFrameCheckBox.setActionCommand("hexTagFrame");

        armyPathComboBox.setModel(new javax.swing.DefaultComboBoxModel(getArmyPathComboLabels()));
        armyPathComboBox.setSelectedIndex(getArmyPathIndexSelected());
        armyPathComboBox.setActionCommand("armyPath");

        mapTilesComboBox.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "2a", "2b", "2d", "3d", "flat", "A1", "3D view (experimental)" }));
        mapTilesComboBox.setSelectedItem(settingsManager.getConfig("MapTiles"));
        mapTilesComboBox.setActionCommand("mapTiles");

        pcPathLabel.setText(bundle.getString("SETTINGS.MAP.PCPATH")); // NOI18N
        pcPathLabel.setToolTipText(bundle.getString("SETTINGS.MAP.PCPATH.TOOLTIP")); // NOI18N

        pcPathComboBox.setModel(new javax.swing.DefaultComboBoxModel(getPcPathComboLabels()));
        pcPathComboBox.setSelectedIndex(getPcPathIndexSelected());
        pcPathComboBox.setActionCommand("pcPath");
        pcPathComboBox.setMinimumSize(new java.awt.Dimension(56, 20));
        pcPathComboBox.setName(""); // NOI18N

        mountainColorButton.setText(bundle.getString("SETTINGS.MAP.MOUNTAINCOLOR")); // NOI18N
        mountainColorButton.setActionCommand("MountainColorButton");

        barbarianColorButton.setText(bundle.getString("SETTINGS.MAP.COLORBARBARIAN")); // NOI18N
        barbarianColorButton.setActionCommand("BarbarianColorButton");

        unknownColorButton.setText(bundle.getString("SETTINGS.MAP.COLORUNKNOWN")); // NOI18N
        unknownColorButton.setActionCommand("UnknownColorButton");

        rangeColorButton.setText(bundle.getString("SETTINGS.MAP.COLORHEXRANGE")); // NOI18N
        rangeColorButton.setActionCommand("RangeColorButton");

        map3DRuntimeButton.setText("jButton1");

        map3DRuntimeStatusLabel.setText("jLabel1");

        javax.swing.GroupLayout mapPanelLayout = new javax.swing.GroupLayout(mapPanel);
        mapPanel.setLayout(mapPanelLayout);
        mapPanelLayout.setHorizontalGroup(
            mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(mapPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(mapPanelLayout.createSequentialGroup()
                        .addComponent(mountainColorButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(barbarianColorButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(unknownColorButton))
                    .addComponent(rangeColorButton)
                    .addGroup(mapPanelLayout.createSequentialGroup()
                        .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(armyPathLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(hexTagStyleLabel)
                            .addComponent(mapTilesLabel)
                            .addComponent(pcPathLabel)
                            .addComponent(hexTagFrameCheckBox)
                            .addComponent(map3DRuntimeStatusLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(18, 18, 18)
                        .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(pcPathComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(mapTilesComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(hexTagStyleComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(armyPathComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(map3DRuntimeButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                .addGap(207, 207, 207))
        );
        mapPanelLayout.setVerticalGroup(
            mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, mapPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(mapTilesLabel)
                    .addComponent(mapTilesComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(hexTagStyleLabel)
                    .addComponent(hexTagStyleComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(map3DRuntimeButton)
                    .addComponent(map3DRuntimeStatusLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(hexTagFrameCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(armyPathLabel)
                    .addComponent(armyPathComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pcPathLabel)
                    .addComponent(pcPathComboBox, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(mountainColorButton)
                    .addComponent(barbarianColorButton)
                    .addComponent(unknownColorButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(rangeColorButton)
                .addGap(70, 70, 70))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(gamePanel, javax.swing.GroupLayout.DEFAULT_SIZE, 523, Short.MAX_VALUE)
                    .addComponent(displayPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 523, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(playerPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 533, Short.MAX_VALUE)
                    .addComponent(mapPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 533, Short.MAX_VALUE)))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(playerPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 362, Short.MAX_VALUE)
                    .addComponent(gamePanel, javax.swing.GroupLayout.DEFAULT_SIZE, 362, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(displayPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 337, Short.MAX_VALUE)
                    .addComponent(mapPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 337, Short.MAX_VALUE)))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void autoLoadCheckActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_autoLoadCheckActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_autoLoadCheckActionPerformed

    private void downloadPortraitsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_downloadPortraitsButtonActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_downloadPortraitsButtonActionPerformed

    private void portraitFolderNameTextFieldActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_portraitFolderNameTextFieldActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_portraitFolderNameTextFieldActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JCheckBox AutoSaveOnMapPick;
    private javax.swing.JRadioButton allFiltroRadioButton;
    private javax.swing.JRadioButton alphabeticOrderButton;
    private javax.swing.JComboBox armyPathComboBox;
    private javax.swing.JLabel armyPathLabel;
    private javax.swing.JCheckBox autoDownloadPortraitsCheck;
    private javax.swing.JButton autoLoadActionButton;
    private javax.swing.JCheckBox autoLoadActionCheck;
    private javax.swing.JLabel autoLoadActionLabel;
    private javax.swing.JTextField autoLoadActionTextField;
    private javax.swing.JButton autoLoadButton;
    private javax.swing.JCheckBox autoLoadCheck;
    private javax.swing.JLabel autoLoadDirLabel;
    private javax.swing.JTextField autoLoadTextField;
    private javax.swing.JCheckBox autoMoveCheckBox;
    private javax.swing.JCheckBox autoSaveOrdersCheck;
    private javax.swing.JButton barbarianColorButton;
    private javax.swing.JCheckBox colorDifficultyCheckBox;
    private javax.swing.JCheckBox copyActionsPopUpCheckBox;
    private javax.swing.JCheckBox copyOrdersCheckBox;
    private javax.swing.JPanel displayPanel;
    private javax.swing.JCheckBox displayPortraitCheckBox;
    private javax.swing.JButton downloadPortraitsButton;
    private javax.swing.JButton fetchTokenButton;
    private javax.swing.ButtonGroup filtroButtonGroup;
    private javax.swing.JLabel filtroLabel;
    private javax.swing.JCheckBox fogOfWarCheckBox;
    private javax.swing.JPanel gamePanel;
    private javax.swing.JCheckBox hexTagFrameCheckBox;
    private javax.swing.JComboBox hexTagStyleComboBox;
    private javax.swing.JLabel hexTagStyleLabel;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JLabel jlPlayerLogin;
    private javax.swing.JCheckBox keepPopUpCheckBox;
    private javax.swing.JComboBox languageComboBox;
    private javax.swing.JLabel languageLabel;
    private javax.swing.JLabel loadDirLabel;
    private javax.swing.JTextField loadDirTextField;
    private javax.swing.JButton map3DRuntimeButton;
    private javax.swing.JLabel map3DRuntimeStatusLabel;
    private javax.swing.JPanel mapPanel;
    private javax.swing.JComboBox mapTilesComboBox;
    private javax.swing.JLabel mapTilesLabel;
    private javax.swing.JCheckBox maximizeWindowCheckBox;
    private javax.swing.JCheckBox minimizeWindowCheckBox;
    private javax.swing.JButton mountainColorButton;
    private javax.swing.JButton openSaveDir;
    private javax.swing.ButtonGroup ordersSortButtonGroup;
    private javax.swing.JCheckBox overEliminCheckBox;
    private javax.swing.JCheckBox overEliminCheckBox1;
    private javax.swing.JCheckBox overEliminCheckBox2;
    private javax.swing.JRadioButton ownFiltroRadioButton;
    private javax.swing.JComboBox pcPathComboBox;
    private javax.swing.JLabel pcPathLabel;
    private javax.swing.JPanel playerPanel;
    private javax.swing.JLabel playerTokenLabel;
    private javax.swing.JTextField playerTokenTextField;
    private javax.swing.JTextField portraitFolderNameTextField;
    private javax.swing.JLabel portraitsFolderLabel;
    private javax.swing.JButton rangeColorButton;
    private javax.swing.JButton saveDirButton;
    private javax.swing.JLabel saveDirLabel;
    private javax.swing.JTextField saveDirTextField;
    private javax.swing.JCheckBox saveOrdersNoPromptCheck;
    private javax.swing.JCheckBox sendConfirmPopUpCheckBox;
    private javax.swing.JCheckBox sendOrderRequestCheckBox;
    private javax.swing.JRadioButton sequenceRadioButton;
    private javax.swing.JButton setAutoLoadCurrentButton;
    private javax.swing.JLabel sortOrdersLabel;
    private javax.swing.JLabel splitSizeLabel;
    private javax.swing.JSpinner splitSizeSpinner;
    private javax.swing.JCheckBox tableColumnCheckBox;
    private javax.swing.JComboBox<String> themeComboBox;
    private javax.swing.JLabel themeLabel;
    private javax.swing.JButton unknownColorButton;
    // End of variables declaration//GEN-END:variables

    public JTextField getSaveDirTextField() {
        return saveDirTextField;
    }

    public JTextField getPlayerTokenTextField() {
        return playerTokenTextField;
    }

    public JTextField getLoadDirTextField() {
        return loadDirTextField;
    }

    public JTextField getAutoLoadActionTextField() {
        return autoLoadActionTextField;
    }

    public JTextField getAutoLoadTextField() {
        return autoLoadTextField;
    }

    public JButton getAutoLoadActionButton() {
        return autoLoadActionButton;
    }

    public JButton getAutoLoadButton() {
        return autoLoadButton;
    }

    public javax.swing.JCheckBox getAutoLoadCheck() {
        return autoLoadCheck;
    }

    /**
     * The EGF open when Settings was opened, or null if none. Source for the
     * "set autoload to current" button.
     *
     * @return
     */
    public File getCurrentResultsFile() {
        return currentFileSupplier == null ? currentResultsFile : currentFileSupplier.get();
    }

    public void followCurrentFile(java.util.function.Supplier<File> supplier) { currentFileSupplier = supplier; }

    public void cancelEdits() { settingsControler.cancelEdits(); }

    public void checkDisplayPortraitCheckBox() {
        boolean isEnable = isShowPortraitCheckEnabled();
        displayPortraitCheckBox.setEnabled(isEnable);
        autoDownloadPortraitsCheck.setEnabled(isEnable);
    }

    private boolean isAutoDownloadPortraitsSelected() {
        return "true".equalsIgnoreCase(settingsManager.getConfig("autoDownloadPortraits", "false"));
    }

    private boolean isOverrideSelected() {
        return settingsManager.getConfig("OverrideElimination", "0").equals("1");
    }

    private boolean isAutoSaveActionsSelected() {
        return settingsManager.getConfig("AutoSaveActions", "1").equals("1");
    }

    private boolean isSaveOrdersNoPromptSelected() {
        return settingsManager.getConfig("SaveOrdersNoPrompt", "0").equals("1");
    }

    private boolean isAutoSaveOnMapPickSelected() {
        return settingsManager.getConfig("AutoSaveOnMapPick", "0").equals("1");
    }

    private boolean isLoadActionsBehaviorSelected() {
        return settingsManager.getConfig("LoadActionsBehavior", "append").equals("append");
    }

    private boolean isLoadActionsOtherNationsSelected() {
        return settingsManager.getConfig("LoadActionsOtherNations", "allow").equals("allow");
    }

    private boolean isConfirmOrderSelected() {
        return settingsManager.getConfig("SendOrderConfirmationPopUp", "0").equals("1");
    }

    private boolean isRecieveConfirmSelected() {
        return settingsManager.getConfig("SendOrderReceiptRequest", "0").equals("1");
    }

    private boolean isMaximizeWindowSelected() {
        return settingsManager.getConfig("maximizeWindowOnStart", "0").equals("1");
    }

    private boolean isTableColumnAdjustSelected() {
        return settingsManager.getConfig("TableColumnAdjust", "0").equals("1");
    }

    private boolean isColorDifficultySelected() {
        return settingsManager.getConfig("ColorDifficulty", "1").equals("1");
    }

    private boolean isCopyActionsPopUpSelected() {
        return settingsManager.getConfig("CopyActionsPopUp", "0").equals("1");
    }

    private boolean isCopyOrdersPopUpSelected() {
        return settingsManager.getConfig("CopyActionsOrder", "0").equals("1");
    }

    private boolean isKeepPopUpSelected() {
        return settingsManager.getConfig("KeepPopupOpen", "0").equals("1");
    }

    private boolean isFogOfWarSelected() {
        return settingsManager.getConfig("fogOfWarType", "1").equals("1");
    }

    private boolean isAutoMoveNextSelected() {
        return settingsManager.getConfig("AutoMoveNextAction", "0").equals("1");
    }

    private boolean isTagFrameSelected() {
        return settingsManager.getConfig("HexTagFrame", "0").equals("1");
    }

    private int getArmyPathIndexSelected() {
        String indexStr = settingsManager.getConfig("ShowArmyMovPath", "1");
        int index = Integer.parseInt(indexStr);
        return index;
    }

    private int getPcPathIndexSelected() {
        return settingsManager.getConfigAsInt("drawPcPath", "1");
    }

    private ComboItem[] getLanguageComboModel() {
        String languages[] = new String[]{"PT", "ES", "EN", "IT", "CA"};
        ComboItem[] combo = new ComboItem[languages.length];

        for (int i = 0; i < languages.length; i++) {
            final String langLabel = LABELS.getString("SETTINGS.LABEL.LANGUAGE.".concat(languages[i]));
            combo[i] = new ComboItem(languages[i].toLowerCase(), langLabel);
        }

        return combo;
    }

    private ComboBoxModel getLanguageModel() {
        ComboBoxModel comboBoxModel = new DefaultComboBoxModel(getLanguageComboModel());

        String langSelected = settingsManager.getConfig("language", "EN").toUpperCase();

        comboBoxModel.setSelectedItem(LABELS.getString("SETTINGS.LABEL.LANGUAGE.".concat(langSelected)));

        return comboBoxModel;
    }

    /**
     * Model for the look-and-feel theme dropdown. Values match LookAndFeelTheme
     * config tokens; the default selection uses Application.DEFAULT_LAF_THEME
     * so it agrees with what actually loads at startup (single source of
     * truth). The chosen theme applies on the next restart.
     *
     * @return
     */
    public final ComboBoxModel getThemeModel() {
        ComboItem[] items = new ComboItem[]{
            new ComboItem("FlatLight", LABELS.getString("SETTINGS.THEME.MODERNLIGHT")),
            new ComboItem("FlatDark", LABELS.getString("SETTINGS.THEME.MODERNDARK")),
            new ComboItem("0", LABELS.getString("SETTINGS.THEME.SYSTEM")),
            new ComboItem("Cross", LABELS.getString("SETTINGS.THEME.CROSS")),
            new ComboItem("Metal", "Metal"), // L&F proper names - not translated
            new ComboItem("Nimbus", "Nimbus")
        };
        DefaultComboBoxModel comboBoxModel = new DefaultComboBoxModel(items);
        String current = settingsManager.getConfig("LookAndFeelTheme", baseLib.Application.DEFAULT_LAF_THEME);
        for (ComboItem item : items) {
            if (item.getValue().equals(current)) {
                comboBoxModel.setSelectedItem(item);
                break;
            }
        }
        return comboBoxModel;
    }

    private String[] getArmyPathComboLabels() {
        String[] combo = new String[3];
        combo[0] = LABELS.getString("SETTINGS.MAP.ARMYPATH.NONE");
        combo[1] = LABELS.getString("SETTINGS.MAP.ARMYPATH.ARMY");
        combo[2] = LABELS.getString("SETTINGS.MAP.ARMYPATH.NAVY");
        return combo;
    }

    private String[] getPcPathComboLabels() {
        String[] combo = new String[4];
        combo[0] = LABELS.getString("SETTINGS.MAP.PCPATH.NONE");
        combo[1] = LABELS.getString("SETTINGS.MAP.PCPATH.BOTH");
        combo[2] = LABELS.getString("SETTINGS.MAP.PCPATH.PAST");
        combo[3] = LABELS.getString("SETTINGS.MAP.PCPATH.FUTURE");
        return combo;
    }

    public class ComboItem {

        private final String value;
        private final String label;

        private ComboItem(String value, String label) {
            this.value = value;
            this.label = label;
        }

        @Override
        public String toString() {
            return this.label;
        }

        public String getValue() {
            return this.value;
        }
    }

    private void initFilterRadiobutton() {
        boolean isAll = settingsManager.getConfig("filtro.default", "0").equals("0");
        if (isAll) {
            allFiltroRadioButton.setSelected(true);
            ownFiltroRadioButton.setSelected(false);
        } else {
            allFiltroRadioButton.setSelected(false);
            ownFiltroRadioButton.setSelected(true);
        }
    }

    private void initSortOrdersRadiobutton() {
        boolean isSorted = settingsManager.getConfig("SortAllCombos", "0").equals("1");
        if (isSorted) {
            alphabeticOrderButton.setSelected(true);
            sequenceRadioButton.setSelected(false);
        } else {
            alphabeticOrderButton.setSelected(false);
            sequenceRadioButton.setSelected(true);
        }
    }

    private boolean isAutoLoadFilled() {
        boolean filled = true;
        String path = settingsManager.getConfig("autoLoad");
        if (path == null || path.isEmpty()) {
            filled = false;
        }
        return filled;
    }

    private boolean isAutoLoadActionFilled() {
        boolean filled = true;
        String path = settingsManager.getConfig("autoLoadActions");
        if (path == null || path.isEmpty()) {
            filled = false;
        }
        return filled;
    }

    private boolean isShowPortraitChecked() {
        boolean showPortrait = SettingsManager.getInstance().isConfig("ShowCharacterPortraits", "1", "0");
        return showPortrait;
    }

    private boolean isShowPortraitCheckEnabled() {
        String folderPath = settingsManager.getConfig("PortraitsFolder", "");

        final File portraitsFolder = new File(folderPath);
        boolean enableCheck = portraitsFolder.exists() && portraitsFolder.list().length > 0;

        return isShowPortraitChecked() || enableCheck;
    }

    public JTextField getPortraitFolderNameTextField() {
        return this.portraitFolderNameTextField;
    }
}
