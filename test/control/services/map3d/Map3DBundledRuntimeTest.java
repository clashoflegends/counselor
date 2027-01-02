package control.services.map3d;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class Map3DBundledRuntimeTest {
    @TempDir Path temp;
    private static final String PLATFORM="windows-amd64";
    private Path input(String name)throws IOException{
        Path input=Files.createDirectory(temp.resolve(name));Files.write(input.resolve("PbmCounselor.jar"),new byte[]{1});return input;
    }
    private Path zip(String text)throws IOException{
        byte[] payload=text.getBytes(StandardCharsets.US_ASCII);
        String descriptor="format=1\napi="+Map3DRuntimeManifest.API+"\nplatform="+PLATFORM+"\nengine="+Map3DRuntimeManifest.ENGINE
                +"\nfiles=1\nfile.0.path=extension/EmbeddedCounselor.class\nfile.0.bytes="+payload.length+"\nfile.0.sha256="+Map3DRuntimeManifest.hash(payload)+"\nfile.0.mode=0644\n";
        Path archive=Files.createTempFile(temp,"runtime-",".zip");
        try(var out=new ZipOutputStream(Files.newOutputStream(archive))){
            out.putNextEntry(new ZipEntry(Map3DRuntimeManifest.NAME));out.write(descriptor.getBytes(StandardCharsets.US_ASCII));out.closeEntry();
            out.putNextEntry(new ZipEntry("extension/EmbeddedCounselor.class"));out.write(payload);out.closeEntry();
        }return archive;
    }
    private Path select(Path app)throws IOException{return Map3DBundledRuntime.selected(app,PLATFORM,temp.resolve("cache"));}
    @Test void sealedStagingAndLazyCachePreserveCoreAndPreferences()throws Exception{
        Path app=input("app");Files.writeString(app.resolve("properties.config"),"CANARY");
        Path archive=Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        assertEquals(app.resolve(Map3DBundledRuntime.ARCHIVE),archive);assertFalse(Files.exists(temp.resolve("cache")));
        Path runtime=select(app);Map3DRuntimeManifest.read(runtime,PLATFORM).verify(runtime);
        assertEquals(runtime,select(app),"Warm startup reuses the verified exact-ID generation");
        assertEquals("CANARY",Files.readString(app.resolve("properties.config")));assertArrayEquals(new byte[]{1},Files.readAllBytes(app.resolve("PbmCounselor.jar")));
        try(var files=Files.list(app)){assertEquals(Set.of("PbmCounselor.jar","properties.config",Map3DBundledRuntime.ARCHIVE,Map3DBundledRuntime.MARKER),new HashSet<>(files.map(p->p.getFileName().toString()).toList()));}
    }
    @Test void bundledArchiveWinsOverOldUserPointerWithoutModifyingIt()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        Path user=Files.createDirectory(temp.resolve("user"));Files.writeString(user.resolve(Map3DRuntimeInstaller.POINTER),"old-broken-selection\n");
        Path runtime=select(app);assertEquals(runtime,OptionalMap3D.locate(app,user,PLATFORM,temp.resolve("cache")));
        assertEquals("old-broken-selection\n",Files.readString(user.resolve(Map3DRuntimeInstaller.POINTER)));
        Files.writeString(app.resolve(Map3DBundledRuntime.MARKER),"0".repeat(64)+"\n"+"0".repeat(64)+"\n");
        assertNull(OptionalMap3D.locate(app,user,PLATFORM,temp.resolve("cache")));
    }
    @Test void malformedOrMissingManagedArchiveNeverFallsBack()throws Exception{
        Path app=input("app"),user=Files.createDirectories(temp.resolve("user/.classes"));Files.write(user.resolve("LiveCounselor.class"),new byte[0]);
        for(String marker:List.of("", "a".repeat(64),"A".repeat(64)+"\n","a".repeat(64)+"\nextra","../other\n","a".repeat(1000),"a".repeat(64)+"\n"+"b".repeat(64)+"\n")){
            Files.writeString(app.resolve(Map3DBundledRuntime.MARKER),marker);assertTrue(Map3DBundledRuntime.present(app));
            assertNull(OptionalMap3D.locate(app,user.getParent(),PLATFORM,temp.resolve("cache")));
        }assertFalse(Files.exists(temp.resolve("cache")));
    }
    @Test void changedArchiveOrWrongPlatformIsRejectedEvenWithGoodWarmCache()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);select(app);
        assertNull(OptionalMap3D.locate(app,null,"macosx-arm64",temp.resolve("cache")));
        Files.writeString(app.resolve(Map3DBundledRuntime.ARCHIVE),"bad");
        assertNull(OptionalMap3D.locate(app,null,PLATFORM,temp.resolve("cache")));
    }
    @Test void missingBindingCannotFallBackToAnOldManualRuntime()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        Path old=Files.createDirectories(temp.resolve("old/.classes"));Files.write(old.resolve("LiveCounselor.class"),new byte[0]);
        Files.delete(app.resolve(Map3DBundledRuntime.MARKER));
        assertTrue(Map3DBundledRuntime.present(app));assertNull(OptionalMap3D.locate(app,old.getParent(),PLATFORM,temp.resolve("cache")));
    }
    @Test void linkedIntermediateCacheDirectoryIsNeverReturnedOrChanged()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);Path initial=select(app);
        Path versions=initial.resolve("extension"),external=temp.resolve("external");Files.move(versions,external);
        try{Files.createSymbolicLink(versions,external);}
        catch(IOException|UnsupportedOperationException unavailable){org.junit.jupiter.api.Assumptions.assumeTrue(false,"Directory links unavailable");return;}
        Path recovered=select(app);assertNotEquals(initial,recovered);assertTrue(recovered.startsWith(temp.resolve("cache")));
        assertEquals("new",Files.readString(external.resolve("EmbeddedCounselor.class")));
        assertTrue(Files.isSymbolicLink(versions));
    }
    @Test void damagedCacheGetsANewVerifiedGenerationWithoutMovingOldFiles()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        Path original=select(app);Files.writeString(original.resolve("extension/EmbeddedCounselor.class"),"bad");
        Path recovered=select(app);assertNotEquals(original,recovered);
        assertEquals("bad",Files.readString(original.resolve("extension/EmbeddedCounselor.class")));
        assertEquals("new",Files.readString(recovered.resolve("extension/EmbeddedCounselor.class")));assertEquals(recovered,select(app));
    }
    @Test void cacheLockContentionFallsBackWithoutPartialInstallation()throws Exception{
        Path app=input("app"),cache=Files.createDirectory(temp.resolve("cache"));Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        try(var channel=FileChannel.open(cache.resolve("bundle.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);var held=channel.lock()){
            assertNull(OptionalMap3D.locate(app,null,PLATFORM,cache));
        }
        try(var files=Files.list(cache)){assertEquals(List.of("bundle.lock"),files.map(p->p.getFileName().toString()).toList());}
    }
    @Test void interruptionDoesNotStartCacheExtraction()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        try{Thread.currentThread().interrupt();assertThrows(IOException.class,()->select(app));}
        finally{Thread.interrupted();}
        assertFalse(Files.exists(temp.resolve("cache")));
    }
    @Test void cacheGenerationLimitIsBoundedAndDoesNotDeleteAnything()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        String id=Files.readAllLines(app.resolve(Map3DBundledRuntime.MARKER)).getFirst();Path cache=Files.createDirectory(temp.resolve("cache"));
        for(int i=0;i<17;i++)Files.createDirectory(cache.resolve(id+"-"+String.format(Locale.ROOT,"%032x",i)));
        assertThrows(IOException.class,()->select(app));
        try(var paths=Files.list(cache)){assertEquals(18,paths.count());}
    }
    @Test void stageRefusesExistingTargetsAndCleansFailedOwnedWork()throws Exception{
        Path app=input("app");Map3DBundledRuntime.stage(zip("new"),app,PLATFORM);
        byte[] before=Files.readAllBytes(app.resolve(Map3DBundledRuntime.MARKER));
        assertThrows(IOException.class,()->Map3DBundledRuntime.stage(zip("different"),app,PLATFORM));assertArrayEquals(before,Files.readAllBytes(app.resolve(Map3DBundledRuntime.MARKER)));
        Path other=input("other");assertThrows(IOException.class,()->Map3DBundledRuntime.stage(zip("new"),other,"macosx-arm64"));
        try(var files=Files.list(other)){assertEquals(List.of("PbmCounselor.jar"),files.map(p->p.getFileName().toString()).toList());}
    }
    @Test void managedPackagesHideOnlyTheSuppliedDesignerInstallControls()throws Exception{
        javax.swing.SwingUtilities.invokeAndWait(()->{
            var parent=new javax.swing.JPanel();var button=new javax.swing.JButton();var label=new javax.swing.JLabel();
            parent.add(button);parent.add(label);Map3DRuntimeActions.bind(parent,button,label,true);
            assertEquals(2,parent.getComponentCount());assertFalse(button.isVisible());assertFalse(label.isVisible());assertEquals(0,button.getActionListeners().length);
        });
    }
}
