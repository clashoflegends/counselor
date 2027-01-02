package control.services.map3d;

import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class Map3DRuntimeInstallerTest {
    @TempDir Path temp;
    private final String platform="windows-amd64";
    private byte[] manifest(Map<String,byte[]> entries){
        StringBuilder text=new StringBuilder("format=1\napi="+Map3DRuntimeManifest.API+"\nplatform="+platform+"\nengine="+Map3DRuntimeManifest.ENGINE+"\nfiles="+entries.size()+"\n");int i=0;
        for(var entry:new TreeMap<>(entries).entrySet()){
            String prefix="file."+(i++)+".";
            text.append(prefix).append("path=").append(entry.getKey()).append('\n').append(prefix).append("bytes=").append(entry.getValue().length).append('\n')
                    .append(prefix).append("sha256=").append(Map3DRuntimeManifest.hash(entry.getValue())).append('\n').append(prefix).append("mode=0644\n");
        }return text.toString().getBytes(StandardCharsets.US_ASCII);
    }
    private Map<String,byte[]> payload(String value){return Map.of("extension/EmbeddedCounselor.class",value.getBytes(StandardCharsets.US_ASCII));}
    private Path archive(byte[] description,Map<String,byte[]> entries)throws IOException{
        Path path=Files.createTempFile(temp,"runtime-",".zip");
        try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(path))){
            out.putNextEntry(new ZipEntry(Map3DRuntimeManifest.NAME));out.write(description);out.closeEntry();
            for(var entry:entries.entrySet()){out.putNextEntry(new ZipEntry(entry.getKey()));out.write(entry.getValue());out.closeEntry();}
        }return path;
    }
    private Path install(String value,Path base)throws IOException{var entries=payload(value);return Map3DRuntimeInstaller.install(archive(manifest(entries),entries),base,platform);}
    @Test void versionsInstallAlongsideEachOtherAndRepeatWithoutOverwriting()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);String firstId=first.getFileName().toString();
        assertEquals(first,Map3DRuntimeInstaller.selected(base));assertEquals(firstId,Map3DRuntimeManifest.read(first,platform).id());
        Path second=install("second",base);assertNotEquals(first,second);assertTrue(Files.isRegularFile(first.resolve("extension/EmbeddedCounselor.class")));
        assertEquals(second,Map3DRuntimeInstaller.selected(base));assertEquals(second,install("second",base));
        assertEquals("first",Files.readString(first.resolve("extension/EmbeddedCounselor.class")));
        try(var paths=Files.list(base.resolve("runtimes"))){assertEquals(2,paths.count(),"No abandoned extraction directories");}
    }
    @Test void corruptPayloadAndExtraOrMissingEntriesPreserveThePreviousSelection()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);byte[] pointer=Files.readAllBytes(base.resolve(Map3DRuntimeInstaller.POINTER));
        var entries=payload("second");var corrupt=payload("broken");
        for(var files:List.of(corrupt,Map.<String,byte[]>of(),Map.of("extension/EmbeddedCounselor.class",entries.values().iterator().next(),"profile.json",new byte[0]))){
            assertThrows(IOException.class,()->Map3DRuntimeInstaller.install(archive(manifest(entries),files),base,platform));
            assertArrayEquals(pointer,Files.readAllBytes(base.resolve(Map3DRuntimeInstaller.POINTER)));assertEquals(first,Map3DRuntimeInstaller.selected(base));
        }
    }
    @Test void strictDescriptorRejectsDuplicateUnknownAndNoncanonicalFields()throws Exception{
        String valid=new String(manifest(payload("one")),StandardCharsets.US_ASCII);
        for(String text:List.of(valid+"api=1\n",valid+"surprise=value\n",valid.replace("api="+Map3DRuntimeManifest.API,"api=999"),valid.replace("files=1","files=01"),
                valid.replace("format=1","format=2"),valid.replace("mode=0644","mode=0777"),valid.replace("bytes=3","bytes=536870913"),
                valid.replace("engine="+Map3DRuntimeManifest.ENGINE,"engine=other"),valid.replace("windows-amd64","macosx-arm64"),
                valid.replace("file.0.","file.00."),valid.replace("\n","\r\n"))){
            assertThrows(IOException.class,()->Map3DRuntimeManifest.parse(text.getBytes(StandardCharsets.US_ASCII),platform),text.substring(0,Math.min(30,text.length())));
        }
    }
    @Test void traversalCoreConfigurationAndOtherPlatformsNamespacesAreRejected()throws Exception{
        for(String path:List.of("../outside.class","/absolute.class","extension/../outside.class","extension/CON.class","extension/folder/Evil.class",
                "dist/PbmCounselor.jar","properties.config","notices/secret.key","assets/local/macosx-arm64/jcef-natives/helper",
                "assets/local/jcef-natives/../escape.dll","assets/local/jcef-natives/escape.dll.","assets/local/jcef-natives/C:drive.dll")){
            assertThrows(IOException.class,()->Map3DRuntimeManifest.parse(manifest(Map.of(path,new byte[0])),platform),path);
        }
        assertThrows(IOException.class,()->Map3DRuntimeManifest.parse(manifest(Map.of("notices/A.txt",new byte[0],"notices/a.txt",new byte[0])),platform));
    }
    @Test void changedInstalledTreeCannotBeSelectedAgainOrLoaded()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);Path second=install("second",base);
        Files.writeString(first.resolve("extension/EmbeddedCounselor.class"),"other");
        assertThrows(IOException.class,()->install("first",base));assertEquals(second,Map3DRuntimeInstaller.selected(base));
        assertThrows(IOException.class,()->Map3DRuntimeManifest.read(first,platform).verify(first));
        Files.writeString(second.resolve("unexpected.txt"),"CANARY");assertThrows(IOException.class,()->Map3DRuntimeManifest.read(second,platform).verify(second));
    }
    @Test void unsafePointerIsRejectedAndInstallerDoesNotTouchOtherFiles()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);Path settings=temp.resolve("properties.config");Files.writeString(settings,"CANARY");
        Files.writeString(base.resolve(Map3DRuntimeInstaller.POINTER),"../outside\n");assertThrows(IOException.class,()->Map3DRuntimeInstaller.selected(base));
        install("second",base);assertEquals("CANARY",Files.readString(settings));assertTrue(Files.exists(first));
    }
    @Test void lockContentionAndPartialExtractionPreservePreviousPointer()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);
        try(FileChannel channel=FileChannel.open(base.resolve("install.lock"),StandardOpenOption.WRITE);FileLock lock=channel.lock()){
            assertThrows(IOException.class,()->install("second",base));
        }
        var entries=Map.of("notices/a",new byte[]{1},"notices/a/b",new byte[]{2});
        assertThrows(IOException.class,()->Map3DRuntimeInstaller.install(archive(manifest(entries),entries),base,platform));
        assertEquals(first,Map3DRuntimeInstaller.selected(base));
        try(var versions=Files.list(base.resolve("runtimes"))){assertEquals(1,versions.count());}
    }
    @Test void duplicateZipEntriesAreRejectedBeforeWritingPayload()throws Exception{
        var entries=Map.of("notices/aaa",new byte[]{1},"notices/bbb",new byte[]{2});Path archive=archive(manifest(entries),entries);
        byte[] encoded=Files.readAllBytes(archive);byte[] from="notices/bbb".getBytes(StandardCharsets.US_ASCII),to="notices/aaa".getBytes(StandardCharsets.US_ASCII);
        for(int i=0;i<=encoded.length-from.length;i++){
            boolean match=true;for(int j=0;j<from.length;j++)if(encoded[i+j]!=from[j])match=false;
            if(match)System.arraycopy(to,0,encoded,i,to.length);
        }
        Files.write(archive,encoded);Path base=temp.resolve("map3d");
        assertThrows(IOException.class,()->Map3DRuntimeInstaller.install(archive,base,platform));assertFalse(Files.exists(base.resolve(Map3DRuntimeInstaller.POINTER)));
    }
    @Test void incompatibleManifestIsRejectedByBootstrapBeforeLoadingClasses()throws Exception{
        Path base=temp.resolve("map3d"),installed=install("first",base);
        Files.writeString(installed.resolve(Map3DRuntimeManifest.NAME),new String(manifest(payload("first")),StandardCharsets.US_ASCII).replace("api="+Map3DRuntimeManifest.API,"api=999"));
        assertThrows(IOException.class,()->Map3DBootstrap.classpath(installed,platform));
        assertThrows(ClassNotFoundException.class,()->Class.forName("org.cef.CefApp",false,getClass().getClassLoader()));
    }
    @Test void invalidPointerDoesNotFallBackToStaticOrDevelopmentFiles()throws Exception{
        Path base=temp.resolve("mixed");Files.createDirectories(base.resolve("extension"));Files.write(base.resolve("extension/LiveCounselor.class"),new byte[0]);
        Files.createDirectories(base.resolve(".classes"));Files.write(base.resolve(".classes/LiveCounselor.class"),new byte[0]);
        assertEquals(base,OptionalMap3D.candidate(base));Files.writeString(base.resolve(Map3DRuntimeInstaller.POINTER),"broken\n");
        assertThrows(IOException.class,()->OptionalMap3D.candidate(base));
    }
    @Test void redundantStageCleanupFailureDoesNotChangeTheSelectedVersion()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base),second=install("second",base);var entries=payload("first");
        assertThrows(IOException.class,()->Map3DRuntimeInstaller.install(archive(manifest(entries),entries),base,platform,
                (stage,versions)->{throw new IOException("Expected cleanup failure");}));
        assertEquals(second,Map3DRuntimeInstaller.selected(base));assertTrue(Files.exists(first));
        try(var paths=Files.list(base.resolve("runtimes"))){assertEquals(2,paths.count());}
    }
    @Test void extraEmptyDirectoriesInvalidateAnInstalledInventory()throws Exception{
        Path installed=install("first",temp.resolve("map3d"));Files.createDirectory(installed.resolve("unlisted"));
        assertThrows(IOException.class,()->Map3DRuntimeManifest.read(installed,platform).verify(installed));
    }
    @Test void progressIsBoundedAndObserverFailureCannotUndoActivation()throws Exception{
        var entries=payload("first");var events=new ArrayList<Map3DRuntimeInstaller.Progress>();Path base=temp.resolve("map3d");
        Path installed=Map3DRuntimeInstaller.install(archive(manifest(entries),entries),base,platform,event->{
            events.add(event);if(event.phase()==Map3DRuntimeInstaller.Phase.DONE)throw new IllegalStateException("Expected observer failure");
        });
        assertEquals(installed,Map3DRuntimeInstaller.selected(base));assertEquals(Map3DRuntimeInstaller.Phase.CHECKING,events.getFirst().phase());
        assertEquals(Map3DRuntimeInstaller.Phase.DONE,events.getLast().phase());
        for(var event:events)assertTrue(event.completed()>=0&&event.completed()<=event.total());
    }
    @Test void interruptionBeforeCommitPreservesSelectionAndCleansOwnedStage()throws Exception{
        Path base=temp.resolve("map3d"),first=install("first",base);var entries=payload("second");
        try{
            assertThrows(java.io.InterruptedIOException.class,()->Map3DRuntimeInstaller.install(archive(manifest(entries),entries),base,platform,event->{
                if(event.phase()==Map3DRuntimeInstaller.Phase.ACTIVATING)Thread.currentThread().interrupt();
            }));
        }finally{Thread.interrupted();}
        assertEquals(first,Map3DRuntimeInstaller.selected(base));
        try(var paths=Files.list(base.resolve("runtimes"))){assertFalse(paths.anyMatch(p->p.getFileName().toString().startsWith(".staging-")));}
    }
    @Test void canonicalInstallTargetWinsOverLegacyStaticAndSourceRuntime()throws Exception{
        Path home=temp.resolve("portable");Files.createDirectories(home.resolve("extension"));Files.write(home.resolve("extension/LiveCounselor.class"),new byte[0]);
        Path version=install("new",home.resolve("map3d"));assertEquals(version,OptionalMap3D.locate(home,null));
        Path data=temp.resolve("data/map3d"),preferred=install("preferred",data);assertEquals(preferred,OptionalMap3D.locate(home,data));
        Files.writeString(data.resolve(Map3DRuntimeInstaller.POINTER),"invalid\n");assertNull(OptionalMap3D.locate(home,data));
        Files.writeString(home.resolve("map3d/active-runtime.txt"),"invalid\n");assertNull(OptionalMap3D.locate(home,null));
    }
}
