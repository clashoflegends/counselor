package gui.services;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.Color;
import java.awt.image.BufferedImage;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SvgIconTest {
    @Test void statusTintsKeepTheLoadedGlyphAndItsTransparentBackground() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var icon = (FlatSVGIcon) SvgIcon.themed("cloud-upload", 24);
            assertTrue(icon.hasFound(), "The Submit SVG must be included in the application");
            for (Color color : new Color[]{Color.RED, Color.GRAY, Color.BLUE, new Color(0xD9920A), new Color(0x2E9E44)}) {
                assertTrue(SvgIcon.recolor(icon, color));
                BufferedImage image = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                try { icon.paintIcon(new JLabel(), graphics, 0, 0); } finally { graphics.dispose(); }
                int painted = 0;
                for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) if ((image.getRGB(x, y) >>> 24) != 0) painted++;
                assertTrue(painted > 30 && painted < 400, "Status tint must paint the upload glyph, not a solid error square");
                assertEquals(0, image.getRGB(0, 0) >>> 24);
            }
        });
    }

    @Test void recoloringDoesNotResolveTheResourceAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var denied = new java.util.concurrent.atomic.AtomicBoolean();
            ClassLoader loader = new ClassLoader(SvgIcon.class.getClassLoader()) {
                @Override public java.net.URL getResource(String name) {
                    if (denied.get()) throw new AssertionError("A status change tried to reload an already loaded SVG");
                    return super.getResource(name);
                }
            };
            FlatSVGIcon icon = new FlatSVGIcon("images/icons/cloud-upload.svg", 20, 20, loader);
            assertTrue(icon.hasFound()); denied.set(true);
            for (Color color : new Color[]{Color.GRAY, Color.BLUE, Color.RED, Color.GREEN}) assertTrue(SvgIcon.recolor(icon, color));
            assertFalse(SvgIcon.recolor(new ImageIcon(), Color.RED));
        });
    }
}
