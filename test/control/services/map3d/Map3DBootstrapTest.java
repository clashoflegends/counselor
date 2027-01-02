package control.services.map3d;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class Map3DBootstrapTest {
    @TempDir Path root;
    @Test void installedRuntimeUsesOnlyTheTenPinnedLibrariesOnEverySupportedPlatform()throws Exception{
        for(String platform:List.of("windows-amd64","macosx-amd64","macosx-arm64")){
            var installed=Map3DBootstrap.expectedLibraries(platform,true);
            var build=Map3DBootstrap.expectedLibraries(platform,false);
            assertEquals(10,installed.size());assertEquals(11,build.size());
            assertTrue(installed.keySet().stream().noneMatch(name->name.startsWith("jcef-natives-")));
            installed.forEach((name,hash)->assertEquals(hash,build.get(name),"Runtime hashes must remain pinned"));
        }
    }
    @Test void supportedArchitecturesFollowJavaRatherThanTheHostCpu(){
        assertEquals("windows-amd64",Map3DBootstrap.platform("Windows 11","amd64"));
        assertEquals("macosx-amd64",Map3DBootstrap.platform("Mac OS X","x86_64"));
        assertEquals("macosx-arm64",Map3DBootstrap.platform("Mac OS X","aarch64"));
        assertNull(Map3DBootstrap.platform("Linux","amd64"));assertNull(Map3DBootstrap.platform("Windows 11","arm64"));
    }
    @Test void defaultOffDoesNotCreateAnOptionalClassLoader()throws Exception{
        var settings=persistenceCommons.SettingsManager.getInstance();String old=settings.getConfig(OptionalMap3D.CONFIG);
        try{
            settings.setConfig(OptionalMap3D.CONFIG,"0");Map3DBootstrap.prepareAtStartup();
            var loader=Map3DBootstrap.class.getDeclaredField("loader");loader.setAccessible(true);assertNull(loader.get(null));
            assertThrows(ClassNotFoundException.class,()->Class.forName("org.cef.CefApp",false,getClass().getClassLoader()));
        }finally{if(old==null)settings.removeConfig(OptionalMap3D.CONFIG);else settings.setConfig(OptionalMap3D.CONFIG,old);}
    }
    @Test void missingExtraAndModifiedRuntimeFilesAreRejectedBeforeAnyNativeLoad()throws Exception{
        assertThrows(NoSuchFileException.class,()->Map3DBootstrap.classpath(root,"windows-amd64"));
        for(String name:List.of(".classes/EmbeddedCounselor.class","local/desktop-classes/map3d/desktop/EmbeddedEngine.class","local/jcef-natives/build_meta.json")){
            Path file=root.resolve(name);Files.createDirectories(file.getParent());Files.write(file,new byte[]{0});
        }
        Path libs=root.resolve("local/desktop-libs");Files.createDirectories(libs);
        Properties pins=new Properties();try(var input=Map3DBootstrap.class.getResourceAsStream("runtime.properties")){pins.load(input);}
        for(String key:pins.stringPropertyNames())for(String prefix:List.of("common.","windows-amd64."))
            if(key.startsWith(prefix))Files.write(libs.resolve(key.substring(prefix.length())),new byte[]{0});
        assertThrows(IllegalStateException.class,()->Map3DBootstrap.classpath(root,"windows-amd64"));
        Files.write(libs.resolve("unexpected.jar"),new byte[]{0});
        assertThrows(IllegalStateException.class,()->Map3DBootstrap.classpath(root,"windows-amd64"));
        assertThrows(ClassNotFoundException.class,()->Class.forName("org.cef.CefApp",false,getClass().getClassLoader()));
    }
}
