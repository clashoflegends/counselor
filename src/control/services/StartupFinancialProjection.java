package control.services;

import business.facade.CenarioFacade;
import business.facade.NacaoFacade;
import business.facade.OrdemFacade;
import business.facade.TroopKeyResolver;
import business.facade.PartidaFacade;
import business.rules.StartupPackageRules;
import java.util.*;
import model.*;

/** One calculation only. Never install the preview in the world, actor slots or order files. */
public final class StartupFinancialProjection {
    private record Selection(Habilidade pack, PersonagemOrdem action, int fee) {}
    record Entry(String name, int amount) {}

    final Nacao nation;
    final Collection<Exercito> armies;
    final List<Entry> cash = new ArrayList<>();
    private final Map<PersonagemOrdem, Integer> fees = new IdentityHashMap<>();
    private int extraSkills;
    private int addedSingleClass;
    private int highestAwardedSkill;
    private boolean multiClassApplied;
    private final Map<Cidade, Map<Produto, Integer>> extraStock = new IdentityHashMap<>();
    final List<Entry> troopUpkeep = new ArrayList<>();
    private final Map<Cidade, Cidade> cities = new IdentityHashMap<>();
    private final Map<Local, Local> locations = new IdentityHashMap<>();

    public static boolean enabled(Partida game) {
        return game != null && game.getTurno() == 0 && game.isNationPackages();
    }

    public Nacao nation() {
        return nation;
    }

    public int startupCost(PersonagemOrdem action, int regularCost) {
        return fees.getOrDefault(action, regularCost);
    }

    Cidade city(Cidade original) {
        return cities.getOrDefault(original, original);
    }

    List<Entry> recurring(int turn) {
        List<Entry> payments = new ArrayList<>();
        if (turn <= 5) payment(payments, ";NTG;", turn);
        payment(payments, ";PPG1;", -1);
        if (turn == 1) payment(payments, ";PM20;", -1);
        if (turn <= 30) for (int i = 2; i <= 6; i++) payment(payments, ";PPG" + i + ";", -1);
        return payments;
    }

    private void payment(List<Entry> payments, String code, int factor) {
        Habilidade power = nation.getHabilidades().get(code);
        if (power != null) payments.add(new Entry(power.getNome(), power.getValor() * factor));
    }

    public static StartupFinancialProjection of(Partida game, Nacao source, Collection<Exercito> all) {
        if (!enabled(game) || game.getCenario() == null || source == null || source.getAcoes().isEmpty()) {
            return new StartupFinancialProjection(source, all);
        }
        Cenario scenario = game.getCenario();
        int points = new CenarioFacade().getStartupPackagesLimit(game);
        var groups = new TreeMap<Integer, List<Selection>>();
        var rules = new OrdemFacade();
        for (PersonagemOrdem action : source.getAcoes().values()) {
            if (action == null || action.getOrdem() == null) continue;
            String code = action.getOrdem().getCodigo();
            if (code == null || !code.matches("9[01][0-9]{2}") || "9000".equals(code)
                    || "9115".equals(code) || code.compareTo("9138") > 0) continue;
            Ordem order = scenario.getOrdens().get(code);
            if (order == null || !"N".equalsIgnoreCase(order.getTipoPersonagem())
                    || order.getHabilidades().values().stream().anyMatch(p -> p == null || p.getCodigo() == null
                            || p.getHabilidades() == null || p.getHabilidades().values().stream()
                                    .anyMatch(h -> h == null || h.getCodigo() == null || h.getTipo() == null))
                    || !rules.isPacoteNacaoOk(source, order, true, scenario)) continue;
            for (Habilidade pack : order.getHabilidades().values()) {
                if (!"PACKAGE".equalsIgnoreCase(pack.getTipo()) || pack.getCost() <= 0) continue;
                groups.computeIfAbsent(order.getNumero(), k -> new ArrayList<>()).add(
                        new Selection(pack, action, order.getCusto()));
            }
        }
        if (groups.isEmpty()) return new StartupFinancialProjection(source, all);
        var preview = new StartupFinancialProjection(new Nacao(), new ArrayList<>());
        preview.copyFrom(source, all);
        for (var group : groups.values()) {
            for (Selection selection : group) preview.fees.put(selection.action, 0);
        }
        Set<String> received = new HashSet<>();
        for (var group : groups.values()) {
            Set<String> unique = new HashSet<>();
            group.removeIf(s -> !preview.eligible(s.pack, game) || received.contains(s.pack.getCodigo())
                    || StartupPackageRules.isNewPackage(s.pack.getCodigo()) && !unique.add(s.pack.getCodigo()));
            // Execution breaks equal sequence numbers randomly. Never choose an over-budget winner.
            if (group.size() > 1 && (group.stream().mapToLong(s -> s.pack.getCost()).sum() > points
                    || group.stream().mapToLong(Selection::fee).sum() > preview.nation.getMoney()
                    || group.stream().anyMatch(s -> s.pack.hasHabilidade(";PCF4;")
                            || s.pack.hasHabilidade(";PCO;") || s.pack.hasHabilidade(";PCM;")))) break;
            for (Selection selection : group) {
                Habilidade pack = selection.pack;
                if (pack.getCost() > points || selection.fee > preview.nation.getMoney()) continue;
                if (StartupPackageRules.isNewPackage(pack.getCodigo()) && !received.add(pack.getCodigo())) continue;
                // Reserve points even for unmodelled grants. Never spend leftover points by guessing a preset.
                points -= pack.getCost();
                preview.nation.setMoney(preview.nation.getMoney() - selection.fee);
                preview.fees.put(selection.action, selection.fee);
                for (Habilidade power : pack.getHabilidades().values()) {
                    if (!"NATION".equalsIgnoreCase(power.getTipo())) continue;
                    var args = selection.action.getParametrosId();
                    preview.apply(power, pack, args == null ? List.of() : args, game);
                }
            }
        }
        return preview;
    }

