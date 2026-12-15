package control.services.inspection;

import java.util.List;

/** Read-only presentation data. Not an EGF model; other subjects may supply the same rows. */
public record Inspection(String subject, String subtitle, String notice, List<Entry> entries) {
    public Inspection {
        entries = List.copyOf(entries);
    }

    public record Entry(String key, String label, String value, String detail,
            List<Entry> children, boolean initiallyExpanded) {
        public Entry {
            children = List.copyOf(children);
        }
        public static Entry leaf(String key, String label, String value) {
            return new Entry(key, label, value, "", List.of(), false);
        }
    }
}
