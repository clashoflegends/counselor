import control.services.map3d.OptionalMap3D;
import control.support.ControlBase;
import control.support.DispatchManager;
import gui.MainResultWindowGui;
import java.awt.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import map3d.desktop.EmbeddedEngine;

/** Optional in-process renderer, prepared before AWT by the normal or explicit bootstrap. */
public final class EmbeddedCounselor extends ControlBase implements AutoCloseable {
    private final Path assets;
    private final EmbeddedEngine engine;
    private final AtomicBoolean closed=new AtomicBoolean();
    private volatile EmbeddedSession current;
    private final java.util.concurrent.atomic.AtomicLong activations=new java.util.concurrent.atomic.AtomicLong();

    EmbeddedCounselor(Path assets,EmbeddedEngine engine){this.assets=assets;this.engine=engine;registerDispatchManagerForMsg(DispatchManager.WINDOWS_CLOSING);}

    synchronized AutoCloseable open()throws Exception{
        if(closed.get())throw new IllegalStateException("Embedded bootstrap closed");
        if(current==null)current=new EmbeddedSession();
        EmbeddedSession session=current;long generation=activations.incrementAndGet();
        session.browser.viewMode(generation,true);
        SwingUtilities.invokeLater(()->{if(!closed.get()&&activations.get()==generation)session.activate();});
        return new OptionalMap3D.Activation(){
            private final AtomicBoolean revoked=new AtomicBoolean();
            @Override public void revoke(){
                if(activations.get()!=generation||!revoked.compareAndSet(false,true))return;
                session.browser.enableFileDrops(false);
                session.bridge.revokeEmbedded();
                SwingUtilities.invokeLater(()->{if(activations.get()==generation)session.pause();});
            }
            @Override public void close(){revoke();if(activations.get()==generation)session.browser.viewMode(generation,false);}
        };
    }
    final class EmbeddedSession implements AutoCloseable {
        final LiveMapServer server;
        final LiveCounselor bridge;
        final EmbeddedEngine.Session browser;
        final AtomicBoolean stopped=new AtomicBoolean();
        final Timer timer;
        MainResultWindowGui owner;
        boolean showing=true,created,installed;
        EmbeddedSession()throws Exception{
            server=new LiveMapServer(assets,0);
            try{bridge=LiveCounselor.attachEmbedded(server);}catch(RuntimeException|LinkageError failure){server.close();throw failure;}
            bridge.revokeEmbedded();
            try{browser=engine.open(server.address(),this::toggle,()->{
                    if(stopped.get())return;
                    show(false);DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.STATUS_BAR_MSG,"Embedded 3D unavailable; the 2D map remains available.");
                });
            }catch(RuntimeException|LinkageError failure){bridge.close();throw failure;}
            bridge.embeddedSurface(browser.component());
            browser.fileDropContext(()->persistence.local.WorldManager.getInstance().getWorld());
            browser.onFilesDropped((files,valid)->{
                if(!stopped.get()&&!closed.get()&&showing&&owner!=null&&SwingUtilities.isDescendingFrom(browser.component(),owner))
                    new gui.services.EgfDropHandler(owner).importFiles(files,()->valid.getAsBoolean()&&!stopped.get()&&!closed.get()&&showing
                        &&owner!=null&&SwingUtilities.isDescendingFrom(browser.component(),owner));
            });
            browser.onCreated(this::confirmLayout);
            bridge.embeddedActions(this::toggle,()->show(false));
            timer=new Timer(250,event->attach());
        }
        void activate(){if(stopped.get())return;if(!installed){bridge.install();installed=true;}bridge.resumeEmbedded();showing=true;timer.start();attach();}
        void pause(){if(stopped.get())return;browser.enableFileDrops(false);timer.stop();bridge.pauseEmbedded();showing=false;if(owner!=null)owner.removeMapRenderer(browser.component());}
        void toggle(){show(!showing);}
        void show(boolean enabled){if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("EDT required");if(stopped.get())return;
            showing=enabled;attach();if(owner!=null&&owner.isShowing()){
                if(enabled)browser.component().requestFocusInWindow();else owner.requestFocusInWindow();}}
        void attach(){
            if(stopped.get()||closed.get())return;
            var map=control.facade.WorldFacadeCounselor.getInstance().getMapaControler();
            if(persistence.local.WorldManager.getInstance().getWorld()==null||map==null||map.getTabGui()==null){
                browser.enableFileDrops(false);
                // Keep Counselor's no-turn teaser/hints; there is no map slot to render yet.
                if(owner!=null)owner.removeMapRenderer(browser.component());return;
            }
            MainResultWindowGui next=findMain();
            if(next!=owner){if(owner!=null)owner.removeMapRenderer(browser.component());owner=next;}
            if(owner!=null){
                browser.enableFileDrops(showing);
                boolean attached=SwingUtilities.isDescendingFrom(browser.component(),owner);
                owner.setMapRenderer(showing?browser.component():null);
                if(showing&&!attached){
                    MainResultWindowGui target=owner;
                    // A single deferred layout gives the heavyweight child its final viewport
                    // before native creation; do not create it during split-pane insertion.
                    SwingUtilities.invokeLater(()->{
                        if(stopped.get()||!showing||owner!=target||!SwingUtilities.isDescendingFrom(browser.component(),target))return;
                        var window=SwingUtilities.getWindowAncestor(target);if(window!=null)window.validate();
                        if(browser.component() instanceof Container container)container.doLayout();
                        if(!created&&browser.component().isDisplayable()&&browser.component().getWidth()>0&&browser.component().getHeight()>0){
                            created=true;browser.browser().createImmediately();
                        }else if(created)confirmLayout();
                    });
                }
            }
        }
        void confirmLayout(){
            if(stopped.get()||!showing||owner==null||!SwingUtilities.isDescendingFrom(browser.component(),owner))return;
            var view=browser.component();if(view instanceof Container container)container.doLayout();
            // Windowed JCEF listens for ancestor bounds changes. A newly created/reinserted
            // browser needs the current bounds even when the parent itself did not resize.
            view.dispatchEvent(new java.awt.event.HierarchyEvent(view,java.awt.event.HierarchyEvent.ANCESTOR_RESIZED,view.getParent(),view.getParent()));
        }
        @Override public void close(){
            if(!stopped.compareAndSet(false,true))return;
            timer.stop();bridge.close();
            try{browser.close();}finally{SwingUtilities.invokeLater(()->{if(owner!=null){owner.removeMapRenderer(browser.component());owner=null;}});}
        }
    }
    static MainResultWindowGui findMain(){for(Window window:Window.getWindows())if(window.isDisplayable()){
        MainResultWindowGui found=find(window);if(found!=null)return found;}return null;}
    private static MainResultWindowGui find(Component component){
        if(component instanceof MainResultWindowGui main)return main;
        if(component instanceof Container container)for(Component child:container.getComponents()){var main=find(child);if(main!=null)return main;}return null;
    }
    @Override public void receiveDispatch(int message){if(message!=DispatchManager.WINDOWS_CLOSING||closed.get())return;
        Thread shutdown=new Thread(this::close,"embedded-map-shutdown");
        var application=baseLib.Application.getInstance();if(application!=null)application.registerThread(shutdown);shutdown.start();
    }
    @Override public void close(){if(!closed.compareAndSet(false,true))return;activations.incrementAndGet();
        try{var session=current;if(session!=null)session.close();}finally{engine.close();}}

    public static AutoCloseable prepare(Path assets)throws Exception{
        Path work=Files.createTempDirectory("counselor-embedded-");
        EmbeddedEngine engine=new EmbeddedEngine(map3d.desktop.NativePlatform.current().runtime(assets).resolve("jcef-natives"),work,
            Boolean.getBoolean("counselor.map3d.software"));
        EmbeddedCounselor host=new EmbeddedCounselor(assets,engine);
        engine.onQuit(()->{var main=findMain();var window=main==null?null:SwingUtilities.getWindowAncestor(main);
            if(window!=null)window.dispatchEvent(new java.awt.event.WindowEvent(window,java.awt.event.WindowEvent.WINDOW_CLOSING));});
        try{
            OptionalMap3D.installEmbeddedFactory(host::open);return host;
        }catch(Exception|LinkageError failure){host.close();throw failure;}
    }
}
