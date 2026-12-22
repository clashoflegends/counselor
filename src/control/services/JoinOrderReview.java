package control.services;

import baseLib.BaseModel;
import business.facade.PersonagemFacade;
import control.services.TurnReview.Finding;
import control.services.TurnReview.Kind;
import control.services.TurnReview.Level;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import model.Exercito;
import model.Nacao;
import model.Personagem;
import model.PersonagemOrdem;

/**
 * KI-063: visible prerequisites for Move & Join; no execution, mutation or hidden-world inference.
 *
 * <p>Historical validation, 2026-12-22, games 850-907: 19,723 SIM and 2,034 PRE orders.
 * With an unambiguous living target, NPC checks flagged 54/19,710 SIM and 205/2,010 PRE;
 * known non-alliance without preceding diplomacy flagged 71 SIM and 198 PRE. Only two
 * NPC-flagged and eight diplomacy-flagged SIM rows also contained an actual join-success message.
 * SIM alone is not a join-success label: movement can succeed while the nested join fails.
 * The conservative foreign-army check flagged three SIM and one PRE, all three SIM with join
 * messages. The isolated commander check (no preceding actor action, no other nation's army
 * at the starting hex) flagged 28/19,723 SIM and 16/2,034 PRE; 27 SIM contained join messages.
 * These are full-database proxy measurements, not EGF replays or the client's false-positive rate.
 * Those nonzero historical overlaps make the two command snapshots INFORMATIONAL, describing
 * current restrictions without promising an execution outcome; preceding changes suppress them. Generic command
 * flags and an unguarded starting-army check are unsafe: the latter flags 2,771 SIM orders.
 * No historical CPH+ASD or successful Hide Self examples occurred in the resolved cohort;
 * hiding is covered by source-parity regressions and conditional planned-order wording.
 */
final class JoinOrderReview {
    private static final PersonagemFacade CHARACTERS = new PersonagemFacade();

    private JoinOrderReview() { }

