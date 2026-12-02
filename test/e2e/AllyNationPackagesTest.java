package e2e;

import control.MapaControler;
import control.services.SharedOrdersRefresh;
import gui.subtabs.SubTabOrdem;
import gui.tabs.TabNacoesGui;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import model.*;
import org.junit.jupiter.api.Test;
import persistenceCommons.SettingsManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class AllyNationPackagesTest {
    private static Object field(Object owner, String name) throws Exception {
        Field f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    @Test void importedPackagesAreVisibleReadOnlyAndNeverLeakIntoOtherNationSelections() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        var world = TestWorld.load();
        var game = world.getPartida();
        var previousMap = world.getMapaControler();
        var me = game.getJogadorAtivo();
        var own = me.getNacoes().values().iterator().next();
        var ally = world.getNacoes().values().stream().filter(n -> !me.isNacao(n)).findFirst().orElseThrow();
        boolean ownActive = own.isAtiva(), allyActive = ally.isAtiva();
        Jogador previousOwner = ally.getOwner();
        int turn = game.getTurno();
        var previousGsp = game.getHabilidades().get(";GSP;");
        var ownActions = new TreeMap<>(own.getAcoes());
        var allyActions = new TreeMap<>(ally.getAcoes());
        var settings = SettingsManager.getInstance();
        String loadOthers = settings.getConfig("LoadActionsOtherNations", null);
        String filter = settings.getConfig("GuiFilterNation", null);
        Ordem pack = new Ordem();
        pack.setCodigo("test-nation-package"); pack.setNumero(105);
        pack.setNome("Shared city package"); pack.setDescricao("Shared city package");
        pack.setTipoPersonagem("N"); pack.setTipo("Automatic");
        pack.setRequisitos(""); pack.setDificuldade("0"); pack.setAjuda("");
        pack.setParametrosIde(new String[0]); pack.setParametrosIdeDisplay(new String[0]);
        var previousOrder = world.getOrdens().put(pack.getCodigo(), pack);
        try {
            own.setAtiva(true); ally.setAtiva(true);
            Jogador sharedOwner = new Jogador(); sharedOwner.setId(987654); sharedOwner.addNacao(ally);
            ally.setOwner(sharedOwner);
            game.setTurno(0);
            Habilidade gsp = new Habilidade(); gsp.setCodigo(";GSP;"); gsp.setValor(10); game.addHabilidade(gsp);
            settings.setConfig("LoadActionsOtherNations", "allow");
            settings.setConfig("GuiFilterNation", "0");
            own.remAcoes(); ally.remAcoes();
            game.setJogadorAtivo(ally.getOwner());
            Comando shared = new Comando(); shared.setInfos(game);
            shared.addComando(ally, pack, List.of("1010"), List.of("Selected city 1010"), null);
            game.setJogadorAtivo(me);
            var prepared = SharedOrdersRefresh.prepare(shared, game, List.of(own, ally), Map.of(pack.getCodigo(), pack));
            SharedOrdersRefresh.apply(prepared, new java.util.HashMap<>(), (order, nation) -> 0);
            own.setAcao(0, TestWorld.buildOrder(own, pack, "Own selection"));
            SwingUtilities.invokeAndWait(() -> {
                try {
                    // Exercise the real Nations tab without a desktop map window.
                    MapaControler map = new MapaControler(new javax.swing.JPanel()) {
                        @Override public void printTag(Local hex) { }
                        @Override public void remMovementTag() { }
                    };
                    world.setMapaControler(map);
                    new gui.MainMapaGui();
                    TabNacoesGui tab = new TabNacoesGui("Nations", "", map);
                    SubTabOrdem panel = (SubTabOrdem) field(tab, "stOrdens");
                    tab.doMudaNacao(ally);
                    assertSame(ally, panel.getActor().getNacao());
                    assertTrue(panel.isReadOnly());
                    assertEquals(pack.getDescricao(), panel.getOrdemLista().getValueAt(0, 0));
                    assertEquals("Selected city 1010", panel.getOrdemLista().getValueAt(0, 1));
                    for (String button : List.of("jbOk", "jbClear", "jbRepeat", "jbDoagain")) {
                        assertFalse(((JButton) field(panel, button)).isEnabled(), button);
                    }
                    assertTrue(panel.getOrdemLista().isEnabled(), "saved rows remain selectable");
                    tab.doMudaNacao(own);
                    assertFalse(panel.isReadOnly());
                    assertTrue(((JButton) field(panel, "jbClear")).isEnabled());
                    assertEquals("Own selection", panel.getOrdemLista().getValueAt(0, 1));
                    tab.doMudaNacao(ally);
                    assertTrue(panel.isReadOnly(), "switching back must restore the ownership gate");
                    game.getHabilidades().remove(";GSP;"); tab.doMudaNacao(ally);
                    assertFalse(panel.getOrdemLista().isEnabled(), "custom packages must be enabled");
                    game.addHabilidade(gsp);
                    game.setTurno(1); tab.doMudaNacao(ally);
                    assertFalse(panel.getOrdemLista().isEnabled(), "package browsing is setup-only");
                    game.setTurno(0); ally.remAcoes(); tab.doMudaNacao(ally);
                    assertFalse(panel.getOrdemLista().isEnabled(), "no stale package details for an unloaded nation");
                } catch (Exception ex) { throw new AssertionError(ex); }
            });
        } finally {
            game.setJogadorAtivo(me); game.setTurno(turn);
            world.setMapaControler(previousMap);
            own.setAtiva(ownActive); ally.setAtiva(allyActive);
            Field ownerField = Nacao.class.getDeclaredField("jogador"); ownerField.setAccessible(true);
            ownerField.set(ally, previousOwner); // stripped reports legitimately have no owner
            game.getHabilidades().remove(";GSP;");
            if (previousGsp != null) game.addHabilidade(previousGsp);
            own.remAcoes(); own.getAcoes().putAll(ownActions);
            ally.remAcoes(); ally.getAcoes().putAll(allyActions);
            world.getOrdens().remove(pack.getCodigo());
            if (previousOrder != null) world.getOrdens().put(pack.getCodigo(), previousOrder);
            if (loadOthers == null) settings.removeConfig("LoadActionsOtherNations");
            else settings.setConfig("LoadActionsOtherNations", loadOthers);
            if (filter == null) settings.removeConfig("GuiFilterNation"); else settings.setConfig("GuiFilterNation", filter);
        }
    }
}
