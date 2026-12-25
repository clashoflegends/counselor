package gui.services;

import business.ImageManager;
import business.MapTerrainStyle;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.function.BooleanSupplier;
import persistenceCommons.SettingsManager;

/** Flat terrain colors inspired by Anel Um, drawn on the existing map geometry. */
public final class A1TerrainStyle implements MapTerrainStyle {

    private static final int[] HEX_X = {30, 60, 60, 30, 0, 0};
    private static final int[] HEX_Y = {0, 15, 45, 60, 45, 15};
    private final BooleanSupplier enabled;
    private final Map<Character, BufferedImage> tiles;
    private final BufferedImage[] roads = new BufferedImage[6];
    private final BufferedImage[] rivers = new BufferedImage[6];
    private final BufferedImage[] streams = new BufferedImage[6];
    private final BufferedImage[] bridges = new BufferedImage[6];
    private final BufferedImage[] crossings = new BufferedImage[6];
    private final BufferedImage[] cityLegendImages = new BufferedImage[21];
    private final Map<Long, BufferedImage> armyImages = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, BufferedImage> eldest) {
            return size() > 128;
        }
    };
    private final Image[] landingSources = new Image[6];
    private final Map<Long, BufferedImage> navyImages = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, BufferedImage> eldest) {
            return size() > 128;
        }
    };
    private final BufferedImage[] landingImages = new BufferedImage[6];

    public A1TerrainStyle() {
        this(() -> "A1".equals(SettingsManager.getInstance().getConfig("MapTiles", "2b")));
    }

    A1TerrainStyle(BooleanSupplier enabled) {
        this.enabled = enabled;
        BufferedImage sea = tile(0xAABEFF);
        BufferedImage plains = tile(0xEBFFEB);
        tiles = Map.of(
                'E', sea,
                'C', tile(0x8C8CFF),
                'L', plains, // Shore shares the reference's land/plains fill.
                'F', tile(0x82CD50),
                'P', plains,
                'M', tile(0x8C8C8C),
                'H', tile(0xC8C864),
                'S', tile(0xAAEBAA),
                'D', tile(0xFAFA32),
                'K', sea); // Lake uses water blue; not a separate reference terrain.
        for (int index = 0; index < 6; index++) {
            // NW, NE, E, SE, SW, W: the edge before each clockwise vertex.
            int start = (index + 5) % 6;
            float x1 = HEX_X[start], y1 = HEX_Y[start];
            float x2 = HEX_X[index], y2 = HEX_Y[index];
            roads[index] = line(30, 30, (x1 + x2) / 2, (y1 + y2) / 2, 0x826E3C, 2.5f);
            rivers[index] = line(x1, y1, x2, y2, 0x4646A0, 3f);
            streams[index] = line(x1, y1, x2, y2, 0x7878EB, 1.25f);
            float midpointX = (x1 + x2) / 2, midpointY = (y1 + y2) / 2;
            // Align with the center-to-edge road, including the existing nonregular hex proportions.
            float dx = midpointX - 30, dy = midpointY - 30;
            float distance = (float) Math.hypot(dx, dy);
            dx /= distance; dy /= distance;
            bridges[index] = line(midpointX - dx * 7, midpointY - dy * 7,
                    midpointX + dx * 7, midpointY + dy * 7, 0x328232, 6f, BasicStroke.CAP_BUTT);
            crossings[index] = line(midpointX - dx * 6, midpointY - dy * 6,
                    midpointX + dx * 6, midpointY + dy * 6, 0xB49678, 5f, BasicStroke.CAP_BUTT);
        }
    }

    @Override
    public Image getTerrainImage(String terrainCode, Image defaultImage) {
        if (!enabled.getAsBoolean() || terrainCode == null || terrainCode.isEmpty()) {
            return defaultImage;
        }
        // Unknown and wasteland retain the existing artwork and its meaning.
        Image tile = tiles.get(terrainCode.charAt(0));
        return tile == null ? defaultImage : tile;
    }

    @Override
    public Image getLandingImage(int direction, Image defaultImage) {
        if (!enabled.getAsBoolean()) {
            return defaultImage;
        }
        int index = direction - 1;
        if (landingSources[index] != defaultImage) {
            int width = defaultImage.getWidth(null), height = defaultImage.getHeight(null);
            if (width <= 0 || height <= 0) return defaultImage;
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.drawImage(defaultImage, 0, 0, null);
                graphics.setComposite(AlphaComposite.SrcIn);
                graphics.setColor(new Color(0x8C8CFF));
                graphics.fillRect(0, 0, width, height);
            } finally {
                graphics.dispose();
            }
            // Replace these six slots on reload instead of retaining every old sprite.
            landingSources[index] = defaultImage;
            landingImages[index] = image;
        }
        return landingImages[index];
    }

    @Override
    public Image getRoadImage(int direction, Image defaultImage) {
        return enabled.getAsBoolean() ? roads[direction - 1] : defaultImage;
    }

    @Override
    public Image getRiverImage(int direction, Image defaultImage) {
        return enabled.getAsBoolean() ? rivers[direction - 1] : defaultImage;
    }

    @Override
    public Image getStreamImage(int direction, Image defaultImage) {
        return enabled.getAsBoolean() ? streams[direction - 1] : defaultImage;
    }

    @Override
    public Image getBridgeImage(int direction, Image defaultImage) {
        return enabled.getAsBoolean() ? bridges[direction - 1] : defaultImage;
    }

    @Override
    public Image getCrossingImage(int direction, Image defaultImage) {
        return enabled.getAsBoolean() ? crossings[direction - 1] : defaultImage;
    }

    @Override
    public boolean drawFortification(Graphics2D graphics, int x, int y, int level, boolean ruin) {
        if (!enabled.getAsBoolean() || level < 0 || level > 5) return false;
        A1CitySymbols.fortification(graphics, x, y, level, ruin);
        return true;
    }

    @Override
    public boolean drawSettlement(Graphics2D graphics, int x, int y, int size, boolean hidden, Color fill, Color border) {
        if (!enabled.getAsBoolean() || size < 0 || size > 5) return false;
        A1CitySymbols.settlement(graphics, x, y, size, hidden, fill, border);
        return true;
    }

    @Override
    public boolean drawDockMarker(Graphics2D graphics, int x, int y, int level) {
        if (!enabled.getAsBoolean() || level < 0 || level > 2) return false;
        A1CitySymbols.docks(graphics, x, y, level);
        return true;
    }

    @Override
    public boolean drawCapitalMarker(Graphics2D graphics, int x, int y) {
        if (!enabled.getAsBoolean()) return false;
        A1CitySymbols.capital(graphics, x, y);
        return true;
    }

    @Override
    public boolean drawCoordinates(Graphics2D graphics, int x, int y, String coordinates) {
        if (!enabled.getAsBoolean()) return false;
        A1CitySymbols.coordinates(graphics, x, y, coordinates);
        return true;
    }

    @Override
    public Image getCityLegendImage(int index, Image defaultImage) {
        if (!enabled.getAsBoolean() || index < 0 || index >= cityLegendImages.length) return defaultImage;
        if (cityLegendImages[index] == null) cityLegendImages[index] = A1CitySymbols.legendImage(index);
        return cityLegendImages[index];
    }

    @Override
    public Image getArmyImage(Color fill, Color border, Image defaultImage) {
        if (!enabled.getAsBoolean() || fill == null || border == null) return defaultImage;
        long key = ((long) fill.getRGB() << 32) | (border.getRGB() & 0xFFFFFFFFL);
        BufferedImage cached = armyImages.get(key);
        if (cached != null) return cached;
        BufferedImage image = new BufferedImage(9, 9, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillOval(0, 0, 9, 9);
            graphics.drawOval(0, 0, 8, 8);
            graphics.setColor(fill);
            graphics.fillOval(1, 1, 7, 7);
            graphics.setColor(border);
            graphics.drawOval(1, 1, 6, 6);
        } finally {
            graphics.dispose();
        }
        armyImages.put(key, image);
        return image;
    }

    @Override
    public Image getNavyImage(Color fill, Color border, Image defaultImage) {
        if (!enabled.getAsBoolean() || fill == null || border == null) return defaultImage;
        long key = ((long) fill.getRGB() << 32) | (border.getRGB() & 0xFFFFFFFFL);
        BufferedImage cached = navyImages.get(key);
        if (cached != null) return cached;
        BufferedImage image = new BufferedImage(9, 9, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillPolygon(new int[]{4, 8, 0}, new int[]{0, 8, 8}, 3);
            graphics.drawPolygon(new int[]{4, 8, 0}, new int[]{0, 8, 8}, 3);
            Polygon triangle = new Polygon(new int[]{4, 7, 1}, new int[]{1, 7, 7}, 3);
            graphics.setColor(fill);
            graphics.fillPolygon(triangle);
            graphics.setColor(border);
            graphics.drawPolygon(triangle);
        } finally {
            graphics.dispose();
        }
        navyImages.put(key, image);
        return image;
    }

    private static BufferedImage line(float x1, float y1, float x2, float y2, int rgb, float width) {
        return line(x1, y1, x2, y2, rgb, width, BasicStroke.CAP_ROUND);
    }

    private static BufferedImage line(float x1, float y1, float x2, float y2, int rgb, float width, int cap) {
        BufferedImage image = new BufferedImage(ImageManager.HEX_SIZE, ImageManager.HEX_SIZE,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(rgb));
            graphics.setStroke(new BasicStroke(width, cap, BasicStroke.JOIN_ROUND));
            graphics.draw(new Line2D.Float(x1, y1, x2, y2));
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static BufferedImage tile(int rgb) {
        BufferedImage image = new BufferedImage(ImageManager.HEX_SIZE, ImageManager.HEX_SIZE,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            // Existing 60px horizontal / 45px vertical pitch, not the reference GIF's proportions.
            Polygon hex = new Polygon(HEX_X, HEX_Y, 6);
            graphics.setColor(new Color(rgb));
            graphics.fillPolygon(hex);
            graphics.setColor(Color.BLACK);
            graphics.drawPolygon(hex);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
