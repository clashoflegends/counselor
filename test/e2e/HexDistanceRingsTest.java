package e2e;

import business.converter.ConverterFactory;
import business.facade.LocalFacade;
import gui.services.HexDistanceRings;
import gui.services.ScaledMapIcon;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import model.Local;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import persistence.local.WorldManager;

import static org.junit.jupiter.api.Assertions.*;

class HexDistanceRingsTest {

    @BeforeAll
    static void loadWorld() throws Exception {
        TestWorld.load();
    }

    @Test
    void contoursContainExactlyTheExistingHexesWithinEachDistance() {
        var hexes = WorldManager.getInstance().getLocais();
        Local origin = hexes.values().iterator().next();
        var rings = HexDistanceRings.build(origin, hexes);
        assertEquals(List.of(8, 12, 16, 20, 24), rings.stream().map(HexDistanceRings.Ring::distance).toList());
        assertEquals(Color.WHITE, rings.get(1).color());
        assertTrue(rings.get(0).color().getGreen() > rings.get(0).color().getRed());
        assertEquals(5, rings.stream().map(HexDistanceRings.Ring::color).distinct().count());
        LocalFacade facade = new LocalFacade();
        for (var ring : rings) {
            for (Local hex : hexes.values()) {
                Point point = ConverterFactory.localToPoint(hex);
                assertEquals(facade.getDistancia(origin, hex) <= ring.distance(),
                        ring.outline().contains(point.x + 30, point.y + 30),
                        "distance " + ring.distance() + ", hex " + hex.getCodigo());
            }
        }
    }

    @Test
    void missingOriginClearsRatherThanDrawingStaleRings() {
        assertTrue(HexDistanceRings.build(null, WorldManager.getInstance().getLocais()).isEmpty());
    }

    @Test
    void colorsAndContrastingHaloSurviveLightAndNightBackgroundsAtEveryZoom() {
        var rings = HexDistanceRings.build(WorldManager.getInstance().getLocais().values().iterator().next(),
                WorldManager.getInstance().getLocais());
        for (Color background : List.of(new Color(245, 235, 195), new Color(15, 22, 35))) {
            for (double zoom : new double[]{0.5, 1, 1.5, 2, 3}) {
                for (var ring : rings) {
                    ScaledMapIcon icon = new ScaledMapIcon();
                    BufferedImage base = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
                    Graphics2D ground = base.createGraphics();
                    ground.setColor(background);
                    ground.fillRect(0, 0, 100, 100);
                    ground.dispose();
                    icon.setBase(base);
                    icon.setZoom(zoom);
                    icon.setDistanceRings(List.of(new HexDistanceRings.Ring(ring.distance(), ring.color(),
                            new Rectangle2D.Double(20, 20, 60, 60))));
                    BufferedImage output = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D graphics = output.createGraphics();
                    icon.paintIcon(null, graphics, 0, 0);
                    graphics.dispose();
                    int x = (int) (20 * zoom), y = (int) (50 * zoom);
                    assertEquals(ring.color().getRGB(), output.getRGB(x, y), "contour color at zoom " + zoom);
                    assertNotEquals(background.getRGB(), output.getRGB(x - 3, y), "halo at zoom " + zoom);
                    icon.setDistanceRings(List.of());
                    graphics = output.createGraphics();
                    icon.paintIcon(null, graphics, 0, 0);
                    graphics.dispose();
                    assertEquals(background.getRGB(), output.getRGB(x, y), "clearing removes the overlay");
                }
            }
        }
    }
}
