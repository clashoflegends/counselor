package gui.services;

import java.util.Locale;
import java.util.ResourceBundle;
import persistenceCommons.SettingsManager;

/** Counselor-owned UTF-8 resources; unsupported languages fall back to English, not the OS locale. */
public final class HintText {
    private static final String BASE = "gui.services.hints";
    private HintText() { }
    public static String text(String key) {
        return text(key, Locale.forLanguageTag(SettingsManager.getInstance().getConfig("language", "en")));
    }
    public static String text(String key, Locale locale) {
        return ResourceBundle.getBundle(BASE, locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)).getString(key);
    }
}
