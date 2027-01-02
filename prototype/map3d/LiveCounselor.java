import control.facade.WorldFacadeCounselor;
import control.services.map3d.MapSceneCapture;
import control.support.ControlBase;
import control.support.DispatchManager;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import model.Local;
import model.World;

/** Embedded map bridge: capture on the EDT and route semantic input through the shared controller. */
public final class LiveCounselor extends ControlBase implements AutoCloseable {
    private final LiveMapServer server;
    private final Supplier<World> worlds;
    private final Supplier<Local> selection;
    private final java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "map3d-publish"); thread.setDaemon(true); return thread;
    });
    private final AtomicBoolean busy = new AtomicBoolean(), closed = new AtomicBoolean();
    private final Timer timer;
    private World previous;
    private boolean dirty;
    private boolean selectionClicked;
    private long version;
    private volatile long captureMillis;
    private MapSceneCapture captured;
    private boolean ordersDirty = true;
    private java.util.List<java.util.List<String>> routes = java.util.List.of();
    private java.util.List<MapLiveData.Route> routeDetails=java.util.List.of();
    private java.util.Map<String,Integer> lastProjection;
    private java.util.Map<String,Integer> desiredProjection;
    private record Projection(long version,String json) { }
    private final java.util.concurrent.atomic.AtomicReference<Projection> projected = new java.util.concurrent.atomic.AtomicReference<>(new Projection(-1,null));
    private final java.util.concurrent.atomic.AtomicLong projectionGeneration = new java.util.concurrent.atomic.AtomicLong();
    private final AtomicBoolean projecting = new AtomicBoolean();
    private long uiRevision;
    private java.awt.event.AWTEventListener inputs;
    private java.awt.Component embeddedSurface;
    void embeddedSurface(java.awt.Component surface) { embeddedSurface = surface; }
    private boolean interactive;
    private final AtomicBoolean paused=new AtomicBoolean();
    private control.services.map3d.MapAppearance appearance;
    private String displayPreferences="";
    void revokeEmbedded(){if(paused.compareAndSet(false,true)){server.suspendInput();projectionGeneration.incrementAndGet();}}
    void pauseEmbedded(){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("EDT required");
        revokeEmbedded();timer.stop();previous=null;captured=null;routes=java.util.List.of();routeDetails=java.util.List.of();lastProjection=null;desiredProjection=null;
        projected.set(new Projection(-1,null));selectionClicked=false;dirty=false;ordersDirty=true;uiRevision++;restoreHotkey();
    }
    void resumeEmbedded(){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("EDT required");
        if(closed.get())return;paused.set(false);server.commands(this::command);previous=null;dirty=true;timer.start();tick();
    }
    private Runnable embeddedToggle,embeddedReturn;
    void embeddedActions(Runnable toggle,Runnable return2d){embeddedToggle=toggle;embeddedReturn=return2d;}
    private boolean hotkeyInstalled;
    private javax.swing.JRootPane hotkeyRoot;
    private Object oldF10;
    private javax.swing.Action oldAction,hotkeyAction;
    private boolean hadF10,hadAction;

    void enableInput() { interactive=true;server.commands(this::command); }
    private control.MapaControler map() { return WorldFacadeCounselor.getInstance().getMapaControler(); }
    private long gesture() { var map=map();return uiRevision+control.services.map3d.MapInputContext.revision()+(map==null?0:map.getInteractionRevision()); }
    private int command(LiveMapServer.Command request) {
        if(!SwingUtilities.isEventDispatchThread())return 503;
        if(closed.get()||paused.get()||request.version()!=version||System.nanoTime()>request.deadline())return 409;
        if(request.action().equals("RETURN_2D")){if(embeddedReturn==null)return 503;embeddedReturn.run();return 200;}
        World world=worlds.get();var map=map();
        if(closed.get()||world==null||world!=previous||request.version()!=version||request.gesture()!=gesture()
            ||System.nanoTime()>request.deadline()||map==null)return 409;
        Local local=world.getLocais().get(request.id());if(local==null)return 409;
        if(request.action().equals("SELECT")){long errors=gui.services.Toast.errorCount();map.acceptMapClick(local,false);ordersDirty=true;
            return gui.services.Toast.errorCount()==errors?200:422;}
        if(request.action().startsWith("RADIAL_")){
            var menu=map.getMapMenuManager().getMainMenu();menu.setHierarchyAncestor(map);
            for(var button:menu.getRootMenu())if(button.getRadialAction().name().equals(request.action().substring(7))){
                button.setLocal(local);menu.getOptionListener().activateMapAction(button);return 200;
            }
        }
        return 422;
    }
    private javax.swing.JRootPane mainRoot(){
        var map=map();var root=map==null||map.getTabGui()==null?null:map.getTabGui().getRootPane();if(root!=null)return root;
        for(var window:java.awt.Window.getWindows()){var found=findRoot(window);if(found!=null)return found;}return null;
    }
    private static javax.swing.JRootPane findRoot(java.awt.Component component){
        if(component instanceof gui.MainResultWindowGui panel)return panel.getRootPane();
        if(component instanceof java.awt.Container container)for(var child:container.getComponents()){var root=findRoot(child);if(root!=null)return root;}
        return null;
    }
    private void installHotkey(){
        if(embeddedToggle==null||hotkeyInstalled)return;var root=mainRoot();if(root==null)return;
        installHotkey(root);
    }
    private void installHotkey(javax.swing.JRootPane root){
        var key=javax.swing.KeyStroke.getKeyStroke("F10");var inputs=root.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);var actions=root.getActionMap();
        hadF10=inputs.keys()!=null&&java.util.Arrays.asList(inputs.keys()).contains(key);oldF10=inputs.get(key);
        hadAction=actions.keys()!=null&&java.util.Arrays.asList(actions.keys()).contains("open-map3d");oldAction=actions.get("open-map3d");
        hotkeyAction=new javax.swing.AbstractAction(){@Override public void actionPerformed(java.awt.event.ActionEvent e){
            if(!closed.get()&&embeddedToggle!=null)embeddedToggle.run();
        }};
        inputs.put(key,"open-map3d");actions.put("open-map3d",hotkeyAction);hotkeyRoot=root;hotkeyInstalled=true;
    }
    private void restoreHotkey(){
        Runnable restore=()->{var root=hotkeyRoot;if(root==null)return;var key=javax.swing.KeyStroke.getKeyStroke("F10");
            var inputs=root.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);var actions=root.getActionMap();
            if(actions.get("open-map3d")==hotkeyAction){if(hadAction)actions.put("open-map3d",oldAction);else actions.remove("open-map3d");}
            if("open-map3d".equals(inputs.get(key))){if(hadF10)inputs.put(key,oldF10);else inputs.remove(key);}
            hotkeyRoot=null;oldF10=null;oldAction=null;hotkeyAction=null;hotkeyInstalled=false;
        };
        if(SwingUtilities.isEventDispatchThread())restore.run();else SwingUtilities.invokeLater(restore);
    }

    LiveCounselor(LiveMapServer server, Supplier<World> worlds, Supplier<Local> selection) {
        this.server = server; this.worlds = worlds; this.selection = selection;
        timer = new Timer(500, event -> tick()); timer.setCoalesce(true);
    }
    void install() {
        if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("EDT required");
        if(closed.get())return;
        for (int message : new int[] {DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES, DispatchManager.LOCAL_MAP_CLICK,
                DispatchManager.WINDOWS_CLOSING,DispatchManager.ACTIONS_MAP_REDRAW,DispatchManager.ACTIONS_RELOAD,DispatchManager.PACKAGE_RELOAD}) registerDispatchManagerForMsg(message);
        if(interactive&&!java.awt.GraphicsEnvironment.isHeadless()){
            inputs=event->{
                if(event.getID()!=java.awt.event.MouseEvent.MOUSE_PRESSED&&event.getID()!=java.awt.event.KeyEvent.KEY_PRESSED)return;
                // Native browser events may originate on a heavyweight Canvas outside
                // getUIComponent's Swing subtree. Only known Swing editor input is a
                // context change; never let native input invalidate its own SELECT.
                if(!(event.getSource() instanceof javax.swing.JComponent component))return;
                if(!(component instanceof javax.swing.JTable||component instanceof javax.swing.AbstractButton
                        ||component instanceof javax.swing.JComboBox||component instanceof javax.swing.JList
                        ||component instanceof javax.swing.JSpinner||component instanceof javax.swing.JSlider
                        ||component instanceof javax.swing.JTabbedPane||component instanceof javax.swing.text.JTextComponent))return;
                if(embeddedSurface!=null&&SwingUtilities.isDescendingFrom(component,embeddedSurface))return;
                uiRevision++;
            };
            java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(inputs,java.awt.AWTEvent.MOUSE_EVENT_MASK|java.awt.AWTEvent.KEY_EVENT_MASK);
        }
        timer.start(); tick();
    }
    void tick() {
        if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("EDT required");
        if (closed.get()||paused.get()) return;
        try {
            installHotkey();
            World world = worlds.get();
            var style=control.services.map3d.MapAppearance.capture();server.appearance(style);
            var settings=persistenceCommons.SettingsManager.getInstance();String preferences=settings.getConfig("DrawAllArmyIcons","1")+"/"+settings.getConfig("showCampRestriction","0");
            if(!style.equals(appearance)||!preferences.equals(displayPreferences)){
                appearance=style;displayPreferences=preferences;
                if(world!=null&&world==previous&&captured!=null)previous=null; // Reuse the normal invalidation/capture path; never recolor stale data.
            }
            if (world != previous) {
                previous = world; version = server.reset(world == null ? "waiting" : "loading"); dirty = world != null;
                captured=null;ordersDirty=true;routes=java.util.List.of();routeDetails=java.util.List.of();lastProjection=null;desiredProjection=null;projectionGeneration.incrementAndGet();projected.set(new Projection(-1,null));
            }
            if (world == null) return;
            Local local = selection.get();
            server.select(local != null && world.getLocais().get(local.getCodigo()) == local ? local.getCodigo() : null, selectionClicked);
            selectionClicked = false;
            if(captured!=null&&interactive)updateOverlay(world);
            if (!dirty || busy.get()) return;
            dirty = false;
            // All live-model reads stay on the EDT; only the immutable DTO reaches the worker.
            long start = System.nanoTime(); MapSceneCapture capture = MapSceneCapture.from(world);
            captured=capture;ordersDirty=true;
            captureMillis = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            long target = version; busy.set(true);
            LiveMapServer output = server; AtomicBoolean publishing = busy;
            worker.execute(() -> {
                try { output.publish(target, capture.finish()); }
                catch (RuntimeException failure) { output.fail(target); }
                finally { publishing.set(false); }
            });
        } catch (RuntimeException failure) { dirty = false; busy.set(false); server.fail(version); }
    }
    long captureMillis() { return captureMillis; }
    long version() { return version; }
    private void updateOverlay(World world) {
        var currentMap=map();if(currentMap==null||currentMap.getTabGui()==null)return;
        var known=new java.util.HashSet<String>();for(var tile:captured.display().tiles())if(!tile.terrain().equals("?"))known.add(tile.id());
        if(ordersDirty){
            var cells=new java.util.HashSet<String>();for(var tile:captured.display().tiles())cells.add(tile.id());
            routeDetails=MapLiveData.routeDetails(world,cells);routes=routeDetails.stream().filter(r->r.hexes().size()>1).map(MapLiveData.Route::hexes).toList();ordersDirty=false;
        }
        var sizes=MapLiveData.projection(world);
        if(!sizes.equals(desiredProjection)){
            desiredProjection=java.util.Map.copyOf(sizes);lastProjection=null;
            projectionGeneration.incrementAndGet();projected.set(new Projection(version,null));
        }
        if(!sizes.equals(lastProjection)&&!projecting.get()){
            lastProjection=java.util.Map.copyOf(sizes);long stamp=projectionGeneration.get(),target=version;
            if(sizes.isEmpty())projected.set(new Projection(version,null));
            else{
                var input=captured.withProjectedSizes(sizes);var results=projected;var generations=projectionGeneration;var running=projecting;running.set(true);
                worker.execute(()->{try{var plan=input.finish().planning();if(generations.get()==stamp)results.set(new Projection(target,plan==null?null:plan.toJson()));}
                    catch(RuntimeException invalid){if(generations.get()==stamp)results.set(new Projection(target,null));}finally{running.set(false);}});
            }
        }
        Projection result=projected.get();
        server.overlay(version,gesture(),MapLiveData.geometry(currentMap,routes,result.version==version?result.json:null,routeDetails));
    }
    @Override public void receiveDispatch(int message) {
        if (closed.get()) return;
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> receiveDispatch(message)); return; }
        if (message == DispatchManager.WINDOWS_CLOSING) { close(); return; }
        if(paused.get())return;
        if(message==DispatchManager.ACTIONS_MAP_REDRAW||message==DispatchManager.PACKAGE_RELOAD||message==DispatchManager.ACTIONS_RELOAD){ordersDirty=true;return;}
        // Changes coalesce into the next tick. Invalidate before producing the replacement DTO.
        if (message == DispatchManager.LOCAL_MAP_REDRAW_RELOAD_TILES) {
            version = server.reset(previous == null ? "waiting" : "loading"); dirty = previous != null;
            captured=null;lastProjection=null;desiredProjection=null;projectionGeneration.incrementAndGet();projected.set(new Projection(-1,null));
        }
    }
    @Override public void receiveDispatch(int message,String text) { receiveDispatch(message); }
    @Override public void receiveDispatch(int message, Local local) {
        // Do not capture the mutable Local in an asynchronous callback. Read current selection on EDT.
        if (message == DispatchManager.LOCAL_MAP_CLICK) {
            Runnable follow = () -> { selectionClicked = true; tick(); };
            if (SwingUtilities.isEventDispatchThread()) follow.run(); else SwingUtilities.invokeLater(follow);
        }
    }
    @Override public void close() {
        if (closed.compareAndSet(false, true)) {
            timer.stop(); previous = null; server.close(); worker.shutdownNow();restoreHotkey();
            captured=null;projected.set(new Projection(-1,null));routes=java.util.List.of();routeDetails=java.util.List.of();
            if(inputs!=null)java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(inputs);
        }
        if(!SwingUtilities.isEventDispatchThread())try{worker.awaitTermination(3,java.util.concurrent.TimeUnit.SECONDS);}
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
        // DispatchManager holds weak references. The closed receiver is inert and retains no World.
    }
    /** Entry point for the default-off client setting. No second client or startup workflow. */
    static LiveCounselor attachEmbedded(LiveMapServer server){
        LiveCounselor bridge=new LiveCounselor(server,()->persistence.local.WorldManager.getInstance().getWorld(),
            ()->{var map=WorldFacadeCounselor.getInstance().getMapaControler();return map==null?null:map.getLocal();});
        bridge.enableInput();return bridge;
    }

}
