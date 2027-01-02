package gui.services;

import baseLib.GenericoComboBoxModel;
import control.support.ActorInterfacePersonagem;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.JFormattedTextField;
import model.Ordem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ComponentFactorySelectionTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void troopTransferKeepsOnlyOwnCommandersAndGarrison(boolean all) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var hex = new model.Local();
            var nation = new model.Nacao();
            var actor = new ActorInterfacePersonagem();
            for (String code : new String[]{"ulf w", "hugh", "jason", "other"}) {
                var pc = new model.Personagem();
                pc.setCodigo(code);
                pc.setNome(code);
                pc.setNacao(code.equals("jason") ? new model.Nacao() : nation);
                pc.setPericiaComandanteNatural(code.equals("other") ? 0 : 40);
                pc.setLocal(hex);
                hex.getPersonagens().put(code, pc);
                if (code.equals("ulf w")) actor.setPersonagem(pc);
            }
            var factory = new ComponentFactory();
            factory.setActor(actor);
            factory.setAllSelected(all);
            Ordem order = new Ordem();
            order.setCodigo("424");
            String control = "Personagem_Comandante_Ex";
            var combo = (JComboBox<?>) factory.getParametroComponent(control, "hugh", "jason", order);
            assertFalse(combo.isEditable());
            assertEquals(3, combo.getItemCount());
            assertNull(combo.getSelectedItem());
            var distinct = (JComboBox<?>) factory.getParametroComponent(control, "hugh", "hugh ", order);
            assertNull(distinct.getSelectedItem());
            for (String id : new String[]{"ulf w", "hugh", "Guarnicao"}) {
                var restored = (JComboBox<?>) factory.getParametroComponent(control, "old name", id, order);
                assertEquals(id, ((baseLib.IBaseModel) restored.getSelectedItem()).getComboId());
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"130", "132"})
    void onlyHideOtherWidensTheFriendlyPicker(String code) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var factory = new ComponentFactory();
            factory.setActor(new ActorInterfacePersonagem() {
                @Override public GenericoComboBoxModel getPersonagensComboModel(int filter) {
                    assertEquals("130".equals(code) ? 2 : 8, filter);
                    return new GenericoComboBoxModel(new String[0][0]);
                }
            });
            Ordem order = new Ordem();
            order.setCodigo(code);
            order.setNumero(1160);
            var combo = (JComboBox<?>) factory.getParametroComponent("Personagem_Local_Friend", "Aemond", "", order);
            assertTrue(combo.isEditable());
            assertEquals("Aemond", combo.getSelectedItem().toString());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Missing nation", "Known nation"})
    void emptyNoneditableModelRemainsUnselected(String saved) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<?> combo = build(new String[0][0], "Nacao_Ally", saved);
            assertEquals(0, combo.getItemCount());
            assertEquals(-1, combo.getSelectedIndex());
            assertNull(combo.getSelectedItem());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Missing nation", "Known nation"})
    void populatedModelKeepsDefaultAndRestoresKnownSelection(String saved) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<?> combo = build(new String[][]{{"First nation", "1"}, {"Known nation", "2"}},
                    "Nacao_Ally", saved);
            assertEquals(2, combo.getItemCount());
            assertEquals("Known nation".equals(saved) ? 1 : 0, combo.getSelectedIndex());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"Personagem_Local", "Personagem_Comandante_Ex"})
    void editableModelPreservesTypedValueEvenWithoutCandidates(String control) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<?> combo = build(new String[0][0], control, "New commander");
            assertTrue(combo.isEditable());
            assertEquals(1, combo.getItemCount());
            assertEquals(0, combo.getSelectedIndex());
            assertEquals("New commander", combo.getSelectedItem().toString());
        });
    }

    private JComboBox<?> build(String[][] rows, String control, String saved) {
        var model = new GenericoComboBoxModel(rows);
        var actor = new ActorInterfacePersonagem() {
            @Override public GenericoComboBoxModel getNacaoAllyComboModel() { return model; }
            @Override public GenericoComboBoxModel getPersonagensComboModel(int filter) { return model; }
        };
        var factory = new ComponentFactory();
        factory.setActor(actor);
        factory.setAllSelected(true);
        return (JComboBox<?>) factory.getParametroComponent(control, saved, "", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Produto_Metal", "Produto_Armadura"})
    void recruitmentSelectsExistingNoneByIdAndPreservesSavedEquipment(String control) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (String code : new String[]{"411", "413"}) {
                var factory = new ComponentFactory();
                factory.setActor(new ActorInterfacePersonagem() {
                    @Override public GenericoComboBoxModel getProdutoComboModel(int filter) {
                        return new GenericoComboBoxModel(new String[][]{{"Bronze", "br"}, {"Rusted/None", "no"}});
                    }
                });
                Ordem order = new Ordem(); order.setCodigo(code);
                var fresh = (JComboBox<?>) factory.getParametroComponent(control, "", "", order);
                assertEquals("Rusted/None", fresh.getSelectedItem().toString());
                assertEquals("Bronze", fresh.getItemAt(0).toString(), "Keep the existing alphabetical model");
                var saved = (JComboBox<?>) factory.getParametroComponent(control, "Old translated name", "br", order);
                assertEquals("Bronze", saved.getSelectedItem().toString());
                order.setCodigo("470");
                var other = (JComboBox<?>) factory.getParametroComponent(control, "", "", order);
                assertEquals("Bronze", other.getSelectedItem().toString());
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"320", "325"})
    void salesUseMaximumDefaultsWithoutAccessingAnActorOrStores(String code) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var factory = new ComponentFactory();
            Ordem order = new Ordem(); order.setCodigo(code);
            String control = "320".equals(code) ? "Quantidade" : "Percentage";
            var fresh = (JFormattedTextField) factory.getParametroComponent(control, "", "", order);
            assertEquals("320".equals(code) ? "999999" : "100", fresh.getText());
            var saved = (JFormattedTextField) factory.getParametroComponent(control, "27", "27", order);
            assertEquals("27", saved.getText());
            var zero = (JFormattedTextField) factory.getParametroComponent(control, "0", "0", order);
            assertEquals("0", zero.getText());
            var old = (JFormattedTextField) factory.getParametroComponent(control, "", "42", order);
            assertEquals("42", old.getText());
        });
    }
}
