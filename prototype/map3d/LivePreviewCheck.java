import control.services.map3d.MapSceneSnapshot;
import control.support.DispatchManager;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import model.Local;
import model.World;
import persistenceCommons.XmlManager;

/** Headless protocol driver. Never invokes client.Main, a window or a save operation. */
public final class LivePreviewCheck {
    public static void main(String[] args) throws Exception {
        org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.OFF);
        World a = (World) XmlManager.getInstance().get(Path.of(args[1]).toFile());
        World b = (World) XmlManager.getInstance().get(Path.of(args[2]).toFile());
        World large = new World(); large.setPartida(new model.Partida());
        for (int x=1;x<=99;x++) for (int y=1;y<=99;y++) {
            String id=String.format(java.util.Locale.ROOT,"%02d%02d",x,y);Local local=new Local();local.setCodigo(id);local.setCoordenadas(id);
            model.Terreno terrain=new model.Terreno();terrain.setCodigo("P");local.setTerreno(terrain);large.getLocais().put(id,local);
        }
        AtomicReference<World> world = new AtomicReference<>(); AtomicReference<Local> selected = new AtomicReference<>();
        try (LiveMapServer server = new LiveMapServer(Path.of(args[0]), 0);
                LiveCounselor bridge = new LiveCounselor(server, world::get, selected::get)) {
            boolean interactive=args.length>3&&args[3].equals("interactive");
            Runnable overlay=()->{
                if(!interactive||world.get()==null)return;
                var ids=world.get().getLocais().keySet().stream().filter(s->s.matches("[0-9]{4}")).limit(2).toList();
                if(ids.size()<2)return;
                String json=MapLiveData.json(java.util.Map.of("costs",java.util.List.of(java.util.List.of(2,2,4,12,true)),"range",java.util.List.of(),"rings",java.util.List.of(),
                    "routes",java.util.List.of(ids),"menu",java.util.List.of(java.util.Map.of("id","RANGE_PLOT","label","Range"))));
                server.overlay(bridge.version(),control.services.map3d.MapInputContext.revision(),json.substring(0,json.length()-1)+",\"projected\":null}");
            };
            java.util.function.ToIntFunction<LiveMapServer.Command> handler=c->{
                if(c.gesture()!=control.services.map3d.MapInputContext.revision()||world.get()==null||System.nanoTime()>c.deadline())return 409;
                if(c.action().equals("RETURN_2D"))return 200;
                if(!c.action().equals("SELECT")&&!c.action().equals("RADIAL_RANGE_PLOT"))return 422;
                selected.set(world.get().getLocais().get(c.id()));server.select(c.id(),true);return 200;
            };
            if(interactive)server.commands(handler);
            SwingUtilities.invokeAndWait(bridge::install);
            System.out.println(server.address()); System.out.flush();
            BufferedReader input = new BufferedReader(new InputStreamReader(System.in)); String command;
            while ((command = input.readLine()) != null && !command.equals("exit")) {
                String action = command;
                if(action.equals("block")||action.equals("blockshort")){
                    SwingUtilities.invokeLater(()->{try{Thread.sleep(action.equals("block")?2600:600);}catch(InterruptedException e){Thread.currentThread().interrupt();}});
                    System.out.println("ACK 0");System.out.flush();continue;
                }
                if(action.equals("queued-slot")){
                    SwingUtilities.invokeLater(()->{control.services.map3d.MapInputContext.changed();overlay.run();});
                    System.out.println("ACK 0");System.out.flush();continue;
                }
                if(action.equals("suspend")){
                    server.suspendInput(); // Must revoke even when the EDT is blocked by earlier work.
                    System.out.println("ACK 0");System.out.flush();continue;
                }
                SwingUtilities.invokeAndWait(() -> {
                    switch (action) {
                        case "resume" -> {server.commands(handler);bridge.receiveDispatch(DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES);}
                        case "a" -> world.set(a);
                        case "b" -> world.set(b);
                        case "large" -> world.set(large);
                        case "none" -> world.set(null);
                        case "refresh" -> DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES);
                        case "orders" -> { for (int i=0;i<100;i++) DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.ACTIONS_MAP_REDRAW); }
                        case "failure" -> world.set(new World());
                        case "verify" -> {
                            String direct=MapSceneSnapshot.from(world.get()).toJson();
                            String detached=control.services.map3d.MapSceneCapture.from(world.get()).finish().toJson();
                            if(!direct.equals(detached))throw new AssertionError("Detached snapshot differs from direct snapshot");
                        }
                        default -> {
                            if (!action.matches("select [0-9]{4}") || world.get() == null) throw new IllegalArgumentException("Test command");
                            selected.set(world.get().getLocais().get(action.substring(7)));
                            DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.LOCAL_MAP_CLICK, selected.get());
                        }
                    }
                    bridge.tick();
                    overlay.run();
                });
                System.out.println("ACK " + bridge.captureMillis()); System.out.flush();
            }
        }
        // AWT's headless event queue normally exits after its timer is stopped.
    }
}
