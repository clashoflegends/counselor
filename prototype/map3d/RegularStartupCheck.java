import control.services.map3d.Map3DBootstrap;
import control.services.map3d.OptionalMap3D;
import java.nio.file.*;

/** Test entry point deliberately has no CEF/Gson/extension classes on its system classpath. */
public final class RegularStartupCheck {
    public static void main(String[] args)throws Exception{
        persistenceCommons.SettingsManager.getInstance().setConfig(OptionalMap3D.CONFIG,"1");
        Map3DBootstrap.prepareAtStartup();
        var field=Map3DBootstrap.class.getDeclaredField("owner");field.setAccessible(true);Object owner=field.get(null);
        if(owner==null)throw new AssertionError("Regular startup did not initialize embedded owner");
        ClassLoader child=owner.getClass().getClassLoader();
        if(child==RegularStartupCheck.class.getClassLoader())throw new AssertionError("CEF was not isolated in the runtime child loader");
        var urls=((java.net.URLClassLoader)child).getURLs();
        if(java.util.Arrays.stream(urls).anyMatch(url->url.toString().contains("/jcef-natives-")&&url.toString().endsWith(".jar")))
            throw new AssertionError("Build-only native distribution archive leaked onto the runtime classpath");
        if(Class.forName("org.cef.CefApp",false,child).getClassLoader()!=child)throw new AssertionError("CEF split across class loaders");
        // Define private test support in the renderer's runtime package, so its package
        // access works without adding test classes or dependencies to the shipped bundle.
        var lookup=java.lang.invoke.MethodHandles.privateLookupIn(owner.getClass(),java.lang.invoke.MethodHandles.lookup());
        try(var files=Files.list(Path.of(args[3]).resolve("extension-checks"))){
            for(Path file:files.filter(p->p.getFileName().toString().startsWith("EmbeddedCheck")&&p.toString().endsWith(".class")).sorted().toList())
                lookup.defineClass(Files.readAllBytes(file));
        }
        Class<?> check=Class.forName("EmbeddedCheck",true,child);
        Thread diagnostics=new Thread(()->{try{Thread.sleep(35000);StringBuilder out=new StringBuilder();
            Thread.getAllStackTraces().forEach((thread,stack)->{if(thread.getName().equals("main")||thread.getName().contains("AWT-EventQueue")||thread.getName().contains("CEF")||thread.getName().contains("map")||thread.getName().contains("close-wait")){
                out.append(thread.getName()).append(' ').append(thread.getState()).append('\n');for(var frame:stack)out.append("  ").append(frame).append('\n');}});
            Files.writeString(Path.of(args[3]).resolve("startup-threads.txt"),out);
        }catch(Exception ignored){}},"startup-test-diagnostics");diagnostics.setDaemon(true);diagnostics.start();
        try{check.getMethod("runPrepared",String[].class,owner.getClass()).invoke(null,args,owner);}
        catch(java.lang.reflect.InvocationTargetException failure){failure.getCause().printStackTrace(System.err);System.exit(1);}
        System.out.println("Regular startup child-loader checks passed");
    }
}
