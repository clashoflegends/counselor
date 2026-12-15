package gui.subtabs;

import control.services.inspection.Inspection;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubTabSkillsPowersTest {
    @Test void untouchedRowsUseTheirOwnDefaultsAndManualChoicesSurviveSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SubTabSkillsPowers panel = new SubTabSkillsPowers();
            panel.showInspection(inspection("Vanilla", false));
            JButton toggle = toggle(panel, "commander");
            assertEquals(false, toggle.getClientProperty("inspection.expanded"));
            panel.showInspection(inspection("Boosted", true));
            toggle = toggle(panel, "commander");
            assertEquals(true, toggle.getClientProperty("inspection.expanded"));
            toggle.doClick();
            panel.showInspection(inspection("Another boosted character", true));
            assertEquals(false, toggle(panel, "commander").getClientProperty("inspection.expanded"));
            assertDoesNotThrow(() -> panel.showInspection(null));
        });
    }

    private Inspection inspection(String name, boolean boosted) {
        var sources = List.of(Inspection.Entry.leaf("commander.natural", "Natural", "40"));
        var row = new Inspection.Entry("commander", "Commander", boosted ? "60" : "40", "", sources, boosted);
        return new Inspection(name, "Nation", "", List.of(row));
    }

    private JButton toggle(Container parent, String key) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && key.equals(button.getName())) return button;
            if (child instanceof Container container) {
                JButton found = toggle(container, key);
                if (found != null) return found;
            }
        }
        return null;
    }
}
