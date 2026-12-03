package control.services.hints;

import java.util.HashMap;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HintBrowserModelTest {
    @Test void nextPreviousSuppressionAndContextRefreshNeverConsumeAutomaticRounds() {
        var data = new HashMap<String, String>();
        var history = new HintHistory(new HintHistory.Store() {
            public String get(String key, String fallback) { return data.getOrDefault(key, fallback); }
            public void put(String key, String value) { data.put(key, value); }
        }, new Random(1));
        HintCatalog.all().forEach(t -> history.suppress(t.id(), true));
        var browser = new HintBrowserModel(history);
        String first = browser.current().id();
        browser.next(); browser.previous();
        assertEquals(first, browser.current().id()); assertTrue(history.seen(first));
        browser.suppress(false); assertFalse(browser.suppressed());
        assertFalse(data.containsKey("hints.offered")); assertFalse(data.containsKey("hints.lastOffered"));
        browser.category(HintCatalog.Category.STARTUP);
        assertNull(browser.current()); assertEquals(0, browser.count());
        browser.next(); browser.previous(); browser.suppress(true); // empty is harmless
        browser.refresh(new HintContext(true, false, false, false, true, false));
        assertNotNull(browser.current()); assertEquals(2, browser.count());
        browser.refresh(HintContext.empty());
        assertNull(browser.current(), "a previously selected game's tip must not survive its applicability");
    }
}
