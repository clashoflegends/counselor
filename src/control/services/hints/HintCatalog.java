package control.services.hints;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Offline learning catalogue. IDs are persistent; wording belongs in localized resources. */
public final class HintCatalog {
    public enum Category { GETTING_STARTED, MAP, MOVEMENT, ORDERS, REVIEW, STARTUP, REPORTS, WEBSITE }
    public enum Destination {
        NONE, MAP, NATIONS, REVIEW, FIND, RECENT, HISTORY;
        public boolean available(HintContext context) {
            return switch (this) {
                case NONE -> false;
                case MAP, NATIONS, REVIEW, FIND -> context.loaded();
                case RECENT, HISTORY -> true;
            };
        }
    }
    public enum Applies {
        GENERAL, GAME, ARMY, NAVY, PROXIMITY, CUSTOM_PACKAGES, SHARED_ORDERS;
        public boolean matches(HintContext context) {
            return switch (this) {
                case GENERAL -> true;
                case GAME -> context.loaded();
                case ARMY -> context.loaded() && context.armies();
                case NAVY -> context.loaded() && context.navies();
                case PROXIMITY -> context.loaded() && context.proximity();
                case CUSTOM_PACKAGES -> context.loaded() && context.customPackages();
                case SHARED_ORDERS -> context.loaded() && context.sharedOrders();
            };
        }
    }
    public record Tip(String id, Category category, Applies applies, Destination destination, int introducedIn) {
        public String textKey() { return id + ".text"; }
        public String detailKey() { return id + ".detail"; }
    }
    private static Tip tip(String id, Category category, Applies applies, Destination destination) {
        return new Tip(id, category, applies, destination, 951);
    }
    private static Tip tip(String id, Category category, Applies applies, Destination destination, int introducedIn) {
        return new Tip(id, category, applies, destination, introducedIn);
    }
    private static final List<Tip> TIPS = List.of(
        tip("army.remove-last", Category.MOVEMENT, Applies.ARMY, Destination.NONE),
        tip("army.clear-route", Category.MOVEMENT, Applies.ARMY, Destination.NONE),
        tip("army.destination", Category.MOVEMENT, Applies.ARMY, Destination.NONE),
        tip("army.costs", Category.MOVEMENT, Applies.ARMY, Destination.NONE),
        tip("map.range", Category.MAP, Applies.GENERAL, Destination.MAP),
        tip("city.potential", Category.MAP, Applies.PROXIMITY, Destination.MAP),
        tip("city.colors", Category.MAP, Applies.PROXIMITY, Destination.MAP),
        tip("city.towns", Category.MAP, Applies.PROXIMITY, Destination.MAP),
        tip("city.sna-preview", Category.STARTUP, Applies.CUSTOM_PACKAGES, Destination.MAP),
        tip("nation.shared-packages", Category.STARTUP, Applies.CUSTOM_PACKAGES, Destination.NATIONS),
        tip("orders.shared-readonly", Category.ORDERS, Applies.SHARED_ORDERS, Destination.NONE),
        tip("review.advisory", Category.REVIEW, Applies.GENERAL, Destination.REVIEW),
        tip("review.equipment", Category.REVIEW, Applies.GENERAL, Destination.REVIEW),
        tip("navy.capacity", Category.REVIEW, Applies.NAVY, Destination.REVIEW),
        tip("orders.save-submit", Category.ORDERS, Applies.GENERAL, Destination.NONE),
        tip("basics.find", Category.GETTING_STARTED, Applies.GAME, Destination.FIND),
        tip("basics.feedback", Category.GETTING_STARTED, Applies.GENERAL, Destination.HISTORY),
        tip("basics.recent", Category.GETTING_STARTED, Applies.GENERAL, Destination.RECENT),
        tip("city.blocker", Category.MAP, Applies.PROXIMITY, Destination.MAP),
        tip("map.layers", Category.MAP, Applies.GENERAL, Destination.MAP),
        tip("character.skills-powers", Category.GETTING_STARTED, Applies.GAME, Destination.NONE, 953),
        tip("reports.pdf-appearance", Category.REPORTS, Applies.GENERAL, Destination.NONE, 953),
        tip("reports.corrections", Category.REPORTS, Applies.GAME, Destination.NATIONS, 953),
        tip("website.chronicles", Category.WEBSITE, Applies.GENERAL, Destination.NONE, 953),
        tip("website.auto-start", Category.WEBSITE, Applies.GENERAL, Destination.NONE, 953),
        tip("website.extensions", Category.WEBSITE, Applies.GENERAL, Destination.NONE, 953),
        tip("website.surrender", Category.WEBSITE, Applies.GENERAL, Destination.NONE, 953)
    );
    private static final Set<String> IDS = TIPS.stream().map(Tip::id).collect(Collectors.toUnmodifiableSet());
    private HintCatalog() { }
    public static List<Tip> all() { return TIPS; }
    public static Set<String> ids() { return IDS; }
    public static List<Tip> available(HintContext context, Category category) {
        return TIPS.stream().filter(t -> t.applies().matches(context))
                .filter(t -> category == null || t.category() == category).toList();
    }
}