    /** True when a specific conflict replaces the less useful destination-mismatch finding. */
    static boolean add(List<Finding> out, Personagem actor, Personagem target, int slot,
            PersonagemOrdem join, Collection<BaseModel> actors, Collection<Personagem> world) {
        List<BaseModel> visible = visible(actors, world, actor, target);
        if (commands(actor) && !commandMayChange(actor, join, visible, world)) {
            out.add(new Finding(Level.INFO, Kind.JOIN_COMMANDS, actor, slot, actor.getNome()));
            return true;
        }
        // An unresolved editable ident can belong to an ally whose file has not been loaded.
        if (target == null) return false;
        Kind blocked = null;
        if (CHARACTERS.isNpc(target)) {
            blocked = Kind.JOIN_NPC;
        } else if (target.hasHabilidade(";CPH;") && join.getOrdem().hasHabilidade(";ASD;")) {
            blocked = Kind.JOIN_HIDDEN;
        } else if (actor.getNacao() != null && target.getNacao() != null
                && actor.getNacao() != target.getNacao()) {
            if (commands(target) && !commandMayChange(target, join, visible, world)) {
                blocked = Kind.JOIN_FOREIGN_ARMY;
            } else if ((knownNonAlly(actor.getNacao(), target.getNacao())
                    || knownNonAlly(target.getNacao(), actor.getNacao()))
                    && !diplomacyMayChange(actor.getNacao(), target.getNacao(), join, visible)) {
                blocked = Kind.JOIN_DIPLOMACY;
            }
        }
        if (blocked != null) {
            out.add(new Finding(blocked == Kind.JOIN_FOREIGN_ARMY ? Level.INFO : Level.WARN,
                    blocked, actor, slot, actor.getNome(), target.getNome()));
            return true;
        }
        for (BaseModel source : visible) {
            for (PersonagemOrdem order : source.getAcoes().values()) {
                if (earlier(order, join, false) && hides(source, order, target, world)) {
                    out.add(new Finding(Level.WARN, Kind.JOIN_HIDE_PLANNED, actor, slot,
                            actor.getNome(), target.getNome(), source.getNome()));
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean commands(Personagem character) {
        return character.getExercito() != null && character.getExercito().getComandante() == character;
    }

    private static boolean commandMayChange(Personagem character, PersonagemOrdem join,
            List<BaseModel> visible, Collection<Personagem> world) {
        // Combat and group processing also change command. Do not predict their outcomes from a
        // short whitelist of transfers: an earlier actor order makes this snapshot check uncertain.
        if (character.getLocal() != null) {
            for (Exercito army : character.getLocal().getExercitos().values()) {
                if (army.getNacao() != null && army.getNacao() != character.getNacao()) return true;
            }
        }
        for (BaseModel source : visible) {
            for (PersonagemOrdem order : source.getAcoes().values()) {
                if (!earlier(order, join, true)) continue;
                if (source == character) return true;
                if ("132".equals(code(order)) && hides(source, order, character, world)) return true;
            }
        }
        return false;
    }

    private static boolean knownNonAlly(Nacao nation, Nacao target) {
        Integer relation = nation.getRelacionamentos().get(target);
        return relation != null && relation < 2;
    }

    private static boolean diplomacyMayChange(Nacao first, Nacao second, PersonagemOrdem join,
            List<BaseModel> visible) {
        for (BaseModel source : visible) {
            Nacao nation = source instanceof Nacao ? (Nacao) source : source.getNacao();
            if (nation != first && nation != second) continue;
            Nacao other = nation == first ? second : first;
            for (PersonagemOrdem order : source.getAcoes().values()) {
                if (!"188".equals(code(order)) || !earlier(order, join, true)) continue;
                String target = parameter(order);
                if (target == null || other.getCodigo() == null
                        || sameNationCode(target, other.getCodigo())) return true;
            }
        }
        return false;
    }

    private static boolean hides(BaseModel source, PersonagemOrdem order, Personagem target,
            Collection<Personagem> world) {
        if (!(source instanceof Personagem caster) || caster.getVida() <= 0 || caster.isRefem()) return false;
        if ("131".equals(code(order))) return caster == target;
        if (!"130".equals(code(order)) && !"132".equals(code(order))) return false;
        if (caster.getLocal() == null || target.getLocal() == null
                || caster.getLocal().getCodigo() == null
                || !Objects.equals(caster.getLocal().getCodigo(), target.getLocal().getCodigo())) return false;
        return caster != target && TurnReview.byIdent(parameter(order), caster, world) == target;
    }

    private static boolean sameNationCode(String entered, String code) {
        if (entered.trim().equalsIgnoreCase(code)) return true;
        try {
            return Integer.parseInt(entered.trim()) == Integer.parseInt(code);
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private static String parameter(PersonagemOrdem order) {
        return order.getParametrosId() == null || order.getParametrosId().isEmpty()
                ? null : order.getParametrosId().get(0);
    }

    private static String code(PersonagemOrdem order) {
        return order == null || order.getOrdem() == null ? "" : order.getOrdem().getCodigo();
    }

    private static boolean earlier(PersonagemOrdem order, PersonagemOrdem join, boolean allowUnknown) {
        if (order == null || order == join || order.getOrdem() == null) return false;
        int number = order.getOrdem().getNumero();
        int joinNumber = join.getOrdem().getNumero();
        if (number <= 0 || joinNumber <= 0) return allowUnknown;
        // Ties cannot justify a warning, but may prevent us proving a snapshot-based failure.
        return allowUnknown ? number <= joinNumber : number < joinNumber;
    }

    private static List<BaseModel> visible(Collection<BaseModel> actors, Collection<Personagem> world,
            Personagem actor, Personagem target) {
        Set<BaseModel> found = Collections.newSetFromMap(new IdentityHashMap<>());
        List<BaseModel> result = new ArrayList<>();
        java.util.function.Consumer<BaseModel> add = entry -> {
            if (entry != null && found.add(entry)) result.add(entry);
        };
        if (actors != null) actors.forEach(add);
        if (world != null) world.forEach(add);
        add.accept(actor);
        add.accept(actor.getNacao());
        if (target != null) {
            add.accept(target);
            add.accept(target.getNacao());
        }
        return result;
    }
}