    private StartupFinancialProjection(Nacao source, Collection<Exercito> all) {
        this.nation = source;
        this.armies = all;
    }

    private boolean eligible(Habilidade pack, Partida game) {
        if (!StartupPackageRules.isNewPackage(pack.getCodigo())) return true;
        if (pack.hasHabilidade(";NWIN;") && new PartidaFacade().hasHabilidade(game, ";GW0;")) return false;
        if (pack.hasHabilidade(";PCI;") && nation.getPersonagens().stream().noneMatch(pc -> pc.getVida() > 0)) return false;
        return !pack.hasHabilidade(";PCF4;") || nation.getCidades().stream()
                .anyMatch(c -> c.getTamanho() == 4 && c.getFortificacao() < 5);
    }

    /** Random recipients can still have a fixed total. Never guess a promotion or a capped skill. */
    int characterUpkeep(Partida game) {
        Cenario scenario = game.getCenario();
        if (!enabled(game)) return new NacaoFacade().getCustoPersonagens(nation, scenario);
        if (scenario.hasHabilidade(";SUP;")) return 0;
        int skills = extraSkills;
        int highest = highestAwardedSkill;
        boolean eligible = true;
        for (Personagem pc : nation.getPersonagens()) {
            if (pc.getNacao() != nation) continue;
            int total = pc.getPericiaNaturalTotal();
            skills += total;
            eligible &= total > 0;
            highest = Math.max(highest, highestSkill(pc));
        }
        int limit = skillLimit(game);
        if (eligible && !nation.getPersonagens().isEmpty()) {
            for (var actor : List.of(game, scenario)) {
                for (String code : List.of(";SPB;", ";SPB5;")) {
                    int count = actor.getHabilidadeValor(code);
                    int step = count <= 3 ? 5 : 3;
                    // Each draw can hit the same PC. Only count the guaranteed increase.
                    for (int i = 1; i <= count && highest < limit; i++) {
                        int increase = Math.min(limit - highest, step * i);
                        skills += increase;
                        highest += increase;
                    }
                }
            }
        }
        int discount = Math.max(nation.getHabilidadeNacaoValor("0043"),
                Math.max(nation.getHabilidadeValor(";PUC;"), nation.getHabilidadeValor(";PUC5;")));
        int gross = skills * 20;
        return gross - gross * discount / 100;
    }

