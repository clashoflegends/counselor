package e2e;

import control.MapaControler;
import gui.TabBase;
import java.awt.event.MouseEvent;
import javax.swing.*;
import model.Local;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapSelectionSyncTest {
    @BeforeAll static void load() throws Exception { TestWorld.load(); }

    private static class Map extends MapaControler {
        Local selected;
        Map() { super(new JPanel()); }
        @Override public void printTag(Local local) { selected = local; }
        @Override public void focusTag(Local local) { selected = local; }
        @Override public Local getLocal() { return selected; }
    }

    private static class Tab extends TabBase {
        final JTable table = new JTable(new Object[][]{{"draft"}}, new Object[]{"Order"});
        Tab(Map map) {
            setMapaControler(map);
            table.setRowSelectionInterval(0, 0);
            table.setSize(200, 100);
            doConfigTableColumns(table);
        }
        void select(Local hex) { showMapTag(hex); }
        @Override public JTable getMainLista() { return table; }
    }

    @Test void hiddenTabRefreshRemembersItsHexWithoutStealingTheActiveSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var hexes = persistence.local.WorldManager.getInstance().getLocais().values().stream().limit(2).toList();
            Map map = new Map(); Tab active = new Tab(map), hidden = new Tab(map);
            JTabbedPane tabs = new JTabbedPane(); tabs.addTab("active", active); tabs.addTab("hidden", hidden);
            active.select(hexes.get(0)); hidden.select(hexes.get(1));
            assertSame(hexes.get(0), map.getLocal());
            tabs.setSelectedComponent(hidden); hidden.reassertMapTag();
            assertSame(hexes.get(1), map.getLocal());
            assertEquals("draft", hidden.table.getValueAt(0, 0));
        });
    }

    @Test void clickingTheAlreadySelectedRowRestoresItsHexWithoutReselectingOrRebuilding() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var hexes = persistence.local.WorldManager.getInstance().getLocais().values().stream().limit(2).toList();
            Map map = new Map(); Tab tab = new Tab(map); tab.select(hexes.get(0));
            var model = tab.table.getModel(); var changes = new java.util.concurrent.atomic.AtomicInteger();
            tab.table.getSelectionModel().addListSelectionListener(e -> changes.incrementAndGet());
            map.printTag(hexes.get(1));
            MouseEvent click = new MouseEvent(tab.table, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1);
            for (var listener : tab.table.getMouseListeners()) listener.mouseClicked(click);
            assertSame(hexes.get(0), map.getLocal());
            assertEquals(0, changes.get()); assertSame(model, tab.table.getModel());
            assertEquals("draft", tab.table.getValueAt(0, 0));
        });
    }

    @Test void clearingATabSelectionClearsTheSharedHexAndDoesNotHighlightAnUnknownCell() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Map map = new Map(); Tab tab = new Tab(map);
            tab.select(persistence.local.WorldManager.getInstance().getLocais().values().iterator().next());
            tab.doTagHide(); assertNull(map.getLocal());
            var renderer = new gui.services.LocalTableCellRenderer(map, tab.table);
            var cell = renderer.getTableCellRendererComponent(tab.table, null, false, false, 0, 0);
            assertEquals(tab.table.getBackground(), cell.getBackground());
        });
    }
}
