package control.services.hints;

/** A capability snapshot, without references to a game, actor, hex or order draft. */
public record HintContext(boolean loaded, boolean armies, boolean navies, boolean proximity,
        boolean customPackages, boolean sharedOrders) {
    public static HintContext empty() { return new HintContext(false, false, false, false, false, false); }
}
