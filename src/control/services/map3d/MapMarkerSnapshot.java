package control.services.map3d;

import business.facade.*;
import java.util.*;
import model.*;
import persistenceCommons.SettingsManager;

/** Only display categories, never character/item identities, strengths or raw abilities. */
public final class MapMarkerSnapshot {
    public record Marker(String kind,boolean spent) { }
    private static final Map<String,String> LANDMARKS=Map.of(";LFC;","cave",";LFH;","henge",";LFI;","igloo",
            ";LFK;","lake",";LFL;","lith",";LFE;","temple",";LFR;","ruins",";LFT;","tower",";LFW;","weirwood");
    private MapMarkerSnapshot(){ }
    static List<Marker> from(Local local,boolean visible,boolean knownCity,Jogador player,Cenario scenario){
        Map<String,Marker> markers=new TreeMap<>();LocalFacade locals=new LocalFacade();
        // New map markers are current-visible only, including reported item/character indices.
        if(!visible)return List.of();
        if(knownCity&&scenario!=null&&scenario.getCodigo()!=null){
            if(CenarioFacade.isPrintGoldMine(scenario,local))put(markers,"goldmine",false);
            if(CenarioFacade.isPrintNome(scenario,local.getCidade()))put(markers,"nation-label",false);
        }
        // Raw local indices can include stale actor/item facts. Fog off is never authorization.
        for(Habilidade landmark:local.getHabilidades().values()){
            if(landmark==null||landmark.getCodigo()==null||";LFX;".equals(landmark.getCodigo()))continue;
            if(!locals.isTerrainLandmark(landmark))continue;
            put(markers,LANDMARKS.getOrDefault(landmark.getCodigo(),"landmark"),locals.isTerrainLandmarkSpent(local));
        }
        for(Artefato item:local.getArtefatos().values())if(item!=null)put(markers,item.isPosse()?"item-carried":"item-ground",false);
        PersonagemFacade characters=new PersonagemFacade();JogadorFacade players=new JogadorFacade();
        for(Personagem pc:local.getPersonagens().values())if(pc!=null&&characters.isLocalConhecido(pc)){
            String kind;
            try{kind=characters.isNpc(pc)?"npc":player!=null&&players.isMine(pc,player)?"character-own":player!=null&&players.isAlly(pc,player)?"character-ally":"character-other";}
            catch(RuntimeException incomplete){kind="character-other";}
            put(markers,kind,false);
        }
        if(locals.isCombatTookPlace(local))put(markers,locals.isCombatTookPlaceBigNavy(local)?"combat-navy":locals.isCombatTookPlaceBigArmy(local)?"combat-army":"combat",false);
        if(locals.isOverrunTookPlace(local))put(markers,"overrun",false);
        try{if(locals.isBarcos(local))put(markers,"ships",false);}catch(RuntimeException incomplete){/* no inferred fleet */}
        if(player!=null&&SettingsManager.getInstance().isConfig("showCampRestriction","1","0")&&locals.isCampingAllowed(player,local))put(markers,"camping",false);
        return List.copyOf(markers.values());
    }
    private static void put(Map<String,Marker> markers,String kind,boolean spent){markers.put(kind,new Marker(kind,spent));}
}
