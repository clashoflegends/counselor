package control.services;

import gui.services.CityDevelopmentOverlay;
import gui.services.ScaledMapIcon;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityDevelopmentRenderingTest {
    @Test void exportLegendWrapsOnSmallMapsAndDoesNotChangeSourcePixels() {
        BufferedImage map = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
        map.setRGB(10, 10, Color.GREEN.getRGB());
        var coverage = new CityDevelopment.Coverage(Map.of(), false, true,
                List.of("CITYDEV.PREVIEW.RANDOM"), "Planning nation");
        BufferedImage exported = CityDevelopmentOverlay.withLegend(map, coverage);
        assertEquals(map.getWidth(), exported.getWidth());
        assertTrue(exported.getHeight() > map.getHeight());
        assertEquals(Color.GREEN.getRGB(), exported.getRGB(10, 10));
        assertEquals(200, map.getHeight());
    }

    @Test void bothTargetColorsRemainVisibleOverLightAndNightMapsAtAllZoomsAndClearCleanly() {
        var fixture = new CityDevelopmentTest.Fixture(); fixture.cap();
        fixture.city("1010", 3); fixture.city("1310", 5); fixture.city("1515", 3);
        var result = fixture.run(false);
        var coverage = new CityDevelopment.Coverage(Map.of("1010", result.entries().get("1010"),
                "1310", result.entries().get("1310"), "1515", result.entries().get("1515")), true, false, List.of());
        for (Color background : List.of(new Color(230, 225, 190), new Color(15, 22, 35))) {
            BufferedImage base = new BufferedImage(1200, 1200, BufferedImage.TYPE_INT_RGB);
            var ground = base.createGraphics(); ground.setColor(background); ground.fillRect(0, 0, 1200, 1200); ground.dispose();
            for (double zoom : new double[]{.5, 1, 1.5, 2}) {
                ScaledMapIcon icon = new ScaledMapIcon(); icon.setBase(base); icon.setZoom(zoom);
                icon.setCityDevelopment(coverage);
                BufferedImage output = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_RGB);
                var graphics = output.createGraphics(); icon.paintIcon(null, graphics, 0, 0); graphics.dispose();
                assertTrue(containsColor(output, CityDevelopmentOverlay.BURGH), "burgh contour at zoom " + zoom);
                assertTrue(containsColor(output, CityDevelopmentOverlay.METROPOLIS), "metropolis contour at zoom " + zoom);
                icon.setCityDevelopment(null);
                graphics = output.createGraphics(); icon.paintIcon(null, graphics, 0, 0); graphics.dispose();
                assertFalse(containsColor(output, CityDevelopmentOverlay.BURGH));
                assertFalse(containsColor(output, CityDevelopmentOverlay.METROPOLIS));
            }
        }
    }

    @Test void opportunityFilterHidesCompletedBlockedAndTownOnlyGrowthByDefault() {
        var f = new CityDevelopmentTest.Fixture(); f.cap();
        f.city("1010", 5); f.city("1110", 4); f.city("1210", 3); f.city("0910", 1);
        var coverage = f.run(false);
        assertFalse(CityDevelopmentOverlay.visible(coverage.entries().get("1010"), true), "metropolis already complete");
        assertFalse(CityDevelopmentOverlay.visible(coverage.entries().get("1110"), true), "burgh cannot improve further");
        assertFalse(CityDevelopmentOverlay.visible(coverage.entries().get("1210"), true), "town blocked by visible cities");
        assertFalse(CityDevelopmentOverlay.visible(coverage.entries().get("0910"), false), "town-only growth hidden by default");
        assertTrue(CityDevelopmentOverlay.visible(coverage.entries().get("0910"), true), "town-only growth is optional");
    }

    @Test void townPreferenceDefaultsOffAndUsesTheSavedSetting() {
        var settings = persistenceCommons.SettingsManager.getInstance();
        String previous = settings.getConfig(CityDevelopmentOverlay.SHOW_TOWNS, null);
        try {
            settings.removeConfig(CityDevelopmentOverlay.SHOW_TOWNS);
            assertFalse(CityDevelopmentOverlay.showTowns());
            settings.setConfig(CityDevelopmentOverlay.SHOW_TOWNS, "1");
            assertTrue(CityDevelopmentOverlay.showTowns());
        } finally {
            if (previous == null) settings.removeConfig(CityDevelopmentOverlay.SHOW_TOWNS);
            else settings.setConfig(CityDevelopmentOverlay.SHOW_TOWNS, previous);
        }
    }

    private static boolean containsColor(BufferedImage image, Color color) {
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if (image.getRGB(x, y) == color.getRGB()) return true;
        }
        return false;
    }
}
