package gui.services;

import business.MapaManager;
import java.awt.Color;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import model.Cenario;
import model.Exercito;
import model.Habilidade;
import model.Local;
import model.Nacao;
import model.Pelotao;
import model.Terreno;
import model.TipoTropa;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;

class A1ArmySymbolsTest {

    private final Image fallback = new BufferedImage(9, 9, BufferedImage.TYPE_INT_ARGB);

    @Test
    void dotUsesFillBorderWhiteHaloAndTransparentCorners() {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        BufferedImage dot = (BufferedImage) style.getArmyImage(Color.MAGENTA, Color.BLUE, fallback);
        assertEquals(9, dot.getWidth()); assertEquals(9, dot.getHeight());
        assertEquals(Color.MAGENTA.getRGB(), dot.getRGB(4, 4));
        assertEquals(Color.BLUE.getRGB(), dot.getRGB(4, 1));
        assertEquals(Color.WHITE.getRGB(), dot.getRGB(4, 0));
        assertEquals(0, dot.getRGB(0, 0));
        assertSame(dot, style.getArmyImage(Color.MAGENTA, Color.BLUE, fallback));
        assertNotSame(dot, style.getArmyImage(Color.MAGENTA, Color.BLACK, fallback));
        assertNotSame(dot, style.getArmyImage(new Color(255, 0, 255, 128), Color.BLUE, fallback));
        assertNotSame(dot, style.getArmyImage(Color.MAGENTA, new Color(0, 0, 255, 128), fallback));
    }

    @Test
    void dotCacheIsBoundedAndInactiveStylesUseOriginal() {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        Image first = style.getArmyImage(new Color(0x123456), Color.BLACK, fallback);
        for (int index = 0; index < 128; index++) style.getArmyImage(new Color(index), Color.WHITE, fallback);
        assertNotSame(first, style.getArmyImage(new Color(0x123456), Color.BLACK, fallback));
        assertSame(fallback, new A1TerrainStyle(() -> false).getArmyImage(Color.RED, Color.BLACK, fallback));
        assertSame(fallback, style.getArmyImage(null, Color.BLACK, fallback));
    }

    private static Local hex() {
        Local local = new Local(); local.setCodigo("0101"); local.setCoordenadas("0101"); local.setVisible(true);
        Terreno terrain = new Terreno(); terrain.setCodigo("P"); local.setTerreno(terrain);
        local.setEstrada(""); local.setRio(""); local.setRiacho(""); local.setPonte(""); local.setVau(""); local.setRastro("");
        return local;
    }

    @Test
    void navyTriangleHasNationColorsAndBoundedCache() {
        A1TerrainStyle style = new A1TerrainStyle(() -> true);
        BufferedImage triangle = (BufferedImage) style.getNavyImage(Color.RED, Color.BLUE, fallback);
        assertEquals(Color.RED.getRGB(), triangle.getRGB(4, 4));
        assertEquals(Color.BLUE.getRGB(), triangle.getRGB(4, 1));
        assertEquals(Color.WHITE.getRGB(), triangle.getRGB(4, 0));
        assertEquals(0, triangle.getRGB(1, 1));
        assertNotEquals(((BufferedImage) style.getArmyImage(Color.RED, Color.BLUE, fallback)).getRGB(1, 1), triangle.getRGB(1, 1));
        assertSame(triangle, style.getNavyImage(Color.RED, Color.BLUE, fallback));
        assertNotSame(triangle, style.getNavyImage(new Color(255, 0, 0, 128), Color.BLUE, fallback));
        for (int index = 0; index < 128; index++) style.getNavyImage(new Color(index), Color.WHITE, fallback);
        assertNotSame(triangle, style.getNavyImage(Color.RED, Color.BLUE, fallback));
        assertSame(fallback, new A1TerrainStyle(() -> false).getNavyImage(Color.RED, Color.BLUE, fallback));
        assertSame(fallback, style.getNavyImage(null, Color.BLUE, fallback));
    }

