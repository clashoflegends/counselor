package control.services.map3d;

import java.io.InputStream;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import persistenceCommons.SettingsManager;

/** Early optional native startup. No AWT calls, native dependencies or background initializer. */
public final class Map3DBootstrap {
    private enum State { COLD, MISSING, FAILED, READY }
    private static volatile State state=State.COLD;
    private static boolean attempted;
    private static volatile URLClassLoader loader;
    private static volatile AutoCloseable owner;
    private Map3DBootstrap() { }

    static String platform(String os,String arch) {
        os=os.toLowerCase(Locale.ROOT);arch=arch.toLowerCase(Locale.ROOT);
        boolean intel=Set.of("amd64","x86_64").contains(arch);
        if(os.startsWith("windows")&&intel)return "windows-amd64";
        if(os.equals("mac os x")||os.equals("darwin")){
            if(intel)return "macosx-amd64";if(Set.of("aarch64","arm64").contains(arch))return "macosx-arm64";
        }
        return null;
    }
    static String platform(){return platform(System.getProperty("os.name",""),System.getProperty("os.arch",""));}
    static Path assets(Path runtime){return Files.isDirectory(runtime.resolve("assets"))?runtime.resolve("assets"):runtime;}
    static Path nativeHome(Path assets,String platform){return platform.startsWith("macosx-")?assets.resolve("local").resolve(platform):assets.resolve("local");}

    /** One synchronous attempt before Main touches Toolkit/Swing. Never retry JNI in this JVM. */
    public static synchronized void prepareAtStartup() {
        if(attempted)return;
        attempted=true;
        if(!"1".equals(SettingsManager.getInstance().getConfig(OptionalMap3D.CONFIG,"0"))||Boolean.getBoolean("java.awt.headless"))return;
        String platform=platform();if(platform==null)return;
        Path runtime=OptionalMap3D.locate();if(runtime==null){state=State.MISSING;return;}
        try {
            var urls=classpath(runtime,platform);
            loader=new URLClassLoader(urls.toArray(java.net.URL[]::new),Map3DBootstrap.class.getClassLoader());
            Runtime.getRuntime().addShutdownHook(new Thread(()->{
                try{if(owner!=null)inLoader(owner.getClass().getClassLoader(),()->{owner.close();return null;});}catch(Exception|LinkageError ignored){}
                finally{try{loader.close();}catch(java.io.IOException ignored){}}
            },"embedded-loader-shutdown"));
            owner=inLoader(loader,()->(AutoCloseable)Class.forName("EmbeddedCounselor",true,loader).getMethod("prepare",Path.class).invoke(null,assets(runtime)));
            state=State.READY;
        }catch(NoSuchFileException missing){state=State.MISSING;}
        catch(Exception|LinkageError failure){
            // The initializer has returned/cleaned up. Never abandon a still-running initializer
            // and start Swing alongside it, or try a replacement class loader in this JVM.
            state=State.FAILED;System.err.println("Optional embedded 3D could not initialize; using the 2D map.");
        }
    }
    static <T> T inLoader(ClassLoader child,java.util.concurrent.Callable<T> action)throws Exception{
        Thread thread=Thread.currentThread();ClassLoader before=thread.getContextClassLoader();
        try{thread.setContextClassLoader(child);return action.call();}finally{thread.setContextClassLoader(before);}
    }
    static List<java.net.URL> classpath(Path runtime,String platform)throws Exception{
        boolean packaged=Files.isDirectory(runtime.resolve("extension"));
        if(packaged){
            var manifest=Map3DRuntimeManifest.read(runtime,platform);manifest.verify(runtime);
            if(runtime.getParent()!=null&&runtime.getParent().getFileName().toString().equals("runtimes")&&!runtime.getFileName().toString().equals(manifest.id()))
                throw Map3DRuntimeManifest.invalid();
        }
        Path assets=assets(runtime),home=nativeHome(assets,platform),libs=home.resolve("desktop-libs");
        Path extension=runtime.resolve(Files.isDirectory(runtime.resolve("extension"))?"extension":".classes");
        Path desktop=home.resolve("desktop-classes");
        for(Path file:List.of(extension.resolve("EmbeddedCounselor.class"),desktop.resolve("map3d/desktop/EmbeddedEngine.class"),home.resolve("jcef-natives/build_meta.json")))
            if(!Files.isRegularFile(file))throw new NoSuchFileException("Optional 3D component missing");
        var expected=expectedLibraries(platform,packaged);
        Set<String> actual=new HashSet<>();try(var files=Files.list(libs)){files.forEach(p->actual.add(p.getFileName().toString()));}
        if(expected.size()!=(packaged?10:11)||!actual.equals(expected.keySet()))throw new IllegalStateException("Unexpected optional 3D dependencies");
        var urls=new ArrayList<java.net.URL>();urls.add(extension.toUri().toURL());urls.add(desktop.toUri().toURL());
        byte[] buffer=new byte[1024*1024];
        for(var entry:expected.entrySet()){
            Path file=libs.resolve(entry.getKey());if(Files.isSymbolicLink(file)||!Files.isRegularFile(file))throw new IllegalStateException("Invalid optional dependency");
            MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream input=Files.newInputStream(file)){
                int count;while((count=input.read(buffer))!=-1)digest.update(buffer,0,count);
            }
            if(!HexFormat.of().formatHex(digest.digest()).equals(entry.getValue()))throw new IllegalStateException("Changed optional 3D dependency");
            if(!entry.getKey().startsWith("jcef-natives-"))urls.add(file.toUri().toURL());
        }
        return urls;
    }

    static SortedMap<String,String> expectedLibraries(String platform,boolean packaged)throws java.io.IOException{
        Properties pins=new Properties();try(InputStream input=Map3DBootstrap.class.getResourceAsStream("runtime.properties")){
            if(input==null)throw new IllegalStateException("Runtime inventory missing");pins.load(input);
        }
        var expected=new TreeMap<String,String>();
        for(String key:pins.stringPropertyNames())for(String prefix:List.of("common.",platform+"."))
            if(key.startsWith(prefix))expected.put(key.substring(prefix.length()),pins.getProperty(key));
        // The verified build cache keeps the archive for extraction; installed runtimes do not.
        if(packaged)expected.keySet().removeIf(name->name.startsWith("jcef-natives-"));
        return expected;
    }
    static String feedbackKey(){
        if(OptionalMap3D.bundled()&&(state==State.FAILED||state==State.MISSING))return "bundledFailed";
        if(state==State.FAILED)return "failed";
        if(state==State.MISSING)return "missing";
        Path runtime=OptionalMap3D.locate();if(runtime==null)return OptionalMap3D.bundled()?"bundledFailed":"missing";
        try{classpath(runtime,platform());return "restart";}
        catch(NoSuchFileException missing){return "missing";}
        catch(Exception invalid){return OptionalMap3D.bundled()?"bundledFailed":"failed";}
    }
}
