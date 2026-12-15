package control.services.hints;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HintHistoryTest {
    private final Map<String, String> data = new HashMap<>();
    private HintHistory history() {
        return new HintHistory(new HintHistory.Store() {
            public String get(String key, String fallback) { return data.getOrDefault(key, fallback); }
            public void put(String key, String value) { data.put(key, value); }
        }, new Random(42));
    }
    @Test void beforeLoadingOnlyGeneralTipsAreOfferedAndNoReservationConsumesHistory() {
        var history = history();
        for (int i = 0; i < 20; i++) {
            var tip = history.chooseAutomatic(HintContext.empty());
            assertEquals(HintCatalog.Applies.GENERAL, tip.applies());
        }
        assertTrue(data.isEmpty(), "choosing without confirmed paint must not persist anything");
    }
    @Test void everyEligibleTipIsOfferedBeforeRepeatingEvenWhenSomeWereManuallySeen() {
        var history = history(); var context = HintContext.empty();
        var available = HintCatalog.available(context, null);
        history.markSeen(available.getFirst().id());
        var round = new HashSet<String>();
        for (int i = 0; i < available.size(); i++) {
            var tip = history.chooseAutomatic(context);
            assertTrue(round.add(tip.id()), "no starvation or repeated fast-load hints within a round");
            history.recordOffered(tip.id(), context);
        }
        String last = data.get("hints.lastOffered");
        var next = history.chooseAutomatic(context);
        assertNotEquals(last, next.id(), "avoid immediate repeat across rounds");
        assertEquals(available.size(), round.size());
    }
    @Test void offeredDoesNotMeanLearnedAndPreferencesSurviveNewHistoryInstance() {
        var history = history(); var context = HintContext.empty();
        var tip = history.chooseAutomatic(context); history.recordOffered(tip.id(), context);
        assertFalse(history.seen(tip.id()));
        history.suppress(tip.id(), true); history.setShowOnLoad(false);
        var reloaded = history();
        assertTrue(reloaded.suppressed(tip.id())); assertFalse(reloaded.showOnLoad());
        assertNull(reloaded.chooseAutomatic(context));
        reloaded.setShowOnLoad(true); reloaded.suppress(tip.id(), false);
        assertFalse(history.suppressed(tip.id()), "views read current preferences, not cached copies");
    }
    @Test void allSuppressedStillAllowsManualBrowsingAndCanBeReversed() {
        var history = history();
        HintCatalog.all().forEach(t -> history.suppress(t.id(), true));
        assertNull(history.chooseAutomatic(HintContext.empty()));
        assertEquals(27, HintCatalog.all().size());
        assertFalse(HintCatalog.available(HintContext.empty(), null).isEmpty());
        var tip = HintCatalog.available(HintContext.empty(), null).getFirst();
        history.suppress(tip.id(), false);
        assertEquals(tip, history.chooseAutomatic(HintContext.empty()));
        history.recordOffered(tip.id(), HintContext.empty());
        assertEquals(tip, history.chooseAutomatic(HintContext.empty()), "one eligible tip is safe");
    }
    @Test void capabilitiesCannotLeakThroughAnUnloadedSnapshot() {
        var context = new HintContext(false, true, true, true, true, true);
        assertTrue(HintCatalog.available(context, null).stream().allMatch(t -> t.applies() == HintCatalog.Applies.GENERAL));
        var game = new HintContext(true, true, false, false, false, false);
        assertFalse(HintCatalog.available(game, null).stream().anyMatch(t -> t.applies() == HintCatalog.Applies.NAVY
                || t.applies() == HintCatalog.Applies.CUSTOM_PACKAGES || t.applies() == HintCatalog.Applies.PROXIMITY));
        assertFalse(HintCatalog.Destination.MAP.available(HintContext.empty()));
        assertTrue(HintCatalog.Destination.HISTORY.available(HintContext.empty()));
        assertTrue(HintCatalog.Destination.MAP.available(game));
    }
    @Test void malformedRemovedAndOversizedHistoryIsIgnoredWithoutBlockingLoading() {
        data.put("hints.offered", "removed,unknown,,,army.remove-last");
        data.put("hints.suppressed", "x".repeat(9000));
        assertNotNull(history().chooseAutomatic(HintContext.empty()));
        history().markSeen("removed");
        assertFalse(data.containsKey("hints.seen"));
        assertEquals(HintCatalog.all().size(), HintCatalog.ids().size(), "IDs are unique");
    }
    @Test void newTopicsEnterRotationWithoutResettingExistingPreferences() {
        String oldIds = String.join(",", HintCatalog.all().stream()
                .filter(t -> t.introducedIn() == 951).map(HintCatalog.Tip::id).toList());
        data.put("hints.seen", oldIds);
        data.put("hints.offered", oldIds);
        data.put("hints.suppressed", "map.layers");
        var history = history();
        var context = HintContext.empty();
        var newTopics = HintCatalog.available(context, null).stream()
                .filter(t -> t.introducedIn() > 951).toList();
        assertFalse(newTopics.isEmpty());
        var offered = new HashSet<String>();
        for (int i = 0; i < newTopics.size(); i++) {
            var tip = history.chooseAutomatic(context);
            assertTrue(newTopics.contains(tip));
            assertTrue(offered.add(tip.id()));
            history.recordOffered(tip.id(), context);
        }
        assertTrue(history.suppressed("map.layers"));
        assertEquals(oldIds, data.get("hints.seen"));
        assertTrue(HintCatalog.available(context, HintCatalog.Category.WEBSITE).size() > 0);
        assertFalse(HintCatalog.available(context, null).stream()
                .anyMatch(t -> t.id().equals("character.skills-powers")));
    }
}
