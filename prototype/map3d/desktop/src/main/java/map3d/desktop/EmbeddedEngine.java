package map3d.desktop;

import java.nio.file.*;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import me.friwi.jcefmaven.*;
import org.cef.*;
import org.cef.browser.*;
import org.cef.callback.*;
import org.cef.handler.*;
import org.cef.misc.BoolRef;
import org.cef.network.CefRequest;

/** Bootstrap-wide optional engine. Initialize before AWT; sessions never dispose/reinitialize it. */
public final class EmbeddedEngine implements AutoCloseable {
    private final CefApp app;
    private final CefClient startupClient;
    private final CountDownLatch terminated=new CountDownLatch(1);
    private final AtomicBoolean closed=new AtomicBoolean();
    private RuntimeException shutdownFailure;
    private final Set<Session> sessions=ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.atomic.AtomicInteger consoleErrors=new java.util.concurrent.atomic.AtomicInteger();
    public int errors(){return consoleErrors.get();}
    private final java.util.function.Consumer<String> checkpoint;
    private volatile Runnable quitRequest=()->{};
    public void onQuit(Runnable request){quitRequest=java.util.Objects.requireNonNull(request);}

    public EmbeddedEngine(Path natives,Path work,boolean software)throws Exception {
        this(natives,work,software,phase->{});
    }
    /** Optional test checkpoint permits bounded constructor-rollback checks in isolated processes. */
    public EmbeddedEngine(Path natives,Path work,boolean software,java.util.function.Consumer<String> checkpoint)throws Exception {
        this.checkpoint=java.util.Objects.requireNonNull(checkpoint);
        if(Thread.currentThread().getName().startsWith("AWT-EventQueue"))throw new IllegalStateException("Initialize before Swing startup");
        NativePlatform.current().validate(natives);
        Files.createDirectories(work);
        CefAppBuilder builder=new CefAppBuilder();builder.setInstallDir(natives.toFile());builder.setSkipInstallation(true);builder.setMirrors(java.util.List.of());
        builder.getCefSettings().windowless_rendering_enabled=false;
        builder.getCefSettings().remote_debugging_port=0;builder.getCefSettings().persist_session_cookies=false;
        builder.getCefSettings().root_cache_path=work.resolve("profile").toAbsolutePath().toString();
        builder.getCefSettings().log_file=work.resolve("cef.log").toAbsolutePath().toString();
        builder.getCefSettings().log_severity=CefSettings.LogSeverity.LOGSEVERITY_ERROR;
        builder.addJcefArgs("--disable-background-networking","--disable-component-update","--disable-sync","--disable-extensions","--no-first-run",
            "--no-default-browser-check","--deny-permission-prompts","--mute-audio","--disable-features=MediaRouter,OptimizationHints,AutofillServerCommunication");
        if(software)builder.addJcefArgs("--use-angle=swiftshader","--enable-unsafe-swiftshader");
        builder.setAppHandler(new MavenCefAppHandlerAdapter(){
            @Override public boolean onBeforeTerminate(){SwingUtilities.invokeLater(quitRequest);return true;}
            @Override public void stateHasChanged(CefApp.CefAppState state){if(state==CefApp.CefAppState.TERMINATED)terminated.countDown();}
        });
        app=builder.build();
        CefClient first=null;
        try{checkpoint.accept("engine");first=app.createClient();checkpoint.accept("startupClient");startupClient=first;}
        catch(RuntimeException|LinkageError failure){try{if(first!=null)first.dispose();}finally{app.dispose();terminated.await(15,TimeUnit.SECONDS);}throw failure;}
    }

    public synchronized Session open(String origin,Runnable toggle,Runnable failure) {
        if(closed.get())throw new IllegalStateException("Engine closed");
        Session session=new Session(new HostPolicy(origin,true),toggle,failure);sessions.add(session);return session;
    }