    private static int highestSkill(Personagem pc) {
        return Math.max(Math.max(pc.getPericiaComandanteNatural(), pc.getPericiaMagoNatural()),
                Math.max(pc.getPericiaAgenteNatural(), pc.getPericiaEmissarioNatural()));
    }

    private static int skillLimit(Partida game) {
        int limit = new PartidaFacade().getHabilidadeValor(game, ";GSS;");
        return limit > 0 ? limit : 100;
    }

    private void trainCharacters(Partida game) {
        // Five distinct recipients, heroes first. Price the minimum gain when recipients can hit the cap.
        int[] awards = {20, 20, 10, 10, 10};
        var recipients = nation.getPersonagens().stream()
                .sorted(Comparator.comparing(Personagem::isHero).reversed()
                        .thenComparing(Comparator.comparingInt(StartupFinancialProjection::highestSkill).reversed()))
                .limit(awards.length).toList();
        int prior = highestAwardedSkill;
        for (int i = 0; i < recipients.size(); i++) {
            int highest = Math.max(prior, highestSkill(recipients.get(i)));
            if (highest <= 0) continue;
            int gain = Math.min(awards[i], Math.max(0, skillLimit(game) - highest));
            extraSkills += gain;
            highestAwardedSkill = Math.max(highestAwardedSkill, highest + gain);
        }
    }

    private static int baseSkill(Partida game) {
        for (String key : List.of(";PB50;", ";PB40;", ";PB30;")) {
            if (game.hasHabilidade(key)) return game.getHabilidadeValor(key);
        }
        return scenarioBase(game.getCenario());
    }

    private static int scenarioBase(Cenario scenario) {
        if (scenario.hasHabilidade(";PB40;")) return scenario.getHabilidadeValor(";PB40;");
        if (scenario.hasHabilidade(";PB50;")) return scenario.getHabilidadeValor(";PB50;");
        return 30;
    }

    int stock(Cidade city, Produto product) {
        return city.getEstoque(product) + extraStock.getOrDefault(city, Map.of()).getOrDefault(product, 0);
    }

    // The resource grant runs immediately, so later packages cannot change its production basis.
    private void resources(Partida game, Habilidade power) {
        var production = new FinancialReview.Production(game);
        int gold = 0;
        for (Cidade city : nation.getCidades()) {
            if (city.getTamanho() <= 0 || city.getLocal() == null) continue;
            for (Produto product : game.getCenario().getProdutos().values()) {
                int grant = production.amount(city, product) * power.getValor();
                if (grant <= 0) continue;
                if (product.isMoney()) gold += grant;
                else extraStock.computeIfAbsent(city, k -> new IdentityHashMap<>()).merge(product, grant, Integer::sum);
            }
        }
        if (gold > 0) {
            cash.add(new Entry(power.getNome(), gold));
            nation.setMoney(nation.getMoney() + gold);
        }
    }

