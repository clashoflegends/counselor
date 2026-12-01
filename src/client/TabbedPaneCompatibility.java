package client;

import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/** Keeps Windows tab painting independent of native theme handles. */
final class TabbedPaneCompatibility {

    private TabbedPaneCompatibility() {
    }

    static void install() {
        UIDefaults defaults = UIManager.getLookAndFeelDefaults();
        if ("com.sun.java.swing.plaf.windows.WindowsTabbedPaneUI".equals(defaults.get("TabbedPaneUI"))) {
            // WindowsTabbedPaneUI can throw InternalError: HTHEME is null during painting.
            // Change only this LAF's tab delegate, before forms are built; other themes keep
            // their own delegates. Do not catch/suppress unrelated rendering failures.
            defaults.put("TabbedPaneUI", BasicTabbedPaneUI.class.getName());
        }
    }
}
