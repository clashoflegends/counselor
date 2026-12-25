package gui.services;

import business.MapaManager;
import business.ImageManager;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.imageio.ImageIO;
import model.Cenario;
import model.Cidade;
import model.Artefato;
import model.Exercito;
import model.Local;
import model.Nacao;
import model.Personagem;
import model.Terreno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class A1CitySymbolsTest {

    private final A1TerrainStyle style = new A1TerrainStyle(() -> true);

    private static BufferedImage render(Consumer<Graphics2D> draw) {
        BufferedImage image = new BufferedImage(61, 61, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try { draw.accept(graphics); } finally { graphics.dispose(); }
        return image;
    }

    private static Rectangle bounds(BufferedImage image) {
        Rectangle result = null;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) == 0) continue;
                if (result == null) result = new Rectangle(x, y, 1, 1);
                else result.add(new Rectangle(x, y, 1, 1));
            }
        }
        return result;
    }

    private static int inkOnRow(BufferedImage image, int y) {
        int count = 0;
        for (int x = 0; x < image.getWidth(); x++) if ((image.getRGB(x, y) >>> 24) != 0) count++;
        return count;
    }

    private static boolean contains(BufferedImage image, int rgb) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) if (image.getRGB(x, y) == rgb) return true;
        }
        return false;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void settlementSizeColorAndHiddenOrientation(int size) {
        BufferedImage normal = render(g -> style.drawSettlement(g, 0, 0, size, false, Color.MAGENTA, Color.BLUE));
        BufferedImage hidden = render(g -> style.drawSettlement(g, 0, 0, size, true, Color.MAGENTA, Color.BLUE));
        Rectangle area = bounds(normal), hiddenArea = bounds(hidden);
        assertNotNull(area); assertNotNull(hiddenArea);
        assertEquals(area.width, hiddenArea.width);
        assertTrue(inkOnRow(normal, area.y) < inkOnRow(normal, area.y + area.height - 1));
        assertTrue(inkOnRow(hidden, hiddenArea.y) > inkOnRow(hidden, hiddenArea.y + hiddenArea.height - 1));
        assertTrue(contains(normal, Color.MAGENTA.getRGB()));
        assertTrue(contains(normal, Color.BLUE.getRGB()));
        assertTrue(contains(hidden, Color.MAGENTA.getRGB()));
    }

    @Test
    void sizesAreDistinctAndZeroDoesNotAddASettlement() {
        int previousWidth = 0;
        for (int size = 1; size <= 5; size++) {
            int selected = size;
            Rectangle area = bounds(render(g -> style.drawSettlement(g, 0, 0, selected, false, Color.RED, Color.BLACK)));
            assertTrue(area.width > previousWidth);
            previousWidth = area.width;
        }
        assertNull(bounds(render(g -> style.drawSettlement(g, 0, 0, 0, false, Color.RED, Color.BLACK))));
        assertNull(bounds(render(g -> style.drawFortification(g, 0, 0, 0, true))));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void fortificationHasTheRequestedNumberOfSlits(int level) {
        BufferedImage image = render(g -> style.drawFortification(g, 0, 0, level, false));
        Rectangle area = bounds(image);
        int runs = 0;
        boolean blackBefore = false;
        for (int x = area.x + 1; x < area.x + area.width - 1; x++) {
            boolean black = image.getRGB(x, 27) == Color.BLACK.getRGB();
            if (black && !blackBefore) runs++;
            blackBefore = black;
        }
        assertEquals(level, runs);
        assertTrue(contains(image, Color.WHITE.getRGB()));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void fortifiedRuinAddsTheDarkGrayCircle(int level) {
        BufferedImage ruin = render(g -> style.drawFortification(g, 0, 0, level, true));
        BufferedImage ordinary = render(g -> style.drawFortification(g, 0, 0, level, false));
        assertEquals(0xFF787878, ruin.getRGB(30, 40));
        assertEquals(0, ordinary.getRGB(30, 40));
    }

    @Test
    void hiddenSettlementsLeaveFortificationsUpright() {
        BufferedImage normal = render(g -> {
            style.drawFortification(g, 0, 0, 5, false);
            style.drawSettlement(g, 0, 0, 5, false, Color.RED, Color.BLACK);
        });
        BufferedImage hidden = render(g -> {
            style.drawFortification(g, 0, 0, 5, false);
            style.drawSettlement(g, 0, 0, 5, true, Color.RED, Color.BLACK);
        });
        assertArrayEquals(normal.getRGB(0, 20, 61, 14, null, 0, 61), hidden.getRGB(0, 20, 61, 14, null, 0, 61));
    }

    @Test
    void capitalRingIsCyanAndLeavesTheCenterOpen() {
        BufferedImage image = render(g -> style.drawCapitalMarker(g, 0, 0));
        assertTrue(contains(image, Color.CYAN.getRGB()));
        assertEquals(0, image.getRGB(30, 37));
        Rectangle area = bounds(image);
        assertTrue(area.x >= 9 && area.y >= 16);
        assertTrue(area.getMaxX() <= 52 && area.getMaxY() <= 59);
    }

    @Test
    void dockAndPortLettersRemainIntactAboveCoordinates() {
        assertNull(bounds(render(g -> style.drawDockMarker(g, 0, 0, 0))));
        for (int level = 1; level <= 2; level++) {
            int selected = level;
            BufferedImage marker = render(g -> style.drawDockMarker(g, 0, 0, selected));
            BufferedImage withCoordinates = render(g -> {
                style.drawDockMarker(g, 0, 0, selected);
                style.drawCoordinates(g, 0, 0, "3645");
            });
            assertArrayEquals(marker.getRGB(0, 0, 61, 9, null, 0, 61), withCoordinates.getRGB(0, 0, 61, 9, null, 0, 61));
            assertEquals(Color.BLACK.getRGB(), marker.getRGB(28, 3));
            assertEquals(selected == 1 ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), marker.getRGB(32, 8));
        }
    }

    @Test
    void hooksPreserveCallerGraphicsState() {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.translate(3, 4); graphics.scale(1.1, 1.2);
            graphics.setClip(new Rectangle(0, 0, 80, 80));
            graphics.setPaint(new GradientPaint(0, 0, Color.RED, 50, 50, Color.BLUE));
            graphics.setFont(new Font(Font.SERIF, Font.BOLD, 15));
            graphics.setStroke(new BasicStroke(3f));
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .7f));
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            var transform = graphics.getTransform(); var clip = graphics.getClipBounds();
            var paint = graphics.getPaint(); var font = graphics.getFont(); var stroke = graphics.getStroke();
            var composite = graphics.getComposite(); var hints = graphics.getRenderingHints();
            style.drawFortification(graphics, 0, 0, 3, true);
            style.drawSettlement(graphics, 0, 0, 5, true, Color.RED, Color.BLACK);
            style.drawDockMarker(graphics, 0, 0, 2);
            style.drawCapitalMarker(graphics, 0, 0);
            style.drawCoordinates(graphics, 0, 0, "1410");
            assertEquals(transform, graphics.getTransform()); assertEquals(clip, graphics.getClipBounds());
            assertEquals(paint, graphics.getPaint()); assertEquals(font, graphics.getFont());
            assertEquals(stroke, graphics.getStroke()); assertEquals(composite, graphics.getComposite());
            assertEquals(hints, graphics.getRenderingHints());
        } finally { graphics.dispose(); }
    }

    @Test
    void compactLegendStaysInsideTheExistingCanvas() {
        BufferedImage fallback = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        int bottom = 50;
        for (int index = 0; index < 21; index++) {
            BufferedImage image = (BufferedImage) style.getCityLegendImage(index, fallback);
            assertSame(image, style.getCityLegendImage(index, fallback));
            assertTrue(image.getWidth() < 50);
            assertTrue(image.getHeight() < 50);
            if (index == 0 || index == 12) assertNull(bounds(image));
            else assertNotNull(bounds(image));
            assertTrue(bottom + image.getHeight() < 800);
            bottom += image.getWidth() + 12;
        }
    }

    @Test
    void realRendererUsesCityColorsCoordinatesAndCapitalHooks() {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        map.setTerrainStyle(style);
        Local local = new Local(); local.setCodigo("0101"); local.setCoordenadas("0101"); local.setVisible(true);
        Terreno terrain = new Terreno(); terrain.setCodigo("M"); local.setTerreno(terrain);
        local.setEstrada(""); local.setRio(""); local.setRiacho(""); local.setPonte(""); local.setVau(""); local.setRastro("");
        Nacao nation = new Nacao(); nation.setCodigo("5"); nation.setFillColor(Color.MAGENTA); nation.setBorderColor(Color.BLACK);
        Cidade city = new Cidade(); city.setNacao(nation); city.setLocal(local); city.setTamanho(5);
        city.setFortificacao(3); city.setDocas(2); city.setCapital(true); local.setCidade(city);
        BufferedImage result = map.printMapaGeral(List.of(local), List.of(), null);
        assertEquals(Color.MAGENTA.getRGB(), result.getRGB(30, 42));
        assertEquals(Color.WHITE.getRGB(), result.getRGB(30, 31));
        assertEquals(Color.BLACK.getRGB(), result.getRGB(28, 3));
        BufferedImage coordinates = render(g -> style.drawCoordinates(g, 0, 0, "0101"));
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 61; x++) {
                if ((coordinates.getRGB(x, y) >>> 24) != 0) assertEquals(coordinates.getRGB(x, y), result.getRGB(x, y));
            }
        }
        assertTrue(contains(result, Color.CYAN.getRGB()));
    }

    private static Local plainHex(String coordinate) {
        Local local = new Local(); local.setCodigo(coordinate); local.setCoordenadas(coordinate); local.setVisible(true);
        Terreno terrain = new Terreno(); terrain.setCodigo("P"); local.setTerreno(terrain);
        local.setEstrada(""); local.setRio(""); local.setRiacho(""); local.setPonte(""); local.setVau(""); local.setRastro("");
        return local;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void dockAndPortSurviveBothNorthernNeighborsInEitherPaintOrder(int level) {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel()); map.setTerrainStyle(style);
        Local port = plainHex("0304"), northwest = plainHex("0303"), northeast = plainHex("0403");
        Nacao nation = new Nacao(); nation.setCodigo("5");
        Cidade city = new Cidade(); city.setNacao(nation); city.setLocal(port); city.setTamanho(3); city.setDocas(level);
        port.setCidade(city);
        BufferedImage expected = render(g -> style.drawDockMarker(g, 0, 0, level));
        var origin = business.converter.ConverterFactory.localToPoint(port);
        for (List<Local> hexes : List.of(List.of(port, northwest, northeast), List.of(northwest, northeast, port))) {
            BufferedImage result = map.printMapaGeral(hexes, List.of(), null);
            assertArrayEquals(expected.getRGB(27, 3, 7, 6, null, 0, 7),
                    result.getRGB(origin.x + 27, origin.y + 3, 7, 6, null, 0, 7));
        }
    }

    @Test
    void crowdedArmyNpcAndArtifactMarkersStayAboveTheCityArtwork() throws Exception {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel()); map.setTerrainStyle(style);
        Local local = plainHex("0101");
        Nacao cityNation = new Nacao(); cityNation.setCodigo("5"); cityNation.setFillColor(Color.MAGENTA);
        Cidade city = new Cidade(); city.setNacao(cityNation); city.setLocal(local); city.setTamanho(5);
        city.setFortificacao(5); city.setDocas(2); city.setCapital(true); local.setCidade(city);
        BufferedImage expected = new BufferedImage(61, 61, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = expected.createGraphics();
        try {
            int[][] positions = {{6,36},{12,39},{18,42},{24,45},{30,45},{36,42},{40,39},{46,36}};
            for (int index = 0; index < 8; index++) {
                Nacao nation = new Nacao(); nation.setCodigo(Integer.toString(index + 1));
                Exercito army = new Exercito(); army.setCodigo("A" + index); army.setNacao(nation); army.setLocal(local);
                var colors = new business.facade.CidadeFacade();
                graphics.drawImage(style.getArmyImage(colors.getNationColorFill(nation), colors.getNationColorBorder(nation),
                        ImageManager.getInstance().getExercito(army)), positions[index][0], positions[index][1], null);
            }
            Artefato artifact = new Artefato(); artifact.setCodigo("Artifact"); local.addArtefato(artifact);
            assertFalse(artifact.isPosse());
            graphics.drawImage(ImageIO.read(MapaManager.class.getResource("/images/mapa/hex_artefatoKnown.gif")), 46, 22, null);
            Personagem npc = new Personagem(); npc.setCodigo("NPC"); npc.setNome("Test NPC"); npc.setNpc(true); npc.setLocal(local);
            graphics.drawImage(ImageIO.read(MapaManager.class.getResource("/images/mapa/hex_npc.gif")), 12, 19, null);
        } finally { graphics.dispose(); }
        BufferedImage actual = map.printMapaGeral(List.of(local), List.of(), null);
        for (int y = 0; y < 61; y++) {
            for (int x = 0; x < 61; x++) {
                if ((expected.getRGB(x, y) >>> 24) == 255) assertEquals(expected.getRGB(x, y), actual.getRGB(x, y));
            }
        }
    }
}
