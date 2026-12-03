package control.services.hints;

import java.util.List;

/** Manual navigation is deterministic and never consumes the automatic loading rotation. */
public final class HintBrowserModel {
    private final HintHistory history;
    private HintCatalog.Category category;
    private HintContext context = HintContext.empty();
    private List<HintCatalog.Tip> tips = List.of();
    private String currentId;
    public HintBrowserModel(HintHistory history) { this.history = history; refresh(context); }
    public HintCatalog.Tip current() {
        return tips.stream().filter(t -> t.id().equals(currentId)).findFirst().orElse(null);
    }
    public int count() { return tips.size(); }
    public void category(HintCatalog.Category value) { category = value; refresh(context); }
    public void refresh(HintContext value) {
        context = value;
        tips = HintCatalog.available(context, category); // suppressed IDs remain browsable and reversible
        if (current() == null) currentId = tips.isEmpty() ? null : tips.getFirst().id();
    }
    public void next() {
        if (current() == null) return;
        history.markSeen(currentId);
        move(1);
    }
    public void previous() { move(-1); }
    private void move(int step) {
        var tip = current();
        if (tip == null) return;
        int index = Math.floorMod(tips.indexOf(tip) + step, tips.size());
        currentId = tips.get(index).id();
    }
    public boolean suppressed() { return currentId != null && history.suppressed(currentId); }
    public void suppress(boolean value) { if (currentId != null) history.suppress(currentId, value); }
}
