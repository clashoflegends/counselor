package control.services;

import business.facade.CidadeFacade;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import model.Cidade;
import model.Jogador;
import model.Local;
import model.Nacao;
import model.Partida;

/** Read-only, individual-location potential, not a prediction of an Improve order's success. */
public final class CityDevelopment {
    public enum Status { ALREADY, NO_KNOWN_BLOCKER, BLOCKED }
    public enum Relation { OWN, ALLY, ENEMY, NEUTRAL, UNKNOWN, EMPTY }
    public record Target(Status status, Local blocker) {
        public boolean possible() {
            return status == Status.ALREADY || status == Status.NO_KNOWN_BLOCKER;
        }
    }
    public record Entry(Local local, int size, boolean projected, Relation relation,
            Target burgh, Target metropolis) {
        public int potential() {
            return metropolis.possible() ? 5 : burgh.possible() ? 4 : size > 0 && size < 3 ? 3 : 0;
        }
    }
    public record Coverage(Map<String, Entry> entries, boolean proximity, boolean preview,
            List<String> notices, String planningNation) {
        public Coverage(Map<String, Entry> entries, boolean proximity, boolean preview, List<String> notices) {
            this(entries, proximity, preview, notices, null);
        }
        public Coverage {
            entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
            notices = List.copyOf(notices);
        }
        public Entry at(Local hex) { return hex == null ? null : entries.get(hex.getCodigo()); }
    }

    private static final CidadeFacade CITIES = new CidadeFacade();
    private static final Nacao ORDINARY = new Nacao();
    private static Coverage current;

    private CityDevelopment() { }
    public static Coverage getCurrent() { return current; }
    public static void setCurrent(Coverage value) { current = value; }

    public static boolean hasProximity(Partida game) {
        return game != null && (game.hasHabilidade(";SCC;")
                || game.getCenario() != null && game.getCenario().hasHabilidade(";SCC;"));
    }

    public static Coverage compute(Partida game, SortedMap<String, Local> locals, Jogador observer,
            Nacao planningNation, boolean preview) {
        if (locals == null || game == null) return new Coverage(Map.of(), false, preview, List.of());
        if (planningNation != null && (observer == null || !observer.isNacao(planningNation))) {
            planningNation = null; // never use stripped foreign powers as a planning profile
        }
        var projection = preview ? CityDevelopmentProjection.build(game, locals, observer)
                : new CityDevelopmentProjection.Projection(Map.of(), List.of());
        SortedMap<String, Local> projected = new TreeMap<>(locals);
        // Only the changed hexes need copies. A candidate overrides getters rather than using
        // Cidade.setNacao/setLocal, which would mutate the live nation's city list or the live hex.
        projection.sizes().forEach((code, size) -> {
            Local original = locals.get(code);
            try {
                Local copy = original.clone();
                Cidade city = original.getCidade();
                copy.setCidade(new Candidate(copy, city.getNacao(), size, city.isCapital()));
                projected.put(code, copy);
            } catch (CloneNotSupportedException ex) {
                throw new IllegalStateException("Cannot detach planning hex", ex);
            }
        });
        Map<String, Entry> entries = new LinkedHashMap<>();
        boolean proximity = hasProximity(game);
        for (Local original : locals.values()) {
            if (!isDevelopmentLocation(original)) continue;
            Local hex = projected.get(original.getCodigo());
            Cidade city = hex.getCidade();
            int size = city == null ? 0 : city.getTamanho();
            Nacao owner = city == null ? planningNation : city.getNacao();
            // Visible cities and explicitly known powers are facts. Missing foreign flags
            // mean no known exemption, not an uncertain growth result.
            Nacao rulesNation = owner == null ? ORDINARY : owner;
            boolean capital = city != null && city.isCapital();
            Target burgh = target(hex, size, 4, capital, rulesNation, proximity, projected);
            Target metropolis = target(hex, size, 5, capital, rulesNation, proximity, projected);
            // A future metropolis still has to pass through burgh first. Explicit SNA upgrades
            // have already changed size above, so their bypass is reflected without guessing.
            if (size < 4 && burgh.blocker() != null && metropolis.blocker() == null) {
                metropolis = new Target(burgh.status(), burgh.blocker());
            }
            entries.put(original.getCodigo(), new Entry(original, size,
                    projection.sizes().containsKey(original.getCodigo()),
                    city == null ? Relation.EMPTY : relation(owner, observer), burgh, metropolis));
        }
        return new Coverage(entries, proximity, preview, projection.notices(), planningNation == null ? null : planningNation.getNome());
    }

