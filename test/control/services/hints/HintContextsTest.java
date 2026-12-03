package control.services.hints;

import java.util.List;
import model.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HintContextsTest {
    @Test void packageFlagsAreGameSpecificAndOnlyApplyAtTurnZero() {
        Partida game = new Partida(); game.setCenario(new Cenario()); game.setJogadorAtivo(new Jogador());
        Habilidade gsp = new Habilidade(); gsp.setCodigo(";GSP;"); game.addHabilidade(gsp);
        assertTrue(HintContexts.snapshot(game, List.of(), List.of()).customPackages());
        game.setTurno(1);
        assertFalse(HintContexts.snapshot(game, List.of(), List.of()).customPackages());
        game.setTurno(0); game.getHabilidades().clear(); game.getCenario().addHabilidade(gsp);
        assertFalse(HintContexts.snapshot(game, List.of(), List.of()).customPackages(), "GSP uses the game's actual helper");
    }
    @Test void importedAlliedOrdersAndOwnNaviesAreRecapturedWithoutRetainingDomainReferences() {
        Partida game = new Partida(); game.setCenario(new Cenario());
        Jogador me = new Jogador(); game.setJogadorAtivo(me);
        Nacao own = new Nacao(); own.setId(1); own.setCodigo("own"); me.addNacao(own);
        Nacao ally = new Nacao(); ally.setId(2); ally.setCodigo("ally");
        Exercito force = new Exercito(); force.setNacao(own); force.setTamanhoEsquadra(1);
        Personagem pc = new Personagem(); pc.setNacao(ally);
        var before = HintContexts.snapshot(game, List.of(force), List.of(pc));
        assertTrue(before.armies()); assertTrue(before.navies()); assertFalse(before.sharedOrders());
        pc.setAcao(0, new PersonagemOrdem());
        var after = HintContexts.snapshot(game, List.of(force), List.of(pc));
        assertTrue(after.sharedOrders()); assertFalse(before.sharedOrders(), "snapshot is detached");
        assertFalse(HintContexts.snapshot(game, List.of(), List.of()).navies());
    }
    @Test void missingWorldCannotAdvertiseGameFeatures() {
        assertEquals(HintContext.empty(), HintContexts.snapshot(null, List.of(), List.of()));
        assertEquals(HintContext.empty(), HintContexts.snapshot(new Partida(), List.of(), List.of()));
    }
}
