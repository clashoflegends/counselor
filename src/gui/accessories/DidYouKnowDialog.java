/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JDialog.java to edit this template
 */
package gui.accessories;

/**
 *
 * @author John
 */
public class DidYouKnowDialog extends javax.swing.JDialog {
    private control.services.hints.HintHistory history;
    private control.services.hints.HintBrowserModel browser;
    private java.util.function.Supplier<control.services.hints.HintContext> context;
    private java.util.function.Consumer<control.services.hints.HintCatalog.Destination> navigation;
    private control.support.ControlBase hintEvents;
    private boolean refreshing;
    private boolean whatsNew;
    
    private static final java.util.logging.Logger logger = java.util.logging.Logger.getLogger(DidYouKnowDialog.class.getName());

    /**
     * Creates new form DidYouKnowDialog
     */
    public DidYouKnowDialog(java.awt.Frame parent, boolean modal) {
        this((java.awt.Window) parent, false, control.services.hints.HintContexts::current, null);
    }

    public DidYouKnowDialog(java.awt.Window owner, boolean whatsNew,
            java.util.function.Supplier<control.services.hints.HintContext> context,
            java.util.function.Consumer<control.services.hints.HintCatalog.Destination> navigation) {
        super(owner, java.awt.Dialog.ModalityType.MODELESS);
        initComponents();
        this.whatsNew = whatsNew;
        this.context = context;
        this.navigation = navigation;
        history = control.services.hints.HintHistory.local();
        browser = new control.services.hints.HintBrowserModel(history);
        configureHints();
    }

    private String tx(String key) { return gui.services.HintText.text(key); }

    private control.services.hints.HintContext currentContext() {
        try { return context.get(); }
        catch (RuntimeException ex) {
            org.apache.commons.logging.LogFactory.getLog(DidYouKnowDialog.class).debug("Hint context unavailable", ex);
            return control.services.hints.HintContext.empty();
        }
    }

