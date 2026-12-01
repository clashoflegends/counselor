package gui.services;

import business.facade.LocalFacade;
import java.awt.Color;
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

    private HexDistanceRings() {
    }

    public record Ring(int distance, Color color, Shape outline) {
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
                rings.add(new Ring(DISTANCES[i], COLORS[i], outline));
            }
        }
        return List.copyOf(rings);
    }
}
