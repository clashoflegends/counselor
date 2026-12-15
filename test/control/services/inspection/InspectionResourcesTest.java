package control.services.inspection;

import java.util.Locale;
import java.util.ResourceBundle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InspectionResourcesTest {
    @Test void supportedLanguagesContainTheWholeInspectorVocabulary() {
        String base = "control.services.inspection.inspector";
        ResourceBundle english = ResourceBundle.getBundle(base, Locale.ENGLISH);
        for (String language : new String[]{"pt", "es", "ca", "it"}) {
            var translated = ResourceBundle.getBundle(base, Locale.forLanguageTag(language));
            assertEquals(language, translated.getLocale().getLanguage());
            for (String key : english.keySet()) {
                assertFalse(translated.getString(key).isBlank(), language + " " + key);
                assertFalse(translated.getString(key).contains("�"));
            }
            assertDoesNotThrow(() -> new InspectionText(Locale.forLanguageTag(language)).get("bodyguards.detail", 20));
        }
    }
}
