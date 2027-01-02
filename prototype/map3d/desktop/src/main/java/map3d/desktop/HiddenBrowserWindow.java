package map3d.desktop;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.cef.browser.CefBrowser;

/** Build-only realized peer for exact-runtime credits; never shown or focused. */
final class HiddenBrowserWindow {
    private JFrame frame;

    void open(CefBrowser browser) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            frame = new JFrame();
            frame.setAutoRequestFocus(false);
            frame.setFocusableWindowState(false);
            frame.add(browser.getUIComponent());
            frame.setSize(1280, 900);
            frame.pack();
            frame.setSize(1280, 900);
            frame.validate();
        });
    }

    void dispose() throws Exception {
        SwingUtilities.invokeAndWait(() -> { if (frame != null) frame.dispose(); });
    }
}
