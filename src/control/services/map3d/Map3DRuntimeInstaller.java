package control.services.map3d;

import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Offline install only: no Swing, Settings, network, native loading or in-process activation. */
public final class Map3DRuntimeInstaller {
    public static final String POINTER="active-runtime.txt";
    public enum Phase { CHECKING, EXTRACTING, VERIFYING, ACTIVATING, DONE }
    public record Progress(Phase phase,long completed,long total) { }
    private static void progress(java.util.function.Consumer<Progress> listener,Phase phase,long completed,long total){
        try{listener.accept(new Progress(phase,completed,total));}catch(RuntimeException ignored){/* observation cannot change transaction outcome */}
    }
    private static void interrupted()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("3D runtime installation interrupted before activation");
    }
    private Map3DRuntimeInstaller(){ }
    @FunctionalInterface interface StageCleanup { void remove(Path stage,Path versions)throws IOException; }
    private static void directory(Path path)throws IOException{
        if(Files.isSymbolicLink(path)||!Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS))throw Map3DRuntimeManifest.invalid();
    }
    private static void permissions(Path path,int mode)throws IOException{
        if(Files.getFileAttributeView(path,PosixFileAttributeView.class,LinkOption.NOFOLLOW_LINKS)!=null)
            Files.setPosixFilePermissions(path,PosixFilePermissions.fromString(mode==0700?"rwx------":mode==0755?"rwxr-xr-x":"rw-r--r--"));
    }
    /** Resolve only canonical version IDs. The bootstrap verifies the inventory before loading. */
    static Path selected(Path base)throws IOException{
        directory(base);Path pointer=base.resolve(POINTER);Map3DRuntimeManifest.regular(pointer);
        byte[] bytes;try(InputStream input=Files.newInputStream(pointer,LinkOption.NOFOLLOW_LINKS)){bytes=Map3DRuntimeManifest.bounded(input,65);}
        String id=new String(bytes,StandardCharsets.US_ASCII);if(!id.matches("[a-f0-9]{64}\n"))throw Map3DRuntimeManifest.invalid();
        Path versions=base.resolve("runtimes");directory(versions);Path runtime=versions.resolve(id.trim());directory(runtime);
        if(!runtime.toRealPath().startsWith(base.toRealPath()))throw Map3DRuntimeManifest.invalid();return runtime;
    }
    public static Path install(Path archive,Path destination)throws IOException{
        return install(archive,destination,event->{});
    }
    public static Path install(Path archive,Path destination,java.util.function.Consumer<Progress> listener)throws IOException{
        String platform=Map3DBootstrap.platform();if(platform==null)throw Map3DRuntimeManifest.invalid();
        return install(archive,destination,platform,listener);
    }
    static Path install(Path archive,Path destination,String platform,java.util.function.Consumer<Progress> listener)throws IOException{
        return install(archive,destination,platform,Map3DRuntimeInstaller::removeStage,Objects.requireNonNull(listener));
    }
    static Path install(Path archive,Path destination,String platform)throws IOException{
        return install(archive,destination,platform,Map3DRuntimeInstaller::removeStage);
    }
    // Keep I/O-failure testing local to one transaction, with no global mutable hooks.
    static Path install(Path archive,Path destination,String platform,StageCleanup cleanup)throws IOException{
        return install(archive,destination,platform,cleanup,event->{});
    }
    private static Path install(Path archive,Path destination,String platform,StageCleanup cleanup,java.util.function.Consumer<Progress> listener)throws IOException{
        progress(listener,Phase.CHECKING,0,0);
        interrupted();
        Map3DRuntimeManifest.regular(archive);
        if(Files.size(archive)>Map3DRuntimeManifest.MAX_TOTAL+10_000_000)throw Map3DRuntimeManifest.invalid();
        Path base=destination.toAbsolutePath().normalize();Files.createDirectories(base);directory(base);base=base.toRealPath();
        Path lock=base.resolve("install.lock");if(Files.exists(lock,LinkOption.NOFOLLOW_LINKS))Map3DRuntimeManifest.regular(lock);
        try(FileChannel channel=FileChannel.open(lock,StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            FileLock owned;try{owned=channel.tryLock();}catch(OverlappingFileLockException busy){throw new IOException("Another 3D runtime installation is active");}
            if(owned==null)throw new IOException("Another 3D runtime installation is active");
            try(FileLock held=owned){return stage(archive,base,platform,cleanup,listener);}
        }
    }
    private static Path stage(Path archive,Path base,String platform,StageCleanup cleanup,java.util.function.Consumer<Progress> listener)throws IOException{
        Path stage=null,pointerStage=null;
        try(ZipFile zip=new ZipFile(archive.toFile(),StandardCharsets.UTF_8)){
            ZipEntry description=zip.getEntry(Map3DRuntimeManifest.NAME);if(description==null||description.isDirectory())throw Map3DRuntimeManifest.invalid();
            byte[] encoded;try(InputStream in=zip.getInputStream(description)){encoded=Map3DRuntimeManifest.bounded(in,Map3DRuntimeManifest.MAX_MANIFEST);}
            CRC32 manifestCrc=new CRC32();manifestCrc.update(encoded);if(manifestCrc.getValue()!=description.getCrc())throw Map3DRuntimeManifest.invalid();
            Map3DRuntimeManifest manifest=Map3DRuntimeManifest.parse(encoded,platform);
            long expectedTotal=manifest.files().values().stream().mapToLong(Map3DRuntimeManifest.Entry::bytes).sum();
            Set<String> entries=new HashSet<>();var iterator=zip.entries();
            while(iterator.hasMoreElements()){
                ZipEntry entry=iterator.nextElement();String name=entry.getName();
                if(entry.isDirectory()||!entries.add(name)||entries.size()>Map3DRuntimeManifest.MAX_FILES+1)throw Map3DRuntimeManifest.invalid();
                if(name.equals(Map3DRuntimeManifest.NAME))continue;
                var expected=manifest.files().get(name);
                if(expected==null||entry.getSize()!=expected.bytes())throw Map3DRuntimeManifest.invalid();
            }
            Set<String> expectedNames=new HashSet<>(manifest.files().keySet());expectedNames.add(Map3DRuntimeManifest.NAME);
            if(!entries.equals(expectedNames))throw Map3DRuntimeManifest.invalid();
            Path versions=base.resolve("runtimes");Files.createDirectories(versions);directory(versions);
            stage=Files.createTempDirectory(versions,".staging-");permissions(stage,0700);Path stageReal=stage.toRealPath();
            byte[] buffer=new byte[64*1024];long total=0;
            progress(listener,Phase.EXTRACTING,0,expectedTotal);
            for(var item:manifest.files().entrySet()){
                Path output=stage.resolve(item.getKey());Files.createDirectories(output.getParent());
                Path parent=output.getParent();directory(parent);
                if(!parent.toRealPath().startsWith(stageReal))throw Map3DRuntimeManifest.invalid();
                var expected=item.getValue();MessageDigest hash=Map3DRuntimeManifest.digest();CRC32 crc=new CRC32();long size=0;
                try(InputStream in=zip.getInputStream(zip.getEntry(item.getKey()));
                        OutputStream out=Files.newOutputStream(output,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                    int n;while((n=in.read(buffer))!=-1){
                        interrupted();
                        size+=n;total+=n;if(size>expected.bytes()||total>Map3DRuntimeManifest.MAX_TOTAL)throw Map3DRuntimeManifest.invalid();
                        out.write(buffer,0,n);hash.update(buffer,0,n);crc.update(buffer,0,n);
                        progress(listener,Phase.EXTRACTING,total,expectedTotal);
                    }
                }
                if(size!=expected.bytes()||!HexFormat.of().formatHex(hash.digest()).equals(expected.hash())
                        ||crc.getValue()!=zip.getEntry(item.getKey()).getCrc())throw Map3DRuntimeManifest.invalid();
                permissions(output,expected.mode());
            }
            Files.write(stage.resolve(Map3DRuntimeManifest.NAME),encoded,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            permissions(stage.resolve(Map3DRuntimeManifest.NAME),0644);
            // Directories, including native Mac bundles, retain traverse permissions.
            try(var paths=Files.walk(stage)){for(Path path:paths.filter(p->Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)).toList())permissions(path,path.equals(stage)?0700:0755);}
            progress(listener,Phase.VERIFYING,total,expectedTotal);manifest.verify(stage);
            Path installed=versions.resolve(manifest.id());
            if(Files.exists(installed,LinkOption.NOFOLLOW_LINKS)){
                directory(installed);var existing=Map3DRuntimeManifest.read(installed,platform);
                if(!existing.id().equals(manifest.id()))throw Map3DRuntimeManifest.invalid();existing.verify(installed);
                cleanup.remove(stage,versions);stage=null; // Finish fallible redundant work before committing the pointer.
            }else{Files.move(stage,installed,StandardCopyOption.ATOMIC_MOVE);stage=null;}
            Path pointer=base.resolve(POINTER);if(Files.exists(pointer,LinkOption.NOFOLLOW_LINKS))Map3DRuntimeManifest.regular(pointer);
            progress(listener,Phase.ACTIVATING,total,expectedTotal);
            interrupted();
            pointerStage=Files.createTempFile(base,".active-",".tmp");
            try(FileChannel out=FileChannel.open(pointerStage,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                var bytes=StandardCharsets.US_ASCII.encode(manifest.id()+"\n");while(bytes.hasRemaining())out.write(bytes);out.force(true);
            }
            // No non-atomic fallback: a failure here must preserve the previous pointer.
            Files.move(pointerStage,pointer,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);pointerStage=null;
            progress(listener,Phase.DONE,total,expectedTotal);
            return installed;
        }finally{if(pointerStage!=null)Files.deleteIfExists(pointerStage);if(stage!=null)removeStage(stage,base.resolve("runtimes"));}
    }
    private static void removeStage(Path stage,Path versions)throws IOException{
        // Only delete the exact temporary directory this invocation created beneath versions.
        if(!stage.toAbsolutePath().normalize().getParent().equals(versions.toAbsolutePath().normalize())
                ||!stage.getFileName().toString().startsWith(".staging-"))throw Map3DRuntimeManifest.invalid();
        Files.walkFileTree(stage,new SimpleFileVisitor<>(){
            @Override public FileVisitResult visitFile(Path path,BasicFileAttributes attrs)throws IOException{Files.delete(path);return FileVisitResult.CONTINUE;}
            @Override public FileVisitResult postVisitDirectory(Path path,IOException error)throws IOException{if(error!=null)throw error;Files.delete(path);return FileVisitResult.CONTINUE;}
        });
    }
    public static void main(String[] args){
        if(args.length!=2){System.err.println("Usage: Map3DRuntimeInstaller <trusted-runtime.zip> <map3d-directory>");System.exit(2);}
        try{install(Path.of(args[0]),Path.of(args[1]));System.out.println("3D runtime installed. Restart Counselor to activate it; preferences were not changed.");}
        catch(IOException|RuntimeException failure){System.err.println("3D runtime was not activated. Check package compatibility and destination access; the previous selection is preserved.");System.exit(1);}
    }
}
