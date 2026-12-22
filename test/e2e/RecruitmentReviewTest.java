package e2e;

import baseLib.BaseModel;
import control.services.RecruitmentReview;
import control.services.TurnReview.Finding;
import control.services.TurnReview.Kind;
import java.util.*;
import model.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecruitmentReviewTest {
    static void ability(BaseModel target, String token, int value) {
        Habilidade h = new Habilidade(); h.setCodigo(token); h.setValor(value); target.addHabilidade(h);
    }
    static long count(List<Finding> findings, Kind kind) {
        return findings.stream().filter(f -> f.getKind() == kind).count();
    }
    static Finding first(List<Finding> findings, Kind kind) {
        return findings.stream().filter(f -> f.getKind() == kind).findFirst().orElseThrow();
    }
    static class Fixture {
        final Jogador me = new Jogador(); final Nacao nation = new Nacao();
        final Raca race = new Raca(); final TipoTropa troop = new TipoTropa();
        final Partida game = new Partida(); final Cidade city = new Cidade();
        final List<BaseModel> actors = new ArrayList<>(); final Produto[] products = new Produto[7];
        Fixture() {
            me.setNome("Player"); me.setCodigo("player"); nation.setNome("Nation"); nation.setCodigo("n");
            nation.setOwner(me); me.addNacao(nation); nation.setRaca(race); nation.setMoney(100000);
            race.setNome("Race"); race.setCodigo("race"); troop.setNome("Infantry"); troop.setCodigo("inf");
            race.getTropas().put(troop, 0); game.setCenario(new Cenario());
            game.getCenario().getTipoTropas().put("by name", troop);
            city.setNome("City"); city.setCodigo("city"); city.setNacao(nation); city.setRaca(race); city.setTamanho(3);
            Local l = new Local(); l.setCodigo("0101"); l.setCidade(city); city.setLocal(l);
            Terreno terrain = new Terreno(); terrain.setCodigo("P"); l.setTerreno(terrain);
            String[] codes = {"CR", "BR", "FE", "AC", "CM", "LE", "MO"};
            for (int i=0; i<7; i++) {
                Produto p = new Produto(); p.setCodigo(codes[i]); p.setNome(codes[i]); products[i]=p;
                game.getCenario().getProdutos().put(codes[i],p); city.setEstoque(p,10000);
            }
        }
        Personagem order(String code, String... params) {
            Personagem actor = new Personagem(); actor.setCodigo("p"+actors.size()); actor.setNome("Actor"+actors.size());
            actor.setNacao(nation); actor.setLocal(city.getLocal());
            Ordem o = new Ordem(); o.setCodigo(code); o.setNome("Recruit");
            PersonagemOrdem po = new PersonagemOrdem(); po.setOrdem(o); po.setParametrosId(new ArrayList<>(List.of(params)));
            actor.setAcao(0,po); actors.add(actor); return actor;
        }
        Personagem recruit(int qty, String weapon, String armour) {
            return order("411", Integer.toString(qty), "inf", weapon, armour, "0");
        }
        Personagem conjure(int skill) {
            Personagem wizard = order("332");
            wizard.setPericiaMagoNatural(skill);
            return wizard;
        }
        void requireMounts() {
            ability(troop, ";TCM;", 1);
            city.setEstoque(products[6], 0);
        }
        List<Finding> run() { return RecruitmentReview.compute(actors,me,game); }
    }

    @Test void twoCommandersCompeteForCitySlotsAndFindingKeepsIdentity() {
        Fixture f = new Fixture(); Personagem actor=f.recruit(200,"no","no"); f.recruit(200,"no","no");
        var rows=f.run(); assertEquals(1,count(rows,Kind.RECRUIT_CAPACITY));
        assertArrayEquals(new String[]{"City","400","300"},first(rows,Kind.RECRUIT_CAPACITY).getArgs());
        assertSame(actor,first(rows,Kind.RECRUIT_CAPACITY).getActor());
        assertEquals(0,first(rows,Kind.RECRUIT_CAPACITY).getSlot());
        assertTrue(rows.stream().allMatch(row -> row.getLevel() == control.services.TurnReview.Level.WARN));
    }

    @Test void maximumOrdersAreDynamicAndCompeteRatherThanMeaningZero() {
        Fixture f=new Fixture(); f.recruit(0,"no","no"); f.recruit(-1,"no","no");
        assertArrayEquals(new String[]{"City","600","300"},first(f.run(),Kind.RECRUIT_CAPACITY).getArgs());
    }

    @Test void newRulesSlotFactorsAndPerOrderCapAreApplied() {
        Fixture f=new Fixture(); ability(f.game,";GNR;",1); ability(f.troop,";TCR10;",10);
        ability(f.game.getCenario(),";GRL100;",100); f.recruit(20,"no","no");
        assertArrayEquals(new String[]{"20","10","City"},first(f.run(),Kind.RECRUIT_LIMIT).getArgs());
    }

    @Test void materialsAreSummedAcrossOrdersAndNotMutated() {
        Fixture f=new Fixture(); ability(f.troop,";TEI10;",10); f.city.setEstoque(f.products[2],500);
        f.recruit(30,"no","no"); f.recruit(30,"no","no");
        assertArrayEquals(new String[]{"City","FE","600","500"},first(f.run(),Kind.RECRUIT_MATERIAL).getArgs());
        assertEquals(500,f.city.getEstoque(f.products[2])); assertEquals(2,f.actors.size());
        assertEquals(1,count(f.run(),Kind.RECRUIT_MATERIAL));
    }

    @Test void conjuredMountsCoverRecruitmentRegardlessOfActorOrSlotOrderWithoutMutation() {
        Fixture f = new Fixture(); f.requireMounts();
        f.recruit(200, "no", "no");
        Personagem wizard = f.conjure(20);
        PersonagemOrdem spell = wizard.getAcoes().remove(0); wizard.setAcao(2, spell);
        assertTrue(f.run().isEmpty());
        assertTrue(f.run().isEmpty(), "review must not consume or accumulate planned mounts");
        assertEquals(0, f.city.getEstoque(f.products[6]));
        assertEquals(20, wizard.getPericiaMago());
        assertSame(spell, wizard.getAcoes().get(2));
    }

    @Test void plannedMountsAreSharedAcrossRecruitsAndResidualWarningIncludesSupply() {
        Fixture f = new Fixture(); f.requireMounts();
        f.city.setEstoque(f.products[6], 10);
        f.conjure(10); f.recruit(70, "no", "no"); f.recruit(60, "no", "no");
        var rows = f.run();
        assertEquals(1, rows.size());
        assertEquals(0, count(rows, Kind.RECRUIT_MATERIAL));
        assertArrayEquals(new String[]{"City", "130", "10", "100", "20"},
                first(rows, Kind.RECRUIT_MOUNTS_PLANNED).getArgs());
        assertEquals(control.services.TurnReview.Level.WARN, rows.get(0).getLevel());
    }

    @Test void multipleWizardsCombineButDuplicateActorReferencesDoNotMultiplySupply() {
        Fixture f = new Fixture(); f.requireMounts();
        Personagem wizard = f.conjure(10); f.conjure(5);
        f.actors.add(wizard); f.recruit(160, "no", "no");
        assertArrayEquals(new String[]{"City", "160", "0", "150", "10"},
                first(f.run(), Kind.RECRUIT_MOUNTS_PLANNED).getArgs());
    }

    @Test void laterOrEqualSpellsCannotCoverEarlierRecruitment() {
        for (int number : new int[]{411, 500}) {
            Fixture f = new Fixture(); f.requireMounts();
            f.conjure(30).getAcoes().get(0).getOrdem().setNumero(number);
            f.recruit(200, "no", "no");
            assertEquals(1, count(f.run(), Kind.RECRUIT_MATERIAL));
            assertEquals(0, count(f.run(), Kind.RECRUIT_MOUNTS_PLANNED));
        }
    }

    @Test void supplyAfterAnEarlyRecruitCannotRetroactivelyRemoveItsShortfall() {
        Fixture f = new Fixture(); f.requireMounts();
        f.conjure(20);
        f.recruit(50, "no", "no").getAcoes().get(0).getOrdem().setNumero(300);
        f.recruit(50, "no", "no");
        assertArrayEquals(new String[]{"City", "100", "0", "200", "50"},
                first(f.run(), Kind.RECRUIT_MOUNTS_PLANNED).getArgs());
    }

    @Test void spellsInAnotherCityAndReadOnlyAlliedOrdersDoNotSupplyThisCity() {
        Fixture f = new Fixture(); f.requireMounts();
        Personagem elsewhere = f.conjure(30);
        Cidade other = new Cidade(); other.setTamanho(3); other.setNacao(f.nation);
        Local local = new Local(); local.setCodigo("0202"); local.setCidade(other); other.setLocal(local);
        elsewhere.setLocal(local);
        Personagem ally = f.conjure(30);
        Nacao alliedNation = new Nacao(); alliedNation.setCodigo("ally"); alliedNation.setNome("Ally");
        Jogador otherPlayer = new Jogador(); otherPlayer.setCodigo("other"); otherPlayer.setNome("Other");
        alliedNation.setOwner(otherPlayer); ally.setNacao(alliedNation);
        f.recruit(200, "no", "no");
        assertEquals(1, count(f.run(), Kind.RECRUIT_MATERIAL));
        assertEquals(0, count(f.run(), Kind.RECRUIT_MOUNTS_PLANNED));
    }

    @Test void noWizardSkillAndMalformedInputsDoNotHideShortagesOrOtherMaterials() {
        Fixture f = new Fixture(); f.requireMounts(); f.actors.add(null);
        f.conjure(0); f.order("330", "bad").setPericiaMagoNatural(20);
        f.recruit(20, "no", "no");
        assertEquals(1, count(f.run(), Kind.RECRUIT_MATERIAL));
        f.conjure(20); ability(f.troop, ";TEI10;", 10); f.city.setEstoque(f.products[2], 0);
        var rows = f.run();
        assertEquals(1, rows.size());
        assertEquals("FE", first(rows, Kind.RECRUIT_MATERIAL).getArgs()[1]);
    }

    @Test void effectiveWizardSkillAndCapitalOrderBonusDetermineMountQuantity() {
        Fixture f = new Fixture(); f.requireMounts();
        Personagem wizard = f.conjure(10); wizard.setPericiaMago(15);
        f.nation.setCapital(f.city); ability(f.nation, ";PSC;", 5);
        f.recruit(200, "no", "no"); assertTrue(f.run().isEmpty());
        f.nation.setCapital(null);
        assertEquals("50", first(f.run(), Kind.RECRUIT_MOUNTS_PLANNED).getArgs()[4]);
    }

    @Test void legacyConjurationUsesKnownSpellAndNaturalSkillWithRequestedQuantityCap() {
        Fixture f = new Fixture(); f.requireMounts();
        Personagem wizard = f.order("330", "508", "80"); wizard.setPericiaMagoNatural(10);
        wizard.setPericiaMago(100);
        Feitico spell = new Feitico(); spell.setNumero(508); spell.setValor(10);
        wizard.addFeitico(spell, 50);
        f.recruit(100, "no", "no");
        assertEquals("20", first(f.run(), Kind.RECRUIT_MOUNTS_PLANNED).getArgs()[4]);
        wizard.getAcoes().get(0).getParametrosId().set(1, "1000");
        assertTrue(f.run().isEmpty());
        wizard.getAcoes().get(0).getParametrosId().set(1, "");
        assertTrue(f.run().isEmpty());
        wizard.getFeiticos().clear();
        assertEquals(1, count(f.run(), Kind.RECRUIT_MATERIAL));
    }

    @Test void musterAndGarrisonRecruitmentAlsoUseTheSameMountSupply() {
        Fixture f = new Fixture(); f.requireMounts(); f.city.setTamanho(4);
        f.nation.addCidade(f.city); f.conjure(20); f.order("401", "inf");
        assertEquals("200", first(f.run(), Kind.RECRUIT_MOUNTS_PLANNED).getArgs()[4]);
        f.actors.remove(f.actors.size() - 1); f.order("413", "200", "inf", "no", "no", "0");
        assertTrue(f.run().isEmpty());
    }

    @Test void equipmentCannotSpendRecruitmentOrOtherEquipmentStockTwice() {
        Fixture f=new Fixture(); ability(f.troop,";TEI10;",10); f.city.setEstoque(f.products[2],115);
        f.recruit(10,"FE","FE"); var rows=f.run();
        assertEquals(0,count(rows,Kind.RECRUIT_MATERIAL));
        assertArrayEquals(new String[]{"City","FE","10","10","15"},first(rows,Kind.RECRUIT_EQUIPMENT).getArgs());
        assertEquals(control.services.TurnReview.Level.INFO, first(rows,Kind.RECRUIT_EQUIPMENT).getLevel());
        assertEquals(0,count(rows,Kind.RECRUIT_CAPACITY));
    }

    @Test void hidingEquipmentStillShowsRequiredMaterialsForTheSameResource() {
        Fixture f=new Fixture(); ability(f.troop,";TEI10;",10); f.city.setEstoque(f.products[2],5);
        f.recruit(10,"FE","FE"); var rows=f.run();
        assertEquals(1, count(rows, Kind.RECRUIT_EQUIPMENT));
        var visible = rows.stream().filter(row -> gui.services.TurnReviewDialog.isVisible(row.getKind(), false, false)).toList();
        assertEquals(0, count(visible, Kind.RECRUIT_EQUIPMENT));
        assertEquals(1, count(visible, Kind.RECRUIT_MATERIAL));
        assertEquals(control.services.TurnReview.Level.WARN, first(visible, Kind.RECRUIT_MATERIAL).getLevel());
    }

    @Test void capitalWaiverAndWoodDiscountAreIncluded() {
        Fixture f=new Fixture(); ability(f.troop,";TTC;",1); ability(f.nation,";PCR;",1); f.city.setCapital(true);
        ability(f.game.getCenario(),";SNC;",1);
        f.city.setEstoque(f.products[0],0); f.city.setEstoque(f.products[6],0); f.recruit(50,"no","no");
        assertEquals(0,count(f.run(),Kind.RECRUIT_MATERIAL));
        ability(f.troop,";TTN;",1); ability(f.troop,";TTW;",100); ability(f.nation,";PSW;",2);
        f.city.setEstoque(f.products[5],2000);
        assertArrayEquals(new String[]{"City","LE","2500","2000"},first(f.run(),Kind.RECRUIT_MATERIAL).getArgs());
    }
    @Test void capitalWaiverRequiresTheScenarioCapitalRule() {
        Fixture f=new Fixture(); ability(f.troop,";TTC;",1); ability(f.nation,";PCR;",1); f.city.setCapital(true);
        f.city.setEstoque(f.products[0],0); f.city.setEstoque(f.products[6],0); f.recruit(10,"no","no");
        assertEquals(2,count(f.run(),Kind.RECRUIT_MATERIAL));
    }

    @Test void foodProvisionIsSeparateFromFoodToRaiseTroops() {
        Fixture f=new Fixture(); ability(f.troop,";TEF100;",100); f.city.setEstoque(f.products[4],1100);
        f.order("413","10","inf","no","no","200");
        assertEquals(0,count(f.run(),Kind.RECRUIT_MATERIAL));
        assertArrayEquals(new String[]{"City","200","100"},first(f.run(),Kind.RECRUIT_PROVISION).getArgs());
    }

    @Test void musterSharesCapacityWithoutRulesOrAutomaticProvisionMessages() {
        Fixture f=new Fixture(); f.city.setTamanho(4); f.city.setEstoque(f.products[4],1000);
        f.order("401","inf"); f.recruit(50,"no","no"); var rows=f.run();
        assertEquals(1,count(rows,Kind.RECRUIT_CAPACITY));
        assertEquals(0,count(rows,Kind.RECRUIT_PROVISION));
        assertEquals(1,rows.size());
    }

    @Test void goldIncludesDiscountAndCompetingRecruitRequestsAcrossNation() {
        Fixture f=new Fixture(); f.troop.setRecruitCostMoney(10); ability(f.nation,";NDH;",50);
        f.nation.setMoney(99); f.recruit(10,"no","no"); f.recruit(10,"no","no");
        assertArrayEquals(new String[]{"100","99"},first(f.run(),Kind.RECRUIT_GOLD).getArgs());
    }

    @Test void missingStocksAndUnsupportedOrderDoNotInventFindingsOrReserveMaterials() {
        Fixture f=new Fixture(); ability(f.troop,";TEI10;",10); f.city.getEstoques().remove(f.products[2]);
        f.recruit(10,"no","no"); assertTrue(f.run().isEmpty());
        f.actors.clear(); f.order("411","300","missing","no","no","0"); f.recruit(1,"no","no");
        assertTrue(f.run().isEmpty());
    }

    @Test void noResourceRecruitDoesNotInterpretAllyTargetAsWeaponOrRequireFood() {
        Fixture f=new Fixture(); ability(f.game.getCenario(),";SNR;",1); ability(f.troop,";TTW;",100);
        f.order("411","10","inf","ally-ident");
        assertTrue(f.run().isEmpty());
        f.order("413","10","inf","no","no","0");
        assertTrue(f.run().isEmpty());
    }

    @Test void unavailableTroopsFlagEligibilityAndUnknownTypeIsNotSilentlySubstituted() {
        Fixture f=new Fixture(); ability(f.troop,";TTRP;",1); f.recruit(1,"no","no");
        assertEquals(1,count(f.run(),Kind.RECRUIT_ELIGIBILITY));
        f.order("411","10","missing","no","no","0"); assertEquals(1,f.run().size());
    }

    @Test void failedRecruitEligibilityStillCompetesForFoodProvision() {
        Fixture f=new Fixture(); ability(f.troop,";TTRP;",1); f.city.setEstoque(f.products[4],100);
        f.order("411","1","inf","no","no","80");
        TipoTropa eligible=new TipoTropa(); eligible.setCodigo("other"); eligible.setNome("Other");
        f.race.getTropas().put(eligible,0); f.game.getCenario().getTipoTropas().put("other",eligible);
        f.order("411","1","other","no","no","80");
        assertArrayEquals(new String[]{"City","160","100"},first(f.run(),Kind.RECRUIT_PROVISION).getArgs());
        assertEquals(1,count(f.run(),Kind.RECRUIT_ELIGIBILITY));
    }

    @Test void readOnlyAlliedActorsAndNonRecruitOrdersAreExcluded() {
        Fixture f=new Fixture(); Personagem ally=f.recruit(999,"no","no");
        Nacao other=new Nacao(); other.setNome("Other"); other.setCodigo("other");
        Jogador owner=new Jogador(); owner.setNome("Other player"); owner.setCodigo("other player");
        other.setOwner(owner); ally.setNacao(other);
        f.order("1001"," "); assertTrue(f.run().isEmpty());
    }
    @Test void malformedActorDoesNotHideValidCityShortage() {
        Fixture f=new Fixture(); f.actors.add(null); f.recruit(200,"no","no"); f.recruit(200,"no","no");
        var rows=f.run(); assertEquals(1,rows.size());
        assertEquals(1,count(rows,Kind.RECRUIT_CAPACITY));
    }

    @Test void blankQuantityAndFoodAreValidAndStillParticipateInCapacityChecks() {
        Fixture f=new Fixture();
        f.order("411","","inf","no","no","");
        assertTrue(f.run().isEmpty(),"a valid basic recruit with no concrete issue needs no message");
        f.order("411"," ","inf","no","no"," ");
        var rows=f.run(); assertEquals(1,rows.size());
        assertArrayEquals(new String[]{"City","600","300"},first(rows,Kind.RECRUIT_CAPACITY).getArgs());
    }

    @Test void omittedOrNullOptionalFoodDefaultsToNone() {
        Fixture f=new Fixture();
        var actor=f.order("411","1","inf","no","no");
        assertTrue(f.run().isEmpty());
        actor.getAcoes().get(0).getParametrosId().add(null);
        assertTrue(f.run().isEmpty());
    }

    @Test void musterDoesNotInventFoodDemandForAnEarlierBlankRecruitOrder() {
        Fixture f=new Fixture(); f.city.setTamanho(4); f.city.setEstoque(f.products[4],0);
        f.order("411","","inf","no","no",""); f.order("401","inf");
        var rows=f.run(); assertEquals(0,count(rows,Kind.RECRUIT_PROVISION));
        assertEquals(1,rows.size()); assertEquals(1,count(rows,Kind.RECRUIT_CAPACITY));
    }

    @Test void foodWarningBelongsToAnActorWhoActuallyRequestedFood() {
        Fixture f=new Fixture(); f.city.setEstoque(f.products[4],0);
        var noFood=f.order("411","10","inf","no","no","");
        var withFood=f.order("411","10","inf","no","no","100");
        var row=first(f.run(),Kind.RECRUIT_PROVISION);
        assertSame(withFood,row.getActor()); assertNotSame(noFood,row.getActor());
        assertEquals(0,row.getSlot()); assertEquals(1,f.run().size());
    }

    @Test void aMusterWithNoConcreteProblemProducesNoFinding() {
        Fixture f=new Fixture(); f.city.setTamanho(4); f.city.setEstoque(f.products[4],0);
        f.order("401","inf"); assertTrue(f.run().isEmpty());
    }
    @Test void duplicateCityReferencesDoNotMultiplyMusterDemand() {
        Fixture f=new Fixture(); f.city.setTamanho(4); f.nation.addCidade(f.city);
        f.order("401","inf"); assertTrue(f.run().isEmpty());
    }
}
