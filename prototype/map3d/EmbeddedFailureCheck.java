import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import map3d.desktop.EmbeddedEngine;

/** Each initialization fault runs in a fresh JVM: CEF cannot be reinitialized after final shutdown. */
public final class EmbeddedFailureCheck {
    public static void main(String[] args)throws Exception{
        var injected=new AtomicBoolean();String fault=args[2];
        EmbeddedEngine engine=null;
        try{
            engine=new EmbeddedEngine(Path.of(args[0]).resolve("local/jcef-natives"),Path.of(args[1]),false,phase->{
                if(phase.equals(fault)&&injected.compareAndSet(false,true))throw new IllegalStateException("Expected injected constructor failure");
            });
            if(!fault.equals("sessionClient"))throw new AssertionError("Startup fault was not injected");
            try{engine.open("http://127.0.0.1:8765/",()->{},()->{});throw new AssertionError("Session fault was not injected");}
            catch(IllegalStateException expected){if(!injected.get())throw expected;}
        }catch(IllegalStateException expected){if(!injected.get())throw expected;}
        finally{if(engine!=null)engine.close();}
        if(!injected.get())throw new AssertionError("Fault checkpoint missing");
        System.out.println("Embedded constructor rollback passed: "+fault);
    }
}