    private void apply(Habilidade power, Habilidade pack, List<String> args, Partida game) {
        Cenario scenario = game.getCenario();
        String code = power.getCodigo();
        int value = power.getValor();
        switch (code) {
            case ";PG10;", ";PG20;", ";PG25;", ";PG40;", ";PG50;", ";PG75;", ";PG100;", ";PG125;", ";PG200;" -> {
                cash.add(new Entry(pack.getNome(), value));
                nation.setMoney(nation.getMoney() + value);
            }
            case ";PEP;" -> resources(game, power);
            case ";PPL;" -> nation.getCidades().forEach(c -> c.setLealdade(Math.min(100, c.getLealdade() + value)));
            case ";PCN;", ";PDN;", ";PRN;", ";PWN;", ";PWN1;", ";PWN5;", ";PNP;" -> {
                extraSkills += value * (baseSkill(game) + (";PNP;".equals(code) ? 0 : 10));
                addedSingleClass += value;
            }
            case ";PMC;" -> {
                // The new class is random, but the award per single-class character is fixed.
                int recipients = addedSingleClass;
                if (!multiClassApplied) for (Personagem pc : nation.getPersonagens()) {
                    int classes = (pc.isComandante() ? 1 : 0) + (pc.isAgente() ? 1 : 0)
                            + (pc.isEmissario() ? 1 : 0) + (pc.isMago() ? 1 : 0);
                    if (classes == 1) recipients++;
                }
                extraSkills += recipients * value;
                addedSingleClass = 0;
                multiClassApplied = true;
            }
            case ";PSB;" -> trainCharacters(game);
            case ";PEH;", ";PEH1;", ";PEHC;" -> {
                for (int i = 0; i < Math.min(value, args.size()); i++) {
                    String id = args.get(i);
                    if (id == null || id.isBlank()) continue;
                    String key = id.substring(0, Math.min(5, id.length()));
                    for (Personagem pc : nation.getPersonagens()) {
                        if (!key.equalsIgnoreCase(pc.getCodigo()) || pc.isHero()) continue;
                        if (";PEHC;".equals(code) && (!pc.isComandante() || pc.getPericiaComandante() < 30)) continue;
                        pc.setOrdensExtraQt(1);
                    }
                }
            }
            case ";PBR;" -> nightsong(scenario, pack.getNome());
            case ";PCM;" -> moveCapital(nation.getCidades().stream()
                    .filter(c -> "Oldtown".equalsIgnoreCase(c.getNome())).findFirst().orElse(null));
            case ";PCO;" -> {
                if (!args.isEmpty() && args.get(0) != null) moveCapital(at(args.get(0).trim()));
            }
            case ";PCU;", ";PFU;", ";PF2;" -> upgrade(code, value, args);
            case ";PCF1;", ";PCF2;", ";PCF3;", ";PCF4;", ";PCF5;" -> {
                for (Cidade city : nation.getCidades()) {
                    if (city.getTamanho() == value) improve(city, false);
                }
            }
            case ";PMK;", ";PRR;", ";PRC;", ";PTC;", ";PCC;", ";PKR;" -> {
                if (args.size() >= 3 && at(args.get(2)) != null) {
                    extraSkills += baseSkill(game);
                    addedSingleClass++;
                }
                grantTroops(scenario, code, value, args, pack.getNome());
            }
            case ";NPC2;", ";NSET;", ";PCI;" -> { /* Character creation and random bonuses are uncertain. */ }
            default -> nation.addHabilidade(power);
        }
    }

    /** Each power receives the same original parameters. Short lists trigger the random fallback. */
    private void upgrade(String code, int count, List<String> args) {
        boolean size = ";PCU;".equals(code);
        if (args.size() < count) {
            improve(mainCity(), size);
            return;
        }
        for (int i = 0; i < count; i++) improve(at(args.get(i)), size);
    }

    private static void improve(Cidade city, boolean size) {
        if (city == null) return;
        if (size) city.setTamanho(Math.min(5, city.getTamanho() + 1));
        else city.setFortificacao(Math.min(5, city.getFortificacao() + 1));
    }

    private Cidade at(String coordinate) {
        return nation.getCidades().stream().filter(c -> c.getLocal() != null
                && Objects.equals(coordinate, c.getLocal().getCoordenadas())).findFirst().orElse(null);
    }

    private void moveCapital(Cidade target) {
        if (target == null || target.getTamanho() < 4 || target.isCapital()) return;
        if (nation.getCapital() != null) nation.getCapital().setCapital(false);
        target.setCapital(true);
    }

    private Cidade mainCity() {
        if (nation.getCapital() != null) return nation.getCapital();
        return uniqueBest(nation.getCidades(), c -> c.getTamanho() * 1000000
                + c.getFortificacao() * 1000 + c.getLealdade());
    }

    private static <T> T uniqueBest(Collection<T> choices, java.util.function.ToIntFunction<T> rank) {
        int best = Integer.MIN_VALUE;
        T winner = null;
        for (T choice : choices) {
            int score = rank.applyAsInt(choice);
            if (score > best) {
                best = score;
                winner = choice;
            } else if (score == best) winner = null;
        }
        return winner;
    }

