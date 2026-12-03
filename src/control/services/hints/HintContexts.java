package control.services.hints;

import baseLib.BaseModel;
import business.facade.ExercitoFacade;
import control.facade.WorldFacadeCounselor;
import java.util.Collection;
import model.Exercito;
import model.Partida;

/** Capture afresh on load/order refresh or navigation; never retain domain objects in a hint. */
public final class HintContexts {
    private HintContexts() { }
    public static HintContext current() {
        var world = WorldFacadeCounselor.getInstance();
        var game = world.getPartida();
        if (game == null || game.getCenario() == null || game.getJogadorAtivo() == null) return HintContext.empty();
        return snapshot(game, world.getExercitos(), world.getActorsAll().values());
    }
    static HintContext snapshot(Partida game, Collection<Exercito> forces, Collection<? extends BaseModel> actors) {
        if (game == null || game.getCenario() == null || game.getJogadorAtivo() == null) return HintContext.empty();
        var player = game.getJogadorAtivo();
        var armies = new ExercitoFacade();
        boolean ownArmy = false, ownNavy = false;
        for (var force : forces) {
            if (force.getNacao() != null && player.isNacao(force.getNacao())) {
                ownArmy = true;
                ownNavy |= armies.isEsquadra(force) || force.getTamanhoEsquadra() > 0;
            }
        }
        boolean shared = actors.stream().anyMatch(actor -> actor.getNacao() != null
                && !player.isNacao(actor.getNacao()) && actor.getAcaoSize() > 0);
        boolean proximity = control.services.CityDevelopment.hasProximity(game);
        return new HintContext(true, ownArmy, ownNavy, proximity, game.getTurno() == 0 && game.isNationPackages(), shared);
    }
}
