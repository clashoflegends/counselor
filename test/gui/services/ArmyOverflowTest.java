package gui.services;

import business.ImageManager;
import business.MapaManager;
import business.facade.CidadeFacade;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import model.Artefato;
import model.Cenario;
import model.Exercito;
import model.Habilidade;
import model.Local;
import model.Nacao;
import model.Pelotao;
import model.Personagem;
import model.Terreno;
import model.TipoTropa;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;

class ArmyOverflowTest {

    private static final int[][] POSITIONS = {{6,36},{12,39},{18,42},{24,45},{30,45},{36,42},{40,39}};

    private record Fixture(MapaManager map, Local hex, Local east, List<Exercito> armies, A1TerrainStyle style) {
        BufferedImage render() { return map.redrawMapaGeral(List.of(hex, east), List.of(), null); }
    }

    private static Local hex(String code) {
        Local hex = new Local(); hex.setCodigo(code); hex.setCoordenadas(code); hex.setVisible(true);
        Terreno terrain = new Terreno(); terrain.setCodigo("P"); hex.setTerreno(terrain);
        hex.setEstrada(""); hex.setRio(""); hex.setRiacho(""); hex.setVau(""); hex.setPonte(""); hex.setRastro("");
        return hex;
    }

    private static Fixture fixture(int count) {
        Cenario scenario = new Cenario(); scenario.setCodigo("GOT12");
        MapaManager map = new MapaManager(scenario, new JPanel());
        A1TerrainStyle style = new A1TerrainStyle(); map.setTerrainStyle(style);
        Local hex = hex("0101"), east = hex("0201"); List<Exercito> armies = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            Nacao nation = new Nacao(); nation.setCodigo(String.format("%03d", index + 1)); nation.setNome("Nation " + index);
            nation.setFillColor(Color.getHSBColor(index / (float) Math.max(1, count), .8f, .8f)); nation.setBorderColor(Color.BLACK);
            Exercito army = new Exercito(); army.setCodigo(String.format("A%03d", index)); army.setNacao(nation); army.setLocal(hex);
            armies.add(army);
        }
        return new Fixture(map, hex, east, armies, style);
    }

    private static Stream<Arguments> cases() {
        List<Arguments> cases = new ArrayList<>();
        for (String tiles : new String[]{"2a","2b","2d","3d","flat","A1"}) {
            for (String mode : new String[]{"0","1"}) {
                for (int count : new int[]{0,1,4,5,6,7,8,9,10,20,100}) cases.add(Arguments.of(tiles, mode, count));
            }
        }
        return cases.stream();
    }

    private static void settings(String tiles, String mode, Runnable work) {
        SettingsManager settings = SettingsManager.getInstance();
        String oldTiles = settings.getConfig("MapTiles", "2b"), oldMode = settings.getConfig("DrawAllArmyIcons", "1");
        try {
            settings.setConfig("MapTiles", tiles); settings.setConfig("DrawAllArmyIcons", mode);
            work.run();
        } finally {
            settings.setConfig("MapTiles", oldTiles); settings.setConfig("DrawAllArmyIcons", oldMode);
            ImageManager.getInstance().doLoadTerrainImages();
        }
    }

    @ParameterizedTest(name = "{0}, grouping {1}, {2} nations")
    @MethodSource("cases")
    void allTilesetsLayoutsAndGroupingModes(String tiles, String mode, int count) {
        settings(tiles, mode, () -> {
            Fixture fixture = fixture(count);
            BufferedImage image = assertDoesNotThrow(fixture::render);
            assertEquals(count > 8 ? count - 7 : 0, MapaManager.getArmyOverflowCount(fixture.hex));
            assertEquals(count, fixture.hex.getExercitos().size());
            if (count > 8) {
                assertEquals(Color.BLACK.getRGB(), image.getRGB(46, 32));
                assertEquals(Color.BLACK.getRGB(), image.getRGB(58, 41));
                assertEquals(Color.WHITE.getRGB(), image.getRGB(47, 33));
            }
        });
    }

    private static BufferedImage buffered(Image original) {
        BufferedImage image = new BufferedImage(original.getWidth(null), original.getHeight(null), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try { graphics.drawImage(original, 0, 0, null); } finally { graphics.dispose(); }
        return image;
    }

    @ParameterizedTest
    @ValueSource(strings = {"2a","2b","2d","3d","flat","A1"})
    void allSevenMarkersHaveUnobscuredOpaquePixels(String tiles) {
        settings(tiles, "1", () -> {
            Fixture fixture = fixture(9); BufferedImage result = fixture.render();
            List<BufferedImage> images = new ArrayList<>(); CidadeFacade colors = new CidadeFacade();
            for (int index = 0; index < 7; index++) {
                Exercito army = fixture.armies.get(index); Nacao nation = army.getNacao();
                images.add(buffered(fixture.style.getArmyImage(colors.getNationColorFill(nation),
                        colors.getNationColorBorder(nation), ImageManager.getInstance().getExercito(army))));
            }
            for (int index = 0; index < 7; index++) {
                BufferedImage marker = images.get(index); int checked = 0;
                for (int y = 0; y < marker.getHeight(); y++) {
                    for (int x = 0; x < marker.getWidth(); x++) {
                        int worldX = POSITIONS[index][0] + x, worldY = POSITIONS[index][1] + y;
                        if ((marker.getRGB(x,y) >>> 24) != 255 || worldX >= 60) continue;
                        if (worldX >= 46 && worldX <= 58 && worldY >= 32 && worldY <= 41) continue;
                        boolean covered = false;
                        for (int later = index + 1; later < 7; later++) {
                            int lx = worldX - POSITIONS[later][0], ly = worldY - POSITIONS[later][1];
                            BufferedImage next = images.get(later);
                            if (lx >= 0 && ly >= 0 && lx < next.getWidth() && ly < next.getHeight()
                                    && (next.getRGB(lx,ly) >>> 24) != 0) covered = true;
                        }
                        if (!covered) {
                            assertEquals(marker.getRGB(x,y), result.getRGB(worldX,worldY)); checked++;
                        }
                    }
                }
                assertTrue(checked > 0, "Marker " + index + " was hidden");
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"2a","2b","2d","3d","flat","A1"})
    void overflowKeepsNavyNpcAndArtifactPixels(String tiles) throws Exception {
        settings(tiles, "1", () -> {
            try {
                Fixture fixture = fixture(20);
                TipoTropa ship = new TipoTropa(); ship.setCodigo("SHIP");
                Habilidade flag = new Habilidade(); flag.setCodigo(";TTN;"); ship.addHabilidade(flag);
                Pelotao platoon = new Pelotao(); platoon.setTipoTropa(ship); platoon.setQtd(1);
                fixture.armies.getFirst().getPelotoes().put("SHIP", platoon);
                Artefato artifact = new Artefato(); artifact.setCodigo("Artifact"); fixture.hex.addArtefato(artifact);
                Personagem npc = new Personagem(); npc.setCodigo("NPC"); npc.setNome("Test NPC"); npc.setNpc(true); npc.setLocal(fixture.hex);
                // Existing army icons may already cover some ship pixels. Compare against the
                // same seven-marker composition to detect any additional overflow-badge masking.
                for (int index = 7; index < fixture.armies.size(); index++) fixture.hex.getExercitos().remove(fixture.armies.get(index).getCodigo());
                BufferedImage reference = fixture.render();
                for (int index = 7; index < fixture.armies.size(); index++) {
                    Exercito army = fixture.armies.get(index); fixture.hex.getExercitos().put(army.getCodigo(), army);
                }
                BufferedImage image = fixture.render();
                for (Object[] sample : new Object[][]{{"hex_navio.gif",34,30},{"hex_artefatoKnown.gif",46,22},{"hex_npc.gif",12,19}}) {
                    BufferedImage original = ImageIO.read(MapaManager.class.getResource("/images/mapa/" + sample[0]));
                    for (int y = 0; y < original.getHeight(); y++) {
                        for (int x = 0; x < original.getWidth(); x++) {
                            if ((original.getRGB(x,y) >>> 24) == 255) assertEquals(
                                    reference.getRGB(x + (int)sample[1], y + (int)sample[2]),
                                    image.getRGB(x + (int)sample[1], y + (int)sample[2]));
                        }
                    }
                }
                assertEquals(20, fixture.hex.getExercitos().size());
            } catch (Exception ex) { throw new AssertionError(ex); }
        });
    }
}
