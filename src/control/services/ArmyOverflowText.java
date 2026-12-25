package control.services;

import business.MapaManager;
import business.facade.ExercitoFacade;
import model.Exercito;
import model.Local;
import model.Nacao;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;

/** Describes only the armies already present in the player's loaded hex data. */
public final class ArmyOverflowText {

    private static final BundleManager LABELS = SettingsManager.getInstance().getBundleManager();
    private static final ExercitoFacade ARMIES = new ExercitoFacade();

    private ArmyOverflowText() { }

    public static String describe(Local hex) {
        int overflow = MapaManager.getArmyOverflowCount(hex);
        if (overflow == 0) return "";
        StringBuilder text = new StringBuilder();
        text.append(LABELS.getString("NACOES")).append(": ")
                .append(overflow + MapaManager.MAX_ARMY_MARKERS - 1).append('\n');
        text.append(LABELS.getString("EXERCITOS")).append(": ").append(hex.getExercitos().size());
        for (Exercito army : hex.getExercitos().values()) {
            Nacao nation = army.getNacao();
            String name = ARMIES.getNacaoNome(army);
            if (name == null || name.isBlank()) name = nation == null ? "-" : nation.getCodigo();
            if (name == null) name = "-";
            String commander = army.getComandanteNome();
            if (commander == null || commander.isBlank()) commander = army.isGarrison() ? LABELS.getString("GUARNICAO") : "-";
            text.append('\n').append(name).append(" / ").append(commander);
        }
        return text.toString();
    }

    public static String tooltip(Local hex, String cityDescription) {
        String armies = describe(hex);
        String city = cityDescription == null ? "" : cityDescription;
        String text = city.isEmpty() ? armies : armies.isEmpty() ? city : city + "\n\n" + armies;
        return text.isEmpty() ? null : CityDevelopmentText.html(text);
    }
}