    public final class Session implements AutoCloseable {
        private final CefClient client;
        private final CefBrowser browser;
        private final AtomicBoolean closing=new AtomicBoolean();
        private volatile Runnable ready=()->{};
        public void onCreated(Runnable callback){ready=java.util.Objects.requireNonNull(callback);}
        private final java.util.concurrent.atomic.AtomicInteger errors=new java.util.concurrent.atomic.AtomicInteger();
        private Session(HostPolicy policy,Runnable toggle,Runnable failure) {
            client=app.createClient();
            try{
            checkpoint.accept("sessionClient");
            client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter(){
                @Override public void onAfterCreated(CefBrowser b){SwingUtilities.invokeLater(()->{if(!closing.get())ready.run();});}
                @Override public boolean onBeforePopup(CefBrowser b,CefFrame f,String url,String name){return true;}
            });
            client.addRequestHandler(new CefRequestHandlerAdapter(){
                @Override public boolean onBeforeBrowse(CefBrowser b,CefFrame f,CefRequest r,boolean gesture,boolean redirect){return !f.isMain()||!policy.permitsDocument(r.getURL());}
                @Override public boolean onOpenURLFromTab(CefBrowser b,CefFrame f,String url,boolean gesture){return true;}
                @Override public CefResourceRequestHandler getResourceRequestHandler(CefBrowser b,CefFrame f,CefRequest r,boolean navigation,boolean download,String initiator,BoolRef disable){
                    return new CefResourceRequestHandlerAdapter(){@Override public boolean onBeforeResourceLoad(CefBrowser bb,CefFrame ff,CefRequest rr){return !policy.permitsResource(rr.getURL(),rr.getMethod());}};
                }
            });
            client.addDownloadHandler(new CefDownloadHandlerAdapter(){
                @Override public boolean onBeforeDownload(CefBrowser b,CefDownloadItem item,String name,CefBeforeDownloadCallback cb){return true;}
                @Override public void onDownloadUpdated(CefBrowser b,CefDownloadItem item,CefDownloadItemCallback cb){cb.cancel();}
            });
            client.addDialogHandler((b,mode,title,path,filters,extensions,descriptions,cb)->{cb.Cancel();return true;});
            client.addJSDialogHandler(new CefJSDialogHandlerAdapter(){@Override public boolean onJSDialog(CefBrowser b,String url,JSDialogType type,String message,String prompt,CefJSDialogCallback cb,BoolRef suppress){cb.Continue(false,"");return true;}});
            client.addContextMenuHandler(new CefContextMenuHandlerAdapter(){@Override public void onBeforeContextMenu(CefBrowser b,CefFrame f,CefContextMenuParams p,CefMenuModel m){m.clear();}});
            client.addKeyboardHandler(new CefKeyboardHandlerAdapter(){@Override public boolean onKeyEvent(CefBrowser b,CefKeyEvent event){
                if(event.windows_key_code==121&&event.type==CefKeyEvent.EventType.KEYEVENT_RAWKEYDOWN){SwingUtilities.invokeLater(toggle);return true;}return false;
            }});
            client.addDisplayHandler(new CefDisplayHandlerAdapter(){@Override public boolean onConsoleMessage(CefBrowser b,CefSettings.LogSeverity level,String message,String source,int line){
                if(level==CefSettings.LogSeverity.LOGSEVERITY_ERROR||level==CefSettings.LogSeverity.LOGSEVERITY_FATAL){errors.incrementAndGet();consoleErrors.incrementAndGet();}return true;}});
            client.addLoadHandler(new CefLoadHandlerAdapter(){@Override public void onLoadError(CefBrowser b,CefFrame f,ErrorCode code,String text,String url){
                if(f.isMain()&&!closing.get()&&code!=ErrorCode.ERR_ABORTED)SwingUtilities.invokeLater(failure);
            }});
            browser=client.createBrowser(policy.address(),false,false);
            }catch(RuntimeException|LinkageError error){client.dispose();throw error;}
        }
        public int errors(){return errors.get();}
        public void viewMode(long epoch,boolean active){
            if(closing.get()||browser.getIdentifier()<=0)return;
            if(SwingUtilities.isEventDispatchThread())throw new IllegalStateException("View synchronization must not block EDT");
            String code="window.dispatchEvent(new CustomEvent('counselor-view-mode',{detail:{epoch:"+epoch+",active:"+active+"}}));true";
            try{browser.getDevToolsClient().executeDevToolsMethod("Runtime.evaluate",new com.google.gson.Gson().toJson(java.util.Map.of("expression",code,"returnByValue",true))).get(3,TimeUnit.SECONDS);}
            catch(Exception failed){throw new IllegalStateException("Embedded view synchronization unavailable",failed);}
        }
        public java.awt.Component component(){return browser.getUIComponent();}
        public CefBrowser browser(){return browser;}
        @Override public void close(){
            // Settings only pauses this cached session. Destruction belongs to the final
            // engine owner, including browsers which have not acquired a native peer yet.
            EmbeddedEngine.this.close();
        }
    }
    @Override public synchronized void close(){
        if(SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Close engine off EDT");
        // synchronized makes concurrent callers await the same completed shutdown/result.
        if(!closed.compareAndSet(false,true)){if(shutdownFailure!=null)throw shutdownFailure;return;}
        try{
            for(Session session:sessions){session.closing.set(true);session.browser.setCloseAllowed();}
            // JCEF invokes our onBeforeClose before its internal client cleanup finishes.
            // Disposing clients there and then the app can invert app/browser-map locks.
            // Let CefApp initiate and own all client/browser disposal exactly once.
            app.dispose();
            if(!terminated.await(15,TimeUnit.SECONDS))throw new IllegalStateException("Embedded engine shutdown timeout");
        }catch(InterruptedException interrupted){Thread.currentThread().interrupt();shutdownFailure=new IllegalStateException("Embedded shutdown interrupted",interrupted);throw shutdownFailure;}
        catch(RuntimeException failure){shutdownFailure=failure;throw failure;}
        finally{sessions.clear();}
    }
}
