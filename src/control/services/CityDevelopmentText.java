package control.services;

import model.Local;
import persistenceCommons.SettingsManager;

/** One explanation for hover and hex information, including the assumptions behind a marker. */
public final class CityDevelopmentText {
    private CityDevelopmentText() { }
    public static String text(String key) {
        return SettingsManager.getInstance().getBundleManager().getString(key);
    }
    public static String describe(CityDevelopment.Coverage coverage, Local hex) {
        if (coverage == null || coverage.at(hex) == null) return "";
        var entry = coverage.at(hex);
        StringBuilder out = new StringBuilder(text("CITYDEV.TITLE")).append(" — ").append(coordinates(hex));
        if (hex.getCidade() != null) {
            String name = hex.getCidade().getNome();
            if (name != null && !name.isBlank()) out.append('\n').append(name);
            if (hex.getCidade().getNacao() != null) {
                String owner = hex.getCidade().getNacao().getNome();
                if (owner != null && !owner.isBlank()) out.append(name == null || name.isBlank() ? "\n" : " / ").append(owner);
            }
        }
        out.append('\n').append(text("CITYDEV.REL." + entry.relation()));
        if (entry.relation() == CityDevelopment.Relation.EMPTY) out.append('\n').append(profile(coverage));
        if (!coverage.proximity()) out.append('\n').append(text("CITYDEV.NOCAP"));
        if (entry.projected()) out.append('\n').append(text("CITYDEV.PROJECTED")).append(' ').append(entry.size());
        if (entry.potential() == 3) out.append('\n').append(text("CITYDEV.SMALL"));
        out.append('\n').append(target("CITYDEV.BURGH", entry.burgh()));
        out.append('\n').append(target("CITYDEV.METROPOLIS", entry.metropolis()));
        if (coverage.preview()) out.append('\n').append(text("CITYDEV.PREVIEW.ASSUMPTION"));
        for (String notice : coverage.notices()) out.append('\n').append(text(notice));
        return out.append('\n').append(text("CITYDEV.CAVEAT")).toString();
    }
    public static String profile(CityDevelopment.Coverage coverage) {
        return text("CITYDEV.PROFILE") + ": " + (coverage.planningNation() == null
                ? text("CITYDEV.ORDINARY") : coverage.planningNation());
    }
    private static String target(String name, CityDevelopment.Target target) {
        String result = text(name) + ": " + text("CITYDEV.STATUS." + target.status());
        Local blocker = target.blocker();
        if (blocker != null) {
            String city = blocker.getCidade() == null ? "" : blocker.getCidade().getNome();
            result += " — " + (city == null ? "" : city + " ") + "(" + coordinates(blocker) + ")";
        }
        return result;
    }
    private static String coordinates(Local hex) {
        return hex.getCoordenadas() == null || hex.getCoordenadas().isBlank() ? hex.getCodigo() : hex.getCoordenadas();
    }
    public static String html(String value) {
        return "<html><body style='width:350px'>" + value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\n", "<br>") + "</body></html>";
    }
}
