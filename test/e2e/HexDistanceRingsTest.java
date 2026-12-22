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
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;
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
    void labelsFollowAllSixDirectionsAndMatchTheRequestedCoordinates() {
        var hexes = grid();
        var rings = HexDistanceRings.build(hexes.get("1552"), hexes);
        assertEquals(List.of("1144", "1944", "2352", "1960", "1160", "0752"),
                rings.getFirst().corners().stream().map(HexDistanceRings.Corner::coordinate).toList());
        assertTrue(rings.get(1).corners().stream().anyMatch(c -> c.coordinate().equals("0940")));
        assertTrue(rings.get(2).corners().stream().anyMatch(c -> c.coordinate().equals("0736")));
        LocalFacade facade = new LocalFacade();
        for (String origin : List.of("4040", "4041")) {
            for (var ring : HexDistanceRings.build(hexes.get(origin), hexes)) {
                assertEquals(6, ring.corners().size(), "six labels on either row parity");
                for (var corner : ring.corners()) {
                    Local hex = hexes.get(corner.coordinate());
                    assertEquals(ring.distance(), facade.getDistancia(hexes.get(origin), hex));
                    Point tile = ConverterFactory.localToPoint(hex);
                    assertEquals(new Point(tile.x + 30, tile.y + 30), new Point(corner.x(), corner.y()));
                }
            }
        }
    }

    @Test
    void clippedOrMissingCornersAreNotMovedAndInteriorHolesDoNotShortenDistance() {
        var hexes = grid();
        hexes.remove("1348"); // a missing intermediate hex on the NW ray
        assertTrue(HexDistanceRings.build(hexes.get("1552"), hexes).getFirst().corners().stream()
                .anyMatch(c -> c.coordinate().equals("1144")));
        hexes.remove("1144");
        assertFalse(HexDistanceRings.build(hexes.get("1552"), hexes).getFirst().corners().stream()
                .anyMatch(c -> c.coordinate().equals("1144")));
        assertEquals(List.of("0901", "0509"), HexDistanceRings.build(hexes.get("0101"), hexes)
                .getFirst().corners().stream().map(HexDistanceRings.Corner::coordinate).toList());
    }

    @Test
    void cornerBadgesStayReadableAtConstantScreenSizeAndClearWithTheRings() {
        java.awt.Rectangle firstBounds = null;
        for (Color background : List.of(new Color(245, 235, 195), new Color(15, 22, 35))) {
            for (double zoom : new double[]{0.5, 1, 1.5, 2, 3}) {
                BufferedImage base = new BufferedImage(140, 140, BufferedImage.TYPE_INT_RGB);
                Graphics2D ground = base.createGraphics();
                ground.setColor(background); ground.fillRect(0, 0, 140, 140); ground.dispose();
                ScaledMapIcon icon = new ScaledMapIcon(); icon.setBase(base); icon.setZoom(zoom);
                var outline = new Rectangle2D.Double(25, 25, 90, 90);
                icon.setDistanceRings(List.of(new HexDistanceRings.Ring(12, Color.WHITE, outline)));
                BufferedImage without = render(icon);
                icon.setDistanceRings(List.of(new HexDistanceRings.Ring(12, Color.WHITE, outline,
                        List.of(new HexDistanceRings.Corner("test", 70, 70)))));
                BufferedImage with = render(icon);
                java.awt.Rectangle changed = null;
                for (int y = 0; y < with.getHeight(); y++) {
                    for (int x = 0; x < with.getWidth(); x++) {
                        if (with.getRGB(x, y) != without.getRGB(x, y)) {
                            if (changed == null) changed = new java.awt.Rectangle(x, y, 1, 1);
                            else changed.add(new java.awt.Rectangle(x, y, 1, 1));
                        }
                    }
                }
                assertNotNull(changed, "visible badge on both backgrounds");
                assertTrue(changed.width >= 20 && changed.height >= 18);
                if (firstBounds == null) firstBounds = changed;
                assertEquals(firstBounds.width, changed.width, 2, "badge width at zoom " + zoom);
                assertEquals(firstBounds.height, changed.height, 2, "badge height at zoom " + zoom);
                icon.setDistanceRings(List.of());
                BufferedImage cleared = render(icon);
                assertEquals(background.getRGB(), cleared.getRGB((int) (70 * zoom), (int) (70 * zoom)));
            }
        }
    }

    private static BufferedImage render(ScaledMapIcon icon) {
        var image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try { icon.paintIcon(null, graphics, 0, 0); } finally { graphics.dispose(); }
        return image;
    }

    private static SortedMap<String, Local> grid() {
        SortedMap<String, Local> hexes = new TreeMap<>();
        for (int col = 1; col <= 80; col++) {
            for (int row = 1; row <= 90; row++) {
                Local hex = new Local();
                hex.setCodigo(String.format(Locale.ROOT, "%02d%02d", col, row));
                hexes.put(hex.getCodigo(), hex);
            }
        }
        return hexes;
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
