package client;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.ComponentOrientation;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class TabbedPaneCompatibilityTest {

    @Test
    void windowsMappingUsesNonNativePainterAndKeyboardNavigation() throws Exception {
        onEdt(() -> {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
            // Exercise the mapping on non-Windows CI too; the actual Windows defaults get
            // a separate platform test below. This isn't a simulation of native handle failure.
            UIManager.getLookAndFeelDefaults().put("TabbedPaneUI",
                    "com.sun.java.swing.plaf.windows.WindowsTabbedPaneUI");
            Object buttonUi = UIManager.get("ButtonUI");
            TabbedPaneCompatibility.install();
            TabbedPaneCompatibility.install(); // repeated initialization is harmless
            assertEquals(buttonUi, UIManager.get("ButtonUI"));
            exerciseTabs();
        });
    }

    @Test
    void actualWindowsDefaultsCanPaintWithBasicDelegate() throws Exception {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        onEdt(() -> {
            UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
            assertEquals("com.sun.java.swing.plaf.windows.WindowsTabbedPaneUI",
                    UIManager.get("TabbedPaneUI"));
            TabbedPaneCompatibility.install();
            exerciseTabs();
        });
    }

    @Test
    void otherThemesRetainTheirDelegatesAndCanStillPaint() throws Exception {
        onEdt(() -> {
            for (LookAndFeel theme : new LookAndFeel[]{new FlatLightLaf(), new FlatDarkLaf(),
                    new MetalLookAndFeel(), new NimbusLookAndFeel()}) {
                UIManager.setLookAndFeel(theme);
                Object delegate = UIManager.get("TabbedPaneUI");
                Class<?> uiClass = new JTabbedPane().getUI().getClass();
                TabbedPaneCompatibility.install();
                assertEquals(delegate, UIManager.get("TabbedPaneUI"));
                JTabbedPane tabs = tabs(JTabbedPane.TOP, JTabbedPane.WRAP_TAB_LAYOUT);
                assertEquals(uiClass, tabs.getUI().getClass());
                paint(tabs);
            }
        });
    }

    @Test
    void replacementDoesNotLeakIntoSubsequentlyInstalledTheme() throws Exception {
        onEdt(() -> {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
            UIManager.getLookAndFeelDefaults().put("TabbedPaneUI",
                    "com.sun.java.swing.plaf.windows.WindowsTabbedPaneUI");
            TabbedPaneCompatibility.install();
            UIManager.setLookAndFeel(new FlatDarkLaf());
            assertEquals("com.formdev.flatlaf.ui.FlatTabbedPaneUI", UIManager.get("TabbedPaneUI"));
        });
    }

    private void exerciseTabs() {
        for (int placement : new int[]{JTabbedPane.TOP, JTabbedPane.BOTTOM, JTabbedPane.LEFT, JTabbedPane.RIGHT}) {
            for (int layout : new int[]{JTabbedPane.WRAP_TAB_LAYOUT, JTabbedPane.SCROLL_TAB_LAYOUT}) {
                for (ComponentOrientation orientation : new ComponentOrientation[]{
                        ComponentOrientation.LEFT_TO_RIGHT, ComponentOrientation.RIGHT_TO_LEFT}) {
                    JTabbedPane tabs = tabs(placement, layout);
                    tabs.applyComponentOrientation(orientation);
                    assertEquals(BasicTabbedPaneUI.class, tabs.getUI().getClass());
                    paint(tabs);
                    // Page navigation varies with placement/wrapping/direction, but it must
                    // move off the first tab and never select the disabled tab.
                    Object key = tabs.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                            .get(KeyStroke.getKeyStroke("ctrl PAGE_DOWN"));
                    assertNotNull(key, "missing tab-navigation binding");
                    Action action = tabs.getActionMap().get(key);
                    assertNotNull(action, "missing tab-navigation action");
                    action.actionPerformed(new ActionEvent(tabs, ActionEvent.ACTION_PERFORMED, key.toString()));
                    int selected = tabs.getSelectedIndex();
                    assertNotEquals(0, selected);
                    assertTrue(tabs.isEnabledAt(selected));
                    tabs.updateUI();
                    assertEquals(BasicTabbedPaneUI.class, tabs.getUI().getClass());
                    assertEquals(selected, tabs.getSelectedIndex());
                    paint(tabs);
                }
            }
        }
    }

    private JTabbedPane tabs(int placement, int layout) {
        JTabbedPane tabs = new JTabbedPane(placement, layout);
        for (int i = 0; i < 8; i++) tabs.addTab("Orders " + i, new JPanel());
        tabs.setEnabledAt(1, false);
        tabs.setSelectedIndex(0);
        tabs.setSize(360, 240);
        return tabs;
    }

    private void paint(JTabbedPane tabs) {
        tabs.doLayout();
        Graphics2D graphics = new BufferedImage(360, 240, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try { tabs.paint(graphics); }
        finally { graphics.dispose(); }
    }

    private void onEdt(CheckedAction action) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try { action.run(); }
            catch (Exception ex) { throw new AssertionError(ex); }
            finally {
                try { UIManager.setLookAndFeel(original); }
                catch (Exception ex) { throw new AssertionError(ex); }
            }
        });
    }

    private interface CheckedAction {
        void run() throws Exception;
    }
}