    private static Target target(Local hex, int size, int target, boolean capital, Nacao nation,
            boolean proximity, SortedMap<String, Local> locals) {
        if (size >= target) return new Target(Status.ALREADY, null);
        if (!proximity) return new Target(Status.NO_KNOWN_BLOCKER, null);
        Local blocker = CITIES.isCheckCitySizeCapToUpgrade(
                new Candidate(hex, nation, target - 1, capital), locals);
        Status status = blocker == null ? Status.NO_KNOWN_BLOCKER : Status.BLOCKED;
        return new Target(status, blocker);
    }

    /** Only offer planning profiles that change empty-hex potential in the selected snapshot. */
    public static List<Nacao> planningNations(Partida game, SortedMap<String, Local> locals,
            Jogador observer, boolean preview) {
        if (observer == null || !hasProximity(game)) return List.of();
        Coverage baseline = null;
        java.util.ArrayList<Nacao> result = new java.util.ArrayList<>();
        for (Nacao nation : observer.getNacoes().values()) {
            if (!nation.hasHabilidade(";PIC;") && !nation.hasHabilidade(";PKW;")) continue;
            if (baseline == null) baseline = compute(game, locals, observer, null, preview);
            Coverage candidate = compute(game, locals, observer, nation, preview);
            for (Entry entry : baseline.entries().values()) {
                if (entry.relation() == Relation.EMPTY && entry.potential()
                        != candidate.entries().get(entry.local().getCodigo()).potential()) {
                    result.add(nation);
                    break;
                }
            }
        }
        return List.copyOf(result);
    }

    public static boolean isDevelopmentLocation(Local hex) {
        if (hex == null) return false;
        // Existing ports/settlements can occupy shore or coastal terrain. Their growth is
        // still meaningful; only EMPTY water must be excluded from hypothetical sites.
        if (hex.getCidade() != null && hex.getCidade().getTamanho() > 0) return true;
        if (hex.getTerreno() == null || hex.getTerreno().isAgua()) return false;
        String code = hex.getTerreno().getCodigo();
        return code != null && List.of("P", "F", "H", "M", "S", "D", "W", "L").contains(code);
    }

    public static Relation relation(Nacao nation, Jogador observer) {
        if (nation == null || observer == null) return Relation.UNKNOWN;
        if (observer.isNacao(nation)) return Relation.OWN;
        boolean ally = false, neutral = false;
        for (Nacao own : observer.getNacoes().values()) {
            Integer value = own.getRelacionamentos().get(nation);
            if (value == null) continue;
            if (value < 0) return Relation.ENEMY; // one known hostility takes precedence
            ally |= value >= 2;
            neutral = true;
        }
        return ally ? Relation.ALLY : neutral ? Relation.NEUTRAL : Relation.UNKNOWN;
    }

    private static final class Candidate extends Cidade {
        private final Local hex;
        private final Nacao owner;
        private final int size;
        private final boolean capital;
        private final String name;
        Candidate(Local hex, Nacao owner, int size, boolean capital) {
            this.hex = hex; this.owner = owner; this.size = size; this.capital = capital;
            this.name = hex.getCidade() == null ? hex.getCodigo() : hex.getCidade().getNome();
        }
        @Override public String getNome() { return name; }
        @Override public Local getLocal() { return hex; }
        @Override public Nacao getNacao() { return owner; }
        @Override public int getTamanho() { return size; }
        @Override public boolean isCapital() { return capital; }
    }
}
