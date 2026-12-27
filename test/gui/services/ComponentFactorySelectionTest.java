package gui.services;

import baseLib.GenericoComboBoxModel;
import control.support.ActorInterfacePersonagem;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import model.Ordem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ComponentFactorySelectionTest {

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
}
