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
        private volatile java.util.function.BiConsumer<java.util.List<java.io.File>,java.util.function.BooleanSupplier> filesDropped=(files,valid)->{};
        private volatile java.util.function.Supplier<?> fileDropContext=()->null;
        private boolean fileDropsEnabled;
        private long dropEpoch;
        private PendingDrop pendingDrop;
        private record PendingDrop(long epoch,long started,java.lang.ref.WeakReference<?> context,java.util.List<java.io.File> files) { }
        public void onCreated(Runnable callback){ready=java.util.Objects.requireNonNull(callback);}
        public void onFilesDropped(java.util.function.BiConsumer<java.util.List<java.io.File>,java.util.function.BooleanSupplier> callback){filesDropped=java.util.Objects.requireNonNull(callback);}
        public void fileDropContext(java.util.function.Supplier<?> context){fileDropContext=java.util.Objects.requireNonNull(context);}
        public synchronized void enableFileDrops(boolean enabled){
            if(fileDropsEnabled!=enabled){fileDropsEnabled=enabled;clearFileDrop();}
        }
        private synchronized void clearFileDrop(){pendingDrop=null;dropEpoch++;}
        private boolean owns(CefBrowser candidate){return candidate==browser;}
        private final java.util.concurrent.atomic.AtomicInteger errors=new java.util.concurrent.atomic.AtomicInteger();
        private Session(HostPolicy policy,Runnable toggle,Runnable failure) {
            client=app.createClient();
            try{
            checkpoint.accept("sessionClient");
            client.addDragHandler((b,data,operations)->{
                synchronized(Session.this){
                    clearFileDrop();
                    if(!owns(b)||!fileDropsEnabled||closing.get()||!data.isFile())return false;
                    var paths=new java.util.Vector<String>();
                    if(!data.getFilePaths(paths)||paths.isEmpty()||paths.size()>100)return false;
                    var files=new java.util.ArrayList<java.io.File>();
                    try{for(String path:paths){var file=new java.io.File(path);if(!file.isAbsolute())return false;files.add(file);}}
                    catch(RuntimeException invalid){return false;}
                    pendingDrop=new PendingDrop(dropEpoch,System.nanoTime(),new java.lang.ref.WeakReference<>(fileDropContext.get()),java.util.List.copyOf(files));
                }
                return false;
            });
            client.addMessageRouter(CefMessageRouter.create(new CefMessageRouter.CefMessageRouterConfig("counselorFileDropQuery","counselorFileDropCancel"),new CefMessageRouterHandlerAdapter(){
                @Override public boolean onQuery(CefBrowser b,CefFrame f,long id,String request,boolean persistent,CefQueryCallback callback){
                    if(!owns(b)||persistent||!f.isMain()||!policy.permitsDocument(f.getURL())||request.length()>32768){callback.failure(1,"Drop unavailable");return true;}
                    if("cancel".equals(request)){synchronized(Session.this){if(pendingDrop!=null)clearFileDrop();}callback.success("");return true;}
                    final PendingDrop drop;
                    synchronized(Session.this){
                        drop=pendingDrop;pendingDrop=null;
                        try{
                            var names=com.google.gson.JsonParser.parseString(request).getAsJsonArray();
                            if(!fileDropsEnabled||closing.get()||drop==null||drop.epoch()!=dropEpoch||drop.context().get()!=fileDropContext.get()
                                    ||System.nanoTime()-drop.started()>TimeUnit.SECONDS.toNanos(60)||names.size()!=drop.files().size())throw new IllegalArgumentException();
                            for(int i=0;i<names.size();i++)if(!drop.files().get(i).getName().equals(names.get(i).getAsString()))throw new IllegalArgumentException();
                        }catch(RuntimeException invalid){callback.failure(1,"Drop unavailable");return true;}
                    }
                    SwingUtilities.invokeLater(()->{
                        synchronized(Session.this){if(!fileDropsEnabled||closing.get()||drop.epoch()!=dropEpoch||drop.context().get()!=fileDropContext.get())return;}
                        filesDropped.accept(drop.files(),()->{synchronized(Session.this){return fileDropsEnabled&&!closing.get()&&drop.epoch()==dropEpoch&&drop.context().get()==fileDropContext.get();}});
                    });
                    callback.success("");return true;
                }
            }));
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
            client.addLoadHandler(new CefLoadHandlerAdapter(){
                @Override public void onLoadStart(CefBrowser b,CefFrame f,CefRequest.TransitionType transition){if(f.isMain())clearFileDrop();}
                @Override public void onLoadEnd(CefBrowser b,CefFrame f,int status){if(f.isMain()&&policy.permitsDocument(f.getURL()))b.executeJavaScript("""
                    if(!window.__counselorFileDrop){
                        window.__counselorFileDrop=true;
                        const signal=request=>window.counselorFileDropQuery({request,onSuccess:()=>{},onFailure:()=>{}});
                        window.addEventListener('dragover',e=>{e.preventDefault();},true);
                        window.addEventListener('drop',e=>{
                            e.preventDefault();e.stopImmediatePropagation();
                            if(!e.isTrusted)return;
                            const files=Array.from(e.dataTransfer?.files||[]);
                            signal(files.length?JSON.stringify(files.map(f=>f.name)):'cancel');
                        },true);
                        window.addEventListener('dragleave',e=>{
                            if(e.isTrusted&&!e.relatedTarget&&(e.clientX<=0||e.clientY<=0||e.clientX>=innerWidth||e.clientY>=innerHeight))signal('cancel');
                        },true);
                        window.addEventListener('dragend',()=>signal('cancel'),true);
                    }
                    """,f.getURL(),0);}
                @Override public void onLoadError(CefBrowser b,CefFrame f,ErrorCode code,String text,String url){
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
            for(Session session:sessions){session.closing.set(true);session.enableFileDrops(false);session.browser.setCloseAllowed();}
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
