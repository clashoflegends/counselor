package control.services.map3d;

import control.support.DispatchManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import persistenceCommons.SettingsManager;
import persistenceCommons.SysApoio;

/** Default-off optional renderer integration. Core code has no compile-time Chromium dependency. */
public final class OptionalMap3D {
    /** Optional embedded activations can revoke queued input before asynchronous cleanup. */
    public interface Activation extends AutoCloseable { void revoke(); }
    public static final String CONFIG = "Map3DEnabled";
    public static final String STYLE = "3D view (experimental)";
    private record Session(AutoCloseable bridge, java.util.concurrent.atomic.AtomicBoolean revoked) implements AutoCloseable {
        Session(AutoCloseable bridge) { this(bridge,new java.util.concurrent.atomic.AtomicBoolean()); }
        void revoke() { if(revoked.compareAndSet(false,true)&&bridge instanceof Activation activation)activation.revoke(); }
        @Override public void close() { try { Map3DBootstrap.inLoader(bridge.getClass().getClassLoader(),()->{bridge.close();return null;}); } catch (Exception|LinkageError ignored) { }
        }
    }
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(1),task->{
        Thread thread=new Thread(task,"optional-map3d");thread.setDaemon(true);return thread;
    },new ThreadPoolExecutor.DiscardOldestPolicy());
    private static final AtomicLong REVISION = new AtomicLong();
    private static volatile boolean requested;
    private static Session session;
    private static volatile java.util.concurrent.Callable<? extends AutoCloseable> embeddedFactory;
    /** Prototype bootstrap provides a session factory backed by its already initialized engine. */
    public static synchronized void installEmbeddedFactory(java.util.concurrent.Callable<? extends AutoCloseable> factory) {
        if (factory == null || embeddedFactory != null || session != null || requested) throw new IllegalStateException("Embedded factory already installed, active session or missing factory");
        embeddedFactory = factory;
    }
    static synchronized boolean running() { return session != null; }
    public static synchronized boolean active() { return session != null || requested; }
    public static long revision() { return REVISION.get(); }
    public static boolean isStyle(String value) { return STYLE.equals(value); }
    static { Runtime.getRuntime().addShutdownHook(new Thread(()->{requested=false;REVISION.incrementAndGet();IO.shutdownNow();closeCurrent();},"optional-map3d-close")); }
    private OptionalMap3D() { }

    public static String text(String key) {
        Locale locale=Locale.forLanguageTag(SettingsManager.getInstance().getConfig("language","en"));
        return ResourceBundle.getBundle("control.services.map3d.optional",locale,
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)).getString(key);
    }
    public static boolean supported() {
        if (embeddedFactory != null) return true; // Bootstrap has already validated/initialized its native platform.
        return Map3DBootstrap.platform()!=null;
    }
    public static void startConfigured() {
        if("1".equals(SettingsManager.getInstance().getConfig(CONFIG,"0")))setEnabled(true);
    }
    /** Existing Matisse selector: localize its 3D entry without ever passing it to the 2D tile loader. */
    public static void bind(JComboBox selector) {
        selector.setRenderer(new javax.swing.DefaultListCellRenderer(){
            @Override public java.awt.Component getListCellRendererComponent(javax.swing.JList list,Object value,int index,boolean selected,boolean focus){
                var label=super.getListCellRendererComponent(list,STYLE.equals(value)?text("label"):value,index,selected,focus);
                if(STYLE.equals(value)&&!supported())label.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));return label;
            }
        });
        selector.setToolTipText(text(supported()?"tooltip":"unsupported"));
        if(active()||"1".equals(SettingsManager.getInstance().getConfig(CONFIG,"0")))
            for(int i=0;i<selector.getItemCount();i++)if(STYLE.equals(selector.getItemAt(i))){selector.setSelectedIndex(i);break;}
    }
    public static void setEnabled(boolean enabled) {
        requested=enabled;REVISION.incrementAndGet();
        Session current;synchronized(OptionalMap3D.class){current=session;}
        if(!enabled&&current!=null)current.revoke();
        IO.execute(OptionalMap3D::reconcile);
    }
    private static void reconcile() {
        long stamp=REVISION.get();
        if(!requested){closeCurrent();return;}
        if(!supported()){feedback("unsupported",stamp);return;}
        synchronized(OptionalMap3D.class){if(session!=null&&!session.revoked.get())return;}
        closeCurrent(); // A coalesced off/on request must replace its revoked activation handle.
        var factory=embeddedFactory;
        if(factory!=null){
            try {
                Session opened=new Session(Map3DBootstrap.inLoader(factory.getClass().getClassLoader(),factory::call));
                synchronized(OptionalMap3D.class){if(requested&&REVISION.get()==stamp){session=opened;return;}}
                opened.close();
            } catch(Exception|LinkageError failure){feedback("failed",stamp);}
            return; // An embedded failure must never launch a second engine/process.
        }
        feedback(Map3DBootstrap.feedbackKey(),stamp);
    }
    static Path locate() {
        Path home=null;
        try{home=appHome();}catch(RuntimeException unavailable){}
        if(Map3DBundledRuntime.present(home))return locate(home,null);
        try{String data=SysApoio.getInstallerDataDir();return locate(home,data==null?null:Path.of(data,"map3d"));}
        catch(RuntimeException unavailable){return null;}
    }
    static Path locate(Path home,Path userRuntime){
        return locate(home,userRuntime,Map3DBootstrap.platform());
    }
    static Path locate(Path home,Path userRuntime,String platform){
        return locate(home,userRuntime,platform,null);
    }
    static Path locate(Path home,Path userRuntime,String platform,Path bundledCache){
        if(Map3DBundledRuntime.present(home)){
            try{return bundledCache==null?Map3DBundledRuntime.selected(home,platform):Map3DBundledRuntime.selected(home,platform,bundledCache);}
            catch(java.io.IOException|RuntimeException invalid){return null;}
        }
        var candidates=new java.util.LinkedHashSet<Path>();if(userRuntime!=null)candidates.add(userRuntime);
        if(home!=null){
            candidates.add(home.resolve("map3d")); // The install target wins over all legacy/static/source locations.
            if(home.getFileName().toString().equals("app"))candidates.add(home.getParent().resolve("map3d"));
            candidates.add(home);candidates.add(home.resolve("prototype/map3d"));
        }
        for(Path path:candidates){
            try{Path selected=candidate(path);if(selected!=null)return selected;}
            catch(java.io.IOException invalid){return null;} // An explicit broken selection never falls back to a different runtime.
        }
        return null;
    }
    /** Same persistent user-data location as installed Counselor; portable/source uses its app home. */
    public static Path installDirectory(){
        String data=SysApoio.getInstallerDataDir();if(data!=null)return Path.of(data,"map3d");
        return appHome().resolve("map3d");
    }
    /** Cheap authoritative package marker check; never hashes the native payload on the EDT. */
    public static boolean bundled(){
        try{return Map3DBundledRuntime.present(appHome());}catch(RuntimeException unavailable){return false;}
    }
    private static Path appHome(){
        try{
            Path code=Path.of(OptionalMap3D.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
            Path home=Files.isDirectory(code)?code:code.getParent();
            if(home.getFileName().toString().equals("classes")&&java.util.Set.of("build","target").contains(home.getParent().getFileName().toString()))home=home.getParent().getParent();
            if(java.util.Set.of("dist","target").contains(home.getFileName().toString()))home=home.getParent();
            return home;
        }catch(Exception unavailable){throw new IllegalStateException("Counselor application location unavailable");}
    }
    static Path candidate(Path path)throws java.io.IOException{
        if(Files.exists(path.resolve(Map3DRuntimeInstaller.POINTER),java.nio.file.LinkOption.NOFOLLOW_LINKS))return Map3DRuntimeInstaller.selected(path);
        return Files.isRegularFile(path.resolve("extension/LiveCounselor.class"))||Files.isRegularFile(path.resolve(".classes/LiveCounselor.class"))?path:null;
    }
    private static void feedback(String key,long stamp) { SwingUtilities.invokeLater(()->{
        if(requested&&REVISION.get()==stamp)DispatchManager.getInstance().sendDispatchForMsg(DispatchManager.STATUS_BAR_MSG,text(key));
    }); }
    private static void closeCurrent() {
        Session current;synchronized(OptionalMap3D.class){current=session;session=null;}
        if(current!=null)current.close();
    }
}
