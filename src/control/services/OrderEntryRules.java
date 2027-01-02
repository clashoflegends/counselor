package control.services;

import business.converter.ConverterFactory;
import business.facade.AcaoFacade;
import business.facade.LocalFacade;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import model.Local;
import model.Ordem;
import model.Partida;
import model.Personagem;
import model.PersonagemOrdem;

/** Read-only defaults and availability for the client order editor. */
public final class OrderEntryRules {
    public static final String DRAGON_REQUIREMENT = ";ORDR;";
    private static final AcaoFacade ACTIONS = new AcaoFacade();
    private static final LocalFacade HEXES = new LocalFacade();

    private OrderEntryRules() { }

    public static Ordem[] available(Ordem[] orders, Personagem actor, Partida game,
            boolean all, PersonagemOrdem saved) {
        List<Ordem> result = new ArrayList<>();
        Integer minimum = rogueMinimum(game);
        for (Ordem order : orders) {
            // Keep an entered order editable; filtering must never replace it with a blank selection.
            boolean existing = saved != null && saved.getOrdem() != null && order != null
                    && Objects.equals(order.getCodigo(), saved.getOrdem().getCodigo());
            if (!all && !existing && actor != null && order != null) {
                if (minimum != null && "615".equals(order.getCodigo())
                        && actor.getPericiaAgenteNatural() < minimum) continue;
                if (order.hasHabilidade(DRAGON_REQUIREMENT) && !hasAttachedDragon(actor)) continue;
            }
            result.add(order);
        }
        return result.toArray(Ordem[]::new);
    }

    public static boolean hasAttachedDragon(Personagem actor) {
        if (actor == null || actor.getLiderados() == null) return false;
        for (Personagem companion : actor.getLiderados().values()) {
            if (companion != null && companion.getLider() == actor && companion.getVida() > 0
                    && companion.hasHabilidade(";RDR;")) return true;
        }
        return false;
    }

    public static boolean recruitmentEquipment(Ordem order, String control) {
        return order != null && ("411".equals(order.getCodigo()) || "413".equals(order.getCodigo()))
                && ("Produto_Metal".equals(control) || "Produto_Armadura".equals(control));
    }

    public static String initialNumber(Ordem order, String control, String display, String id) {
        if (order == null) return display;
        String fallback = "320".equals(order.getCodigo()) && "Quantidade".equals(control) ? "999999"
                : "325".equals(order.getCodigo()) && "Percentage".equals(control) ? "100" : null;
        if (fallback == null || (display != null && !display.isBlank())) return display;
        return id != null && !id.isBlank() ? id : fallback;
    }

    private static Integer rogueMinimum(Partida game) {
        if (game == null) return null;
        try {
            int value;
            if (game.hasHabilidade(";GAR;")) value = game.getHabilidadeValor(";GAR;");
            else if (game.getCenario() != null && game.getCenario().hasHabilidade(";GAR;")) {
                value = game.getCenario().getHabilidadeValor(";GAR;");
            } else return null;
            return value < 0 ? null : value;
        } catch (NullPointerException malformedFlag) {
            return null;
        }
    }

    public static Local mapAreaOrigin(Personagem actor, Ordem selected, SortedMap<String, Local> hexes) {
        if (actor == null) return null;
        if (selected == null || !"970".equals(selected.getCodigo()) || selected.getNumero() <= 0
                || hexes == null) return actor.getLocal();
        try {
            Local projected = before(actor, selected.getNumero(), hexes,
                    Collections.newSetFromMap(new IdentityHashMap<>()));
            return projected == null ? actor.getLocal() : projected;
        } catch (NullPointerException | IndexOutOfBoundsException | IllegalArgumentException invalidMove) {
            return actor.getLocal();
        }
    }

    private static Local before(Personagem actor, int phase, SortedMap<String, Local> hexes,
            Set<Personagem> visited) {
        if (actor == null || visited.size() >= 64 || !visited.add(actor)) return null;
        List<PersonagemOrdem> moves = new ArrayList<>();
        for (PersonagemOrdem action : actor.getAcoes().values()) {
            if (action == null || action.getOrdem() == null || !ACTIONS.isMovimento(action)
                    || ACTIONS.isStationaryMovement(action)) continue;
            int number = action.getOrdem().getNumero();
            if (number <= 0 || number == phase) return null;
            if (number < phase) moves.add(action);
        }
        moves.sort(Comparator.comparingInt(action -> action.getOrdem().getNumero()));
        Local current = actor.getLocal();
        if (actor.getLider() != null) {
            int departure = moves.isEmpty() ? phase : moves.get(0).getOrdem().getNumero();
            current = before(actor.getLider(), followUntil(actor, departure), hexes, visited);
        }
        int previous = -1;
        for (PersonagemOrdem action : moves) {
            int number = action.getOrdem().getNumero();
            if (current == null || previous == number || !ACTIONS.movesTheCharacter(action)) return null;
            previous = number;
            try {
                if (action.getOrdem().getParametroIde(0).contains("Direcao_Ex")) {
                    // Use the projected starting hex, without changing the live character's location.
                    for (String direction : ConverterFactory.armyPathToList(action.getParametrosId().get(0))) {
                        current = hexes.get(HEXES.getIdentificacaoVizinho(current, direction));
                        if (current == null) return null;
                    }
                } else {
                    current = ACTIONS.getLocalDestination(actor, action, hexes);
                }
            } catch (NullPointerException | IndexOutOfBoundsException | IllegalArgumentException invalidMove) {
                return null;
            }
        }
        return current;
    }

    /**
     * A passenger can leave before the leader moves, without issuing a movement order.
     * Keep earlier travel with the leader, then start any independent path at the split.
     * As with movement, assume the planned orders succeed.
     */
    private static int followUntil(Personagem passenger, int departure) {
        for (Personagem issuer : passenger.getLocal().getPersonagens().values()) {
            if (issuer == null || issuer.getLocal() != passenger.getLocal()
                    || issuer.getNacao() != passenger.getNacao()) continue;
            for (PersonagemOrdem action : issuer.getAcoes().values()) {
                if (action == null || action.getOrdem() == null) continue;
                Ordem order = action.getOrdem();
                int phase = order.getNumero();
                if (phase <= 0 || phase >= departure || order.getCodigo() == null) continue;
                boolean leaves = switch (order.getCodigo()) {
                    // Leave group/army or assume command of a garrison.
                    case "760", "790", "782" -> issuer == passenger;
                    // The recipient takes independent command, including a transfer to oneself.
                    case "424" -> receivesTroops(passenger, action);
                    default -> false;
                };
                if (leaves) departure = phase;
            }
        }
        return departure;
    }

    private static boolean receivesTroops(Personagem passenger, PersonagemOrdem transfer) {
        List<String> parameters = transfer.getParametrosId();
        if (parameters == null || parameters.size() < 2 || parameters.get(0) == null
                || parameters.get(1) == null || parameters.get(1).isBlank()) return false;
        String target = parameters.get(0).strip();
        return !target.isEmpty() && !"Guarnicao".equalsIgnoreCase(target)
                && target.equalsIgnoreCase(passenger.getCodigo().strip());
    }
}
