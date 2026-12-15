package control.services.inspection;

import java.util.HashMap;
import java.util.Map;

/** Explicit choices override per-row defaults for this inspector's lifetime, not globally. */
public final class InspectionExpansion {
    private final Map<String, Boolean> choices = new HashMap<>();

    public boolean isExpanded(Inspection.Entry entry) {
        return choices.getOrDefault(entry.key(), entry.initiallyExpanded());
    }

    public void choose(String key, boolean expanded) {
        choices.put(key, expanded);
    }
}
