package control.services;

import business.facade.OrdemFacade;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import model.Habilidade;
import model.Jogador;
import model.Local;
import model.Partida;

/** Explicit PCU choices only. Random/fallback selections remain unresolved, never guessed. */
public final class CityDevelopmentProjection {
    public record Projection(Map<String, Integer> sizes, List<String> notices) {
        public Projection { sizes = Map.copyOf(sizes); notices = List.copyOf(notices); }
    }
    private CityDevelopmentProjection() { }

    public static Projection build(Partida game, SortedMap<String, Local> locals, Jogador observer) {
        Map<String, Integer> sizes = new LinkedHashMap<>();
        List<String> notices = new ArrayList<>();
        if (observer == null || game.getTurno() != 0) {
            return new Projection(sizes, List.of("CITYDEV.PREVIEW.SETUPONLY"));
        }
        OrdemFacade orders = new OrdemFacade();
        for (var nation : observer.getNacoes().values()) {
            for (var action : nation.getAcoes().values()) {
                if (action == null || action.getOrdem() == null) continue;
                List<Habilidade> powers = new ArrayList<>();
                for (Habilidade pack : action.getOrdem().getHabilidades().values()) {
                    if (pack == null) continue;
                    // Execution invokes immediate package components, not arbitrary descendants.
                    for (Habilidade power : pack.getHabilidades().values()) {
                        if (power == null) continue;
                        if (!";PCU;".equals(power.getCodigo()) && !";NSU;".equals(power.getCodigo())) continue;
                        if (business.rules.StartupPackageRules.isNewPackage(pack.getCodigo())
                                && !business.rules.StartupPackageRules.components(pack.getCodigo()).contains(power.getCodigo())) {
                            notices.add("CITYDEV.PREVIEW.UNSUPPORTED");
                        } else powers.add(power);
                    }
                }
                if (powers.isEmpty()) continue;
                if (!orders.isPacoteNacaoOk(nation, action.getOrdem(), true, game.getCenario())) {
                    notices.add("CITYDEV.PREVIEW.INELIGIBLE");
                    continue;
                }
                for (Habilidade power : powers) {
                    if (!";PCU;".equals(power.getCodigo())) {
                        notices.add("CITYDEV.PREVIEW.UNSUPPORTED");
                        continue;
                    }
                    int count = power.getValor();
                    if (count <= 0) continue;
                    List<String> parameters = action.getParametrosId();
                    if (parameters == null || parameters.size() < count) {
                        // The execution falls back to capital + random for the WHOLE selection.
                        notices.add("CITYDEV.PREVIEW.RANDOM");
                        continue;
                    }
                    for (int i = 0; i < count; i++) {
                        String code = parameters.get(i);
                        Local hex = code == null ? null : locals.get(code.trim());
                        if (hex == null || hex.getCidade() == null) {
                            notices.add("CITYDEV.PREVIEW.RANDOM");
                            continue;
                        }
                        int size = sizes.getOrDefault(hex.getCodigo(), hex.getCidade().getTamanho());
                        if (size < 5) sizes.put(hex.getCodigo(), size + 1);
                    }
                }
            }
        }
        if (sizes.isEmpty() && notices.isEmpty()) notices.add("CITYDEV.PREVIEW.NOCHANGE");
        return new Projection(sizes, notices.stream().distinct().toList());
    }

}
