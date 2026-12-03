package gui.services;

import control.services.hints.HintContext;
import control.services.hints.HintHistory;
import control.support.DispatchManager;
import gui.MainResultWindowGui;
import gui.accessories.DidYouKnowDialog;
import gui.accessories.MainSettingsGui;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class DidYouKnowWindowTest {
    private static Object field(Object owner, String name) throws Exception {
        Field f = owner.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(owner);
    }
    private static JButton button(Object owner, String name) throws Exception { return (JButton) field(owner, name); }
    private static JCheckBox check(Object owner, String name) throws Exception { return (JCheckBox) field(owner, name); }
    private static JComboBox<?> categories(Object owner) throws Exception { return (JComboBox<?>) field(owner, "categoryCombo"); }

    @Test void allTranslationsAreModelessAndNoDesignerPlaceholderSurvives() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            var settings = SettingsManager.getInstance(); String previous = settings.getConfig("language", "en");
            try {
                for (String language : List.of("en", "pt", "es", "it", "ca")) {
                    settings.setConfig("language", language);
                    var owner = new JFrame();
                    var dialog = new DidYouKnowDialog(owner, false, HintContext::empty, destination -> { });
                    try {
                        assertFalse(dialog.isModal()); assertSame(owner, dialog.getOwner()); assertFalse(dialog.isVisible());
                        assertEquals(HintText.text("title"), dialog.getTitle());
                        assertEquals(HintText.text("next"), button(dialog, "nextButton").getText());
                        assertEquals(HintText.text("showOnLoad"), check(dialog, "showLoadingHintsCheckBox").getText());
                        assertEquals(HintText.text("category.ALL"), categories(dialog).getItemAt(0));
                        assertFalse(((JTextArea) field(dialog, "hintText")).getText().isBlank());
                        assertFalse(((JTextArea) field(dialog, "detailsText")).getText().isBlank());
                        assertTrue(dialog.getWidth() < 1366); assertTrue(dialog.getHeight() < 768);
                    } finally { dialog.dispose(); owner.dispose(); }
                }
            } catch (Exception ex) { throw new AssertionError(ex); }
            finally { settings.setConfig("language", previous); }
        });
    }

    @Test void browsingSuppressionContextChangesAndSettingsRollbackStaySynchronized() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            var settings = SettingsManager.getInstance();
            var saved = new HashMap<String, String>();
            for (String key : List.of(HintHistory.SHOW_ON_LOAD, "hints.suppressed", "hints.seen", "hints.offered", "hints.lastOffered"))
                saved.put(key, settings.getConfig(key, null));
            DidYouKnowDialog dialog = null;
            try {
                settings.setConfig(HintHistory.SHOW_ON_LOAD, "1"); settings.setConfig("hints.suppressed", "");
                var context = new AtomicReference<>(new HintContext(true, true, true, true, true, true));
                var navigations = new AtomicInteger();
                dialog = new DidYouKnowDialog((java.awt.Window) null, false, context::get, destination -> navigations.incrementAndGet());
                var form = new MainSettingsGui(null);
                var loading = check(dialog, "showLoadingHintsCheckBox");
                var settingLoading = check(form, "jCheckBox1");
                assertEquals(HintText.text("showOnLoad"), settingLoading.getText());
                settingLoading.doClick();
                assertFalse(loading.isSelected()); assertFalse(settingLoading.isSelected());
                form.cancelEdits();
                assertTrue(loading.isSelected()); assertTrue(settingLoading.isSelected());
                settingLoading.doClick(); // settings draft = off
                loading.doClick();        // explicit browser edit = on
                form.cancelEdits();        // must preserve intervening browser choice
                assertTrue(loading.isSelected()); assertTrue(settingLoading.isSelected());

                settingLoading.doClick(); // Settings off, browser explicitly on then off again
                loading.doClick(); loading.doClick(); form.cancelEdits();
                assertFalse(loading.isSelected()); assertFalse(settingLoading.isSelected(),
                        "same-value external edits still supersede Settings rollback ownership");

                String offered = settings.getConfig("hints.offered", "");
                String first = ((JTextArea) field(dialog, "hintText")).getText();
                check(dialog, "suppressHintCheckBox").doClick();
                assertTrue(check(dialog, "suppressHintCheckBox").isSelected());
                button(dialog, "nextButton").doClick(); button(dialog, "previousButton").doClick();
                assertEquals(first, ((JTextArea) field(dialog, "hintText")).getText());
                assertTrue(check(dialog, "suppressHintCheckBox").isSelected());
                check(dialog, "suppressHintCheckBox").doClick();
                assertFalse(check(dialog, "suppressHintCheckBox").isSelected());
                assertEquals(offered, settings.getConfig("hints.offered", ""), "manual browsing must not consume loading rotation");

                categories(dialog).setSelectedIndex(6); // startup packages
                assertTrue(button(dialog, "nextButton").isEnabled());
                button(dialog, "nextButton").doClick(); // nation package topic has useful tab navigation
                assertTrue(button(dialog, "showMeButton").isVisible());
                context.set(HintContext.empty());
                button(dialog, "showMeButton").doClick();
                assertEquals(0, navigations.get(), "stale context must never navigate");
                assertFalse(button(dialog, "nextButton").isEnabled());
                context.set(new HintContext(true, false, false, false, true, false));
                DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.ACTIONS_RELOAD, "orders loaded");
                assertTrue(button(dialog, "nextButton").isEnabled());
                button(dialog, "nextButton").doClick(); // nation package topic
                button(dialog, "showMeButton").doClick();
                assertEquals(1, navigations.get());
            } catch (Exception ex) { throw new AssertionError(ex); }
            finally {
                if (dialog != null) dialog.dispose();
                for (var entry : saved.entrySet()) {
                    if (entry.getValue() == null) settings.removeConfig(entry.getKey()); else settings.setConfig(entry.getKey(), entry.getValue());
                    settings.doConfigSave(entry.getKey());
                }
                HintUiEvents.preferencesChanged();
            }
        });
    }

    @Test void unavailableContextCannotBreakTheBrowserOrAdvertiseGameNavigation() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            var dialog = new DidYouKnowDialog((java.awt.Window) null, false,
                    () -> { throw new IllegalStateException("No game snapshot"); }, destination -> fail("stale navigation"));
            try {
                assertFalse(button(dialog, "showMeButton").isEnabled());
                dialog.refreshContext();
            } catch (Exception ex) { throw new AssertionError(ex); }
            finally { dialog.dispose(); }
        });
    }

    @Test void helpBeforeGameReusesSeparateOwnedWindowsAndWhatsNewIsOffline() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            JFrame owner = new JFrame(); DidYouKnowDialog hints = null, news = null;
            try {
                var main = new MainResultWindowGui(null); owner.setContentPane(main);
                assertTrue(button(main, "jbAbout").isEnabled());
                assertEquals(HintText.text("title"), ((JMenuItem) field(main, "didYouKnowMenuItem")).getText());
                var prepare = MainResultWindowGui.class.getDeclaredMethod("prepareLearningHints", boolean.class); prepare.setAccessible(true);
                hints = (DidYouKnowDialog) prepare.invoke(main, false);
                assertSame(hints, prepare.invoke(main, false)); assertSame(owner, hints.getOwner());
                news = (DidYouKnowDialog) prepare.invoke(main, true);
                assertNotSame(hints, news); assertSame(owner, news.getOwner()); assertFalse(news.isModal());
                assertEquals(HintText.text("whatsNew"), news.getTitle());
                assertTrue(((JTextArea) field(news, "detailsText")).getText().contains("What's New in Counselor"));
                assertFalse(check(news, "showLoadingHintsCheckBox").isVisible());
                assertFalse(button(news, "nextButton").isVisible());
                hints.dispose(); assertNotSame(hints, prepare.invoke(main, false));
                ((DidYouKnowDialog) field(main, "hintsDialog")).dispose();
            } catch (Exception ex) { throw new AssertionError(ex); }
            finally { if (hints != null) hints.dispose(); if (news != null) news.dispose(); owner.dispose(); }
        });
    }
}