    private void configureHints() {
        gui.services.AppIcon.applyTo(this);
        setTitle(tx(whatsNew ? "whatsNew" : "title"));
        setResizable(true);
        previousButton.setText(tx("previous")); nextButton.setText(tx("next"));
        showMeButton.setText(tx("showMe")); closeButton.setText(tx("close"));
        showLoadingHintsCheckBox.setText(tx("showOnLoad")); suppressHintCheckBox.setText(tx("suppress"));
        categoryCombo.getAccessibleContext().setAccessibleName(tx("category.ALL"));
        hintText.getAccessibleContext().setAccessibleName(tx("title"));
        detailsText.getAccessibleContext().setAccessibleName(tx("details"));
        hintText.setFont(new javax.swing.JLabel().getFont().deriveFont(java.awt.Font.BOLD));
        detailsText.setFont(new javax.swing.JLabel().getFont());
        hintText.setColumns(28); hintText.setRows(6);
        detailsText.setColumns(whatsNew ? 72 : 40); detailsText.setRows(whatsNew ? 20 : 10);
        categoryCombo.removeAllItems(); categoryCombo.addItem(tx("category.ALL"));
        for (var category : control.services.hints.HintCatalog.Category.values()) categoryCombo.addItem(tx("category." + category));
        categoryCombo.addActionListener(e -> {
            if (refreshing) return;
            int index = categoryCombo.getSelectedIndex();
            browser.category(index <= 0 ? null : control.services.hints.HintCatalog.Category.values()[index - 1]);
            refreshContext();
        });
        previousButton.addActionListener(e -> { browser.previous(); refreshContext(); });
        nextButton.addActionListener(e -> { browser.next(); refreshContext(); });
        suppressHintCheckBox.addActionListener(e -> {
            if (!refreshing) { browser.suppress(suppressHintCheckBox.isSelected()); refreshContext(); }
        });
        showLoadingHintsCheckBox.addActionListener(e -> {
            if (!refreshing) {
                history.setShowOnLoad(showLoadingHintsCheckBox.isSelected());
                gui.services.HintUiEvents.loadingPreferenceCommitted();
            }
        });
        showMeButton.addActionListener(e -> {
            var tip = browser.current();
            var current = currentContext();
            if (tip == null || !tip.applies().matches(current) || !tip.destination().available(current)) {
                refreshContext(); return;
            }
            if (navigation != null) navigation.accept(tip.destination());
        });
        closeButton.addActionListener(e -> dispose());
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowActivated(java.awt.event.WindowEvent e) { refreshContext(); }
        });
        hintEvents = gui.services.HintUiEvents.listen(() -> { if (isDisplayable()) refreshContext(); }, true);
        if (whatsNew) {
            categoryCombo.setVisible(false); topicLabel.setVisible(false); jScrollPane1.setVisible(false);
            previousButton.setVisible(false); nextButton.setVisible(false); showMeButton.setVisible(false);
            showLoadingHintsCheckBox.setVisible(false); suppressHintCheckBox.setVisible(false);
            detailsText.setText(gui.services.WhatsNewText.read()); detailsText.setCaretPosition(0);
        } else refreshContext();
        pack();
        java.awt.Rectangle available = getGraphicsConfiguration().getBounds();
        setSize(Math.min(getWidth(), Math.max(360, available.width - 80)),
                Math.min(getHeight(), Math.max(240, available.height - 100)));
        setLocationRelativeTo(getOwner());
    }

    public void refreshContext() {
        if (whatsNew || browser == null || refreshing) return;
        refreshing = true;
        try {
            var current = currentContext();
            browser.refresh(current);
            var tip = browser.current();
            topicLabel.setText(tip == null ? "" : tx("category." + tip.category()));
            hintText.setText(tx(tip == null ? "empty" : tip.textKey()));
            detailsText.setText(tip == null ? "" : tx(tip.detailKey()));
            hintText.setCaretPosition(0); detailsText.setCaretPosition(0);
            previousButton.setEnabled(tip != null); nextButton.setEnabled(tip != null);
            suppressHintCheckBox.setEnabled(tip != null); suppressHintCheckBox.setSelected(browser.suppressed());
            showLoadingHintsCheckBox.setSelected(history.showOnLoad());
            showMeButton.setVisible(navigation != null && tip != null
                    && tip.destination() != control.services.hints.HintCatalog.Destination.NONE
                    && tip.destination() != control.services.hints.HintCatalog.Destination.MAP);
            showMeButton.setEnabled(tip != null && tip.destination().available(current));
            showMeButton.setToolTipText(showMeButton.isEnabled() ? null : tx("unavailable"));
        } finally { refreshing = false; }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        categoryCombo = new javax.swing.JComboBox<>();
        topicLabel = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        hintText = new javax.swing.JTextArea();
        jScrollPane2 = new javax.swing.JScrollPane();
        detailsText = new javax.swing.JTextArea();
        showLoadingHintsCheckBox = new javax.swing.JCheckBox();
        suppressHintCheckBox = new javax.swing.JCheckBox();
        previousButton = new javax.swing.JButton();
        nextButton = new javax.swing.JButton();
        showMeButton = new javax.swing.JButton();
        closeButton = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        categoryCombo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        topicLabel.setText("jLabel1");

        hintText.setEditable(false);
        hintText.setColumns(20);
        hintText.setLineWrap(true);
        hintText.setRows(5);
        hintText.setWrapStyleWord(true);
        jScrollPane1.setViewportView(hintText);

        detailsText.setEditable(false);
        detailsText.setColumns(20);
        detailsText.setLineWrap(true);
        detailsText.setRows(5);
        detailsText.setWrapStyleWord(true);
        jScrollPane2.setViewportView(detailsText);

        showLoadingHintsCheckBox.setText("jCheckBox1");

        suppressHintCheckBox.setText("jCheckBox2");

        previousButton.setText("jButton1");

        nextButton.setText("jButton2");

        showMeButton.setText("jButton3");

        closeButton.setText("jButton4");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(previousButton)
                        .addGap(61, 61, 61)
                        .addComponent(nextButton))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(categoryCombo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(topicLabel))
                    .addComponent(showLoadingHintsCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 72, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(showMeButton)
                        .addGap(80, 80, 80)
                        .addComponent(closeButton))
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(suppressHintCheckBox))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(categoryCombo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(topicLabel))
                        .addGap(40, 40, 40)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 211, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(66, 66, 66)
                        .addComponent(jScrollPane2)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(showLoadingHintsCheckBox)
                    .addComponent(suppressHintCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(previousButton)
                    .addComponent(closeButton)
                    .addComponent(showMeButton)
                    .addComponent(nextButton))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            logger.log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the dialog */
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                DidYouKnowDialog dialog = new DidYouKnowDialog(new javax.swing.JFrame(), true);
                dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                    @Override
                    public void windowClosing(java.awt.event.WindowEvent e) {
                        System.exit(0);
                    }
                });
                dialog.setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JComboBox<String> categoryCombo;
    private javax.swing.JButton closeButton;
    private javax.swing.JTextArea detailsText;
    private javax.swing.JTextArea hintText;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JButton nextButton;
    private javax.swing.JButton previousButton;
    private javax.swing.JCheckBox showLoadingHintsCheckBox;
    private javax.swing.JButton showMeButton;
    private javax.swing.JCheckBox suppressHintCheckBox;
    private javax.swing.JLabel topicLabel;
    // End of variables declaration//GEN-END:variables
}
