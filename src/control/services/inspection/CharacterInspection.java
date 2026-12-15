package control.services.inspection;

import baseLib.BaseModel;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import model.Artefato;
import model.Habilidade;
import model.Nacao;
import model.Partida;
import model.Personagem;
import static control.services.inspection.Inspection.Entry;

/** Explains reported values without recalculating or changing the character or its items. */
public final class CharacterInspection {
    private final InspectionText text;
    private final NumberFormat numbers;

    public CharacterInspection(Locale locale) {
        text = new InspectionText(locale);
        numbers = NumberFormat.getNumberInstance(locale);
        numbers.setGroupingUsed(false);
        numbers.setMaximumFractionDigits(6);
    }

    public Inspection describe(Personagem person, Partida game) {
        boolean complete = false;
        if (person != null && person.getNacao() != null && game != null && game.getJogadorAtivo() != null) {
            Nacao nation = person.getNacao();
            complete = game.getJogadorAtivo().isNacao(nation)
                    || (game.isTeamLocked() && new business.facade.NacaoFacade()
                            .isAliado(nation, game.getJogadorAtivo().getNacoes().values()));
            // Do not infer full information from the T0 flag: minimally exported records
            // can also carry the default npc=false without identifying a player character.
        }
        return describe(person, complete);
    }

    /** The caller must establish complete information; a missing foreign field is not zero. */
    public Inspection describe(Personagem person, boolean complete) {
        if (person == null) return new Inspection("", "", text.get("select"), List.of());
        List<Entry> rows = new ArrayList<>();
        skill(rows, person, "commander", person.getPericiaComandanteNatural(),
                person.getPericiaComandante(), Artefato::isComandante, complete);
        skill(rows, person, "rogue", person.getPericiaAgenteNatural(),
                person.getPericiaAgente(), Artefato::isAgente, complete);
        skill(rows, person, "diplomat", person.getPericiaEmissarioNatural(),
                person.getPericiaEmissario(), Artefato::isEmissario, complete);
        skill(rows, person, "wizard", person.getPericiaMagoNatural(),
                person.getPericiaMago(), Artefato::isMago, complete);
        skill(rows, person, "stealth", person.getPericiaFurtividadeNatural(),
                person.getPericiaFurtividade(), Artefato::isFurtividade, complete);
        // Partial records calculate Challenge from disclosed skills only; it is not a reliable total.
        if (complete && person.getDuelo() > 0) rows.add(challenge(person));
        if (complete) {
            rows.add(Entry.leaf("vitality", text.get("vitality"), number(person.getVida())));
            if (person.getOrdensExtraQt() > 0) {
                rows.add(Entry.leaf("extraOrders", text.get("extraOrders"), "+" + person.getOrdensExtraQt()));
            }
        }
        List<Entry> conditional = new ArrayList<>();
        List<Entry> creation = new ArrayList<>();
        nationEffects(person.getNacao(), conditional, creation);
        addPowers(conditional, person, "character", text.get("characterSource"));
        for (Artefato item : person.getArtefatos().values()) {
            addPowers(conditional, item, "item." + item.getId(), safe(item.getNome()));
        }
        addSection(rows, "conditional", "conditional", conditional);
        addSection(rows, "creation", "creation", creation);
        return new Inspection(safe(person.getNome()),
                person.getNacao() == null ? "" : safe(person.getNacao().getNome()),
                complete ? "" : text.get("partial"), rows);
    }

    private void skill(List<Entry> rows, Personagem person, String key, int natural,
            int reported, Predicate<Artefato> effect, boolean complete) {
        if (natural == 0 && reported == 0) return;
        if (!complete) {
            rows.add(Entry.leaf(key, text.get(key), number(reported)));
            return;
        }
        List<Entry> sources = new ArrayList<>();
        sources.add(Entry.leaf(key + ".natural", text.get("natural"), number(natural)));
        long explained = natural;
        if (natural > 0 || key.equals("stealth")) {
            for (Artefato item : person.getArtefatos().values()) {
                if (effect.test(item) && usable(person, item) && item.getValor() != 0) {
                    sources.add(Entry.leaf(key + ".item." + item.getId(), safe(item.getNome()), signed(item.getValor())));
                    explained += item.getValor();
                }
            }
        }
        if (explained != reported) {
            sources.add(new Entry(key + ".unattributed", text.get("unattributed"),
                    signed((long) reported - explained), text.get("unattributedDetail"), List.of(), false));
        }
        rows.add(new Entry(key, text.get(key), number(reported), "", sources, reported != natural));
    }

