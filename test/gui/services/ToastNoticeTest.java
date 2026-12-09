package gui.services;

import java.awt.GraphicsEnvironment;
import java.awt.event.MouseEvent;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class ToastNoticeTest {
    private static Object field(Object target, String name) throws Exception {
        var field = Toast.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    @Test void transientMessagesDoNotConsumeNoticeAndWorldSwitchClearsIt() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            JFrame owner = new JFrame();
            owner.setFocusableWindowState(false);
            owner.setSize(400, 300);
            owner.setLocation(-10000, -10000);
            owner.setVisible(true);
            try {
                AtomicInteger clicks = new AtomicInteger();
                Toast.showPersistent(owner, "Correction", clicks::incrementAndGet);
                Toast.dismissCurrent(); // a cancelled map picker cannot consume the notice
                assertEquals(true, field(field(null, "current"), "persistent"));
                Toast.show(owner, "Transient operation");
                assertEquals(false, field(field(null, "current"), "persistent"));
                Toast.dismissCurrent();
                Object restored = field(null, "current");
                assertEquals(true, field(restored, "persistent"));
                JPanel panel = (JPanel) field(restored, "panel");
                panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 1, 1, 1, false));
                assertEquals(1, clicks.get());
                assertNull(field(null, "current"));
                assertNull(field(null, "pendingNotice"));

                Toast.showPersistent(owner, "Previous world", clicks::incrementAndGet);
                Toast.show(owner, "Still working");
                Toast.dismissNotice(); // another world loaded while a transient message is visible
                Toast.dismissCurrent();
                assertNull(field(null, "current"));
                assertNull(field(null, "pendingNotice"));
            } catch (Exception ex) { throw new AssertionError(ex); }
            finally {
                Toast.dismissNotice();
                Toast.dismissCurrent();
                owner.dispose();
            }
        });
    }
}
