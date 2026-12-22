package gui.services;

import business.facade.LocalFacade;
import business.converter.ConverterFactory;
import java.awt.Color;
import java.awt.Point;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import model.Local;

/** Distance-only contours for the radial Range command, clipped to actual map hexes. */
public final class HexDistanceRings {

    public static final int MAX_DISTANCE = 24;
    private static final int[] DISTANCES = {8, 12, 16, 20, MAX_DISTANCE};
    private static final Color[] COLORS = {
        new Color(80, 230, 110), Color.WHITE, new Color(255, 195, 65),
        new Color(70, 220, 255), new Color(200, 150, 255)
    };
    // One step along NW, NE, E, SE, SW, W on the map's 60x45 pixel grid.
    private static final int[][] CORNER_STEPS = {{-30, -45}, {30, -45}, {60, 0},
        {30, 45}, {-30, 45}, {-60, 0}};

    private HexDistanceRings() {
    }

    public record Corner(String coordinate, int x, int y) {
    }

    public record Ring(int distance, Color color, Shape outline, List<Corner> corners) {
        public Ring {
            corners = List.copyOf(corners);
        }

        public Ring(int distance, Color color, Shape outline) {
            this(distance, color, outline, List.of());
        }
    }

    public static List<Ring> build(Local origin, SortedMap<String, Local> hexes) {
        if (origin == null || hexes == null || hexes.isEmpty()) {
            return List.of();
        }
        LocalFacade facade = new LocalFacade();
        List<Ring> rings = new ArrayList<>();
        for (int i = 0; i < DISTANCES.length; i++) {
            Shape outline = HexRangeOutline.build(
                    facade.getLocalRange(origin, DISTANCES[i], false, hexes).keySet());
            if (outline != null) {
                rings.add(new Ring(DISTANCES[i], COLORS[i], outline, corners(origin, DISTANCES[i], hexes)));
            }
        }
        return List.copyOf(rings);
    }

    private static List<Corner> corners(Local origin, int distance, SortedMap<String, Local> hexes) {
        Point centre = ConverterFactory.localToPoint(origin);
        List<Corner> corners = new ArrayList<>(6);
        for (int[] step : CORNER_STEPS) {
            Point tile = new Point(centre.x + step[0] * distance, centre.y + step[1] * distance);
            String coordinate = ConverterFactory.doPositionToCoord(tile.x + 30, tile.y + 30);
            Local hex = hexes.get(coordinate);
            // The inverse converter rounds outside the grid: never turn an off-map corner into
            // an edge label. Interior holes don't stop distance measurement to an existing corner.
            if (hex != null && ConverterFactory.localToPoint(hex).equals(tile)) {
                corners.add(new Corner(coordinate, tile.x + 30, tile.y + 30));
            }
        }
        return List.copyOf(corners);
    }
}
