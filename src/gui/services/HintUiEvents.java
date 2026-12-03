package gui.services;

import control.support.ControlBase;
import control.support.DispatchManager;
import javax.swing.SwingUtilities;

/** Weak dispatch subscriptions; each view retains its own receiver. */
public final class HintUiEvents {
    private HintUiEvents() { }
    public static ControlBase listen(Runnable refresh, boolean orders) {
        return listen(refresh, null, orders);
    }
    public static ControlBase listen(Runnable refresh, Runnable externallyCommitted, boolean orders) {
        return new ControlBase() {
            {
                registerDispatchManagerForMsg(DispatchManager.HINT_PREFERENCES_CHANGED);
                if (externallyCommitted != null) registerDispatchManagerForMsg(DispatchManager.HINT_LOADING_PREFERENCE_COMMITTED);
                if (orders) registerDispatchManagerForMsg(DispatchManager.ACTIONS_RELOAD);
            }
            private void update(int message) {
                Runnable action = () -> {
                    if (message == DispatchManager.HINT_LOADING_PREFERENCE_COMMITTED && externallyCommitted != null)
                        externallyCommitted.run();
                    refresh.run();
                };
                if (SwingUtilities.isEventDispatchThread()) action.run();
                else SwingUtilities.invokeLater(action);
            }
            @Override public void receiveDispatch(int message) { update(message); }
            @Override public void receiveDispatch(int message, String text) { update(message); }
        };
    }
    public static void preferencesChanged() {
        DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.HINT_PREFERENCES_CHANGED);
    }
    public static void loadingPreferenceCommitted() {
        DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.HINT_LOADING_PREFERENCE_COMMITTED);
        preferencesChanged();
    }
}
