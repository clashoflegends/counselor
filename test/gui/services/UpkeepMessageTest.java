package gui.services;

import control.services.TurnReview.Kind;
import java.util.Locale;
import java.util.ResourceBundle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UpkeepMessageTest {
    private static String render(Locale locale, Kind kind, String... args) {
        ResourceBundle labels = ResourceBundle.getBundle("labels", locale);
        return TurnReviewDialog.formatUpkeep(kind, args, locale,
                labels.getString("REVIEW." + kind), labels.getString("REVIEW.UPKEEP_KEEP_RATE"));
    }

    @Test void distinguishesTotalSalesFromTheBankruptcyFloor() {
        assertEquals("You need 5,257 gold from sales to avoid bankruptcy. "
                + "To keep taxes at 70%, you need 18,757 gold in total sales. "
                + "If you sell less, taxes may rise automatically and city loyalty may fall. "
                + "Planned sales could yield about 33,960 gold if demand holds.",
                render(Locale.US, Kind.UPKEEP_DEPENDENT, "5257", "33960", "false", "70", "18757"));
    }

    @Test void groupsGoldInThePlayersLocaleAndOmitsDuplicateTargets() {
        for (String language : new String[]{"en", "pt", "es", "ca", "it"}) {
            Locale locale = Locale.of(language);
            String target = language.equals("en") ? "18,757" : "18.757";
            String message = render(locale, Kind.UPKEEP_BANKRUPTCY, "18757", "0", "false", "100", "18757");
            assertTrue(message.contains(target), message);
            assertEquals(message.indexOf(target), message.lastIndexOf(target), message);
            String tax = render(locale, Kind.UPKEEP_TAX, "18757", "12345", "false", "70", "18757");
            assertTrue(tax.contains(target) && tax.contains("70%")
                    && tax.contains(language.equals("en") ? "12,345" : "12.345"), tax);
        }
    }
}
