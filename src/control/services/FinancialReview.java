package control.services;

import baseLib.BaseModel;
import business.converter.ConverterFactory;
import business.facade.CenarioFacade;
import business.facade.CidadeFacade;
import business.facade.NacaoFacade;
import business.facade.OrdemFacade;
import business.facade.PartidaFacade;
import control.facade.WorldFacadeCounselor;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import model.*;

/** Pre-maintenance exposure, separate from the end-of-turn forecast. No mutation of orders or stocks. */
public final class FinancialReview {
    private FinancialReview() {}

    private record Sale(Personagem seller, PersonagemOrdem order, boolean national) {}

    /** Both treasury income and goods for sale are produced on the turn being planned. */
    static final class Production {
        private final CidadeFacade cities = new CidadeFacade();
        private final Cenario scenario;
        private final int turn;
        private final boolean winter;
        private final boolean goldOnly;

        Production(Partida game) {
            scenario = game.getCenario();
            turn = game.getTurno() + 1;
            winter = !new PartidaFacade().hasHabilidade(game, ";GW0;")
                    && new CenarioFacade().isWinter(scenario, turn);
            goldOnly = hasStage(scenario, "MilestoneProduction");
        }

        int taxes(Cidade city, int rate) {
            return city.isSitiado() ? 0 : cities.getArrecadacaoImpostos(city, rate);
        }

        int amount(Cidade city, Produto product) {
            if (goldOnly && (city.isSitiado() || !product.isMoney())) return 0;
            if (!goldOnly && city.getTamanho() <= 0) return 0;
            return cities.getProducaoAndBonus(city, product, scenario, turn, winter)[0];
        }
    }

    private static boolean hasStage(Cenario scenario, String name) {
        return scenario != null && scenario.getOrdens().values().stream()
                .anyMatch(order -> order != null && name.equals(order.getNome()));
    }

    static boolean canEstimate(Partida game) {
        // The alternate upkeep stage disbands troops before charging for the remaining army.
        return (game.getTurno() != 0 || !game.isNationPackages())
                && !hasStage(game.getCenario(), "MilestoneUpkeep");
    }

    public static List<TurnReview.Finding> compute(WorldFacadeCounselor world, List<BaseModel> actors, AtomicInteger skipped) {
        List<TurnReview.Finding> result = new ArrayList<>();
        Partida game = world.getPartida();
        if (!canEstimate(game)) return result;
        OrdemFacade orders = new OrdemFacade();
        NacaoFacade nations = new NacaoFacade();
        for (Nacao nation : world.getNacoesJogadorAtivo()) {
            try {
                if (!orders.isAtivo(world.getJogadorAtivo(), nation)) continue;
                List<Sale> sales = new ArrayList<>();
                boolean dismiss = false;
                int taxRate = nation.getImpostos();
                for (BaseModel actor : actors) {
                    if (actor.getNacao() != nation || !orders.isAtivo(world.getJogadorAtivo(), actor)) continue;
                    for (PersonagemOrdem order : actor.getAcoes().values()) {
                        if (order == null || order.getOrdem() == null) continue;
                        String code = order.getOrdem().getCodigo();
                        if ("300".equals(code) && order.getParametrosId() != null && !order.getParametrosId().isEmpty()) {
                            String value = order.getParametrosId().get(0);
                            if (value != null && value.matches("[0-9]{1,3}")) {
                                int requested = Integer.parseInt(value);
                                if (requested > 0 && requested <= 100) taxRate = requested;
                            }
                        }
                        if ("425".equals(code)) dismiss = true;
                        if (actor instanceof Personagem seller && ("320".equals(code) || "325".equals(code))) {
                            sales.add(new Sale(seller, order, "325".equals(code)));
                        }
                    }
                }
                Production production = new Production(game);
                int turn = production.turn;
                long available = nations.getMoney(nation) + (long) nations.getTollIncome(nation, world.getLocais());
                int income = 0;
                for (Cidade city : nation.getCidades()) {
                    if (city.getNacao() != nation) continue;
                    income += production.taxes(city, taxRate);
                    available += production.amount(city, game.getCenario().getMoney());
                }
                if (turn <= 5) available += (long) turn * nation.getHabilidadeValor(";NTG;");
                available -= nation.getHabilidadeValor(";PPG1;");
                if (turn == 1) available -= nation.getHabilidadeValor(";PM20;");
                if (turn <= 30) for (int i = 2; i <= 6; i++) available -= nation.getHabilidadeValor(";PPG" + i + ";");
                long upkeep = nations.getCustoCidades(nation, game.getCenario())
                        + (long) nations.getCustoPersonagens(nation, game.getCenario())
                        + nations.getCustoExercitoNacao(nation, world.getExercitos())
                        - FinancasConverter.armyCredits(nation, world.getExercitos(), turn);
                long gap = upkeep - available - income;
                if (gap <= 0 || taxRate <= 0) continue;
                long extra = (long) income * (100 - taxRate) / taxRate;
                long best = estimate(sales, nation, game, world.getNacoes().size(), production);
                TurnReview.Kind kind = classify(gap, extra, best, game.hasHabilidade(";GMT;"));
                if (kind == null) continue;
                result.add(upkeepFinding(nation, kind, gap, extra, best, dismiss, taxRate));
            } catch (RuntimeException ex) {
                skipped.incrementAndGet();
            }
        }
        return result;
    }

