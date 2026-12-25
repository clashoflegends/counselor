package gui.services;

import business.ImageManager;
import business.MapaManager;
import business.MapTerrainStyle;
import business.converter.ConverterFactory;
import java.awt.Color;
import java.awt.Image;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import model.Cenario;
import model.Local;
import model.Terreno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;

class A1TerrainStyleTest {

    private final Image fallback = new BufferedImage(61, 61, BufferedImage.TYPE_INT_ARGB);
    private static final int[][] EDGES = {
        {0, 15, 30, 0}, {30, 0, 60, 15}, {60, 15, 60, 45},
        {60, 45, 30, 60}, {30, 60, 0, 45}, {0, 45, 0, 15}
    };

    @ParameterizedTest
    @CsvSource({"E,AABEFF", "C,8C8CFF", "L,EBFFEB", "F,82CD50", "P,EBFFEB",
        "M,8C8C8C", "H,C8C864", "S,AAEBAA", "D,FAFA32", "K,AABEFF"})
    void paletteGeometryAndCache(String code, String rgb) {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        BufferedImage tile = (BufferedImage) style.getTerrainImage(code, fallback);
        assertEquals(61, tile.getWidth());
        assertEquals(61, tile.getHeight());
        assertEquals(0xFF000000 | Integer.parseInt(rgb, 16), tile.getRGB(30, 30));
        assertEquals(0, tile.getRGB(0, 0));
        assertEquals(0, tile.getRGB(60, 60));
        assertEquals(Color.BLACK.getRGB(), tile.getRGB(30, 0));
        assertEquals(Color.BLACK.getRGB(), tile.getRGB(60, 30));
        assertSame(tile, style.getTerrainImage(code, fallback));
    }

    @Test
    void togglingStyleUsesCurrentSelectionWithoutChangingFallback() {
        AtomicBoolean selected = new AtomicBoolean(false);
        A1TerrainStyle style = new A1TerrainStyle(selected::get);
        assertSame(fallback, style.getTerrainImage("P", fallback));
        selected.set(true);
        Image a1 = style.getTerrainImage("P", fallback);
        assertNotSame(fallback, a1);
        selected.set(false);
        assertSame(fallback, style.getTerrainImage("P", fallback));
        selected.set(true);
        assertSame(a1, style.getTerrainImage("P", fallback));
    }

    @Test
    void productionProviderFollowsTheExistingTilesetSetting() {
        SettingsManager settings = SettingsManager.getInstance();
        boolean hadSetting = settings.isKeyExist("MapTiles");
        String original = settings.getConfig("MapTiles", "2b");
        try {
            A1TerrainStyle style = new A1TerrainStyle();
            for (String code : new String[]{"2a", "2b", "2d", "3d", "flat"}) {
                settings.setConfig("MapTiles", code);
                assertSame(fallback, style.getTerrainImage("P", fallback));
                assertSame(fallback, style.getLandingImage(1, fallback));
                assertSame(fallback, style.getArmyImage(Color.RED, Color.BLACK, fallback));
                assertSame(fallback, style.getNavyImage(Color.RED, Color.BLACK, fallback));
                assertFalse(style.drawFortification(null, 0, 0, 3, false));
                assertFalse(style.drawSettlement(null, 0, 0, 5, true, Color.RED, Color.BLACK));
                assertFalse(style.drawDockMarker(null, 0, 0, 2));
                assertFalse(style.drawCapitalMarker(null, 0, 0));
                assertFalse(style.drawCoordinates(null, 0, 0, "0101"));
                for (int index = 0; index < 21; index++) assertSame(fallback, style.getCityLegendImage(index, fallback));
                for (int direction = 1; direction <= 6; direction++) {
                    assertSame(fallback, style.getRoadImage(direction, fallback));
                    assertSame(fallback, style.getRiverImage(direction, fallback));
                    assertSame(fallback, style.getStreamImage(direction, fallback));
                    assertSame(fallback, style.getBridgeImage(direction, fallback));
                    assertSame(fallback, style.getCrossingImage(direction, fallback));
                }
            }
            settings.setConfig("MapTiles", "A1");
            assertNotSame(fallback, style.getTerrainImage("P", fallback));
            assertNotSame(fallback, style.getLandingImage(1, fallback));
            assertNotSame(fallback, style.getRoadImage(1, fallback));
            assertNotSame(fallback, style.getRiverImage(1, fallback));
            assertNotSame(fallback, style.getStreamImage(1, fallback));
            assertNotSame(fallback, style.getBridgeImage(1, fallback));
            assertNotSame(fallback, style.getCrossingImage(1, fallback));
            assertNotSame(fallback, new A1TerrainStyle().getTerrainImage("P", fallback));
        } finally {
            if (hadSetting) settings.setConfig("MapTiles", original);
            else settings.removeConfig("MapTiles");
        }
    }

