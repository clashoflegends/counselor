package control.services.map3d;

import java.util.*;
import model.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapMarkerSnapshotTest {
    private Local hex(boolean visible){Local local=new Local();local.setCodigo("1552");local.setCoordenadas("1552");local.setVisible(visible);Terreno terrain=new Terreno();terrain.setCodigo("P");local.setTerreno(terrain);return local;}
    private void flag(baseLib.BaseModel object,String code,boolean landmark){Habilidade flag=new Habilidade();flag.setCodigo(code);flag.setNome("CANARY_PRIVATE_ABILITY");flag.setValor(987654);
        if(landmark){Habilidade type=new Habilidade();type.setCodigo(";FFL;");flag.addHabilidade(type);}object.addHabilidade(flag);}
    private Set<String> kinds(MapSceneSnapshot snapshot){return new TreeSet<>(snapshot.tiles().getFirst().markers().stream().map(MapMarkerSnapshot.Marker::kind).toList());}
    private Personagem pc(Local local,boolean npc){Personagem pc=new Personagem();pc.setCodigo("CANARY_PC_ID");pc.setNome("CANARY_PC_NAME");pc.setVida(100);pc.setNpc(npc);pc.setLocal(local);return pc;}
    @Test void landmarksUseFiniteVisualKindsAndSpentWithoutNamesValuesOrSourceChanges(){
        Local local=hex(true);
        for(String code:List.of(";LFC;",";LFH;",";LFI;",";LFK;",";LFL;",";LFE;",";LFR;",";LFT;",";LFW;",";FUTURE;"))flag(local,code,true);
        flag(local,";LFX;",false);flag(local,";PRIVATE;",false);
        var snapshot=MapSceneSnapshot.from(List.of(local));assertEquals(Set.of("cave","henge","igloo","lake","lith","temple","ruins","tower","weirwood","landmark"),kinds(snapshot));
        assertTrue(snapshot.tiles().getFirst().markers().stream().allMatch(MapMarkerSnapshot.Marker::spent));
        assertFalse(snapshot.toJson().contains("CANARY"));assertFalse(snapshot.toJson().contains("987654"));assertFalse(snapshot.toJson().contains(";FUTURE;"));assertEquals(12,local.getHabilidades().size());
    }
    @Test void addingUnseenItemsActorsLandmarksEventsAndShipsDoesNotChangeSnapshotEvenWithFogOff(){
        var settings=persistenceCommons.SettingsManager.getInstance();String fog=settings.getConfig("fogOfWarType","1");
        try{settings.setConfig("fogOfWarType","0");
            for(String terrain:List.of("P","?")){
                Local local=hex(false);local.getTerreno().setCodigo(terrain);String before=MapSceneSnapshot.from(List.of(local)).toJson();
                flag(local,";LFW;",true);flag(local,";LHC;",false);flag(local,";LHO;",false);
                Artefato item=new Artefato();item.setNome("CANARY_ITEM");local.getArtefatos().put("CANARY",item);local.getPersonagens().put("CANARY",pc(local,true));
                Exercito fleet=new Exercito();fleet.setTamanhoEsquadra(5);local.getExercitos().put("CANARY",fleet);
                assertEquals(before,MapSceneSnapshot.from(List.of(local)).toJson());
                local.setVisible(true);if(terrain.equals("?"))assertEquals(before,MapSceneSnapshot.from(List.of(local)).toJson());
            }
        }finally{settings.setConfig("fogOfWarType",fog);}
    }
    @Test void itemsCharactersAndEventsExportPresenceOnlyAndDeadHostagesAreExcluded(){
        Local local=hex(true);Personagem holder=pc(local,false);local.getPersonagens().put("holder",holder);
        Personagem npc=pc(local,true);local.getPersonagens().put("npc",npc);
        Personagem dead=pc(local,true);dead.setVida(0);local.getPersonagens().put("dead",dead);
        Personagem hostage=pc(local,true);hostage.setRefem(true);local.getPersonagens().put("hostage",hostage);
        Artefato ground=new Artefato();ground.setNome("CANARY_ITEM_NAME");local.getArtefatos().put("CANARY_ITEM_ID",ground);
        Artefato carried=new Artefato();carried.setOwner(holder);local.getArtefatos().put("held",carried);
        flag(local,";LHC;",false);flag(local,";LHCN;",false);flag(local,";LHO;",false);
        var snapshot=MapSceneSnapshot.from(List.of(local));assertTrue(kinds(snapshot).containsAll(Set.of("item-ground","item-carried","character-other","npc","combat-navy","overrun")));
        assertFalse(snapshot.toJson().contains("CANARY"));assertEquals(1,snapshot.tiles().getFirst().markers().stream().filter(m->m.kind().equals("npc")).count());
    }
    @Test void scenarioCitySubstitutionsCannotRevealAnUnauthorizedHiddenCity(){
        Local local=hex(true);World world=new World();Partida game=new Partida();Cenario scenario=new Cenario();scenario.setCodigo("SW001");game.setCenario(scenario);world.setPartida(game);world.addLocal(local);
        String absent=MapSceneSnapshot.from(world).toJson();Cidade city=new Cidade();city.setTamanho(1);city.setOculto(true);city.setNome("CANARY_HIDDEN_MINE");local.setCidade(city);
        assertEquals(absent,MapSceneSnapshot.from(world).toJson());city.setOculto(false);
        var direct=MapSceneSnapshot.from(world);assertTrue(kinds(direct).contains("goldmine"));assertEquals(direct.toJson(),MapSceneCapture.from(world).finish().toJson());
    }
    @Test void landingEdgesFollowReportedDirectionsForBothRowParities(){
        for(String id:List.of("1552","1553")){Local local=hex(true);local.setCodigo(id);local.setCoordenadas(id);local.setLanding("6632514");
            var tile=MapSceneSnapshot.from(List.of(local)).tiles().getFirst();assertEquals("123456",tile.landings());assertEquals("6632514",local.getLanding());
            local.getTerreno().setCodigo("?");assertEquals("",MapSceneSnapshot.from(List.of(local)).tiles().getFirst().landings());}
    }
    @Test void malformedOptionalLandmarkDoesNotPreventRendering(){
        Local local=hex(true);Habilidade malformed=new Habilidade();local.getHabilidades().put("legacy",malformed);
        assertDoesNotThrow(()->MapSceneSnapshot.from(List.of(local)));
    }
    @Test void effectiveThemeIsCapturedAndDoesNotFollowLaterUiOrPendingPreferences(){
        Object panel=javax.swing.UIManager.get("Panel.background"),foreground=javax.swing.UIManager.get("Label.foreground");
        try{
            javax.swing.UIManager.put("Panel.background",new java.awt.Color(0x25282b));javax.swing.UIManager.put("Label.foreground",java.awt.Color.WHITE);
            var dark=MapSceneSnapshot.from(List.of(hex(true)));assertTrue(dark.appearance().dark());assertEquals("#25282b",dark.appearance().background());
            javax.swing.UIManager.put("Panel.background",java.awt.Color.WHITE);javax.swing.UIManager.put("Label.foreground",java.awt.Color.BLACK);
            assertFalse(MapSceneSnapshot.from(List.of(hex(true))).appearance().dark());assertTrue(dark.appearance().dark());
        }finally{javax.swing.UIManager.put("Panel.background",panel);javax.swing.UIManager.put("Label.foreground",foreground);}
    }
}
