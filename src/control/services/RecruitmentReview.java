package control.services;

import baseLib.BaseModel;
import business.converter.ConverterFactory;
import business.facade.CenarioFacade;
import business.facade.LocalFacade;
import business.facade.OrdemFacade;
import business.services.RecruitmentRules;
import control.services.TurnReview.Finding;
import control.services.TurnReview.Kind;
import control.services.TurnReview.Level;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import model.Cidade;
import model.Feitico;
import model.Jogador;
import model.Local;
import model.Nacao;
import model.Partida;
import model.Personagem;
import model.PersonagemOrdem;
import model.Produto;
import model.TipoTropa;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import persistenceCommons.SysApoio;

/** A demand audit against visible stocks and explicit planned supply, never a turn simulation. */
public final class RecruitmentReview {
    private RecruitmentReview() { }
    private static final CenarioFacade SCENARIO = new CenarioFacade();
    private static final OrdemFacade ORDERS = new OrdemFacade();
    private static final Log log = LogFactory.getLog(RecruitmentReview.class);

    private static final class Budget {
        final Cidade city;
        final BaseModel actor;
        final int slot;
        final int capacity;
        long slots;
        long provision;
        BaseModel provisionActor;
        int provisionSlot;
        final long[] recruit = new long[7];
        final long[] weapons = new long[7];
        final long[] armour = new long[7];
        final Map<Integer, Long> mountRequests = new TreeMap<>();
        Budget(Cidade city, BaseModel actor, int slot) {
            this.city = city;
            this.actor = actor;
            this.slot = slot;
            capacity = RecruitmentRules.citySlots(city.getTamanho(),
                    city.getRaca() == city.getNacao().getRaca(), city.getNacao());
        }
    }

    /** Findings hold actor identities for navigation; all arithmetic uses separate local ledgers. */
    public static List<Finding> compute(Collection<BaseModel> actors, Jogador observer, Partida game) {
        List<Finding> out = new ArrayList<>();
        Map<Cidade, Budget> cities = new LinkedHashMap<>();
        Map<Nacao, Long> gold = new IdentityHashMap<>();
        Map<Nacao, BaseModel> representatives = new IdentityHashMap<>();
        if (actors == null) return out;
        Map<Cidade, Map<Integer, Long>> mounts = conjuredMounts(actors, observer);
        for (BaseModel actor : actors) {
            try {
                if (actor == null) throw new IllegalArgumentException();
                if (!ORDERS.isAtivo(observer, actor)) continue;
                for (Map.Entry<Integer, PersonagemOrdem> entry : actor.getAcoes().entrySet()) {
                    PersonagemOrdem order = entry.getValue();
                    if (order == null || order.getOrdem() == null) continue;
                    String code = order.getOrdem().getCodigo();
                    if (!"411".equals(code) && !"413".equals(code) && !"401".equals(code)) continue;
                    try {
                        if (game == null || game.getCenario() == null) throw new IllegalArgumentException();
                        Nacao nation = actor.getNacao();
                        if (nation == null) throw new IllegalArgumentException();
                        boolean muster = "401".equals(code);
                        TipoTropa troop = troop(game, parameter(order, muster ? 0 : 1));
                        if (troop == null) throw new IllegalArgumentException();
                        if (muster) {
                            Set<Cidade> visited = Collections.newSetFromMap(new IdentityHashMap<>());
                            for (Cidade city : nation.getCidades()) {
                                if (!visited.add(city)) continue;
                                if (canMusterAt(nation, city)) {
                                    audit(out, cities, gold, representatives, actor, entry.getKey(), order,
                                            city, nation, troop, game, true);
                                }
                            }
                        } else {
                            Local local = actor instanceof Cidade ? ((Cidade) actor).getLocal()
                                    : actor instanceof Personagem ? ((Personagem) actor).getLocal() : null;
                            if (local == null || local.getCidade() == null) throw new IllegalArgumentException();
                            audit(out, cities, gold, representatives, actor, entry.getKey(), order,
                                    local.getCidade(), nation, troop, game, false);
                        }
                    } catch (RuntimeException ex) {
                        skippedInput();
                    }
                }
            } catch (RuntimeException ex) {
                skippedInput();
            }
        }
        for (Budget b : cities.values()) {
            try {
                finish(out, b, game, mounts.getOrDefault(b.city, Map.of()));
            } catch (RuntimeException ex) {
                skippedInput();
            }
        }
        for (Map.Entry<Nacao, Long> e : gold.entrySet()) {
            if (e.getValue() > e.getKey().getMoney()) {
                add(out, Level.WARN, Kind.RECRUIT_GOLD, representatives.get(e.getKey()), -1,
                        Long.toString(e.getValue()), Integer.toString(e.getKey().getMoney()));
            }
        }
        return out;
    }

