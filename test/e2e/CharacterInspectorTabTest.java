package e2e;

import control.MapaControler;
import gui.subtabs.SubTabSkillsPowers;
import gui.tabs.TabPersonagensGui;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import model.Local;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class CharacterInspectorTabTest {
    @Test void tabFollowsSortedSelectionWithoutTakingFocusFromActionOrKeepingStaleDetails() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        var world = TestWorld.load();
        var previousMap = world.getMapaControler();
        Set<Window> before = new HashSet<>(Arrays.asList(Window.getWindows()));
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    MapaControler map = new MapaControler(new JPanel()) {
                        @Override public void printTag(Local hex) { }
                        @Override public void remMovementTag() { }
                    };
                    world.setMapaControler(map);
                    new gui.MainMapaGui();
                    TabPersonagensGui tab = new TabPersonagensGui("Characters", "", map);
                    JTabbedPane tabs = (JTabbedPane) field(tab, "detalhesPersonagem");
                    SubTabSkillsPowers inspector = (SubTabSkillsPowers) field(tab, "stSkillsPowers");
                    assertEquals(0, tabs.getSelectedIndex(), "Action remains the default");
                    assertEquals(2, tabs.indexOfComponent(inspector));
                    assertTrue(hasLabel(inspector, tab.getPersonagem().getNome()));
                    tabs.setSelectedComponent(inspector);
                    var table = tab.getMainLista();
                    assertTrue(table.getRowCount() > 1);
                    table.getRowSorter().toggleSortOrder(0);
                    table.setRowSelectionInterval(1, 1);
                    assertSame(inspector, tabs.getSelectedComponent());
                    assertTrue(hasLabel(inspector, tab.getPersonagem().getNome()));
                    String previousName = tab.getPersonagem().getNome();
                    table.clearSelection();
                    assertFalse(hasLabel(inspector, previousName), "empty selection must clear the previous PC");
                } catch (Exception e) { throw new AssertionError(e); }
            });
        } finally {
            world.setMapaControler(previousMap);
            SwingUtilities.invokeAndWait(() -> {
                for (Window window : Window.getWindows()) if (!before.contains(window)) window.dispose();
            });
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static boolean hasLabel(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label && text.equals(label.getText())) return true;
            if (child instanceof Container container && hasLabel(container, text)) return true;
        }
        return false;
    }
}
