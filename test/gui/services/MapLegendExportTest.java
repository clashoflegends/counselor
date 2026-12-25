package gui.services;

import business.ImageManager;
import business.MapaManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import model.Cenario;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;

class MapLegendExportTest {
    @ParameterizedTest
    @ValueSource(strings = {"2a", "2b", "2d", "3d", "flat", "A1"})
    void everyTerrainIncludingTheLastRowIsExported(String tileset, @TempDir Path folder) throws Exception {
        SettingsManager settings = SettingsManager.getInstance();
        boolean hadSetting = settings.isKeyExist("MapTiles");
        String original = settings.getConfig("MapTiles", "2b");
        ImageManager images = ImageManager.getInstance();
        try {
            settings.setConfig("MapTiles", tileset);
            // Changing the preference alone leaves the previous tileset in the shared cache.
            images.doLoadTerrainImages();
            images.waitForAll();
            Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
            MapaManager map = new MapaManager(scenario, new JPanel());
            A1TerrainStyle style = new A1TerrainStyle(); map.setTerrainStyle(style);
            map.printLegenda(folder + java.io.File.separator);
            BufferedImage legend = ImageIO.read(folder.resolve("map - legend.png").toFile());
            Graphics2D metrics = legend.createGraphics();
            metrics.setFont(new Font("Verdana", Font.BOLD, 14));
            int labelHeight = metrics.getFontMetrics().getHeight(); metrics.dispose();
            int y = 50;
            for (String code : new String[]{"?", "E", "C", "L", "F", "P", "M", "H", "S", "D", "W", "K"}) {
                var tile = style.getTerrainImage(code, images.getTerrainImages(code));
                int width = tile.getWidth(null), height = tile.getHeight(null);
                int rowHeight = Math.max(height, labelHeight);
                assertTrue(y + rowHeight < legend.getHeight() - 12, "Clipped " + tileset + " terrain " + code);
                BufferedImage expected = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = expected.createGraphics();
                graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, width, height);
                graphics.drawImage(tile, 0, 0, null); graphics.dispose();
                assertEquals(expected.getRGB(width / 2, height / 2),
                        legend.getRGB(22 + width / 2, y + (rowHeight - height) / 2 + height / 2),
                        "Missing " + tileset + " terrain " + code);
                y += rowHeight + 12;
            }
        } finally {
            if (hadSetting) settings.setConfig("MapTiles", original); else settings.removeConfig("MapTiles");
            images.doLoadTerrainImages();
            images.waitForAll();
        }
    }
}
