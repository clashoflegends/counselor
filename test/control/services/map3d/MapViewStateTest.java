package control.services.map3d;

import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapViewStateTest {
    @Test void preservesCurvedSourceGeometryWithoutRecalculatingRoutes() {
        var curve = new Path2D.Double();
        curve.moveTo(30, 30);
        curve.curveTo(60, 120, 120, 120, 150, 30);
        var paths = MapViewState.contours(curve);
        assertEquals(new MapViewState.Point(0, 0), paths.getFirst().getFirst());
        assertEquals(new MapViewState.Point(4, 0), paths.getFirst().getLast());
        assertTrue(paths.getFirst().size() > 5);
        assertTrue(paths.getFirst().stream().anyMatch(p -> p.z() > 1));
    }

    @Test void sourceFootprintsSurviveCostClearAndHaveImmutableSnapshots() {
        var state = new MapViewState();
        var square = new Rectangle2D.Double(30, 30, 60, 60);
        state.graphic("threat", List.of(square));
        state.graphic("scout-own", List.of(square));
        var before = state.snapshot();
        state.graphic("scout-own", List.of(square));
        assertEquals(before.revision(), state.snapshot().revision());
        state.cost(60, 60, 4, 12, true);
        state.clear();
        assertEquals(before.graphics(), state.snapshot().graphics());
        assertTrue(state.snapshot().costs().isEmpty());
        state.graphic("threat", List.of());
        assertEquals(2, before.graphics().size());
        assertEquals(1, state.snapshot().graphics().size());
        assertThrows(UnsupportedOperationException.class, () -> before.graphics().clear());
        assertThrows(IllegalArgumentException.class, () -> state.graphic("threat-later", List.of(square)));
    }
}
