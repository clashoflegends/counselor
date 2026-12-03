package gui.services;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LoadingHintsTest {
    @Test void paintedCardRecordsOnceAcrossRepaintsAndPersistenceFailureDoesNotEscape() throws Exception {
        var paints = new java.util.concurrent.atomic.AtomicInteger();
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            var root = new JRootPane(); root.setSize(800, 600);
            var glass = new BusyGlass(root, "Opening", false, "A hint", () -> {
                paints.incrementAndGet(); throw new IllegalStateException("Expected test persistence failure");
            }) { @Override public boolean isShowing() { return true; } };
            glass.setSize(root.getSize()); glass.doLayout();
            var image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            try { glass.paint(graphics); glass.paint(graphics); } finally { graphics.dispose(); }
            assertEquals(0, paints.get(), "persistence is queued outside paint");
        });
        javax.swing.SwingUtilities.invokeAndWait(() -> assertEquals(1, paints.get()));
    }
    @Test void longestGeneralHintsFitTheSmallestSupportedLoadingOverlay() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            for (String language : new String[]{"en", "pt", "es", "it", "ca"}) {
                var locale = java.util.Locale.forLanguageTag(language);
                String longest = control.services.hints.HintCatalog.available(
                        control.services.hints.HintContext.empty(), null).stream()
                        .map(t -> HintText.text(t.textKey(), locale))
                        .max(java.util.Comparator.comparingInt(String::length)).orElseThrow();
                var root = new JRootPane(); root.setSize(360, 180);
                var glass = new BusyGlass(root, "Opening", false, longest, null);
                glass.setSize(root.getSize()); glass.doLayout();
                for (var child : glass.getComponents()) {
                    assertTrue(child.getPreferredSize().width <= 360, language + " width");
                    assertTrue(child.getPreferredSize().height <= 180, language + " height");
                    if (child instanceof java.awt.Container container) container.doLayout();
                }
                var image = new BufferedImage(360, 180, BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                try { glass.paint(graphics); } finally { graphics.dispose(); }
            }
        });
    }
    @Test void absentRootAndSplashAreHarmlessAndDoNotCreateWindows() {
        assertNull(LoadingHints.show(new JPanel(), "Opening"));
        LoadingHints.showSplash(); // the test JVM has no launcher splash
    }
    @Test void insufficientSpaceSkipsTheSplashCardWithoutChangingPixels() {
        var image = new BufferedImage(320, 140, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            assertFalse(LoadingHints.paintSplashHint(graphics, new Dimension(320, 140), "Did you know?", "A tip"));
            assertEquals(0, image.getRGB(40, 100));
        } finally { graphics.dispose(); }
    }
    @Test void allFiveLanguagesFitTheActualSplashAndLongTextDoesNotOverflow() {
        for (String language : new String[]{"en", "pt", "es", "it", "ca"}) {
            for (var tip : control.services.hints.HintCatalog.all()) {
                var image = new BufferedImage(1155, 460, BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                try {
                    var locale = java.util.Locale.forLanguageTag(language);
                    assertTrue(LoadingHints.paintSplashHint(graphics, new Dimension(1155, 460),
                            HintText.text("title", locale), HintText.text(tip.textKey(), locale)), tip.id() + " " + language);
                    assertNotEquals(0, image.getRGB(40, 440));
                } finally { graphics.dispose(); }
            }
        }
    }
    @Test void hiddenLoadingOverlayDoesNotConsumeHistoryAndRestoresThePreviousGlass() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            var root = new JRootPane(); root.setSize(800, 600);
            var parent = new JPanel(); root.setContentPane(parent);
            var previous = root.getGlassPane();
            var paints = new java.util.concurrent.atomic.AtomicInteger();
            var glass = BusyGlass.showWithHint(parent, "Opening", "A hint", paints::incrementAndGet);
            assertNotNull(glass);
            var image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            try { glass.paint(graphics); } finally { graphics.dispose(); }
            assertEquals(0, paints.get(), "offscreen or hidden is not confirmed exposure");
            glass.dismiss(); assertSame(previous, root.getGlassPane());
        });
    }
}
