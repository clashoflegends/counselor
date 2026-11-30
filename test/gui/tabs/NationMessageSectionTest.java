package gui.tabs;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NationMessageSectionTest {
    @Test void headingAndMessageOrderArePreservedIncludingMultilineDetail() {
        assertEquals("\n\nResults\n\nA\n\nB\ndetail",
                TabNacoesGui.formatMessageSection("Results", List.of("A", "B\ndetail")));
    }

    @Test void emptySectionDoesNotPrintHeading() {
        assertEquals("", TabNacoesGui.formatMessageSection("News", List.of()));
    }
}