    private Entry challenge(Personagem person) {
        float[] effective = weighted(person, false);
        List<Entry> sources = new ArrayList<>();
        String[] names = {"commander", "rogue", "diplomat", "wizard"};
        int winner = maximumIndex(effective);
        int maximum = (int) effective[winner];
        for (int i = 0; i < effective.length; i++) {
            // The calculation truncates the largest weighted skill before the secondary sum.
            float contribution = i == winner
                    ? maximum + (effective[i] - maximum) * .25f : effective[i] * .25f;
            if (contribution != 0) sources.add(Entry.leaf("challenge." + names[i],
                    text.get("contribution", text.get(names[i])), number(contribution)));
        }
        if (person.getDueloBonus() != 0) {
            sources.add(new Entry("challenge.bonus", text.get("characterBonus"),
                    signed(person.getDueloBonus()), text.get("bonusHistory"), List.of(), false));
        }
        int weapon = 0;
        Artefato selected = person.getArtefatoCombateAtivo();
        if (selected != null) {
            weapon = selected.getValor() / 50;
            sources.add(new Entry("challenge.weapon", safe(selected.getNome()), signed(weapon),
                    text.get("weaponDetail", number(selected.getValor()), number(weapon)), List.of(), false));
        }
        float calculated = calculate(effective) + weapon + person.getDueloBonus();
        if ((int) calculated != person.getDuelo()) {
            sources.add(new Entry("challenge.unattributed", text.get("unattributed"),
                    signed((long) person.getDuelo() - (int) calculated),
                    text.get("unattributedDetail"), List.of(), false));
        } else if (calculated != (int) calculated) {
            sources.add(Entry.leaf("challenge.rounding", text.get("rounding"),
                    number(calculated) + " → " + number(person.getDuelo())));
        }
        // A permanent bonus is part of natural Challenge, not an item modifier.
        int natural = (int) (calculate(weighted(person, true)) + person.getDueloBonus());
        return new Entry("challenge", text.get("challenge"), number(person.getDuelo()),
                "", sources, person.getDuelo() != natural);
    }

    private static float[] weighted(Personagem p, boolean natural) {
        return natural
                ? new float[]{p.getPericiaComandanteNatural(), p.getPericiaAgenteNatural() * .75f,
                    p.getPericiaEmissarioNatural() * .5f, p.getPericiaMagoNatural()}
                : new float[]{p.getPericiaComandante(), p.getPericiaAgente() * .75f,
                    p.getPericiaEmissario() * .5f, p.getPericiaMago()};
    }

    private static int maximumIndex(float[] values) {
        int index = 0;
        for (int i = 1; i < values.length; i++) if (values[i] > values[index]) index = i;
        return index;
    }

    private static float calculate(float[] values) {
        int largest = (int) values[maximumIndex(values)];
        float result = largest;
        result += (values[0] + values[1] + values[2] + values[3]) * .25f;
        result -= largest * .25f;
        return result;
    }

    private static boolean usable(Personagem person, Artefato item) {
        if ("NEUTRO".equalsIgnoreCase(item.getAlinhamento())) return true;
        return item.getAlinhamento() != null && person.getNacao() != null
                && person.getNacao().getAlianca() != null
                && item.getAlinhamento().equalsIgnoreCase(person.getNacao().getAlianca().getCodigo());
    }

    private void nationEffects(Nacao nation, List<Entry> conditional, List<Entry> creation) {
        if (nation == null) return;
        // Read installed powers only. Package component definitions must never be applied twice.
        for (Habilidade power : nation.getHabilidades().values()) {
            String code = power.getCodigo();
            if (code == null) continue;
            String key = switch (code) {
                case ";PBG;" -> "bodyguards";
                case ";PPO;" -> "poison";
                case ";PR2;" -> "scoutDouble";
                case ";NRB;", ";NRB50;" -> "scoutBonus";
                case ";PWS;" -> "forestScout";
                case ";PSC;" -> "capitalOrders";
                case ";PSE;" -> "enemyCityOrders";
                default -> null;
            };
            if (key != null) {
                conditional.add(new Entry("nation." + code, text.get(key), "",
                        text.get(key + ".detail", power.getValor()) + "\n" + safe(nation.getNome()), List.of(), false));
            } else if (Set.of(";PCB;", ";PWB;", ";PNB;", ";PCI;", ";PNC;", ";NSB;", ";NSN;").contains(code)) {
                creation.add(new Entry("nation." + code, safe(power.getNome()), "",
                        text.get("creationDetail") + "\n" + safe(nation.getNome()), List.of(), false));
            }
        }
    }

    private void addPowers(List<Entry> rows, BaseModel source, String key, String sourceName) {
        Set<Habilidade> path = new HashSet<>();
        for (Habilidade power : source.getHabilidades().values()) {
            Entry entry = power(power, key, sourceName, path, 0);
            if (entry != null) rows.add(entry);
        }
    }

    private Entry power(Habilidade power, String prefix, String source, Set<Habilidade> path, int depth) {
        if (power == null || depth >= 8 || path.contains(power) || ";-;".equals(power.getCodigo())
                || "FILTER".equalsIgnoreCase(power.getTipo()) || "PACKAGE".equalsIgnoreCase(power.getTipo())) return null;
        Set<Habilidade> next = new HashSet<>(path);
        next.add(power);
        String key = prefix + "." + power.getCodigo();
        List<Entry> children = new ArrayList<>();
        for (Habilidade child : power.getHabilidades().values()) {
            Entry entry = power(child, key, source, next, depth + 1);
            if (entry != null) children.add(entry);
        }
        return new Entry(key, safe(power.getNome()), "", source, children, false);
    }

    private void addSection(List<Entry> rows, String key, String label, List<Entry> entries) {
        if (!entries.isEmpty()) rows.add(new Entry(key, text.get(label), "", "", entries, false));
    }

    private String number(Number number) { return numbers.format(number); }
    private String signed(Number number) { return (number.doubleValue() > 0 ? "+" : "") + number(number); }
    private static String safe(String text) { return text == null ? "" : text; }
}
