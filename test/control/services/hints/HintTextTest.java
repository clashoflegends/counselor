package control.services.hints;

import gui.services.HintText;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HintTextTest {
    @Test void everyTopicHasNonblankSentenceAndExplanationInEverySupportedLanguage() {
        for (String language : new String[]{"en", "pt", "es", "it", "ca"}) {
            for (var category : HintCatalog.Category.values()) {
                assertFalse(HintText.text("category." + category, Locale.forLanguageTag(language)).isBlank());
            }
            for (var tip : HintCatalog.all()) {
                assertFalse(HintText.text(tip.textKey(), Locale.forLanguageTag(language)).isBlank());
                assertFalse(HintText.text(tip.detailKey(), Locale.forLanguageTag(language)).isBlank());
            }
        }
    }
    @Test void unsupportedLanguageUsesEnglishEvenWhenTheSystemLocaleIsDifferent() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("pt"));
            assertEquals("Did you know?", HintText.text("title", Locale.forLanguageTag("xx")));
        } finally { Locale.setDefault(previous); }
    }
    @Test void newResourceBundlesDecodeUtf8AccentsCorrectly() {
        assertEquals("Você sabia?", HintText.text("title", Locale.forLanguageTag("pt")));
        assertEquals("¿Sabías que...?", HintText.text("title", Locale.forLanguageTag("es")));
        assertEquals("Novità", HintText.text("whatsNew", Locale.forLanguageTag("it")));
        assertEquals("Revisió", HintText.text("category.REVIEW", Locale.forLanguageTag("ca")));
    }
    @Test void eachLocaleHasTheFullExplicitKeySetWithoutDuplicateKeys() throws Exception {
        Set<String> expected = keys("");
        for (String suffix : new String[]{"_pt", "_es", "_it", "_ca"}) assertEquals(expected, keys(suffix), suffix);
    }
    private Set<String> keys(String suffix) throws Exception {
        String resource = "/gui/services/hints" + suffix + ".properties";
        try (var stream = getClass().getResourceAsStream(resource)) {
            assertNotNull(stream, resource);
            String raw = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            Set<String> keys = new TreeSet<>();
            for (String line : raw.lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                assertTrue(keys.add(line.substring(0, line.indexOf('='))), "duplicate in " + resource);
            }
            return keys;
        }
    }
}