    @ParameterizedTest
    @CsvSource({"0,true,2", "0,false,2", "1,true,2", "1,false,2", "0,true,9", "0,false,9", "1,true,9", "1,false,9"})
    void reportedNaviesRemainTrianglesRegardlessOfGroupingAndOrder(String mode, boolean navyFirst, int count) {
        SettingsManager settings = SettingsManager.getInstance();
        String before = settings.getConfig("DrawAllArmyIcons", "1");
        try {
            settings.setConfig("DrawAllArmyIcons", mode);
            Local local = hex(); Nacao nation = nations(1).getFirst();
            for (int index = 0; index < count; index++) {
                Exercito army = new Exercito(); army.setCodigo("A" + index); army.setNacao(nation); army.setLocal(local);
                if ((index == 0) == navyFirst) army.setTamanhoEsquadra(1);
            }
            BufferedImage image = map().printMapaGeral(List.of(local), List.of(), null);
            boolean firstIsNavy = count > 8 || "0".equals(mode) || navyFirst;
            assertEquals(firstIsNavy ? 0xFFEBFFEB : Color.WHITE.getRGB(), image.getRGB(8, 37));
            if ("1".equals(mode) && count < 9) {
                assertEquals(navyFirst ? Color.WHITE.getRGB() : 0xFFEBFFEB, image.getRGB(18, 43));
            }
        } finally {
            settings.setConfig("DrawAllArmyIcons", before);
        }
    }

    private MapaManager map() {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel()); map.setTerrainStyle(new A1TerrainStyle(() -> true));
        return map;
    }

    private static List<Nacao> nations(int count) {
        List<Nacao> result = new ArrayList<>();
        Color[] colors = {Color.RED, Color.BLUE, Color.GREEN, Color.ORANGE, Color.MAGENTA, Color.CYAN, Color.YELLOW, Color.BLACK};
        for (int index = 0; index < count; index++) {
            Nacao nation = new Nacao(); nation.setCodigo(Integer.toString(index + 1)); nation.setFillColor(colors[index]);
            nation.setBorderColor(Color.WHITE); result.add(nation);
        }
        return result;
    }

    @ParameterizedTest
    @CsvSource({"1,1,1,1", "4,4,1,4", "5,5,1,5", "6,6,1,6", "8,8,1,8", "8,2,1,8",
        "8,2,0,2", "9,2,1,2", "9,1,1,1"})
    void existingGroupingAndEveryCrowdedPositionStayReadable(int armyCount, int nationCount, String mode, int markerCount) {
        SettingsManager settings = SettingsManager.getInstance();
        boolean hadSetting = settings.isKeyExist("DrawAllArmyIcons");
        String before = settings.getConfig("DrawAllArmyIcons", "1");
        try {
            settings.setConfig("DrawAllArmyIcons", mode);
            MapaManager map = map(); Local local = hex(); List<Nacao> nations = nations(nationCount);
            for (int index = 0; index < armyCount; index++) {
                Exercito army = new Exercito(); army.setCodigo(String.format("A%02d", index));
                army.setNacao(nations.get(index % nationCount)); army.setLocal(local);
            }
            BufferedImage image = map.printMapaGeral(List.of(local), List.of(), null);
            int[][] positions = markerCount < 5 ? new int[][]{{7,36},{17,42},{34,42},{46,36}}
                    : markerCount < 7 ? new int[][]{{6,36},{12,39},{18,42},{36,42},{40,39},{46,36}}
                    : new int[][]{{6,36},{12,39},{18,42},{24,45},{30,45},{36,42},{40,39},{46,36}};
            for (int index = 0; index < markerCount; index++) {
                Color expected = nations.get(index % nationCount).getFillColor();
                assertEquals(expected.getRGB(), image.getRGB(positions[index][0] + 4, positions[index][1] + 4));
            }
            if (markerCount == 1) assertEquals(0xFFEBFFEB, image.getRGB(21, 46));
            if (markerCount == 2) assertEquals(0xFFEBFFEB, image.getRGB(38, 46));
        } finally {
            if (hadSetting) settings.setConfig("DrawAllArmyIcons", before); else settings.removeConfig("DrawAllArmyIcons");
        }
    }

    @Test
    void navyPresentIndicatorKeepsItsExistingPixels() throws Exception {
        MapaManager map = map(); Local local = hex();
        Exercito army = new Exercito(); army.setCodigo("Navy"); army.setNacao(nations(1).getFirst()); army.setLocal(local);
        TipoTropa ship = new TipoTropa(); ship.setCodigo("SHIP");
        Habilidade flag = new Habilidade(); flag.setCodigo(";TTN;"); ship.addHabilidade(flag);
        Pelotao platoon = new Pelotao(); platoon.setTipoTropa(ship); platoon.setQtd(1); army.getPelotoes().put("SHIP", platoon);
        BufferedImage image = map.printMapaGeral(List.of(local), List.of(), null);
        BufferedImage original = ImageIO.read(MapaManager.class.getResource("/images/mapa/hex_navio.gif"));
        for (int y = 0; y < original.getHeight(); y++) {
            for (int x = 0; x < original.getWidth(); x++) {
                if ((original.getRGB(x, y) >>> 24) == 255) assertEquals(original.getRGB(x, y), image.getRGB(x + 34, y + 30));
            }
        }
    }
}