    @Test
    void undefinedTerrainRetainsExistingMeaningAndArtwork() {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        for (String code : new String[]{null, "", "?", "W", "unknown"}) {
            assertSame(fallback, style.getTerrainImage(code, fallback));
        }
    }

    @Test
    void landingTintPreservesShapeAndCachesOnlyCurrentSourcePerDirection() {
        AtomicBoolean enabled = new AtomicBoolean(true);
        A1TerrainStyle style = new A1TerrainStyle(enabled::get);
        BufferedImage source = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(1, 0, 0xFFFFFFFF);
        source.setRGB(2, 0, 0x8000FFFF);
        for (int direction = 1; direction <= 6; direction++) {
            BufferedImage tinted = (BufferedImage) style.getLandingImage(direction, source);
            assertEquals(0, tinted.getRGB(0, 0));
            assertEquals(0xFF8C8CFF, tinted.getRGB(1, 0));
            assertEquals(0x80, tinted.getRGB(2, 0) >>> 24);
            assertEquals(0xFFFFFFFF, source.getRGB(1, 0));
            assertSame(tinted, style.getLandingImage(direction, source));
            BufferedImage replacement = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
            assertNotSame(tinted, style.getLandingImage(direction, replacement));
        }
        enabled.set(false);
        assertSame(source, style.getLandingImage(1, source));
    }

    private static int alphaNear(BufferedImage image, int x, int y) {
        int alpha = 0;
        for (int py = Math.max(0, y - 1); py <= Math.min(image.getHeight() - 1, y + 1); py++) {
            for (int px = Math.max(0, x - 1); px <= Math.min(image.getWidth() - 1, x + 1); px++) {
                alpha = Math.max(alpha, image.getRGB(px, py) >>> 24);
            }
        }
        return alpha;
    }