    static TurnReview.Finding upkeepFinding(Nacao nation, TurnReview.Kind kind, long gap,
            long extraTaxIncome, long bestSales, boolean dismiss, int taxRate) {
        // Both targets are total sales proceeds. Only the bankruptcy floor assumes higher taxes.
        long minimum = kind == TurnReview.Kind.UPKEEP_TAX ? gap : gap - extraTaxIncome;
        return new TurnReview.Finding(TurnReview.Level.WARN, kind, nation, -1,
                Long.toString(minimum), Long.toString(bestSales), Boolean.toString(dismiss),
                Integer.toString(taxRate), Long.toString(gap));
    }

    static TurnReview.Kind classify(long gap, long extra, long sales, boolean protectedTaxes) {
        if (gap <= 0) return null;
        if (gap > extra && !protectedTaxes) {
            return sales < gap - extra ? TurnReview.Kind.UPKEEP_BANKRUPTCY : TurnReview.Kind.UPKEEP_DEPENDENT;
        }
        return sales < gap ? TurnReview.Kind.UPKEEP_TAX : null;
    }

    private static long estimate(List<Sale> orders, Nacao nation, Partida game, int nations, Production production) {
        // 320 executes before 325. The scarce-market outcome can be zero regardless of demand.
        orders.sort(Comparator.comparing(Sale::national));
        Map<Produto, Map<Cidade, Integer>> stock = new IdentityHashMap<>();
        long raw = 0, gold = 0;
        for (Sale sale : orders) {
            if (raw > 52500) break;
            var city = sale.seller.getLocal().getCidade();
            if (city == null || city.getNacao() != nation || city.isSitiado() || sale.national && !city.isCapital()) continue;
            var params = sale.order.getParametrosId();
            if (params == null || params.isEmpty()) continue;
            int type = ConverterFactory.estoqueToInt(params.get(0));
            if (type < 0 || type > 6) continue;
            Produto product = game.getCenario().getProdutos().values().stream()
                    .filter(p -> ConverterFactory.estoqueToInt(p.getCodigo()) == type).findFirst().orElseThrow();
            int price = game.getMercado().getProdutoVlVenda(product);
            if (price <= 0) continue;
            int amount = params.size() < 2 || params.get(1) == null || params.get(1).isBlank()
                    ? 0 : Integer.parseInt(params.get(1).trim());
            var pool = stock.computeIfAbsent(product, p -> {
                Map<Cidade, Integer> stocks = new IdentityHashMap<>();
                for (Cidade c : nation.getCidades()) {
                    if (c.getNacao() == nation) stocks.put(c, c.getEstoque(p) + production.amount(c, p));
                }
                return stocks;
            });
            Fill filled = fill(pool, city, sale.national, amount, orderLimit(nations) / price);
            long base = (long) filled.credited() * price;
            raw += (long) filled.absorbed() * price;
            int premium = nation.hasHabilidade(";PBS;") ? nation.getHabilidadeValor(";PBS;")
                    : nation.hasHabilidadeNacao("0008") ? 20 : 0;
            gold += base * (100 + premium + sale.seller.getHabilidadeValor(";AHB;")) / 100;
        }
        return gold;
    }

    static int orderLimit(int nations) {
        // Favorable first market tier and highest price-volume roll. Never count it as certain.
        return (int) (35000L * nations * 110 / (nations + 1) / 100);
    }

    record Fill(int absorbed, int credited) {}

    static Fill fill(Map<Cidade, Integer> stocks, Cidade city, boolean national, int amount, int limit) {
        if (!national) {
            int here = stocks.getOrDefault(city, 0);
            int units = Math.min(here, Math.min(limit, amount <= 0 ? 999999 : amount));
            stocks.put(city, here - units);
            return new Fill(units, units);
        }
        int total = stocks.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return new Fill(0, 0);
        int pct = amount <= 0 || amount > 100 ? 100 : amount;
        int accepted = (int) Math.min(limit, (long) total * pct / 100);
        float sold = (float) accepted / total;
        int filled = 0;
        for (var entry : stocks.entrySet()) {
            int take = (int) (entry.getValue() * sold);
            entry.setValue(entry.getValue() - take);
            filled += take;
        }
        return new Fill(accepted, filled);
    }
}
