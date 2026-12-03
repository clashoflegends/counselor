package gui.services;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WhatsNewTextTest {
    @Test void changelogIsAvailableWithoutNetworkOrAWorkingDirectoryFile() {
        String text = WhatsNewText.read();
        assertTrue(text.startsWith("# What's New in Counselor"));
        assertTrue(text.contains("v2.1."));
        assertTrue(text.contains("City development"));
    }
}