    private static void audit(List<Finding> out, Map<Cidade, Budget> cities, Map<Nacao, Long> gold,
            Map<Nacao, BaseModel> representatives, BaseModel actor, int slot, PersonagemOrdem order,
            Cidade city, Nacao nation, TipoTropa troop, Partida game, boolean muster) {
        // Allied/hidden city stores are not an owned-city budget and must not be invented.
        if (city.getNacao() != nation || city.getRaca() == null || nation.getRaca() == null) {
            throw new IllegalArgumentException();
        }
        if (!SCENARIO.isTropaRecruitable(game.getCenario(), city.getRaca(), nation.getRaca(), troop, city)) {
            add(out, Level.WARN, Kind.RECRUIT_ELIGIBILITY, actor, slot, city.getNome(), troop.getNome());
            // Food may still be transferred to an existing army after recruitment fails.
            if (!muster && SCENARIO.hasResourceManagement(game.getCenario())) {
                Budget b = cities.computeIfAbsent(city, c -> new Budget(c, actor, slot));
                provision(b, actor, slot, number(order, 4));
            }
            return;
        }
        Budget b = cities.computeIfAbsent(city, c -> new Budget(c, actor, slot));
        float factor = troop.getFactorRecruits(game.isNewRules());
        if (!(factor > 0) || b.capacity < 0) throw new IllegalArgumentException();
        int limit = muster ? b.capacity : Math.min(b.capacity, RecruitmentRules.orderSlots(b.capacity, game, nation));
        int maximum = Math.max(0, (int) (limit / factor));
        int requested = muster ? 0 : number(order, 0);
        int quantity = requested <= 0 ? maximum : Math.min(requested, maximum);
        if (requested > maximum) {
            add(out, Level.WARN, Kind.RECRUIT_LIMIT, actor, slot, Integer.toString(requested),
                    Integer.toString(maximum), city.getNome());
        }
        // Preserve ordinary truncation vs Muster's rounding. These are slot units, not troop counts.
        long slots = muster ? Math.round(quantity * factor) : (int) (quantity * factor);
        boolean resources = SCENARIO.hasResourceManagement(game.getCenario());
        if (!resources && (muster || "413".equals(order.getOrdem().getCodigo()))) {
            throw new IllegalArgumentException(); // distinct nonstandard adapters, never assume free equipment
        }
        long[] bill = new long[7];
        int weapon = 0;
        int armour = 0;
        int provision = 0;
        if (resources) {
            if (city.getLocal() == null || city.getLocal().getTerreno() == null) throw new IllegalArgumentException();
            RecruitmentRules.Materials materials = RecruitmentRules.materials(troop, nation, game.isNewRules(),
                    city.isCapital() && game.getCenario().hasHabilidade(";SNC;"),
                    city.getTamanho() >= 4, city.getLocal().getTerreno().isDeserto(),
                    nation.hasHabilidadeNacao("0017"), nation.hasHabilidadeNacao("0018"));
            bill = materials.demand(quantity);
            // Muster automatically takes up to the available food. It is not a player food request.
            if (!muster) {
                weapon = ConverterFactory.produtoToInt(parameter(order, 2));
                armour = ConverterFactory.produtoToInt(parameter(order, 3));
                provision = Math.max(0, number(order, 4));
            }
            if (troop.getFactorWeapon(game.isNewRules()) < 0 || troop.getFactorArmor(game.isNewRules()) < 0)
                throw new IllegalArgumentException();
            for (long amount : bill) if (amount < 0) throw new IllegalArgumentException();
        }
        long cost = muster ? 0 : (long) quantity * troop.getRecruitCostMoney();
        if (!muster && nation.hasHabilidade(";NDH;")) cost = cost * (100 - nation.getHabilidadeValor(";NDH;")) / 100;
        if (cost < 0) throw new IllegalArgumentException();
        // Commit a complete quote atomically, so malformed input cannot leave a half-reserved order.
        b.slots += slots;
        provision(b, actor, slot, provision);
        for (int i = 0; i < 7; i++) b.recruit[i] += bill[i];
        if (bill[6] > 0) b.mountRequests.merge(orderNumber(order), bill[6], Long::sum);
        if (weapon > 0) b.weapons[weapon - 1] += (long) quantity * troop.getFactorWeapon(game.isNewRules());
        if (armour > 0) b.armour[armour - 1] += (long) quantity * troop.getFactorArmor(game.isNewRules());
        if (!muster) {
            gold.merge(nation, cost, Long::sum);
            representatives.putIfAbsent(nation, actor);
        }
    }

