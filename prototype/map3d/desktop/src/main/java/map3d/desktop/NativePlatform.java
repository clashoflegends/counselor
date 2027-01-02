package map3d.desktop;

import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.*;

/** Native layout policy only. Never loads a library, changes signatures or removes quarantine. */
public enum NativePlatform {
    WINDOWS_X64("windows-amd64"),MAC_INTEL("macosx-amd64"),MAC_ARM("macosx-arm64");
    public static final String BUILD="jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83";
    private final String id;
    NativePlatform(String id){this.id=id;}
    public String id(){return id;}
    public boolean mac(){return this!=WINDOWS_X64;}
    public static NativePlatform detect(String os,String arch){
        os=os.toLowerCase(Locale.ROOT);arch=arch.toLowerCase(Locale.ROOT);
        boolean intel=Set.of("amd64","x86_64").contains(arch);
        if(os.startsWith("windows")&&intel)return WINDOWS_X64;
        if(os.equals("mac os x")||os.equals("darwin")){
            if(intel)return MAC_INTEL;if(Set.of("aarch64","arm64").contains(arch))return MAC_ARM;
        }
        throw new IllegalStateException("Unsupported 3D platform or Java architecture");
    }
    public static NativePlatform current(){return detect(System.getProperty("os.name",""),System.getProperty("os.arch",""));}
    public Path runtime(Path assets){return mac()?assets.resolve("local").resolve(id):assets.resolve("local");}
    public List<String> required(){return mac()?List.of("libjcef.dylib","Chromium Embedded Framework.framework/Chromium Embedded Framework",
        "jcef Helper.app/Contents/MacOS/jcef Helper"):List.of("chrome_elf.dll","libcef.dll","jcef.dll","jcef_helper.exe","icudtl.dat");}
    public void validate(Path root)throws java.io.IOException{
        Path base=root.toRealPath();
        var metadata=JsonParser.parseString(Files.readString(base.resolve("build_meta.json"))).getAsJsonObject();
        if(!id.equals(metadata.get("platform").getAsString())||!BUILD.equals(metadata.get("release_tag").getAsString()))
            throw new IllegalStateException("3D native build does not match this Java runtime");
        for(String name:required()){
            Path file=base.resolve(name);
            if(!Files.isRegularFile(file)||!file.toRealPath().startsWith(base))throw new IllegalStateException("Incomplete or escaping native runtime");
        }
        if(mac()&&!Files.isExecutable(base.resolve(required().get(2))))throw new IllegalStateException("Mac native helper is not executable");
        if(mac()){
            Module desktop=ModuleLayer.boot().findModule("java.desktop").orElseThrow();
            for(String name:List.of("sun.awt","sun.lwawt","sun.lwawt.macosx"))
                if(!desktop.isOpen(name,NativePlatform.class.getModule()))throw new IllegalStateException("Mac 3D launcher module openings missing");
        }
    }
    public static void main(String[] args){
        // Scripts select the architecture of this JVM, including an Intel JVM under Rosetta.
        System.out.println(current().id());
    }
}
