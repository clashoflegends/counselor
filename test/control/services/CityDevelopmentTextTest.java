package control.services;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityDevelopmentTextTest {
    @Test void explanationNamesBothTargetsAndTheActualBlockerWithoutPromisingSuccess() {
        var fixture = new CityDevelopmentTest.Fixture(); fixture.cap();
        fixture.city("1010", 3); fixture.city("1310", 5);
        String explanation = CityDevelopmentText.describe(fixture.run(false), fixture.hexes.get("1010"));
        assertTrue(explanation.contains(CityDevelopmentText.text("CITYDEV.BURGH")));
        assertTrue(explanation.contains(CityDevelopmentText.text("CITYDEV.METROPOLIS")));
        assertTrue(explanation.contains("City 1310"));
        assertTrue(explanation.contains(CityDevelopmentText.text("CITYDEV.CAVEAT")));
        assertFalse(explanation.contains("CITYDEV."), "every runtime key resolves");
    }

    @Test void inactiveViewDoesNotAddPlanningTextAndTooltipEscapesNames() {
        var fixture = new CityDevelopmentTest.Fixture();
        assertEquals("", CityDevelopmentText.describe(null, fixture.hexes.get("1010")));
        assertEquals("", CityDevelopmentText.describe(fixture.run(false), null));
        String html = CityDevelopmentText.html("<City & name>\nsecond line");
        assertTrue(html.contains("&lt;City &amp; name&gt;<br>second line"));
    }

    @Test void missingHistoricalNamesUseTheHexWithoutPrintingNull() {
        var fixture = new CityDevelopmentTest.Fixture();
        fixture.city("1010", 3).setNome(null); fixture.nation.setNome(null);
        String explanation = CityDevelopmentText.describe(fixture.run(false), fixture.hexes.get("1010"));
        assertTrue(explanation.contains("1010"));
        assertFalse(explanation.contains("null"));
    }
}