    private static void finish(List<Finding> out, Budget b, Partida game, Map<Integer, Long> mounts) {
        if (b.slots > b.capacity) add(out, Level.WARN, Kind.RECRUIT_CAPACITY, b.actor, b.slot,
                b.city.getNome(), Long.toString(b.slots), Integer.toString(b.capacity));
        if (!SCENARIO.hasResourceManagement(game.getCenario())) return;
        for (int i = 0; i < 7; i++) {
            Produto product = product(game, i);
            long need = b.recruit[i] + b.weapons[i] + b.armour[i] + (i == 4 ? b.provision : 0);
            if (need == 0) continue;
            if (product == null || !b.city.getEstoques().containsKey(product)
                    || b.city.getEstoques().get(product) == null) {
                continue;
            }
            int stock = b.city.getEstoque(product);
            if (i == 6 && !mounts.isEmpty()) {
                mountShortage(out, b, product, stock, mounts);
            } else if (b.recruit[i] > stock) add(out, Level.WARN, Kind.RECRUIT_MATERIAL, b.actor, b.slot,
                    b.city.getNome(), product.getNome(), Long.toString(b.recruit[i]), Integer.toString(stock));
            long afterRecruit = Math.max(0, stock - b.recruit[i]);
            if (b.weapons[i] + b.armour[i] > afterRecruit) {
                add(out, Level.INFO, Kind.RECRUIT_EQUIPMENT, b.actor, b.slot,
                        b.city.getNome(), product.getNome(), Long.toString(b.weapons[i]),
                        Long.toString(b.armour[i]), Long.toString(afterRecruit));
            }
            if (i == 4 && b.provision > afterRecruit) add(out, Level.WARN, Kind.RECRUIT_PROVISION,
                    b.provisionActor, b.provisionSlot, b.city.getNome(),
                    Long.toString(b.provision), Long.toString(afterRecruit));
        }
    }

    private static void mountShortage(List<Finding> out, Budget b, Produto product, int stock,
            Map<Integer, Long> mounts) {
        long available = stock;
        long shortfall = 0;
        long supplied = 0;
        var pending = mounts.entrySet().iterator();
        Map.Entry<Integer, Long> next = pending.hasNext() ? pending.next() : null;
        for (Map.Entry<Integer, Long> request : b.mountRequests.entrySet()) {
            // Equal or unknown execution numbers cannot supply this recruitment.
            while (next != null && next.getKey() < request.getKey()) {
                available += next.getValue();
                supplied += next.getValue();
                next = pending.hasNext() ? pending.next() : null;
            }
            shortfall += Math.max(0, request.getValue() - available);
            available = Math.max(0, available - request.getValue());
        }
        if (shortfall == 0) return;
        if (supplied == 0) {
            add(out, Level.WARN, Kind.RECRUIT_MATERIAL, b.actor, b.slot,
                    b.city.getNome(), product.getNome(), Long.toString(b.recruit[6]), Integer.toString(stock));
        } else {
            add(out, Level.WARN, Kind.RECRUIT_MOUNTS_PLANNED, b.actor, b.slot,
                    b.city.getNome(), Long.toString(b.recruit[6]), Integer.toString(stock),
                    Long.toString(supplied), Long.toString(shortfall));
        }
    }

