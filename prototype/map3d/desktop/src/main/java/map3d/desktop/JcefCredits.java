package map3d.desktop;

import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.concurrent.*;
import me.friwi.jcefmaven.*;
import org.cef.*;
import org.cef.browser.*;
import org.cef.handler.*;

/** Offline notice extraction from the exact prepared Chromium runtime. No report or network access. */
public final class JcefCredits {
    public static void main(String[] args)throws Exception{
        Path natives=Path.of(args[0]).toAbsolutePath(),work=Path.of(args[1]).toAbsolutePath();Files.createDirectories(work);
        NativePlatform.current().validate(natives);
        CountDownLatch terminated=new CountDownLatch(1),loaded=new CountDownLatch(1),closed=new CountDownLatch(1);
        CefAppBuilder builder=new CefAppBuilder();builder.setInstallDir(natives.toFile());builder.setSkipInstallation(true);builder.setMirrors(java.util.List.of());
        builder.getCefSettings().windowless_rendering_enabled=false;builder.getCefSettings().root_cache_path=work.resolve("profile").toString();
        builder.getCefSettings().log_file=work.resolve("credits.log").toString();builder.getCefSettings().remote_debugging_port=0;
        builder.addJcefArgs("--disable-background-networking","--disable-component-update","--no-first-run","--disable-sync","--mute-audio");
        builder.setAppHandler(new MavenCefAppHandlerAdapter(){@Override public void stateHasChanged(CefApp.CefAppState state){if(state==CefApp.CefAppState.TERMINATED)terminated.countDown();}});
        CefApp app=builder.build();CefClient client=app.createClient();HiddenBrowserWindow window=new HiddenBrowserWindow();
        client.addLoadHandler(new CefLoadHandlerAdapter(){@Override public void onLoadEnd(CefBrowser b,CefFrame f,int status){if(f.isMain())loaded.countDown();}});
        client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter(){@Override public void onBeforeClose(CefBrowser b){closed.countDown();}});
        client.addRequestHandler(new CefRequestHandlerAdapter(){
            @Override public CefResourceRequestHandler getResourceRequestHandler(CefBrowser b,CefFrame f,org.cef.network.CefRequest r,boolean navigation,boolean download,String initiator,org.cef.misc.BoolRef disable){
                return new CefResourceRequestHandlerAdapter(){@Override public boolean onBeforeResourceLoad(CefBrowser browser,CefFrame frame,org.cef.network.CefRequest request){
                    return !(request.getURL().startsWith("chrome://")||request.getURL().startsWith("data:"));
                }};
            }
        });
        CefBrowser browser=client.createBrowser("chrome://credits/",false,false);
        try{
            window.open(browser);browser.createImmediately();if(!loaded.await(25,TimeUnit.SECONDS))throw new IllegalStateException("Credits load timeout");
            String result=browser.getDevToolsClient().executeDevToolsMethod("Runtime.evaluate","{\"expression\":\"document.documentElement.textContent\",\"returnByValue\":true}").get(15,TimeUnit.SECONDS);
            String text=JsonParser.parseString(result).getAsJsonObject().getAsJsonObject("result").get("value").getAsString();
            if(text.length()<100000||text.split("Redistribution and use",-1).length<10)throw new IllegalStateException("Runtime did not expose complete credits");
            Files.writeString(work.resolve("CHROMIUM-CREDITS.txt"),text);System.out.println("Extracted runtime credits: "+text.length()+" characters.");
        }finally{try{browser.setCloseAllowed();browser.close(true);closed.await(10,TimeUnit.SECONDS);}finally{
            try{window.dispose();}finally{try{client.dispose();}finally{app.dispose();terminated.await(15,TimeUnit.SECONDS);}}
        }}
    }
}
