package control.services;

import baseLib.BaseModel;
import java.util.List;
import model.Cidade;
import model.Exercito;
import model.Habilidade;
import model.Local;
import model.Nacao;
import model.Pelotao;
import model.Personagem;
import model.TipoTropa;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmyCreditsTest {
    private final Nacao nation = new Nacao();

    private static void power(BaseModel target, String code, int value) {
        Habilidade power = new Habilidade();
        power.setCodigo(code);
        power.setValor(value);
        target.addHabilidade(power);
    }

    private Exercito fleet(int fort, int quantity, boolean anchored) {
        Local hex = new Local();
        hex.setCodigo("1234");
        Cidade city = new Cidade();
        city.setNacao(nation);
        city.setTamanho(3);
        city.setFortificacao(fort);
        city.setDocas(1);
        city.setLocal(hex);
        hex.setCidade(city);
        Exercito fleet = new Exercito();
        fleet.setCodigo("fleet");
        fleet.setNacao(nation);
        fleet.setLocal(hex);
        if (!anchored) fleet.setComandante(new Personagem());
        TipoTropa type = new TipoTropa();
        type.setCodigo("ship");
        type.setUpkeepMoney(4);
        power(type, ";TTN;", 1);
        power(type, ";TTF;", 1);
        Pelotao platoon = new Pelotao();
        platoon.setTipoTropa(type);
        platoon.setQtd(quantity);
        fleet.getPelotoes().put("ship", platoon);
        return fleet;
    }

    @Test void fortressCreditsUseOwnedCitiesAndIncludeCommandedArmies() {
        power(nation, ";PUT1;", 50);
        power(nation, ";PUT;", 50);
        Exercito foreignCity = fleet(3, 10, true);
        foreignCity.getLocal().getCidade().setNacao(new Nacao());
        Exercito foreignArmy = fleet(3, 10, true);
        foreignArmy.setNacao(new Nacao());
        var armies = List.of(fleet(0, 10, true), fleet(1, 10, false), fleet(3, 10, false),
                foreignCity, foreignArmy);
        assertEquals(60, FinancasConverter.armyCredits(nation, armies, 6));
    }

    @Test void garrisonsPayTheConfiguredShareRoundedOncePerNation() {
        power(nation, ";PDG;", 30);
        Exercito away = fleet(0, 10, true);
        away.getLocal().getCidade().setNacao(new Nacao());
        var armies = List.of(fleet(0, 2, true), fleet(0, 2, true), fleet(0, 10, false), away);
        assertEquals(12, FinancasConverter.armyCredits(nation, armies, 6)); // 16 - floor(16 * .30)
    }

    @Test void turnFiveCreditExpiresBeforeTurnSixNavalStoresCalculation() {
        power(nation, ";PAU;", 25);
        power(nation, ";NNUP;", 25);
        var armies = List.of(fleet(0, 10, true));
        assertEquals(17, FinancasConverter.armyCredits(nation, armies, 5)); // 10 + floor(30 * .25)
        assertEquals(10, FinancasConverter.armyCredits(nation, armies, 6));
    }

    @Test void navalStoresUsesOnlyTheRemainderAfterCastleAndFastTroopCredits() {
        power(nation, ";PUT;", 50);
        power(nation, ";NNUP;", 25);
        var armies = List.of(fleet(3, 10, true));
        assertEquals(25, FinancasConverter.armyCredits(nation, armies, 7));
        power(nation, ";NMF;", 2);
        assertEquals(31, FinancasConverter.armyCredits(nation, armies, 7)); // 20 + 8 + 3
    }
}