    /** Count entered spells once, at their city, using the visible wizard skill. */
    private static Map<Cidade, Map<Integer, Long>> conjuredMounts(Collection<BaseModel> actors, Jogador observer) {
        Map<Cidade, Map<Integer, Long>> supplies = new IdentityHashMap<>();
        Set<BaseModel> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BaseModel actor : actors) {
            try {
                if (!(actor instanceof Personagem wizard) || !visited.add(actor)
                        || !ORDERS.isAtivo(observer, wizard) || !wizard.isMago()) continue;
                Local local = wizard.getLocal();
                Cidade city = local == null ? null : local.getCidade();
                if (city == null || city.getTamanho() <= 0 || city.getNacao() != wizard.getNacao()) continue;
                Set<String> spells = new HashSet<>();
                for (PersonagemOrdem order : wizard.getAcoes().values()) {
                    try {
                        if (order == null || order.getOrdem() == null) continue;
                        String code = order.getOrdem().getCodigo();
                        int number = orderNumber(order);
                        if (number <= 0 || spells.contains(code)) continue;
                        long quantity;
                        if ("332".equals(code)) {
                            long skill = wizard.getPericiaMago();
                            if (wizard.getNacao().hasHabilidade(";PSC;")
                                    && new LocalFacade().getDistanciaToCapital(wizard.getNacao(), local) <= 5) {
                                skill += wizard.getNacao().getHabilidadeValor(";PSC;");
                            }
                            quantity = Math.max(0, skill) * 10;
                        } else if ("330".equals(code) && "508".equals(parameter(order, 0))) {
                            // Older scenarios cast spell 508 through the generic conjuration order.
                            var known = wizard.getFeiticos().get(508);
                            if (known == null || known.getHabilidade() <= 0) continue;
                            Feitico spell = known.getFeitico();
                            long maximum = (long) wizard.getPericiaMagoNatural() * spell.getValor();
                            int requested = number(order, 1);
                            quantity = requested <= 0 ? maximum : Math.min(requested, maximum);
                        } else continue;
                        if (quantity <= 0) continue;
                        spells.add(code);
                        supplies.computeIfAbsent(city, c -> new TreeMap<>()).merge(number, quantity, Long::sum);
                    } catch (RuntimeException ex) {
                        skippedInput();
                    }
                }
            } catch (RuntimeException ex) {
                skippedInput();
            }
        }
        return supplies;
    }

    private static int orderNumber(PersonagemOrdem order) {
        if (order.getOrdem().getNumero() > 0) return order.getOrdem().getNumero();
        try {
            int value = Integer.parseInt(order.getOrdem().getCodigo());
            return value > 0 ? value : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    static boolean canMusterAt(Nacao nation, Cidade city) {
        if (city == null || city.getNacao() != nation || city.isSitiado()) return false;
        int minimum = nation.hasHabilidade(";PMT;") ? Math.min(4, nation.getHabilidadeValor(";PMT;"))
                : nation.hasHabilidadeNacao("0048") ? Math.min(4, nation.getHabilidadeNacaoValor("0048")) : 4;
        return city.getTamanho() >= minimum;
    }

    static TipoTropa troop(Partida game, String code) {
        // Lists may be indexed by names. Resolve the object's stable code rather than the map key.
        for (TipoTropa troop : game.getCenario().getTipoTropas().values()) {
            if (code.equalsIgnoreCase(troop.getCodigo())) return troop;
        }
        return null; // do not pretend the runtime's fallback type was explicitly requested
    }

    private static Produto product(Partida game, int index) {
        for (Produto product : game.getCenario().getProdutos().values()) {
            if (ConverterFactory.estoqueToInt(product.getCodigo()) == index) return product;
        }
        return null;
    }

    private static String parameter(PersonagemOrdem order, int index) {
        String value = order.getParametrosId().get(index);
        if (value == null) throw new IllegalArgumentException();
        return value;
    }

    private static int number(PersonagemOrdem order, int index) {
        // Same valid defaults and numeric normalization as execution: blank quantity = maximum,
        // blank food = none. Do not reinterpret a valid saved blank as an invalid order.
        List<String> values = order.getParametrosId();
        return SysApoio.parseInt(index < values.size() ? values.get(index) : "");
    }

    private static void provision(Budget budget, BaseModel actor, int slot, int requested) {
        if (requested <= 0) return;
        if (budget.provisionActor == null) {
            budget.provisionActor = actor;
            budget.provisionSlot = slot;
        }
        budget.provision += requested;
    }

    private static void skippedInput() {
        // Review reports concrete findings only. Unsupported data is diagnostic, not player homework.
        // Omit actor names, parameter values and exception text from diagnostics.
        log.debug("Recruitment review skipped unsupported input");
    }

    private static void add(List<Finding> out, Level level, Kind kind, BaseModel actor, int slot, String... args) {
        out.add(new Finding(level, kind, actor, slot, args));
    }
}
