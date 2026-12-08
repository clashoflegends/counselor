package control.services.hints;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import persistenceCommons.SettingsManager;

/** Local preferences and bounded ID sets. Offered in loading is deliberately distinct from learned. */
public final class HintHistory {
    public static final String SHOW_ON_LOAD = "hints.showOnLoad";
    private static final String SEEN = "hints.seen";
    private static final String OFFERED = "hints.offered";
    private static final String SUPPRESSED = "hints.suppressed";
    private static final String LAST = "hints.lastOffered";
    public interface Store {
        String get(String key, String fallback);
        void put(String key, String value);
    }
    private final Store store;
    private final RandomGenerator random;
    public HintHistory(Store store, RandomGenerator random) {
        this.store = store; this.random = random;
    }
    public static HintHistory local() {
        var settings = SettingsManager.getInstance();
        RandomGenerator generator;
        try {
            generator = RandomGenerator.getDefault();
        } catch (IllegalArgumentException unavailableProvider) {
            // Installer runtimes can omit optional RNG providers; Random is always in java.base.
            generator = new java.util.Random();
        }
        return new HintHistory(new Store() {
            @Override public String get(String key, String fallback) { return settings.getConfig(key, fallback); }
            @Override public void put(String key, String value) {
                settings.setConfig(key, value); settings.doConfigSave(key);
            }
        }, generator);
    }
    public boolean showOnLoad() { return !"0".equals(store.get(SHOW_ON_LOAD, "1")); }
    public void setShowOnLoad(boolean value) { store.put(SHOW_ON_LOAD, value ? "1" : "0"); }
    public boolean suppressed(String id) { return ids(SUPPRESSED).contains(id); }
    public void suppress(String id, boolean value) {
        if (!HintCatalog.ids().contains(id)) return;
        var values = ids(SUPPRESSED);
        if (value) values.add(id); else values.remove(id);
        save(SUPPRESSED, values);
    }
    public void markSeen(String id) {
        if (!HintCatalog.ids().contains(id)) return;
        var values = ids(SEEN); values.add(id); save(SEEN, values);
    }
    public boolean seen(String id) { return ids(SEEN).contains(id); }

    /** Reservation only: a missing root/splash or failed paint must not advance rotation. */
    public HintCatalog.Tip chooseAutomatic(HintContext context) {
        if (!showOnLoad()) return null;
        var candidates = HintCatalog.available(context, null).stream().filter(t -> !suppressed(t.id())).toList();
        if (candidates.isEmpty()) return null;
        var offered = ids(OFFERED);
        var remaining = candidates.stream().filter(t -> !offered.contains(t.id())).toList();
        if (remaining.isEmpty()) remaining = candidates;
        String last = store.get(LAST, "");
        var withoutLast = remaining.stream().filter(t -> !t.id().equals(last)).toList();
        if (!withoutLast.isEmpty()) remaining = withoutLast;
        var seen = ids(SEEN);
        var unseen = remaining.stream().filter(t -> !seen.contains(t.id())).toList();
        if (!unseen.isEmpty()) remaining = unseen;
        return remaining.get(random.nextInt(remaining.size()));
    }

    /** Called only after an automatic card was actually painted. Never marks the tip learned. */
    public void recordOffered(String id, HintContext context) {
        List<String> eligible = HintCatalog.available(context, null).stream()
                .filter(t -> !suppressed(t.id())).map(HintCatalog.Tip::id).toList();
        if (!showOnLoad() || !eligible.contains(id)) return;
        var offered = ids(OFFERED);
        if (offered.containsAll(eligible)) offered.clear();
        offered.add(id);
        save(OFFERED, offered);
        store.put(LAST, id);
    }
    private LinkedHashSet<String> ids(String key) {
        var result = new LinkedHashSet<String>();
        String raw = store.get(key, "");
        if (raw == null || raw.length() > 8192) return result;
        for (String id : raw.split(",")) if (HintCatalog.ids().contains(id.trim())) result.add(id.trim());
        return result;
    }
    private void save(String key, Set<String> ids) { store.put(key, String.join(",", ids)); }
}