    private TipoTropa troop(Cenario scenario, String power) {
        if (scenario.isFirstAge() && nation.getRaca() != null) {
            for (TipoTropa type : nation.getRaca().getTropas().keySet()) {
                if ((";PMK;".equals(power) && type.isFastMovement())
                        || (";PRR;".equals(power) && type.hasHabilidade(";TYTH;"))
                        || (";PKR;".equals(power) && type.isBarcos())) return type;
            }
        }
        String key = switch (power) {
            case ";PMK;" -> scenario.isGot() ? "cpk" : scenario.isFirstAge() ? "1amaml" : "cp";
            case ";PRR;" -> scenario.isGot() ? "marines2" : "ip";
            case ";PKR;" -> scenario.isGot() ? "kraken" : scenario.isFirstAge() ? "1along" : "tr";
            case ";PTC;" -> "ng";
            case ";PCC;" -> "tr";
            default -> "wm";
        };
        if (!"wm".equals(key)) return TroopKeyResolver.resolve(key, scenario.getTipoTropas());
        if (nation.getRaca() == null) return null;
        var roster = nation.getRaca().getTropas();
        var siege = roster.entrySet().stream()
                .filter(e -> Integer.valueOf(0).equals(e.getValue()) || Integer.valueOf(1).equals(e.getValue()))
                .map(Map.Entry::getKey).filter(t -> t.getCodigo() != null && t.getCodigo().matches("wm[0-9]*")).toList();
        TipoTropa selected = uniqueBest(siege, t -> "wm".equals(t.getCodigo()) ? 1 : 0);
        return selected != null && selected.isSiege() ? selected : null;
    }

    private void grantTroops(Cenario scenario, String code, int quantity, List<String> args, String label) {
        TipoTropa type = troop(scenario, code);
        if (type == null || quantity <= 0) return;
        boolean newCommander = args.size() >= 3;
        Cidade target = newCommander ? at(args.get(2)) : mainCity();
        if (nation.getCidades().isEmpty() || newCommander && target == null) return;
        if (!newCommander && type.isBarcos() && target != null && target.getDocas() == 0) {
            target = uniqueBest(nation.getCidades().stream().filter(c -> c.getDocas() > 0).toList(),
                    c -> c.getDocas() * 10 + c.getTamanho());
        }
        // Even when a ship's berth is uncertain, gross upkeep and nationwide allowances are known.
        Local hex = target == null ? null : target.getLocal();
        Exercito army = newCommander || hex == null ? null
                : armies.stream().filter(a -> a.getLocal() == hex).findFirst().orElse(null);
        if (army == null) {
            army = new Exercito();
            army.setCodigo("preview-" + armies.size());
            army.setNacao(nation);
            if (hex != null) army.setLocal(hex);
            army.setComandante(newCommander ? new Personagem() : hex == null ? null : hex.getPersonagens().values().stream()
                    .filter(Personagem::isComandante).max(Comparator.comparingInt(Personagem::getPericiaComandante)).orElse(null));
            armies.add(army);
        }
        addTroops(army, type, quantity, label);
    }

    private void nightsong(Cenario scenario, String label) {
        if (nation.getCidades().isEmpty()) return;
        var infantry = TroopKeyResolver.resolve("ip", scenario.getTipoTropas());
        var cavalry = TroopKeyResolver.resolve("cp", scenario.getTipoTropas());
        if (infantry == null || cavalry == null) return;
        Exercito army = new Exercito();
        army.setCodigo("preview-" + armies.size());
        army.setNacao(nation);
        army.setComandante(new Personagem());
        // The nearest alternative may depend on hidden hexes or a random tie.
        nation.getCidades().stream().filter(c -> "Nightsong".equalsIgnoreCase(c.getNome()))
                .map(Cidade::getLocal).filter(Objects::nonNull).findFirst().ifPresent(army::setLocal);
        extraSkills += scenarioBase(scenario) + 10;
        addedSingleClass++;
        armies.add(army);
        addTroops(army, infantry, 2000, label);
        addTroops(army, cavalry, 1000, label);
    }

