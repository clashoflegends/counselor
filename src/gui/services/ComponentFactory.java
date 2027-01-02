/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package gui.services;

import baseLib.GenericoComboBoxModel;
import baseLib.IBaseModel;
import business.facade.ExercitoFacade;
import control.MapaControler;
import control.OrdemControler;
import control.services.OrderEntryRules;
import control.support.ActorInterface;
import gui.accessories.DialogHexView;
import gui.charts.ChartBar;
import gui.charts.ChartGauge;
import gui.charts.ChartLine;
import gui.charts.ChartPie;
import gui.charts.DataSetForChart;
import gui.components.DialogTextArea;
import gui.components.JLabelGradient;
import gui.subtabs.CidadeAlvoPicker;
import gui.subtabs.SubTabCoordenadas;
import gui.subtabs.SubTabDirecao;
import gui.subtabs.SubTabDirecaoExercito;
import gui.subtabs.SubTabDirecaoExercitoPreview;
import gui.subtabs.SubTabRelacionamento;
import gui.subtabs.SubTabTropas;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.io.Serializable;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JTextField;
import model.Exercito;
import model.Ordem;
import msgs.BaseMsgs;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jfree.chart.ui.UIUtils;
import persistenceCommons.BundleManager;
import persistenceCommons.SettingsManager;
import persistenceCommons.SysApoio;

/**
 *
 * @author jmoura
 */
public class ComponentFactory implements Serializable {

    private static final Log log = LogFactory.getLog(ComponentFactory.class);
    private static final BundleManager labels = SettingsManager.getInstance().getBundleManager();
    private ActorInterface actor;
    private boolean allSelected = false;
    private MapaControler mapaControler;
    private OrdemControler ordemControl;
    // Constantes para busca das chaves no banco.
    private static final String ALIANCA = "Alianca"; //combo: alliance type (Black Servants / Neutrals / Free Peoples)
    private static final String ARTEFATO_CARRIED = "Artefato_Carried"; //combo: artifacts the actor carries (ALL = every artifact)
    private static final String ARTEFATO_CARRIED_SCRY = "Artefato_Carried_Scry"; //combo: actor's carried scrying artifacts (ALL = every artifact)
    private static final String ARTEFATO_CARRIED_SUMMON = "Artefato_Carried_Summon"; //combo: actor's carried summon artifacts (ALL = every artifact)
    private static final String ARTEFATO_CARRIED_DRAGONEGG = "Artefato_Carried_Dragonegg"; //combo: actor's carried dragon-egg artifacts (ALL = every artifact)
    private static final String ARTEFATO_NACAO_DROP = "Artefato_Nacao_Drop"; //combo: artifacts the nation owns
    private static final String ARTEFATO_NONACAO = "Artefato_NoNacao"; //combo: artifacts the nation does NOT own (ALL = every artifact)
    private static final String ARTEFATO_ALL = "Artefato_All"; //combo: every artifact
    private static final String CIDADE_ANY = "Cidade_Any"; //combo: a city (ALL = type a 4-digit hex)
    private static final String CIDADE_NACAO = "Cidade_Nacao"; //combo: one of the nation's cities (ALL = type a 4-digit hex)
    private static final String CIDADE_NEWCAPITAL = "Cidade_NewCapital"; //combo: nation's own big cities to relocate the capital (ALL = 4-digit hex)
    private static final String COORDENADA = "Coordenada"; //map hex picker, unlimited range, land only
    private static final String COORDENADAW = "CoordenadaW"; //map hex picker, unlimited range, all hexes incl. water
    private static final String COORDENADAC = "Coordenadac"; //map hex picker, unlimited range, land cities only
    private static final String COORDENADAX = "Coordenadax"; //map hex picker, unlimited range, all hexes incl. water, non-city only
    private static final String COORDENADA_3 = "Coordenada_3"; //map hex picker, range 3, land only
    private static final String COORDENADA_3C = "Coordenada_3c"; //map hex picker, range 3, land cities only
    private static final String COORDENADA_3X = "Coordenada_3x"; //map hex picker, range 3, land non-city only
    private static final String COORDENADA_3W = "Coordenada_3w"; //map hex picker, range 3, land only
    private static final String COORDENADA_5 = "Coordenada_5"; //map hex picker, range 5, land only
    private static final String COORDENADA_5C = "Coordenada_5c"; //map hex picker, range 5, land cities only
    private static final String COORDENADA_5X = "Coordenada_5x"; //map hex picker, range 5, land non-city only
    private static final String COORDENADA_5W = "Coordenada_5w"; //map hex picker, range 5, land only
    private static final String COORDENADA_8 = "Coordenada_8"; //map hex picker, range 8, land only
    private static final String COORDENADA_8C = "Coordenada_8c"; //map hex picker, range 8, land cities only
    private static final String COORDENADA_8X = "Coordenada_8x"; //map hex picker, range 8, land non-city only
    private static final String COORDENADA_8W = "Coordenada_8W"; //map hex picker, range 8, all hexes incl. water
    private static final String COORDENADA_12 = "Coordenada_12"; //map hex picker, range 12, land only
    private static final String COORDENADA_12C = "Coordenada_12c"; //map hex picker, range 12, land cities only
    private static final String COORDENADA_12X = "Coordenada_12x"; //map hex picker, range 12, land non-city only
    private static final String COORDENADA_12W = "Coordenada_12w"; //map hex picker, range 12, land only
    private static final String COORDENADA_NAVIO = "Coordenada_Navio"; //free-text 4-digit hex (ship target)
    private static final String DIRECAO = "Direcao"; //combo: compass direction
    private static final String DIRECAO_EX = "Direcao_Ex"; //army movement/direction picker
    private static final String DIRECAO_3 = "Direcao_3"; //direction picker, range 3
    private static final String EVASIVO = "Evasivo"; //combo: Normal / Evasive
    private static final String MALE_FEMALE = "Male_Female"; //combo: Male / Female
    private static final String MAGIA_ALL = "Magia_All"; //combo: spells the actor does NOT know
    private static final String MAGIA_KNOWN = "Magia_Known"; //combo: spells the actor knows (for this order)
    private static final String MAGIA_PRE = "Magia_Pre"; //combo: spells the actor can learn (ALL = broader list)
    private static final String NACAO = "Nacao"; //combo: a nation, excluding the actor's own
    private static final String NACAO_ALLY = "Nacao_Ally"; //combo: an allied nation
    private static final String NACAO_RELACIONAMENTO = "Nacao_Relacionamento"; //relationship editor toward another nation
    private static final String NOME = "Nome"; //free-text name input (max 20, first letter uppercased)
    private static final String NOVACIDADE5 = "NovaCidade"; //two-in-one: name + hex (range-5 non-city) for a new city
    private static final String NOVACIDADE8 = "NovaCidade_8"; //two-in-one: name + hex (range-8 non-city) for a new city
    private static final String NOMEGENDER = "NomeGender"; //two-in-one: name + gender (M/F)
    private static final String NO_VALUE = "None"; //no parameter (throws NOT.IMPLEMENTED; hides a spell param)
    private static final String OURO = "Ouro"; //integer input: gold (0-999999)
    private static final String PERCENTAGE = "Percentage"; //integer input: percent (1-100, default 100)
    private static final String PERSONAGEM_LOCAL_EX_COMANDANTE = "Personagem_Comandante_Ex"; //in hex, PCs= army-commanders of any nation + "Garrison" option (actor removed only if it leads an army)
    private static final String PERSONAGEM_LOCAL = "Personagem_Local"; //in hex, PCs= all minus actor (mine + friendly + neutrals + enemies)
    private static final String PERSONAGEM_LOCAL_SELF = "Personagem_Local_Self"; //in hex, PCs= all plus actor (mine + friendly + neutrals + enemies)
    private static final String PERSONAGEM_LOCAL_NACAO = "Personagem_Local_Nacao"; //in hex, PCs= mine minus actor (friendly, neutrals and enemies excluded)
    private static final String PERSONAGEM_LOCAL_NACAO_NONHERO = "Personagem_Local_Nacao_Nonhero"; //in hex, PCs= mine non-heroes plus actor (friendly, neutrals and enemies excluded)
    private static final String PERSONAGEM_LOCAL_NONACAO = "Personagem_Local_NoNacao"; //in hex, PCs= other nations not allied = enemies + neutrals (mine, friendly and actor excluded)
    private static final String PERSONAGEM_LOCAL_FRIEND = "Personagem_Local_Friend"; //in hex, PCs= mine minus actor plus friendly (neutrals and enemies excluded)
    private static final String PERSONAGEM_LOCAL_FRIEND_SELF = "Personagem_Local_Friend_Self"; //in hex, PCs= mine plus actor plus friendly (neutrals and enemies excluded)
    private static final String PERSONAGEM_ENEMY = "Personagem_Enemy"; //whole map, PCs= not my nation (allies + neutrals + enemies; mine and actor excluded)
    private static final String PERSONAGEM_NACAO = "Personagem_Nacao"; //whole map, PCs= mine minus actor (no enemies, no friends)
    private static final String PERSONAGEM_REFEM = "Personagem_Refem"; //NOT IMPLEMENTED (empty case)
    private static final String PERSONAGEM_REFEM_ENEMY = "Personagem_Refem_Enemy"; //NOT IMPLEMENTED (empty case)
    private static final String PRODUTO = "Produto"; //combo: scenario products, excluding gold
    private static final String PRODUTO_ALL = "Produto_All"; //combo: scenario products, including gold
    private static final String PRODUTO_ARMADURA = "Produto_Armadura"; //combo: armor products
    private static final String PRODUTO_WEAPON = "Produto_Metal"; //combo: weapon/metal products
    private static final String QUANTIDADE = "Quantidade"; //integer input: quantity (0-999999)
    private static final String RELACIONAMENTO_MUDA = "Relacionamento_Muda"; //combo: Improve / Worsen relationship
    private static final String REFEM = "Refem"; //empty case (hostage, not implemented)
    private static final String SIM_NAO = "Sim_Nao"; //combo: Yes / No
    private static final String TATICA = "Tatica"; //combo: battle tactics from the scenario
    private static final String TERRENO = "Terreno"; //combo: terrain types from the scenario
    private static final String TEXTO_20 = "Texto_20"; //free-text input (max 20 chars)
    private static final String TROPA_TIPO = "Tropa_Tipo"; //combo: troop types the nation can recruit (ALL = every type)
    private static final String TROPA_TIPO_BASIC = "Tropa_Tipo_Basic"; //combo: basic troop types the nation can recruit (ALL = every type)
    private static final String TROPA_TABLE = "Tropa_Table"; //table: scenario troop types + quantity (army)
    private static final String TROPA_TABLE_TR = "Tropa_Table_Tr"; //table: transferable troop types + quantity
    private static final String TROPA_TABLE_GARRISON = "Tropa_Table_Garrison"; //table: garrison troop types + quantity
    private static final String VARIADO = "Variado"; //varies - built specifically in the GUI, not here
    // Deprecated parameter tokens renamed 2026-07-19 (see KI-026). Kept ONLY so pre-rename EGFs still open
    // (the controle string is serialized inside the Cenario in each EGF). Retire no earlier than 2027-07-01:
    // remove these + their paired fall-through case labels once no old EGFs are in circulation.
    private static final String PERSONAGEM_LOCAL_NACAO_DEPR = "Personagem_Nacao_Local";
    private static final String PERSONAGEM_LOCAL_NACAO_NONHERO_DEPR = "Personagem_Nacao_Nonhero_Local";
    private static final String PERSONAGEM_ENEMY_DEPR = "Personagem_NoNacao";
    private static final String PERSONAGEM_REFEM_ENEMY_DEPR = "Personagem_Refem_NoNacao";

