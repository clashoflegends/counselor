import java.util.*;
import model.*;
import persistenceCommons.SettingsManager;

/** Synthetic, headless regression of the authoritative own/allied order drawing adapter. */
public final class MapLiveDataCheck {
    private static void require(boolean value){if(!value)throw new AssertionError("Live display adapter regression");}
    private static void order(Personagem pc,int slot,String type,String flag,String parameter,String destination){
        Ordem def=new Ordem();def.setCodigo("test"+slot);def.setTipo(type);def.setParametrosIde(new String[]{parameter});
        if(flag!=null){Habilidade ability=new Habilidade();ability.setCodigo(flag);def.addHabilidade(ability);}
        PersonagemOrdem action=new PersonagemOrdem();action.setOrdem(def);action.setParametrosId(List.of(destination));pc.setAcao(slot,action);
    }
    public static void main(String[] args){
        var settings=SettingsManager.getInstance();settings.setConfig("drawPcPath","1");settings.setConfig("drawResourcePath","1");
        World world=new World();Partida game=new Partida();Jogador player=new Jogador();game.setJogadorAtivo(player);world.setPartida(game);
        Nacao own=new Nacao(),ally=new Nacao(),enemy=new Nacao();own.setCodigo("1");ally.setCodigo("2");enemy.setCodigo("3");player.addNacao(own);ally.addRelacionamento(own,2);
        for(String id:List.of("1010","1110")){Local local=new Local();local.setCodigo(id);local.setCoordenadas(id);world.addLocal(local);}
        int i=0;for(Nacao nation:List.of(own,ally,enemy)){
            Personagem pc=new Personagem();pc.setCodigo("PRIVATE_"+i);pc.setNacao(nation);pc.setLocal(world.getLocais().get("1010"));
            order(pc,0,"Mov",null,"Coordenada","1110");world.getPersonagens().put("pc"+i++,pc);
        }
        var paths=MapLiveData.routeDetails(world,world.getLocais().keySet());require(paths.size()==2);
        require(paths.get(0).kind().equals("character-own")&&paths.get(0).color().equals("#0000ff"));
        require(paths.get(1).kind().equals("character-ally")&&paths.get(1).color().equals("#00ffff"));
        require(paths.get(0).points().size()>3);require(MapLiveData.routeDetails(world,Set.of("1010")).isEmpty());
        settings.setConfig("drawPcPath","2");require(MapLiveData.routeDetails(world,world.getLocais().keySet()).isEmpty());
        Personagem pc=world.getPersonagens().get("pc0");order(pc,1,"Per",";ART;","Cidade","1110");
        var transport=MapLiveData.routeDetails(world,world.getLocais().keySet());require(transport.size()==1&&transport.getFirst().kind().equals("transport"));
        settings.setConfig("drawResourcePath","0");require(MapLiveData.routeDetails(world,world.getLocais().keySet()).isEmpty());
        String overlay=MapLiveData.geometry(null,List.of(),null,paths);require(!overlay.contains("PRIVATE_")&&overlay.contains("routeDetails"));
        System.out.println("Live display adapter checks passed: own/allied colors, enemy exclusion, preferences, curves, transport and scalar-only output");
    }
}