    private void addTroops(Exercito army, TipoTropa type, int quantity, String label) {
        Pelotao platoon = army.getPelotoes().computeIfAbsent(type.getCodigo(), k -> new Pelotao());
        platoon.setTipoTropa(type);
        platoon.addQtd(quantity);
        int cost = type.getUpkeepMoney() * quantity;
        if (cost != 0) troopUpkeep.add(new Entry(label + " (" + quantity + " " + type.getNome() + ")", -cost));
    }

    // Setters register reverse links. Build independent location indexes, even for PCs away from home.
    private Local location(Local source) {
        return locations.computeIfAbsent(source, hex -> {
            Local copy = new Local();
            if (hex.getCodigo() != null) copy.setCodigo(hex.getCodigo());
            copy.setCoordenadas(hex.getCoordenadas());
            copy.setClima(hex.getClima());
            copy.setTerreno(hex.getTerreno());
            copy.setRio(hex.getRio());
            copy.setRiacho(hex.getRiacho());
            copy.setVau(hex.getVau());
            copy.setPonte(hex.getPonte());
            copy.setEstrada(hex.getEstrada());
            copy.addHabilidades(hex.getHabilidades());
            for (String key : hex.getHabilidades().keySet()) {
                String value = hex.getHabilidadeParametro(key);
                if (value != null) copy.setHabilidadeParametro(key, value);
            }
            if (hex.getCoordenadas() != null) copy.getProducao().putAll(hex.getProducao());
            copy.setCidade(hex.getCidade()); // Read-only foreign host. Own cities are rebound below.
            return copy;
        });
    }

    private void copyFrom(Nacao source, Collection<Exercito> all) {
        nation.setId(source.getId());
        if (source.getCodigo() != null) nation.setCodigo(source.getCodigo());
        nation.setNome(source.getNome());
        nation.setRaca(source.getRaca());
        nation.setAlianca(source.getAlianca());
        nation.setImpostos(source.getImpostos());
        nation.setMoney(source.getMoney());
        nation.addHabilidades(source.getHabilidades());
        nation.getHabilidadesNacao().putAll(source.getHabilidadesNacao());
        for (Cidade city : source.getCidades()) {
            if (city.getNacao() != source) continue;
            Cidade copy = city.clone();
            copy.setNacao(nation);
            if (city.getLocal() != null) copy.setLocal(location(city.getLocal()));
            if (city == source.getCapital() || city.isCapital()) nation.setCapital(copy);
            cities.put(city, copy);
        }
        Map<Personagem, Personagem> characters = new IdentityHashMap<>();
        for (Personagem pc : source.getPersonagens()) {
            if (pc.getNacao() != source) continue;
            Personagem copy = new Personagem();
            copy.setCodigo(pc.getCodigo() == null ? "pc-" + characters.size() : pc.getCodigo());
            copy.setVida(pc.getVida());
            copy.setNome(pc.getNome());
            copy.setPericiaComandanteNatural(pc.getPericiaComandanteNatural());
            copy.setPericiaComandante(pc.getPericiaComandante());
            copy.setPericiaAgenteNatural(pc.getPericiaAgenteNatural());
            copy.setPericiaEmissarioNatural(pc.getPericiaEmissarioNatural());
            copy.setPericiaMagoNatural(pc.getPericiaMagoNatural());
            copy.setOrdensExtraQt(pc.getOrdensExtraQt());
            copy.setNacao(nation);
            if (pc.getLocal() != null) copy.setLocal(location(pc.getLocal()));
            copy.setExercito(pc.getExercito());
            characters.put(pc, copy);
        }
        characters.forEach((pc, copy) -> copy.setLider(characters.getOrDefault(pc.getLider(), pc.getLider())));
        for (Exercito army : all) {
            if (army.getNacao() != source) continue;
            Exercito copy = new Exercito();
            copy.setCodigo(army.getCodigo() == null ? "army-" + armies.size() : army.getCodigo());
            copy.setNacao(nation);
            if (army.getLocal() != null) copy.setLocal(location(army.getLocal()));
            if (!army.isGarrison()) copy.setComandante(characters.getOrDefault(army.getComandante(), new Personagem()));
            army.getPelotoes().forEach((key, platoon) -> copy.getPelotoes().put(key, platoon.clone()));
            armies.add(copy);
        }
    }
}