    /**
     * Prepara o componente do parametro da ordem [JComboBox ou
     * JFormattedTextField]
     *
     * @param controle
     * @return componente
     */
//    private Component get ParametroComponent(String controle, String vlInicial,
//            Ordem ordemSelecionada, Ordem ordemGravada) {
    public Component getParametroComponent(String controle, String vlInicialDisplay, String vlDefaultId,
            Ordem ordemSelecionada) {

        Component cNovo = null;
        switch (controle) {
            case ALIANCA: {
                //Alianca
                //FIXME: carregar do cenario, nao utilizada no grecia
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(
                        new String[][]{
                            {labels.getString("ALIANCA.SERVOS.NEGROS"), "sn"},
                            {labels.getString("ALIANCA.NEUTROS"), "ne"},
                            {labels.getString("ALIANCA.POVOS.LIVRES"), "pl"}
                        }));
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_ALL: {
                //Artefato-All
                //é um combo com TODOS os artefatos
                JComboBox cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_CARRIED: {
                //Artefato-Carried
                //é um combo com os artefatos que o actor possui
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(1));
                }
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_CARRIED_SCRY: {
                //Artefato-Carried
                //é um combo com os artefatos que o actor possui
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(4));
                }
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_CARRIED_SUMMON: {
                //Artefato-Carried
                //é um combo com os artefatos que o actor possui
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(5));
                }
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_CARRIED_DRAGONEGG: {
                //Artefato-Carried
                //é um combo com os artefatos que o actor possui
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(6));
                }
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_NACAO_DROP: {
                //Artefato-Nacao-Drop
                //é um combo com os artefatos que a nacao possui
                JComboBox cbTemp = new JComboBox(getActor().getArtefatoComboModel(2));
                cNovo = cbTemp;
                break;
            }
            case ARTEFATO_NONACAO: {
                //Artefato-NoNacao
                //é um combo com os artefatos que a nacao NAO possui
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getArtefatoComboModel(3));
                }
                cNovo = cbTemp;
                break;
            }
            case CIDADE_ANY:
                //Cidade-ANY
                if (isAllSelected()) {
                    //Inputbox
                    JFormattedTextField jtTemp = new JFormattedTextField(
                            SysApoio.createFormatter("####"));
                    jtTemp.setName("jtCidadeAny"); // NOI18N
                    jtTemp.setColumns(4);
                    cNovo = jtTemp;
                } else {
                    //é um combo com o model com os personagens conhecidos no local da mesma nacao
                    //filterable city picker (type name or coord, sort toggle, pick-on-map) - UI only,
                    //still serializes the city coordinate. See CidadeAlvoPicker.
                    cNovo = new CidadeAlvoPicker(getActor().getCidadeComboModel(0), getMapaControler(), "CITY.PICK.MAP.HINT.ANY");
                }
                break;
            case CIDADE_NACAO:
                //Cidade-Nacao
                if (isAllSelected()) {
                    //Inputbox
                    JFormattedTextField jtTemp = new JFormattedTextField(
                            SysApoio.createFormatter("####"));
                    jtTemp.setName("jtCidadeNacao"); // NOI18N
                    jtTemp.setColumns(4);
                    cNovo = jtTemp;
                } else {
                    //é um combo com o model com os personagens conhecidos no local da mesma nacao
                    cNovo = new CidadeAlvoPicker(getActor().getCidadeComboModel(1), getMapaControler(), "CITY.PICK.MAP.HINT.NACAO");
                }
                break;
            case CIDADE_NEWCAPITAL: {
                //Cidade-NewCapital: restrict the choice to the nation's own large cities
                //(burg/metropolis). The combo serializes the selection via getComboId() = the
                //4-digit coordinate, matching the legacy free-text field and the server parse.
                if (isAllSelected()) {
                    //fallback to the legacy 4-digit free-text field (e.g. no eligible city found)
                    JFormattedTextField jtTemp = new JFormattedTextField(
                            SysApoio.createFormatter("####"));
                    jtTemp.setName("jtCidadeNewCapital"); // NOI18N
                    jtTemp.setColumns(4);
                    cNovo = jtTemp;
                } else {
                    //filterable city picker (type name or coord, sort, pick-on-map) over the nation's
                    //own large cities; UI only, still serializes the coordinate. See CidadeAlvoPicker.
                    cNovo = new CidadeAlvoPicker(getActor().getCidadeComboModel(2), getMapaControler(), "CITY.PICK.MAP.HINT.BIG");
                }
                break;
            }
            case COORDENADA: {
                //Coordenada
                //Novo combobox com locais dentro do range
                final int range = 9999;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADAC: {
                //Coordenada, cities only
                //Novo combobox com locais dentro do range
                final int range = 9999;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 1, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADAX: {
                //Coordenada, hide cities
                //Novo combobox com locais dentro do range
                final int range = 9999;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), true, 2, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADAW: {
                //Coordenada
                //Novo combobox com locais dentro do range
                final int range = 9999;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), true, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_3: {
                //Coordenada-3
                //combobox com locais dentro do range
                final int range = 3;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_3C: {
                //Coordenada-3, cities only
                //combobox com locais dentro do range, exclude cities
                final int range = 3;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 1, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_3X: {
                //Coordenada-3, hide cities
                //combobox com locais dentro do range, exclude cities
                final int range = 3;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 2, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_3W: {
                //Coordenada-3, hide cities
                //combobox com locais dentro do range, exclude cities
                final int range = 3;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_5: {
                //Coordenada-5
                //Novo combobox com locais dentro do range
                final int range = 5;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_5C: {
                //Coordenada-5
                //Novo combobox com locais dentro do range
                final int range = 5;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 1, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_5X: {
                //Coordenada-5
                //Novo combobox com locais dentro do range
                final int range = 5;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 2, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_5W: {
                //Coordenada-5
                //Novo combobox com locais dentro do range
                final int range = 5;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_8: {
                //Coordenada-8
                //Novo combobox com locais dentro do range
                final int range = 8;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_8C: {
                //Coordenada-8
                //Novo combobox com locais dentro do range
                final int range = 8;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 1, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_8X: {
                //Coordenada-8
                //Novo combobox com locais dentro do range
                final int range = 8;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 2, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_8W: {
                //Coordenada-8
                //Novo combobox com locais dentro do range
                final int range = 8;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), true, 0, this.getMapaControler());
                if (ordemSelecionada != null && "970".equals(ordemSelecionada.getCodigo())) {
                    jpTemp.showSavedMapTarget(vlDefaultId);
                }
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_12: {
                //Coordenada-12
                //Novo combobox com locais dentro do range
                final int range = 12;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_12C: {
                //Coordenada-12
                //Novo combobox com locais dentro do range
                final int range = 12;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 1, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_12X: {
                //Coordenada-12
                //Novo combobox com locais dentro do range
                final int range = 12;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 2, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_12W: {
                //Coordenada-12
                //Novo combobox com locais dentro do range
                final int range = 12;
                SubTabCoordenadas jpTemp = new SubTabCoordenadas(vlDefaultId, getActor().getParameterOrigin(ordemSelecionada),
                        range, isAllSelected(), false, 0, this.getMapaControler());
                cNovo = jpTemp;
                break;
            }
            case COORDENADA_NAVIO: {
                //Coordenada-Navio
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(
                        SysApoio.createFormatter("####"));
                jtTemp.setName("jtCoordenadaNavio"); // NOI18N
                jtTemp.setColumns(4);
                cNovo = jtTemp;
                break;
            }
            case DIRECAO: {
                //Direcao
                //é um combo com as direcoes validas
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(BaseMsgs.direcoes));
                cNovo = cbTemp;
                break;
            }
            case DIRECAO_EX: {
                //Direcao-Ex
                //PENDING: Fazer uma rosa dos ventos?
                cNovo = "classic".equals(SettingsManager.getInstance().getConfig("ArmyMovementEditor", "preview"))
                        ? new SubTabDirecaoExercito(vlInicialDisplay, getActor(), getMapaControler(),
                                ordemSelecionada, isAllSelected())
                        : new SubTabDirecaoExercitoPreview(vlInicialDisplay, getActor(), getMapaControler(),
                                ordemSelecionada, isAllSelected());
                break;
            }
            case DIRECAO_3: {
                //Direcao-Ex
                //PENDING: Fazer uma rosa dos ventos?
                SubTabDirecao jpTemp = new SubTabDirecao(
                        vlInicialDisplay, this.getActor().getLocal(), 3, false, this.getMapaControler(), isAllSelected());
                cNovo = jpTemp;
                break;
            }
            case EVASIVO: {
                //Evasivo
                //é um combo male/female
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(
                        new String[][]{
                            {labels.getString("NORMAL"), "nr"},
                            {labels.getString("EVASIVO"), "EV"}
                        }));
                cNovo = cbTemp;
                break;
            }
            case MALE_FEMALE: {
                //M/F
                //é um combo male/female
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(
                        new String[][]{
                            {labels.getString("MASCULINO"), "m"},
                            {labels.getString("FEMININO"), "f"}
                        }));
                cNovo = cbTemp;
                break;
            }
            case MAGIA_ALL: {
                //Magia-All
                //é um combo com o model magia, todas as magias que o actor nao tem
                JComboBox cbTemp = new JComboBox(getActor().getFeiticoComboModel(0));
                cNovo = cbTemp;
                break;
            }
            case MAGIA_PRE: {
                //Magia-Pre
                //é um combo com o model magia, todas as magias que o actor pode aprender
                //PENDING: filtrar magias por pre-requisito, talvez livro.
                int filtro = 2;
                if (isAllSelected()) {
                    filtro = 1;
                }
                JComboBox cbTemp = new JComboBox(getActor().getFeiticoComboModel(filtro));
                cNovo = cbTemp;
                break;
            }
            case MAGIA_KNOWN: {
                //Magia-Known
                //é um combo com o model magia do actor para a ordem
                JComboBox cbTemp = new JComboBox(getActor().getFeiticoComboModelByOrdem(ordemSelecionada, isAllSelected()));
                cbTemp.setActionCommand("jcMagia");
                cbTemp.addActionListener(getOrdemControl());
                cNovo = cbTemp;
                break;
            }
            case NACAO: {
                //Nacao
                //é um combo com o model nacao, menos a nacao do actor
                JComboBox cbNacao = new JComboBox(getActor().getNacaoComboModel());
                cNovo = cbNacao;
                break;
            }
            case NACAO_ALLY: {
                //Nacao
                //é um combo com o model nacao, menos a nacao do actor
                JComboBox cbNacao = new JComboBox(getActor().getNacaoAllyComboModel());
                cNovo = cbNacao;
                break;
            }
            case NACAO_RELACIONAMENTO: {
                //Nacao_RELACIONAMENTO
                SubTabRelacionamento jpTemp = new SubTabRelacionamento(vlDefaultId, getActor().getNacao(),
                        getActor().getNacaoNoEnemySwornComboModel(), isAllSelected());
                cNovo = jpTemp;
                break;
            }
            case NOME: {
                //Nome
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(
                        SysApoio.createFormatterName("U*******************"));
                jtTemp.setColumns(20);
                cNovo = jtTemp;
                break;
            }
            case NOMEGENDER: {
                //Nome, Gender
                //two in one (name + hex)
                CompDuplo jtTemp = new CompDuplo();
                String[] vlDisplay = new String[2];
                if (vlInicialDisplay.contains(";")) {
                    vlDisplay = vlInicialDisplay.split(";");
                }
                String[] vlId = new String[2];
                if (vlDefaultId.contains(";")) {
                    vlId = vlDefaultId.split(";");
                }
                final Component nome = this.getParametroComponent(NOME, vlDisplay[0], vlId[0], ordemSelecionada);
                final Component hex = this.getParametroComponent(MALE_FEMALE, vlDisplay[1], vlId[1], ordemSelecionada);
                jtTemp.replaceA(nome);
                jtTemp.replaceB(hex);
                cNovo = jtTemp;
                break;
            }
            case NOVACIDADE5: {
                //Nome, Hex
                //two in one (name + hex)
                CompDuplo jtTemp = new CompDuplo();
                String[] vlDisplay = new String[2];
                if (vlInicialDisplay.contains(";")) {
                    vlDisplay = vlInicialDisplay.split(";");
                }
                String[] vlId = new String[2];
                if (vlDefaultId.contains(";")) {
                    vlId = vlDefaultId.split(";");
                }
                final Component nome = this.getParametroComponent(NOME, vlDisplay[0], vlId[0], ordemSelecionada);
                final Component hex = this.getParametroComponent(COORDENADA_5X, vlDisplay[1], vlId[1], ordemSelecionada);
                jtTemp.replaceA(nome);
                jtTemp.replaceB(hex);
                cNovo = jtTemp;
                break;
            }
            case NOVACIDADE8: {
                //Nome, Hex
                //two in one (name + hex)
                CompDuplo jtTemp = new CompDuplo();
                String[] vlDisplay = new String[2];
                if (vlInicialDisplay.contains(";")) {
                    vlDisplay = vlInicialDisplay.split(";");
                }
                String[] vlId = new String[2];
                if (vlDefaultId.contains(";")) {
                    vlId = vlDefaultId.split(";");
                }
                final Component nome = this.getParametroComponent(NOME, vlDisplay[0], vlId[0], ordemSelecionada);
                final Component hex = this.getParametroComponent(COORDENADA_8X, vlDisplay[1], vlId[1], ordemSelecionada);
                jtTemp.replaceA(nome);
                jtTemp.replaceB(hex);
                cNovo = jtTemp;
                break;
            }
            case NO_VALUE:
                //None
                //Nao deveria ocorrer nunca para uma ordem. Ocorre para algumas magias.
                //Esconder o parametro 1
                throw new UnsupportedOperationException(labels.getString("NOT.IMPLEMENTED"));
            case OURO: {
                //Ouro
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(SysApoio.createFormatterInteger(0, 999999));
                jtTemp.setName("jtOuro"); // NOI18N
                jtTemp.setColumns(5);
                cNovo = jtTemp;
                break;
            }
            case PERCENTAGE: {
                //Percentage
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(SysApoio.createFormatterInteger(1, 100));
                //jtTemp.setName("jtPercentage"); // NOI18N
                jtTemp.setColumns(3);
                jtTemp.setText("100");
                cNovo = jtTemp;
                break;
            }
            case PERSONAGEM_LOCAL_EX_COMANDANTE: {
                if (ordemSelecionada != null && "424".equals(ordemSelecionada.getCodigo())) {
                    // Even All cannot bypass the same-nation requirement. The generic restore
                    // defaults to index zero on a miss, which would redirect an old transfer.
                    GenericoComboBoxModel recipients = getActor().getTroopTransferRecipients();
                    JComboBox combo = new JComboBox(recipients);
                    combo.setSelectedIndex(-1);
                    for (int i = 0; i < recipients.getSize(); i++) {
                        IBaseModel candidate = (IBaseModel) recipients.getElementAt(i);
                        if (vlDefaultId != null && vlDefaultId.equals(candidate.getComboId())) {
                            combo.setSelectedIndex(i);
                            break;
                        }
                    }
                    return combo;
                }
                //Personagem-Comandante-Ex
                //é um combo com o model com os personagens da mesma nacao conhecidos que comandam exercitos
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(1));
                if (isAllSelected()) {
                    cbTemp.setEditable(true);
                }
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL: {
                //Personagem-Local
                //é um combo com o model com os personagens conhecidos no local, independente da nacao.
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(2));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_NACAO_DEPR: // deprecated alias (retire >= 2027-07-01, KI-026)
            case PERSONAGEM_LOCAL_NACAO: {
                //Personagem-Local-Nacao
                //é um combo com o model com os personagens conhecidos no local da mesma nacao
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(3));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_NACAO_NONHERO_DEPR: // deprecated alias (retire >= 2027-07-01, KI-026)
            case PERSONAGEM_LOCAL_NACAO_NONHERO: {
                //é um combo com o model com os personagens conhecidos no local da mesma nacao nao heros
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(7));
                //            cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_NONACAO: {
                //Personagem-Local-NoNacao
                //é um combo com o model com os personagens conhecidos no local e de outra nacao
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(4));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_FRIEND: {
                // Hide Other Character also accepts unwilling targets, even in older results.
                boolean hideOther = ordemSelecionada != null && "130".equals(ordemSelecionada.getCodigo());
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(hideOther ? 2 : 8));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_FRIEND_SELF: {
                //Personagem-Local-Friend-Self
                //como Personagem_Local_Friend (minha nacao + amigas, sem inimigos) mas INCLUI o actor
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(9));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_LOCAL_SELF: {
                //Personagem-Local
                //é um combo com o model com os personagens conhecidos no local, independente da nacao.
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(6));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_ENEMY_DEPR: // deprecated alias (retire >= 2027-07-01, KI-026)
            case PERSONAGEM_ENEMY: {
                //Personagem-Enemy (whole map, not my nation)
                //é um combo com o model com os personagens conhecidos de outras nacoes
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(0));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            case PERSONAGEM_NACAO: {
                //Personagem-Nacao
                //é um combo com o model com os personagens conhecidos
                JComboBox cbTemp = new JComboBox(getActor().getPersonagensComboModel(5));
                cbTemp.setEditable(true);
                cNovo = cbTemp;
                break;
            }
            //Personagem-Refem
            /*
         * FIXME: Refem nao ocorre no cenario 4. deixei pra depois
             */
            case PERSONAGEM_REFEM:
                break;
            //Personagem-Refem-NoNacao
            /*
         * FIXME: Refem nao ocorre no cenario 4. deixei pra depois
             */
            case PERSONAGEM_REFEM_ENEMY_DEPR: // deprecated alias (retire >= 2027-07-01, KI-026)
            case PERSONAGEM_REFEM_ENEMY:
                break;
            case PRODUTO: {
                //Produto
                //é um combo com o model com as produtos do cenario, MENOS ouro
                JComboBox cbTemp = new JComboBox(getActor().getProdutoComboModel(1));
                cNovo = cbTemp;
                break;
            }
            case PRODUTO_ALL: {
                //Produto-All
                //é um combo com o model com as produtos do cenario, inclusive ouro
                JComboBox cbTemp = new JComboBox(getActor().getProdutoComboModel(0));
                cNovo = cbTemp;
                break;
            }
            case PRODUTO_ARMADURA: {
                //Produto-Armadura
                //é um combo com o model com as produtos do cenario
                JComboBox cbTemp = new JComboBox(getActor().getProdutoComboModel(2));
                cNovo = cbTemp;
                break;
            }
            case PRODUTO_WEAPON: {
                //Produto-Metal
                //é um combo com o model com as produtos do cenario
                JComboBox cbTemp = new JComboBox(getActor().getProdutoComboModel(3));
                cNovo = cbTemp;
                break;
            }
            case QUANTIDADE: {
                //Quantidade
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(SysApoio.createFormatterInteger(0, 999999));
                jtTemp.setColumns(5);
                cNovo = jtTemp;
                break;
            }
            case RELACIONAMENTO_MUDA: {
                //Relacionamento_Muda
                //é um combo Melhora/Piora
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(
                        new String[][]{
                            {labels.getString("MELHORAR"), "1"},
                            {labels.getString("REBAIXAR"), "-1"}}));
                cNovo = cbTemp;
                break;
            }
            //Refem
            /*
         * FIXME: Refem nao ocorre no cenario 4. deixei pra depois
             */
            case REFEM:
                break;
            case SIM_NAO: {
                //Sim_Nao
                //é um combo sim/nao
                JComboBox cbTemp = new JComboBox(new GenericoComboBoxModel(
                        new String[][]{
                            {labels.getString("SIM"), "Sim"},
                            {labels.getString("NAO"), "Nao"}
                        }));
                cNovo = cbTemp;
                break;
            }
            case TATICA: {
                //Tatica
                //é um combo com o model com as taticas do cenario
                JComboBox cbTemp = new JComboBox(getOrdemControl().getTaticasComboModel());
                cNovo = cbTemp;
                break;
            }
            case TERRENO: {
                //terrain
                //é um combo com o model com as terrenos do cenario
                JComboBox cbTemp = new JComboBox(getOrdemControl().getTerrainComboModel());
                cNovo = cbTemp;
                break;
            }
            case TEXTO_20: {
                //Texto-20
                //Inputbox
                JFormattedTextField jtTemp = new JFormattedTextField(
                        SysApoio.createFormatter("********************"));
                jtTemp.setColumns(20);
                cNovo = jtTemp;
                break;
            }
            case TROPA_TIPO: {
                //Tropa-Tipo
                //é um combo com o model com os tipos de tropa que a nacao pode recrutar
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getTropaTipoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getTropaTipoComboModel(1));
                }
                cNovo = cbTemp;
                break;
            }
            case TROPA_TIPO_BASIC: {
                //Tropa-Tipo-vanilla
                //é um combo com o model com os tipos de tropa BASICOS que a nacao pode recrutar
                JComboBox cbTemp;
                if (isAllSelected()) {
                    cbTemp = new JComboBox(getActor().getTropaTipoComboModel(0));
                } else {
                    cbTemp = new JComboBox(getActor().getTropaTipoComboModel(2));
                }
                cNovo = cbTemp;
                break;
            }
            case TROPA_TABLE: {
                //Tropa-Table
                //é uma table com o model com os tipos de tropa do cenario + quantidade
                SubTabTropas jpTemp = new SubTabTropas(vlDefaultId, this.getActor().getExercito(), isAllSelected(), 1);
                cNovo = jpTemp;
                break;
            }
            case TROPA_TABLE_TR: {
                //Tropa-Table
                //é uma table com o model com os tipos de tropa que podem transferir + quantidade
                SubTabTropas jpTemp = new SubTabTropas(vlDefaultId, this.getActor().getExercito(), isAllSelected(), 2);
                cNovo = jpTemp;
                break;
            }
            case TROPA_TABLE_GARRISON: {
                //Tropa-Table
                //é uma table com o model com os tipos de tropa do cenario + quantidade
                ExercitoFacade ef = new ExercitoFacade();
                Exercito guarnicao = ef.getGuarnicao(getActor().getNacao(), this.getActor().getLocal());
                SubTabTropas jpTemp = new SubTabTropas(vlDefaultId, guarnicao, isAllSelected(), 1);
                cNovo = jpTemp;
                break;
            }
            case VARIADO:
                //Variado
                /*
                * nao gera aki.
                * gera especifico na GUI
                 */
                cNovo = new JLabel(labels.getString("CONTROLE.VARIADO"));
                break;
            default:
                cNovo = new JLabel(labels.getString("CONTROLE.NAO.IMPLEMENTADO"));
                break;
        }
        //seleciona item default
        if (cNovo instanceof JComboBox) {
            JComboBox cbTemp = (JComboBox) cNovo;
            try {
                GenericoComboBoxModel gcbm = (GenericoComboBoxModel) cbTemp.getModel();
                if (OrderEntryRules.recruitmentEquipment(ordemSelecionada, controle)) {
                    int index;
                    if (vlDefaultId != null && !vlDefaultId.isBlank()) index = gcbm.getIndexById(vlDefaultId);
                    else if (vlInicialDisplay != null && !vlInicialDisplay.isBlank()) index = gcbm.getIndexByDisplay(vlInicialDisplay);
                    else index = gcbm.getIndexById("no");
                    if (index >= 0 && index < cbTemp.getItemCount()) cbTemp.setSelectedIndex(index);
                } else if (!vlInicialDisplay.equals("")) {
                    int index = gcbm.getIndexByDisplay(vlInicialDisplay);
                    if (index == 0 && cbTemp.isEditable()) {
                        cbTemp.insertItemAt(vlInicialDisplay, 0);
                    }
                    // A missing saved value resolves to zero even when the model is empty.
                    if (index >= 0 && index < cbTemp.getItemCount()) {
                        cbTemp.setSelectedIndex(index);
                    }
                } else if (controle.equals(CIDADE_NACAO)) {
                    String actorLocal = getActor().getLocalCoordenadas();
                    int index = gcbm.getIndexById(actorLocal);
                    if (index == 0 && cbTemp.isEditable()) {
                        cbTemp.insertItemAt(actorLocal, 0);
                    }
                    if (index >= 0 && index < cbTemp.getItemCount()) {
                        cbTemp.setSelectedIndex(index);
                    }
                }
            } catch (ClassCastException ex) {
                log.info(ex);
            } catch (IllegalArgumentException ex) {
                //ignore
            } catch (NullPointerException ex) {
                //PENDING: nao tem nada pra selecionar, provavelmente nao pode dar esta ordem agora
                //log.info("JG: " + ex);
            }
        } else if (cNovo instanceof CidadeAlvoPicker) {
            //same default-select rules as the plain city combo above (restore the saved value,
            //else Cidade_Nacao defaults to the actor's own hex) - the picker is a JPanel so it does
            //not match the JComboBox branch.
            CidadeAlvoPicker picker = (CidadeAlvoPicker) cNovo;
            if (!vlInicialDisplay.equals("")) {
                picker.setSelectedByDisplay(vlInicialDisplay);
            } else if (controle.equals(CIDADE_NACAO)) {
                picker.setSelectedById(getActor().getLocalCoordenadas());
            }
        } else if (cNovo instanceof JFormattedTextField) {
            //&& ordemSelecionada == actorOrdemGravada
            JFormattedTextField jtTemp = (JFormattedTextField) cNovo;
            jtTemp.setText(OrderEntryRules.initialNumber(ordemSelecionada, controle, vlInicialDisplay, vlDefaultId));
        }
        if (cNovo instanceof JLabel && ((JLabel) cNovo).getText().equals(labels.getString("CONTROLE.NAO.IMPLEMENTADO"))) {
            log.fatal(labels.getString("CONTROLE.NAO.IMPLEMENTADO") + controle);
        }
        // Player request: for a single-parameter order whose only parameter IS this map-pickable target, let the
        // map hex-pick also save the order and advance (when AutoSaveOnMapPick is on). Guarded on THREE conditions:
        //   - the order has exactly one parameter (getParametrosIdeQtd() == 1) - excludes resource transfers etc.;
        //   - this call is building THAT parameter (controle == the order's param 0) - excludes the recursive
        //     coordinate sub-build of a composite name+coordinate order (NOVACIDADE5/8), which is qtd==1 but must
        //     NOT auto-save while its name field is still empty;
        //   - the built widget is actually a map-pick widget (instanceof).
        // Spell/Variado path passes a null ordemSelecionada -> excluded. Config is re-checked at pick time.
        if (ordemSelecionada != null && ordemSelecionada.getParametrosIdeQtd() == 1
                && controle.equals(ordemSelecionada.getParametroIde(0))) {
            if (cNovo instanceof SubTabCoordenadas) {
                ((SubTabCoordenadas) cNovo).setAutoSaveOnPick(() -> getOrdemControl().doSaveFromMapPick());
            } else if (cNovo instanceof CidadeAlvoPicker) {
                ((CidadeAlvoPicker) cNovo).setAutoSaveOnPick(() -> getOrdemControl().doSaveFromMapPick());
            }
        }
        return cNovo;
    }

    public Component getBlank(boolean visible) {
        Component cNovo = new JLabel(labels.getString("CONTROLE.NAO.IMPLEMENTADO"));
        cNovo.setVisible(visible);
        return cNovo;
    }

    public void getParametros(Component comp, List<String> parId, List<String> parDisplay) {
        String tempId = " ", tempDisplay = " ";
        try {
            if (comp instanceof JComboBox) {
                JComboBox cb = (JComboBox) comp;
                try {
                    IBaseModel par = (IBaseModel) cb.getModel().getSelectedItem();
                    tempId = par.getComboId();
                    tempDisplay = par.getComboDisplay();
                } catch (ClassCastException ex) {
                    String par = (String) cb.getModel().getSelectedItem();
                    tempId = par;
                    tempDisplay = par;
                }
            } else if (comp instanceof CidadeAlvoPicker) {
                CidadeAlvoPicker picker = (CidadeAlvoPicker) comp;
                tempId = picker.getComboId();
                tempDisplay = picker.getComboDisplay();
            } else if (comp instanceof JTextField) {
                JTextField par = (JTextField) comp;
                tempId = par.getText();
                tempDisplay = par.getText();
            } else if (comp instanceof ArmyMovementParameters par) {
                tempId = par.getDirecoesIdTipo();
                tempDisplay = par.getDirecaoDisplay();
            } else if (comp instanceof SubTabDirecao) {
                SubTabDirecao par = (SubTabDirecao) comp;
                tempId = par.getDirecoesIdTipo();
                tempDisplay = par.getDirecaoDisplay();
            } else if (comp instanceof SubTabTropas) {
                SubTabTropas par = (SubTabTropas) comp;
                tempId = par.getTropasId();
                tempDisplay = par.getTropasDisplay();
            } else if (comp instanceof SubTabCoordenadas) {
                SubTabCoordenadas temp = (SubTabCoordenadas) comp;
                IBaseModel par = temp.getCoordenadaSelected();
                tempId = par.getComboId();
                tempDisplay = par.getComboDisplay();
            } else if (comp instanceof SubTabRelacionamento) {
                SubTabRelacionamento temp = (SubTabRelacionamento) comp;
                tempId = temp.getParametrosId();
                tempDisplay = temp.getParametrosDisplay();
            } else if (comp instanceof CompDuplo) {
                CompDuplo temp = (CompDuplo) comp;
                String[] parametros = temp.getParametros();
                tempId = parametros[0];
                tempDisplay = parametros[1];
            }
        } catch (NullPointerException ex) {
            //algum parametro nao foi informado.
            tempId = " ";
            tempDisplay = " ";
            log.info(labels.getString("FALTANDO.PARAMETRO") + comp.getClass() + " - " + ex);
        }
        parId.add(SysApoio.removeAcentos(tempId));
        parDisplay.add(tempDisplay);
    }

    private ActorInterface getActor() {
        return actor;
    }

    public void setActor(ActorInterface actor) {
        this.actor = actor;
    }

    private boolean isAllSelected() {
        return allSelected;
    }

    public void setAllSelected(boolean isAllSelected) {
        this.allSelected = isAllSelected;
    }

    private MapaControler getMapaControler() {
        return this.mapaControler;
    }

    public void setMapaControler(MapaControler mapaControl) {
        this.mapaControler = mapaControl;
    }

    private OrdemControler getOrdemControl() {
        return ordemControl;
    }

    public void setOrdemControl(OrdemControler ordemControl) {
        this.ordemControl = ordemControl;
    }

    public static DialogTextArea showDialogPopup(String title, String text, Component relativeTo) {
        DialogTextArea localTextArea = new DialogTextArea(Feedback.owner(relativeTo), false);
        localTextArea.setAlwaysOnTop(false);
        localTextArea.setText(text);
        localTextArea.setTitle(title);
        //configura jDialog
        if (relativeTo != null) {
            localTextArea.setLocationRelativeTo(relativeTo);
        }
        localTextArea.pack();
        localTextArea.setVisible(true);
        return localTextArea;
    }

    public static DialogHexView showDialogHexView(Component relativeTo) {
        java.awt.Window owner = relativeTo == null ? null : javax.swing.SwingUtilities.getWindowAncestor(relativeTo);
        DialogHexView hexViewDialog = new DialogHexView(owner, false);
        //load configs
        int width = SettingsManager.getInstance().getConfigAsInt("GuiHexViewSizeWidth", "500");
        int height = SettingsManager.getInstance().getConfigAsInt("GuiHexViewSizeHeight", "400");
        int posX = SettingsManager.getInstance().getConfigAsInt("GuiHexViewPositionX", "1");
        int posY = SettingsManager.getInstance().getConfigAsInt("GuiHexViewPositionY", "1");
        //configura jDialog
        if (relativeTo != null && !SettingsManager.getInstance().isKeyExist("GuiHexViewPositionY")) {
            hexViewDialog.setLocationRelativeTo(relativeTo);
        } else {
            //Undocking a laptop leaves the remembered spot on a screen that no longer exists, so the
            //dialog would open where nobody can reach it. Falls back over the main window.
            WindowGeometry.restoreLocation(hexViewDialog, posX, posY, width, height, relativeTo);
        }
        hexViewDialog.setPreferredSize(new Dimension(width, height));
        hexViewDialog.pack();
        hexViewDialog.setVisible(true);
        return hexViewDialog;
    }

    /**
     * Re-own a floating popup dialog to the main window so modal dialogs can appear above it.
     * These popups were built as new JDialog(new JFrame(), false) + setAlwaysOnTop(true); the phantom
     * owner gives no z-order, so alwaysOnTop did the "float above the app" job - and that traps any
     * modal behind them (the Hex View deadlock, KI-043). A JDialog owner is immutable, so this rebuilds
     * it owned by the main window (ancestor of ref), carrying over the content pane, title, name and
     * listeners. Idempotent + lazy: returns the same dialog if already owned or the window is not
     * realized yet, so call it right before the first show. Owner+no-alwaysOnTop lets ownership keep it
     * floating above the main window while a modal owned by that window appears above it.
     */
    public static javax.swing.JDialog reownToAncestor(javax.swing.JDialog d, Component ref) {
        final java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(ref);
        if (owner == null || d.getOwner() == owner) {
            return d;
        }
        final java.awt.Window phantom = d.getOwner();
        final javax.swing.JDialog nd = new javax.swing.JDialog(owner, d.getTitle(), java.awt.Dialog.ModalityType.MODELESS);
        nd.setName(d.getName());
        nd.setContentPane(d.getContentPane());
        nd.setPreferredSize(d.getPreferredSize());
        nd.setLocation(d.getLocation());
        for (java.awt.event.ComponentListener cl : d.getComponentListeners()) {
            nd.addComponentListener(cl);
        }
        for (java.awt.event.WindowListener wl : d.getWindowListeners()) {
            nd.addWindowListener(wl);
        }
        d.dispose();
        if (phantom instanceof javax.swing.JFrame && !phantom.isVisible()) {
            phantom.dispose();
        }
        return nd;
    }

    /**
     * Window types that hold a SNAPSHOT of one game and turn, and must not outlive it.
     *
     * A declared list rather than a chain of {@code instanceof} because the failure mode is
     * forgetting to add one: the window simply keeps working, showing last game's data, and nothing
     * says otherwise. {@code ComponentFactoryStaleWindowTest} asserts the membership so a new
     * snapshot window cannot be added without a decision about this.
     *
     * The BattleSim windows joined the list 2026-09-20, reported by John: "these are from different
     * games. As I opened new EGFs to switch, the BattleSim persisted." Worse than a stale snapshot
     * in their case - a {@code CombatScenario} holds armies, nations and a Partida from the world
     * that built it, while the nation and troop-type combos keep reading the CURRENT world. So an
     * old window offers new-game nations and troop types, and the diplomacy matrix derives against
     * a Partida the armies never belonged to. Two games mixed in one scenario, silently.
     */
    private static final Class<?>[] STALE_ON_NEW_GAME = {
        ChartBar.class, ChartLine.class, ChartPie.class, ChartGauge.class,
        gui.charts.ChartRadar.class, gui.charts.ChartGrowth.class,
        QuickSearchDialog.class, VictoryDashboardDialog.class, TurnReviewDialog.class,
        gui.accessories.BattleSimWindow.class,
        gui.accessories.BattleCasualtySimulatorNew.class,
        gui.accessories.TroopsCasualtiesList.class,
    };

    /** The types above, for the test that keeps this list honest. */
    public static Class<?>[] getStaleOnNewGameTypes() {
        return STALE_ON_NEW_GAME.clone();
    }

    /**
     * Close every window that shows a snapshot of the game being replaced.
     *
     * Called when a different game or turn is opened so those snapshots do not linger showing stale
     * data. Leaves the main window and the map alone - they rebuild in place.
     */
    public static void disposeSecondaryWindows() {
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            for (Class<?> stale : STALE_ON_NEW_GAME) {
                if (stale.isInstance(w)) {
                    w.dispose();
                    break;
                }
            }
        }
    }

    public static ChartPie showChartPie(String title, List<DataSetForChart> dataSet, String subtitle, Component relativeTo) {
        ChartPie chart = new ChartPie(title, dataSet, subtitle);
        chart.doStart();
        chart.pack();
        //configura jDialog
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public static ChartBar showChartBar(String title, List<DataSetForChart> dataSet, String subtitle, String xLabel, String yLabel, Component relativeTo) {
        return showChartBarFinal(title, dataSet, subtitle, xLabel, yLabel, true, false, relativeTo);
    }

    public static ChartBar showChartStackedBar(String title, List<DataSetForChart> dataSet, String subtitle, String xLabel, String yLabel, Component relativeTo) {
        return showChartBarFinal(title, dataSet, subtitle, xLabel, yLabel, false, true, relativeTo);
    }

    private static ChartBar showChartBarFinal(String title, List<DataSetForChart> dataSet, String subtitle, String xLabel, String yLabel, boolean vertical, boolean stackedBar, Component relativeTo) {
        ChartBar chart = new ChartBar(title, dataSet, subtitle);
        chart.setyLabel(yLabel);
        chart.setxLabel(xLabel);
        chart.setOrientation(vertical);
        chart.setStackedBar(stackedBar);
        chart.doStart();
        chart.pack();
        //configura jDialog
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public static gui.charts.ChartRadar showChartRadar(String title, List<DataSetForChart> dataSet, String subtitle, String caveat, Component relativeTo) {
        gui.charts.ChartRadar chart = new gui.charts.ChartRadar(title, dataSet, subtitle, caveat);
        chart.doStart();
        chart.pack();
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public static gui.charts.ChartGrowth showChartGrowth(String title, List<DataSetForChart> dataSet, String subtitle, String caveat, String valueAxisLabel, String baselineLabel, Component relativeTo) {
        gui.charts.ChartGrowth chart = new gui.charts.ChartGrowth(title, dataSet, subtitle, caveat, valueAxisLabel, baselineLabel);
        chart.doStart();
        chart.pack();
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public static ChartLine showChartRank(String title, List<DataSetForChart> dataSet, String subtitle, String xLabel, String yLabel, int nationCount, Component relativeTo) {
        ChartLine chart = new ChartLine(title, dataSet, subtitle);
        chart.setyLabel(yLabel);
        chart.setxLabel(xLabel);
        chart.setOrientation(true);
        chart.setRankMode(nationCount);
        chart.doStart();
        chart.pack();
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public static ChartLine showChartLine(String title, List<DataSetForChart> dataSet, String subtitle, String xLabel, String yLabel, boolean vertical, Component relativeTo) {
        ChartLine chart = new ChartLine(title, dataSet, subtitle);
        chart.setyLabel(yLabel);
        chart.setxLabel(xLabel);
        chart.setOrientation(vertical);
        chart.doStart();
        chart.pack();
        //configura jDialog
        if (relativeTo != null) {
            chart.setLocationRelativeTo(relativeTo);
        } else {
            UIUtils.centerFrameOnScreen(chart);
        }
        chart.setVisible(true);
        return chart;
    }

    public JLabelGradient getLabelGradient() {

        JLabel testLabel = new JLabel(labels.getString("STATUS.MESSAGES")) {
            @Override
            protected void paintComponent(Graphics g) {
                Color colorFinal = Color.RED;
                Color colorStart = Color.BLUE;

//                Point2D doStart = new Point2D.Float(0, 0);
//                Point2D end = new Point2D.Float(50, 50);
//                float[] dist = {0.0f, 0.2f, 1.0f};
//                Color[] colors = {Color.RED, Color.WHITE, Color.BLUE};
//                LinearGradientPaint p = new LinearGradientPaint(doStart, end, dist, colors);
                LinearGradientPaint linearGradientPaintOriginal = new LinearGradientPaint(
                        new Point(0, 25), new Point(0, getHeight()),
                        new float[]{0.240f, 0.250f}, new Color[]{
                            getBackground(), Color.RED});

                Point2D start = new Point2D.Float(0, 25);
                Point2D end = new Point2D.Float(0, getHeight());
                float[] dist = {0.0f, 0.2f, 1.0f};
                Color[] colors = {Color.RED, Color.YELLOW, Color.BLUE};
                LinearGradientPaint linearGradientPaint = new LinearGradientPaint(start, end, dist, colors);

                Graphics2D graphics2d = (Graphics2D) g.create();
                graphics2d.setPaint(linearGradientPaintOriginal);
                graphics2d.fill(new Rectangle(0, 0, getWidth(), getHeight()));
                graphics2d.dispose();

                super.paintComponent(g);
            }
        };
        JLabel labelGradient2 = new JLabel(labels.getString("STATUS.MESSAGES")) {
            @Override
            protected void paintComponent(Graphics g) {
                Color colorFinal = new Color(255, 1, 1);

                Graphics2D graphics2d = (Graphics2D) g.create();
                LinearGradientPaint lpg = new LinearGradientPaint(0, 0, 0, getHeight() / 2,
                        new float[]{0f, 0.3f, 1f},
                        new Color[]{new Color(0.8f, 0.8f, 1f), new Color(0.7f, 0.7f, 1f), new Color(0.6f, 0.6f, 1f)});
                graphics2d.setPaint(lpg);
                graphics2d.fillRect(getWidth() / 2, 0, getWidth(), getHeight());
                graphics2d.dispose();

                super.paintComponent(g);
            }
        };
        return new JLabelGradient();
//        return labelGradient2;
    }
}
