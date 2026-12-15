package control.services.inspection;

import java.util.Locale;
import java.util.ResourceBundle;

/** UTF-8, client-owned strings, with an English fallback independent of the OS language. */
public final class InspectionText {
    private final Locale locale;
    private final ResourceBundle bundle;

    public InspectionText(Locale locale) {
        this.locale = locale;
        bundle = ResourceBundle.getBundle("control.services.inspection.inspector", locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }

    public String get(String key, Object... args) {
        return String.format(locale, bundle.getString(key), args);
    }
}
