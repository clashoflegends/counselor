package control.services.map3d;

import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Sealed installer payload; extract only on demand into a separate, immutable per-user cache. */
public final class Map3DBundledRuntime {
    public static final String MARKER="map3d-bundled.txt", ARCHIVE="map3d-runtime.zip";
    private static final int MAX_GENERATIONS=16;
    private record Bundle(Path archive,Map3DRuntimeManifest manifest) { }
    private Map3DBundledRuntime(){ }
    static boolean present(Path application){
        return application!=null&&(Files.exists(application.resolve(MARKER),LinkOption.NOFOLLOW_LINKS)
                ||Files.exists(application.resolve(ARCHIVE),LinkOption.NOFOLLOW_LINKS));
    }
    private static String hash(Path file)throws IOException{
        Map3DRuntimeManifest.regular(file);
        if(Files.size(file)>Map3DRuntimeManifest.MAX_TOTAL+10_000_000)throw Map3DRuntimeManifest.invalid();
        MessageDigest digest=Map3DRuntimeManifest.digest();byte[] buffer=new byte[1024*1024];long total=0;
        try(InputStream input=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
            int n;while((n=input.read(buffer))!=-1){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Bundled runtime check interrupted");
                total+=n;if(total>Map3DRuntimeManifest.MAX_TOTAL+10_000_000)throw Map3DRuntimeManifest.invalid();
                digest.update(buffer,0,n);
            }
        }return HexFormat.of().formatHex(digest.digest());
    }
    private static Bundle bundle(Path application,String platform)throws IOException{
        Path marker=application.resolve(MARKER);Map3DRuntimeManifest.regular(marker);
        byte[] bytes;try(InputStream input=Files.newInputStream(marker,LinkOption.NOFOLLOW_LINKS)){
            bytes=Map3DRuntimeManifest.bounded(input,130);
        }
        String binding=new String(bytes,StandardCharsets.US_ASCII);
        if(!binding.matches("[a-f0-9]{64}\n[a-f0-9]{64}\n"))throw Map3DRuntimeManifest.invalid();
        Path archive=application.resolve(ARCHIVE);String[] fields=binding.split("\n");
        if(!hash(archive).equals(fields[1]))throw Map3DRuntimeManifest.invalid();
        try(ZipFile zip=new ZipFile(archive.toFile(),StandardCharsets.UTF_8)){
            ZipEntry entry=zip.getEntry(Map3DRuntimeManifest.NAME);
            if(entry==null||entry.isDirectory())throw Map3DRuntimeManifest.invalid();
            byte[] description;try(InputStream in=zip.getInputStream(entry)){description=Map3DRuntimeManifest.bounded(in,Map3DRuntimeManifest.MAX_MANIFEST);}
            var manifest=Map3DRuntimeManifest.parse(description,platform);
            if(!manifest.id().equals(fields[0]))throw Map3DRuntimeManifest.invalid();
            return new Bundle(archive,manifest);
        }
    }
    private static Path cache(){
        String data=persistenceCommons.SysApoio.getInstallerDataDir();
        if(data!=null)return Path.of(data,"map3d","bundled");
        String home=System.getProperty("user.home");
        if(home==null||home.isBlank())throw new IllegalStateException("User cache directory unavailable");
        return Path.of(home,".counselor","map3d","bundled");
    }
    static Path selected(Path application,String platform)throws IOException{
        return selected(application,platform,cache());
    }
    static Path selected(Path application,String platform,Path cache)throws IOException{
        Bundle bundle=bundle(application,platform);return materialize(bundle,platform,cache);
    }
    private static void directory(Path path)throws IOException{
        if(Files.isSymbolicLink(path)||!Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS))throw Map3DRuntimeManifest.invalid();
    }
    private static Path materialize(Bundle bundle,String platform,Path cache)throws IOException{
        cache=cache.toAbsolutePath().normalize();Files.createDirectories(cache);directory(cache);cache=cache.toRealPath();
        Path lock=cache.resolve("bundle.lock");
        if(Files.exists(lock,LinkOption.NOFOLLOW_LINKS))Map3DRuntimeManifest.regular(lock);
        try(FileChannel channel=FileChannel.open(lock,StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            FileLock held;try{held=channel.tryLock();}catch(OverlappingFileLockException busy){throw new IOException("Bundled runtime cache is busy");}
            if(held==null)throw new IOException("Bundled runtime cache is busy");
            try(FileLock owned=held){
                String id=bundle.manifest.id();List<Path> candidates;
                try(var paths=Files.list(cache)){candidates=paths.filter(p->p.getFileName().toString().matches(id+"(-[a-f0-9]{32})?"))
                        .limit(MAX_GENERATIONS+1).sorted().toList();}
                if(candidates.size()>MAX_GENERATIONS)throw new IOException("Bundled runtime cache needs maintenance");
                for(Path bucket:candidates){
                    directory(bucket);
                    if(!bucket.toRealPath().equals(bucket))throw Map3DRuntimeManifest.invalid();
                    try{
                        var installed=Map3DRuntimeManifest.read(bucket,platform);
                        if(!installed.id().equals(id))continue;installed.verify(bucket);return bucket;
                    }catch(IOException damaged){ /* Keep old generations untouched, including files another JVM may use. */ }
                }
                if(candidates.size()==MAX_GENERATIONS)throw new IOException("Bundled runtime cache needs maintenance");
                Path bucket=cache.resolve(candidates.isEmpty()?id:id+"-"+UUID.randomUUID().toString().replace("-",""));
                Path work=Files.createTempDirectory(cache,".extract-");
                try{
                    Path runtime=Map3DRuntimeInstaller.install(bundle.archive,work.resolve("install"),platform);
                    if(!runtime.getFileName().toString().equals(id))throw Map3DRuntimeManifest.invalid();
                    // A flat, immutable generation also keeps Windows native/helper paths short.
                    Files.move(runtime,bucket,StandardCopyOption.ATOMIC_MOVE);return bucket;
                }finally{removeOwned(work,cache);}
            }
        }
    }
    public static Path stage(Path archive,Path application)throws IOException{
        return stage(archive,application,Map3DBootstrap.platform());
    }
    static Path stage(Path archive,Path application,String platform)throws IOException{
        if(platform==null)throw Map3DRuntimeManifest.invalid();
        Path base=application.toAbsolutePath().normalize();directory(base);base=base.toRealPath();
        Map3DRuntimeManifest.regular(base.resolve("PbmCounselor.jar"));
        Path target=base.resolve(ARCHIVE),marker=base.resolve(MARKER);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)||Files.exists(marker,LinkOption.NOFOLLOW_LINKS))throw new IOException("Use a fresh application staging directory");
        Path work=Files.createTempDirectory(base,".map3d-stage-");boolean copied=false,complete=false;
        try{
            String archiveHash=hash(archive);
            Path runtime=Map3DRuntimeInstaller.install(archive,work.resolve("install"),platform);
            String id=Map3DRuntimeManifest.read(runtime,platform).id();
            Files.copy(archive,target,LinkOption.NOFOLLOW_LINKS);copied=true;
            if(!hash(target).equals(archiveHash))throw Map3DRuntimeManifest.invalid();
            Files.writeString(marker,id+"\n"+archiveHash+"\n",StandardCharsets.US_ASCII,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            complete=true;return target;
        }finally{
            if(!complete&&copied)Files.deleteIfExists(target);
            removeOwned(work,base);
        }
    }
    private static void removeOwned(Path tree,Path base)throws IOException{
        if(!tree.getParent().equals(base)||!tree.toAbsolutePath().normalize().startsWith(base))throw Map3DRuntimeManifest.invalid();
        try(var paths=Files.walk(tree)){for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(path);}
    }
    public static void main(String[] args){
        try{
            String platform=Map3DBootstrap.platform();
            if(args.length==1&&args[0].equals("platform")){
                if(platform==null)throw Map3DRuntimeManifest.invalid();System.out.println(platform);
            }else if(args.length==3&&args[0].equals("stage")){
                stage(Path.of(args[1]),Path.of(args[2]));System.out.println("Verified sealed 3D runtime staged for the application installer.");
            }else if(args.length==2&&args[0].equals("verify")){
                Bundle bundle=bundle(Path.of(args[1]),platform);
                Path work=Files.createTempDirectory("counselor-bundle-verify-");
                try{materialize(bundle,platform,work);System.out.println("Bundled 3D runtime verified without loading native code.");}
                finally{removeOwned(work,work.getParent());}
            }else throw new IllegalArgumentException();
        }catch(Exception failure){System.err.println("3D application staging or verification failed; use a fresh matching-platform build input.");System.exit(1);}
    }
}