    private static long coverage(BufferedImage image) {
        long total = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) total += image.getRGB(x, y) >>> 24;
        }
        return total;
    }

    @ParameterizedTest
    @CsvSource({"1,15,8,45,53", "2,45,8,15,53", "3,60,30,0,30",
        "4,45,53,15,8", "5,15,53,45,8", "6,0,30,60,30"})
    void networkGeometryAndWidths(int direction, int x, int y, int oppositeX, int oppositeY) {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        BufferedImage road = (BufferedImage) style.getRoadImage(direction, fallback);
        BufferedImage river = (BufferedImage) style.getRiverImage(direction, fallback);
        BufferedImage stream = (BufferedImage) style.getStreamImage(direction, fallback);
        assertTrue(alphaNear(road, 30, 30) > 0);
        assertTrue(alphaNear(road, x, y) > 0);
        assertTrue(alphaNear(river, x, y) > 0);
        assertTrue(alphaNear(stream, x, y) > 0);
        assertEquals(0, alphaNear(river, 30, 30));
        assertEquals(0, alphaNear(stream, 30, 30));
        assertEquals(0, alphaNear(road, oppositeX, oppositeY));
        assertTrue(coverage(river) > coverage(stream));
        assertSame(road, style.getRoadImage(direction, fallback));
        assertSame(river, style.getRiverImage(direction, fallback));
        assertSame(stream, style.getStreamImage(direction, fallback));
        assertTrue(hasColor(road, 0x826E3C));
        assertTrue(hasColor(river, 0x4646A0));
        assertTrue(hasColor(stream, 0x7878EB));
    }

    private static boolean hasColor(BufferedImage image, int rgb) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getRGB(x, y);
                if ((pixel >>> 24) < 128) continue;
                boolean match = true;
                for (int shift : new int[]{0, 8, 16}) {
                    if (Math.abs(((pixel >>> shift) & 255) - ((rgb >>> shift) & 255)) > 2) match = false;
                }
                if (match) return true;
            }
        }
        return false;
    }

    @ParameterizedTest
    @CsvSource({"1,15,8,45,53", "2,45,8,15,53", "3,60,30,0,30",
        "4,45,53,15,8", "5,15,53,45,8", "6,0,30,60,30"})
    void bridgeAndCrossingGeometry(int direction, int x, int y, int oppositeX, int oppositeY) {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        BufferedImage bridge = (BufferedImage) style.getBridgeImage(direction, fallback);
        BufferedImage crossing = (BufferedImage) style.getCrossingImage(direction, fallback);
        for (BufferedImage marker : new BufferedImage[]{bridge, crossing}) {
            assertEquals(61, marker.getWidth()); assertEquals(61, marker.getHeight());
            assertEquals(0, alphaNear(marker, 30, 30), "Crossing flag must not create a road to the center");
            assertEquals(0, alphaNear(marker, oppositeX, oppositeY));
            assertTrue(alphaNear(marker, x, y) > 0);
        }
        assertTrue(hasColor(bridge, 0x328232));
        assertTrue(hasColor(crossing, 0xB49678));
        assertSame(bridge, style.getBridgeImage(direction, fallback));
        assertSame(crossing, style.getCrossingImage(direction, fallback));
    }

    private static void colorNear(BufferedImage image, int x, int y, int rgb) {
        for (int py = y - 2; py <= y + 2; py++) {
            for (int px = x - 2; px <= x + 2; px++) {
                if ((image.getRGB(px, py) & 0xFFFFFF) == rgb) return;
            }
        }
        fail("Missing marker color near " + x + "," + y);
    }

    @ParameterizedTest
    @CsvSource({"1,0202", "2,0302", "3,0403", "4,0304", "5,0204", "6,0203"})
    void bridgesAndCrossingsSpanWaterAndPreserveAbsentRoads(int direction, String neighborCode) {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        map.setTerrainStyle(networkStyle());
        Local center = plainHex("0303"), neighbor = plainHex(neighborCode);
        String opposite = Integer.toString((direction + 2) % 6 + 1);
        center.setRio(Integer.toString(direction)); neighbor.setRio(opposite);
        Point a = ConverterFactory.localToPoint(center), b = ConverterFactory.localToPoint(neighbor);
        double length = a.distance(b);
        double midpointX = (a.x + b.x) / 2.0 + 30, midpointY = (a.y + b.y) / 2.0 + 30;
        for (boolean bridge : new boolean[]{true, false}) {
            if (bridge) { center.setPonte(Integer.toString(direction)); neighbor.setPonte(opposite); }
            else {
                center.setRio(""); neighbor.setRio("");
                center.setRiacho(Integer.toString(direction)); neighbor.setRiacho(opposite);
                center.setVau(Integer.toString(direction)); neighbor.setVau(opposite);
            }
            int rgb = bridge ? 0x328232 : 0xB49678;
            for (List<Local> hexes : List.of(List.of(center, neighbor), List.of(neighbor, center))) {
                BufferedImage image = map.printMapaGeral(hexes, List.of(), null);
                for (int step = -4; step <= 4; step++) {
                    int x = (int) Math.round(midpointX + (b.x - a.x) * step / length);
                    int y = (int) Math.round(midpointY + (b.y - a.y) * step / length);
                    colorNear(image, x, y, rgb);
                }
                assertEquals(0xFFEBFFEB, image.getRGB(a.x + 30, a.y + 30));
                assertEquals(0xFFEBFFEB, image.getRGB(b.x + 30, b.y + 30));
            }
            // One-sided knowledge must still leave the marker visible inside the known hex.
            if (bridge) neighbor.setPonte(""); else neighbor.setVau("");
            for (List<Local> hexes : List.of(List.of(center, neighbor), List.of(neighbor, center))) {
                BufferedImage image = map.printMapaGeral(hexes, List.of(), null);
                int x = (int) Math.round(midpointX - (b.x - a.x) * 4 / length);
                int y = (int) Math.round(midpointY - (b.y - a.y) * 4 / length);
                colorNear(image, x, y, rgb);
            }
            center.setPonte(""); neighbor.setPonte(""); center.setVau(""); neighbor.setVau("");
        }
    }

    private static Local plainHex(String coordinate) {
        Local local = new Local();
        local.setCodigo(coordinate); local.setCoordenadas(coordinate);
        Terreno terrain = new Terreno(); terrain.setCodigo("P"); local.setTerreno(terrain);
        local.setVisible(true);
        local.setEstrada(""); local.setRio(""); local.setRiacho("");
        local.setVau(""); local.setPonte(""); local.setRastro("");
        return local;
    }

    /** Network-only fixtures omit coordinate labels, whose opaque backing intentionally covers lines. */
    private MapTerrainStyle networkStyle() {
        A1TerrainStyle original = new A1TerrainStyle(() -> true);
        return new MapTerrainStyle() {
            @Override public Image getTerrainImage(String code, Image fallback) { return original.getTerrainImage(code, fallback); }
            @Override public Image getRoadImage(int direction, Image fallback) { return original.getRoadImage(direction, fallback); }
            @Override public Image getRiverImage(int direction, Image fallback) { return original.getRiverImage(direction, fallback); }
            @Override public Image getStreamImage(int direction, Image fallback) { return original.getStreamImage(direction, fallback); }
            @Override public Image getBridgeImage(int direction, Image fallback) { return original.getBridgeImage(direction, fallback); }
            @Override public Image getCrossingImage(int direction, Image fallback) { return original.getCrossingImage(direction, fallback); }
            @Override public boolean drawCoordinates(java.awt.Graphics2D graphics, int x, int y, String coordinates) { return true; }
        };
    }

    private static void changedNear(BufferedImage baseline, BufferedImage image, int x, int y) {
        boolean changed = false;
        for (int py = y - 1; py <= y + 1; py++) {
            for (int px = x - 1; px <= x + 1; px++) {
                if (baseline.getRGB(px, py) != image.getRGB(px, py)) changed = true;
            }
        }
        assertTrue(changed, "Missing network segment near " + x + "," + y);
    }

    @ParameterizedTest
    @CsvSource({"1,0202", "2,0302", "3,0403", "4,0304", "5,0204", "6,0203"})
    void neighboringHexesConnectInEveryDirection(int direction, String neighborCode) {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        map.setTerrainStyle(networkStyle());
        Local center = plainHex("0303"), neighbor = plainHex(neighborCode);
        List<Local> hexes = List.of(center, neighbor);
        BufferedImage baseline = map.printMapaGeral(hexes, List.of(), null);
        String opposite = Integer.toString((direction + 2) % 6 + 1);
        center.setEstrada(Integer.toString(direction)); neighbor.setEstrada(opposite);
        BufferedImage roads = map.printMapaGeral(hexes, List.of(), null);
        Point a = ConverterFactory.localToPoint(center), b = ConverterFactory.localToPoint(neighbor);
        for (int step = 0; step <= 20; step++) {
            int x = (int) Math.round(a.x + 30 + (b.x - a.x) * step / 20.0);
            int y = (int) Math.round(a.y + 30 + (b.y - a.y) * step / 20.0);
            changedNear(baseline, roads, x, y);
        }
        center.setEstrada(""); neighbor.setEstrada("");
        center.setRio(Integer.toString(direction)); neighbor.setRio(opposite);
        BufferedImage rivers = map.printMapaGeral(hexes, List.of(), null);
        center.setRio(""); neighbor.setRio("");
        center.setRiacho(Integer.toString(direction)); neighbor.setRiacho(opposite);
        BufferedImage streams = map.printMapaGeral(hexes, List.of(), null);
        int[] edge = EDGES[direction - 1];
        for (int step = 1; step < 20; step++) {
            int x = (int) Math.round(a.x + edge[0] + (edge[2] - edge[0]) * step / 20.0);
            int y = (int) Math.round(a.y + edge[1] + (edge[3] - edge[1]) * step / 20.0);
            changedNear(baseline, rivers, x, y);
            changedNear(baseline, streams, x, y);
        }
    }

    @ParameterizedTest
    @CsvSource({"1,0202", "2,0302", "3,0403", "4,0304", "5,0204", "6,0203"})
    void oneSidedWaterEdgesSurviveEitherPaintOrder(int direction, String neighborCode) {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        map.setTerrainStyle(networkStyle());
        Local center = plainHex("0303"), neighbor = plainHex(neighborCode);
        Point a = ConverterFactory.localToPoint(center);
        int[] edge = EDGES[direction - 1];
        for (List<Local> hexes : List.of(List.of(center, neighbor), List.of(neighbor, center))) {
            center.setRio(""); center.setRiacho("");
            BufferedImage baseline = map.printMapaGeral(hexes, List.of(), null);
            center.setRio(Integer.toString(direction));
            BufferedImage rivers = map.printMapaGeral(hexes, List.of(), null);
            center.setRio(""); center.setRiacho(Integer.toString(direction));
            BufferedImage streams = map.printMapaGeral(hexes, List.of(), null);
            for (int step = 1; step < 20; step++) {
                int x = (int) Math.round(a.x + edge[0] + (edge[2] - edge[0]) * step / 20.0);
                int y = (int) Math.round(a.y + edge[1] + (edge[3] - edge[1]) * step / 20.0);
                changedNear(baseline, rivers, x, y);
                changedNear(baseline, streams, x, y);
            }
        }
    }

    @Test
    void actualMapAndLegendUseA1AndSwitchBack(@TempDir Path directory) throws Exception {
        Cenario scenario = new Cenario();
        scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        Local local = new Local();
        local.setCodigo("0101");
        local.setCoordenadas("0101");
        Terreno terrain = new Terreno();
        terrain.setCodigo("P");
        local.setTerreno(terrain);
        local.setVisible(true);
        local.setEstrada(""); local.setRio(""); local.setRiacho("");
        local.setVau(""); local.setPonte(""); local.setRastro("");
        BufferedImage baseline = map.printMapaGeral(List.of(local), List.of(), null);
        AtomicBoolean enabled = new AtomicBoolean(true);
        A1TerrainStyle style = new A1TerrainStyle(enabled::get);
        map.setTerrainStyle(style);
        BufferedImage a1 = map.printMapaGeral(List.of(local), List.of(), null);
        assertEquals(0xFFEBFFEB, a1.getRGB(30, 30));
        assertEquals(baseline.getWidth(), a1.getWidth());
        assertEquals(baseline.getHeight(), a1.getHeight());
        map.printLegenda(directory + File.separator);
        BufferedImage legend = ImageIO.read(directory.resolve("map - legend.png").toFile());
        int plainsY = 50;
        for (String code : new String[]{"?", "E", "C", "L", "F"}) {
            plainsY += style.getTerrainImage(code, ImageManager.getInstance().getTerrainImages(code)).getWidth(null) + 12;
        }
        assertEquals(0xFFEBFFEB, legend.getRGB(52, plainsY + 30));
        enabled.set(false);
        BufferedImage restored = map.redrawMapaGeral(List.of(local), List.of(), null);
        assertArrayEquals(baseline.getRGB(0, 0, baseline.getWidth(), baseline.getHeight(), null, 0, baseline.getWidth()),
                restored.getRGB(0, 0, restored.getWidth(), restored.getHeight(), null, 0, restored.getWidth()));
    }
}
