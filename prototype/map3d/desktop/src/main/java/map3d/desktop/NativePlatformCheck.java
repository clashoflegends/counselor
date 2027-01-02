package map3d.desktop;

import java.nio.file.*;

/** Layout/architecture policy checks; never load any native code. */
public final class NativePlatformCheck {
    private static int checks;
    private static void require(boolean value){checks++;if(!value)throw new AssertionError("Native platform policy mismatch");}
    public static void main(String[] args)throws Exception{
        for(String arch:new String[]{"amd64","x86_64"}){
            require(NativePlatform.detect("Windows 11",arch)==NativePlatform.WINDOWS_X64);
            require(NativePlatform.detect("Mac OS X",arch)==NativePlatform.MAC_INTEL);
        }
        for(String arch:new String[]{"aarch64","arm64"})require(NativePlatform.detect("Mac OS X",arch)==NativePlatform.MAC_ARM);
        require(NativePlatform.detect("Darwin","x86_64")==NativePlatform.MAC_INTEL);
        for(String[] unsupported:new String[][]{{"Windows 11","arm64"},{"Linux","amd64"},{"Mac OS X","ppc"}}){
            try{NativePlatform.detect(unsupported[0],unsupported[1]);throw new AssertionError("Unsupported architecture accepted");}catch(IllegalStateException expected){checks++;}
        }
        Path temporary=Files.createTempDirectory("map3d-layout-");
        try{
            for(NativePlatform platform:NativePlatform.values()){
                Path root=temporary.resolve(platform.id());Files.createDirectories(root);
                Files.writeString(root.resolve("build_meta.json"),"{\"platform\":\"wrong\",\"release_tag\":\""+NativePlatform.BUILD+"\"}");
                try{platform.validate(root);throw new AssertionError("Wrong architecture accepted");}catch(IllegalStateException expected){checks++;}
                Files.writeString(root.resolve("build_meta.json"),"{\"platform\":\""+platform.id()+"\",\"release_tag\":\""+NativePlatform.BUILD+"\"}");
                try{platform.validate(root);throw new AssertionError("Missing framework accepted");}catch(IllegalStateException expected){checks++;}
            }
            require(NativePlatform.MAC_ARM.runtime(temporary).endsWith("local/macosx-arm64"));
            require(NativePlatform.WINDOWS_X64.runtime(temporary).endsWith("local"));
        }finally{try(var paths=Files.walk(temporary)){for(Path p:paths.sorted(java.util.Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.println("Native platform checks passed: "+checks);
    }
}
