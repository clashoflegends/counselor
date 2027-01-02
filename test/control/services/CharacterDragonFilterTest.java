package control.services;

import model.Habilidade;
import model.Jogador;
import model.Nacao;
import model.Personagem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CharacterDragonFilterTest {
    @Test void matchesTheLivingRidersNationRatherThanTheDragonsOwnNation() {
        Jogador player = new Jogador();
        Nacao mine = new Nacao(); mine.setCodigo("mine"); player.addNacao(mine);
        Nacao other = new Nacao(); other.setCodigo("other");
        Personagem rider = new Personagem(); rider.setVida(100); rider.setNacao(mine);
        Personagem dragon = new Personagem(); dragon.setVida(100); dragon.setNpc(true);
        dragon.setNacao(other); dragon.setLider(rider);
        assertFalse(PersonagemConverter.isMyDragon(dragon, player));
        Habilidade race = new Habilidade(); race.setCodigo(";RDR;"); dragon.addHabilidade(race);
        assertTrue(PersonagemConverter.isMyDragon(dragon, player));
        dragon.setNacao(mine); rider.setNacao(other);
        assertFalse(PersonagemConverter.isMyDragon(dragon, player));
        player.addNacao(other);
        assertTrue(PersonagemConverter.isMyDragon(dragon, player));
        rider.setVida(0);
        assertFalse(PersonagemConverter.isMyDragon(dragon, player));
        rider.setVida(100); dragon.setLider(null);
        assertFalse(PersonagemConverter.isMyDragon(dragon, player));
        dragon.setLider(rider); dragon.setVida(0);
        assertFalse(PersonagemConverter.isMyDragon(dragon, player));
    }
}
