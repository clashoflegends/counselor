package gui.services;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRootPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Lightweight modal busy overlay shown on a window's glass pane while a background task runs
 * (e.g. submitting orders, which can take several seconds). Dims the window, shows an indeterminate
 * progress bar + message, and swallows mouse/keyboard input so the UI can't be touched mid-operation.
 *
 * Usage (on the EDT):
 *   BusyGlass busy = BusyGlass.show(someComponent, "Submitting orders...");
 *   // ... start SwingWorker; in done(): busy.hide();
 */
public class BusyGlass extends JComponent {

    private final JRootPane rootPane;
    private final Component previousGlass;
    private final Runnable onHintPaint;
    private boolean hintPainted;

    private BusyGlass(JRootPane rootPane, String message, boolean showProgress) {
        this(rootPane, message, showProgress, null, null);
    }

    BusyGlass(JRootPane rootPane, String message, boolean showProgress, String hint, Runnable onHintPaint) {
        this.rootPane = rootPane;
        this.previousGlass = rootPane.getGlassPane();
        this.onHintPaint = onHintPaint;

        setLayout(new GridBagLayout());
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        JPanel box = new JPanel(new BorderLayout(0, 8));
        box.setOpaque(false);
        JLabel label = new JLabel(message, SwingConstants.CENTER);
        label.setForeground(Color.WHITE);
        box.add(label, BorderLayout.NORTH);
        if (showProgress) {
            JProgressBar bar = new JProgressBar();
            bar.setIndeterminate(true);
            box.add(bar, BorderLayout.CENTER);
        }
        if (hint != null) {
            int width = Math.min(440, rootPane.getWidth() - 64);
            JPanel tip = new JPanel(new BorderLayout(0, 4));
            tip.setOpaque(false);
            JLabel heading = new JLabel(HintText.text("title"));
            heading.setFont(heading.getFont().deriveFont(java.awt.Font.BOLD));
            heading.setForeground(Color.WHITE);
            javax.swing.JTextArea body = new javax.swing.JTextArea(hint);
            body.setFont(label.getFont()); body.setForeground(Color.WHITE); body.setOpaque(false);
            body.setEditable(false); body.setFocusable(false); body.setBorder(null);
            body.setLineWrap(true); body.setWrapStyleWord(true);
            body.setSize(width, Short.MAX_VALUE);
            body.setPreferredSize(new Dimension(width, body.getPreferredSize().height));
            tip.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 0, 0, 0));
            body.getAccessibleContext().setAccessibleName(HintText.text("title"));
            tip.add(heading, BorderLayout.NORTH); tip.add(body, BorderLayout.CENTER);
            box.add(tip, BorderLayout.SOUTH);
        } else {
            box.setPreferredSize(new Dimension(260, showProgress ? 48 : 28));
        }
        add(box);

        // Swallow input while visible so nothing underneath can be clicked or typed.
        addMouseListener(new MouseAdapter() {
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                e.consume();
            }
        });
        setFocusTraversalKeysEnabled(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(new Color(0, 0, 0, 120)); // translucent dim
        g.fillRect(0, 0, getWidth(), getHeight());
        super.paintComponent(g);
    }

    @Override public void paint(Graphics g) {
        super.paint(g);
        if (!hintPainted && onHintPaint != null && isShowing()) {
            hintPainted = true;
            SwingUtilities.invokeLater(() -> {
                try { onHintPaint.run(); }
                catch (RuntimeException ex) {
                    org.apache.commons.logging.LogFactory.getLog(BusyGlass.class).warn("Could not record loading hint", ex);
                }
            });
        }
    }

    /** Passive hint on the existing static opening overlay; no extra wait or automatic window. */
    public static BusyGlass showWithHint(Component anchor, String message, String hint, Runnable onPaint) {
        JRootPane root = SwingUtilities.getRootPane(anchor);
        if (root == null) return null;
        if (root.getWidth() < 360 || root.getHeight() < 180) return show(anchor, message, false);
        BusyGlass glass = new BusyGlass(root, message, false, hint, onPaint);
        root.setGlassPane(glass);
        glass.setSize(root.getSize());
        glass.setVisible(true);
        layoutTree(glass);
        glass.requestFocusInWindow(); // unchanged busy-overlay input protection
        glass.paintImmediately(glass.getBounds()); // parsing blocks the next EDT cycle
        return glass;
    }

    private static void layoutTree(java.awt.Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof java.awt.Container nested) layoutTree(nested);
        }
    }

    /**
     * Shows the overlay on the root pane that contains {@code anchor}. Returns the instance so the
     * caller can hide it when the background task finishes. No-op fallback (returns an instance whose
     * hide() does nothing) if no root pane is found.
     */
    public static BusyGlass show(Component anchor, String message) {
        return show(anchor, message, true);
    }

    /**
     * As {@link #show(Component, String)} but {@code showProgress=false} shows only the dim + message
     * (no progress bar). Use when the work blocks the EDT, where an indeterminate bar would just
     * freeze mid-animation and look broken.
     */
    public static BusyGlass show(Component anchor, String message, boolean showProgress) {
        JRootPane rp = SwingUtilities.getRootPane(anchor);
        if (rp == null) {
            return null;
        }
        BusyGlass glass = new BusyGlass(rp, message, showProgress);
        rp.setGlassPane(glass);
        glass.setVisible(true);
        glass.requestFocusInWindow();
        return glass;
    }

    /**
     * Removes the overlay and restores the previous glass pane. Call from the EDT.
     *
     * NOTE: do NOT name this hide(): that overrides the deprecated java.awt.Component.hide(),
     * which setVisible(false) delegates to, causing infinite recursion (StackOverflowError).
     */
    public void dismiss() {
        setVisible(false);
        if (previousGlass != null) {
            rootPane.setGlassPane(previousGlass);
            previousGlass.setVisible(false);
        }
    }
}
