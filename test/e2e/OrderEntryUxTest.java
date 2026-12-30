package e2e;

import baseLib.GenericoComboObject;
import control.facade.WorldFacadeCounselor;
import control.support.ActorInterfacePersonagem;
import gui.services.ComponentFactory;
import gui.subtabs.SubTabCoordenadas;
import java.util.List;
import javax.swing.SwingUtilities;
import model.Habilidade;
import model.Local;
import model.Ordem;
import model.Personagem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderEntryUxTest {
    @Test
    void reopeningAnEnteredAssassinationKeepsTheActorComboSelection() throws Exception {
        var world = TestWorld.load();
        Personagem pc = (Personagem) TestWorld.freshPersonagem(world);
        int natural = pc.getPericiaAgenteNatural(), modified = pc.getPericiaAgente();
        Ordem previous = world.getOrdens().get("615");
        Habilidade previousFlag = world.getPartida().getHabilidades().get(";GAR;");
        try {
            Ordem assassination = new Ordem(); assassination.setCodigo("615"); assassination.setNumero(1615);
            assassination.setNome("Assass"); assassination.setDescricao("Assassinate Character");
            assassination.setAgente(true); assassination.setTipo("Per"); assassination.setTipoPersonagem("A");
            assassination.setRequisitos("None"); assassination.setParametrosIde(new String[]{"Personagem_Local_NoNacao"});
            world.getOrdens().put("615", assassination);
            Habilidade minimum = new Habilidade(); minimum.setCodigo(";GAR;"); minimum.setValor(85);
            world.getPartida().addHabilidade(minimum); pc.setPericiaAgenteNatural(40); pc.setPericiaAgente(40);
            pc.setAcao(0, TestWorld.buildOrder(pc, assassination, "Target"));
            var actor = new ActorInterfacePersonagem(); actor.setPersonagem(pc);
            var choices = actor.getOrdemComboModel(0, false);
            int index = actor.getOrdemComboIndex(0, choices);
            assertSame(assassination, ((GenericoComboObject) choices.getElementAt(index)).getObject());
        } finally {
            pc.remAcoes(); pc.setPericiaAgenteNatural(natural); pc.setPericiaAgente(modified);
            if (previous == null) world.getOrdens().remove("615"); else world.getOrdens().put("615", previous);
            if (previousFlag == null) world.getPartida().getHabilidades().remove(";GAR;");
            else world.getPartida().addHabilidade(previousFlag);
        }
    }

    @Test
    void rebuiltMappingPickerPreservesAStillValidSavedTarget() throws Exception {
        WorldFacadeCounselor world = TestWorld.load();
        List<Local> hexes = world.getLocais().values().stream().limit(2).toList();
        Local oldOrigin = hexes.get(0), projected = hexes.get(1);
        SwingUtilities.invokeAndWait(() -> {
            var factory = new ComponentFactory();
            factory.setActor(new ActorInterfacePersonagem() {
                @Override public Local getLocal() { return oldOrigin; }
                @Override public Local getParameterOrigin(Ordem order) { return projected; }
            });
            Ordem mapping = new Ordem(); mapping.setCodigo("970"); mapping.setNumero(1970);
            mapping.setParametrosIde(new String[]{"Coordenada_8W"});
            var picker = (SubTabCoordenadas) factory.getParametroComponent("Coordenada_8W",
                    oldOrigin.getCoordenadas(), oldOrigin.getCoordenadas(), mapping);
            assertEquals(oldOrigin.getCodigo(), picker.getCoordenadaSelected().getComboId(),
                    "A saved target distinct from the new origin must remain selected");
        });
    }
}
