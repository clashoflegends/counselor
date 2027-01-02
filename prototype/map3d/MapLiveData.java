import business.facade.AcaoFacade;
import control.MapaControler;
import control.services.CityDevelopmentProjection;
import control.services.map3d.MapSceneCapture;
import control.services.map3d.MapViewState;
import java.util.*;
import model.*;

/** Strict scalar-only geometry adapter. No raw orders, actor IDs/names or powers leave Java. */
final class MapLiveData {
    record Route(String kind,String color,List<MapViewState.Point> points,List<String> hexes) { }
    static List<Map<String,Object>> menu(MapaControler map) {
        if(map==null)return List.of();
        return map.getMapMenuManager().getMainMenu().getRootMenu().stream()
            .filter(b->b.getRadialAction() instanceof radialMenu.mapmenu.MapMenuRadialActions)
            .map(b->Map.<String,Object>of("id",b.getRadialAction().name(),"label",persistenceCommons.SettingsManager.getInstance().getBundleManager()
                .getString(((radialMenu.mapmenu.MapMenuRadialActions)b.getRadialAction()).getLabel()))).toList();
    }
    static List<List<String>> routes(World world, Set<String> known) {
        return routeDetails(world,known).stream().filter(r->r.hexes.size()>1).map(Route::hexes).toList();
    }
    static List<Route> routeDetails(World world,Set<String> known){
        var player=world.getPartida()==null?null:world.getPartida().getJogadorAtivo();
        if(player==null)return List.of();
        List<Route> result=new ArrayList<>();AcaoFacade actions=new AcaoFacade();var players=new business.facade.JogadorFacade();
        var settings=persistenceCommons.SettingsManager.getInstance();
        for(Personagem pc:world.getPersonagens().values()){
            if(pc==null||pc.getNacao()==null||pc.getLocal()==null)continue;
            boolean mine=players.isMine(pc,player),ally=!mine&&players.isAlly(pc,player);if(!mine&&!ally)continue;
            for(var order:pc.getAcoes().values())try{
                if(result.size()>=10000)break;
                List<String> path=new ArrayList<>();path.add(pc.getLocal().getCodigo());String kind=null;
                java.awt.Shape shape=null;
                if(actions.isMovimentoDirection(order)&&!settings.isConfig("drawArmyMovPath","0","1")){
                    for(Local hex:actions.getLocalDestinationPath(pc,order,world.getLocais()).values()){
                        if(hex==null||!known.contains(hex.getCodigo()))break;path.add(hex.getCodigo());
                    }
                    kind=mine?"army-own":"army-ally";
                }else if(actions.isMovimento(order)&&!actions.isMovimentoDirection(order)&&Set.of("1","3").contains(settings.getConfig("drawPcPath","1"))){
                    var end=actions.getLocalDestination(pc,order,world.getLocais());if(end!=null){path.add(end.getCodigo());
                        shape=business.ImageManager.getPathPcShape(business.converter.ConverterFactory.localToPoint(pc.getLocal()),business.converter.ConverterFactory.localToPoint(end),mine);}
                    kind=mine?"character-own":"character-ally";
                }else if(actions.isResourceTransport(order)&&!settings.isConfig("drawResourcePath","0","1")){
                    var cities=actions.getCityDestination(pc,order,world.getLocais());if(cities.isEmpty())continue;
                    Local from=cities.size()==1?pc.getLocal():cities.get(cities.firstKey()),to=cities.get(cities.lastKey());
                    if(from==null||to==null||from==to)continue;path=List.of(from.getCodigo(),to.getCodigo());kind="transport";
                }else if(actions.isScout(order)&&settings.isConfig(business.MapaManager.MAP_OVERLAY_STYLE,business.MapaManager.OVERLAY_STYLE_CIRCLE,business.MapaManager.OVERLAY_STYLE_ANIMATED)
                        &&!settings.isConfig("drawScoutOnMap","0","1")){
                    Local end=actions.getLocalDestination(pc,order,world.getLocais());if(end==null)end=new business.facade.PersonagemFacade().getLocalDestination(pc,world.getLocais());
                    if(end==null)continue;path=List.of(end.getCodigo());kind=mine?"scout-own":"scout-ally";
                }
                if(kind==null||path.size()>100||path.stream().anyMatch(id->id==null||!known.contains(id))||path.size()<2&&!kind.startsWith("scout"))continue;
                List<MapViewState.Point> points;
                if(shape!=null)points=MapViewState.contours(shape).stream().findFirst().orElse(List.of());
                else points=path.stream().map(id->{var p=business.converter.ConverterFactory.localToPoint(world.getLocais().get(id));return new MapViewState.Point(p.x/30.0,p.y/30.0);}).toList();
                if(points.isEmpty())continue;
                String color=kind.startsWith("scout")?"#eb28e1":kind.equals("transport")?"#ffd700":ally?"#00ffff":kind.startsWith("army")?"#0000b2":"#0000ff";
                result.add(new Route(kind,color,List.copyOf(points),List.copyOf(path)));
            }catch(RuntimeException malformed){ /* same unresolved-order boundary as the 2D map */ }
        }
        return List.copyOf(result);
    }
    static Map<String,Integer> projection(World world){
        if(world.getPartida()==null)return Map.of();
        return CityDevelopmentProjection.build(world.getPartida(),world.getLocais(),world.getPartida().getJogadorAtivo()).sizes();
    }
    static String geometry(MapaControler map,List<List<String>> routes,String projected){
        return geometry(map,routes,projected,null);
    }
    static String geometry(MapaControler map,List<List<String>> routes,String projected,List<Route> details){
        MapViewState.Snapshot state=map==null||map.getTabGui()==null?new MapViewState().snapshot():map.getTabGui().previewState().snapshot();
        List<Object> costs=new ArrayList<>();for(var c:state.costs())costs.add(Arrays.asList(c.x(),c.z(),c.cost(),c.budget(),c.route()));
        List<Object> rings=new ArrayList<>();for(var r:state.rings())rings.add(Map.of("distance",r.distance(),"color",r.color(),"loops",points(r.loops()),
            "corners",r.corners().stream().map(p->List.of(p.x(),p.z())).toList()));
        var settings=persistenceCommons.SettingsManager.getInstance();
        List<Object> graphics=new ArrayList<>();for(var graphic:state.graphics())graphics.add(Map.of("kind",graphic.kind(),"paths",points(graphic.paths())));
        Map<String,Object> value=new LinkedHashMap<>();value.put("costs",costs);value.put("range",points(state.range()));value.put("rings",rings);value.put("routes",routes);
        value.put("menu",menu(map));value.put("errors",gui.services.Toast.errorVersion());value.put("graphics",graphics);
        value.put("animated",settings.isConfig("animateMapOverlays","1","1")&&settings.isConfig(business.MapaManager.MAP_OVERLAY_STYLE,business.MapaManager.OVERLAY_STYLE_ANIMATED,business.MapaManager.OVERLAY_STYLE_ANIMATED));
        if(details!=null)value.put("routeDetails",details.stream().map(r->Map.of("kind",r.kind,"color",r.color,"points",r.points.stream().map(p->List.of(p.x(),p.z())).toList())).toList());
        String base=json(value);
        return base.substring(0,base.length()-1)+",\"projected\":"+(projected==null?"null":projected)+"}";
    }
    private static Object points(List<List<MapViewState.Point>> loops){return loops.stream().map(l->l.stream().map(p->List.of(p.x(),p.z())).toList()).toList();}
    static String json(Object value){
        if(value==null)return "null";
        if(value instanceof String s){StringBuilder out=new StringBuilder("\"");s.codePoints().limit(256).forEach(c->{
            if(c=='"'||c=='\\')out.append('\\').append((char)c);else if(c<32||Character.getType(c)==Character.FORMAT)out.append(' ');else out.appendCodePoint(c);});return out.append('"').toString();}
        if(value instanceof Number||value instanceof Boolean)return value.toString();
        if(value instanceof List<?> list)return "["+String.join(",",list.stream().map(MapLiveData::json).toList())+"]";
        if(value instanceof Map<?,?> map)return "{"+String.join(",",map.entrySet().stream().map(e->json(e.getKey().toString())+":"+json(e.getValue())).toList())+"}";
        throw new IllegalArgumentException("Scalar geometry only");
    }
}
