package control.services.map3d;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.*;
import java.util.*;

/** Strict offline add-on inventory. Integrity checks are not publisher authentication. */
public final class Map3DRuntimeManifest {
    public static final String NAME="map3d-runtime.properties";
    public static final String API="3";
    public static final String ENGINE="jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83";
    static final int MAX_MANIFEST=1_000_000, MAX_FILES=2000;
    static final long MAX_FILE=512L*1024*1024, MAX_TOTAL=2L*1024*1024*1024;
    public record Entry(long bytes,String hash,int mode) { }
    private final Map<String,Entry> files;
    private final byte[] encoded;
    private final String platform;

    private Map3DRuntimeManifest(Map<String,Entry> files,byte[] encoded,String platform){
        this.files=Collections.unmodifiableMap(files);this.encoded=encoded.clone();this.platform=platform;
    }
    public Map<String,Entry> files(){return files;}
    public String id(){return hash(encoded);}
    public byte[] encoded(){return encoded.clone();}
    public String platform(){return platform;}
    static IOException invalid(){return new IOException("Invalid or incompatible optional 3D runtime");}
    static byte[] bounded(InputStream in,int limit)throws IOException{
        byte[] bytes=in.readNBytes(limit+1);if(bytes.length>limit)throw invalid();return bytes;
    }
    static String hash(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}}
    static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}}

    static boolean safePath(String name){
        if(name.isEmpty()||name.length()>400||name.startsWith("/")||name.indexOf('\\')>=0)return false;
        for(char c:name.toCharArray())if(c<32||c>126||":?*<>|\"".indexOf(c)>=0)return false;
        for(String part:name.split("/",-1)){
            if(part.isEmpty()||part.equals(".")||part.equals("..")||part.endsWith(".")||part.endsWith(" "))return false;
            String stem=part.split("\\.",2)[0].toUpperCase(Locale.ROOT);
            if(stem.matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]"))return false;
        }
        return true;
    }
    private static boolean namespace(String path,String platform){
        if(!safePath(path))return false;
        String lower=path.toLowerCase(Locale.ROOT);
        if(lower.endsWith("properties.config")||lower.matches(".*\\.(egf|cha|log|pem|pfx|p12|key)$"))return false;
        if(path.equals("LICENSE")||path.startsWith("notices/"))return true;
        if(path.startsWith("extension/"))return path.substring(10).matches("[A-Za-z][A-Za-z0-9_$]*\\.class");
        if(!path.startsWith("assets/"))return false;
        String asset=path.substring(7);
        if(Set.of("index.html","viewer.js","scene.js","topology.js","artwork.js","tactical.js","planning.js","live.js",
                "interactions.js","appearance.js","markers.js","viewer.css","favicon.svg","vendor/three.module.js","vendor/three.core.js",
                "vendor/OrbitControls.js","vendor/LICENSE","vendor/SOURCES.json","desktop/pom.xml","desktop/WINDOWS_RUNTIME.json",
                "desktop/MACOS_RUNTIME.json","desktop/mac-common.sh").contains(asset))return true;
        String nativeBase=platform.equals("windows-amd64")?"local/":"local/"+platform+"/";
        return asset.startsWith(nativeBase+"desktop-classes/map3d/desktop/")&&asset.endsWith(".class")
                ||asset.startsWith(nativeBase+"desktop-libs/")&&asset.substring((nativeBase+"desktop-libs/").length()).matches("[^/]+\\.jar")
                ||asset.startsWith(nativeBase+"jcef-natives/");
    }
    private static long number(String value,long max)throws IOException{
        if(value==null||!value.matches("0|[1-9][0-9]{0,10}"))throw invalid();
        long n=Long.parseLong(value);if(n>max)throw invalid();return n;
    }
    public static Map3DRuntimeManifest parse(byte[] bytes,String platform)throws IOException{
        if(bytes.length==0||bytes.length>MAX_MANIFEST||platform==null||!Set.of("windows-amd64","macosx-amd64","macosx-arm64").contains(platform))throw invalid();
        for(byte b:bytes)if(b!='\n'&&(b<32||b>126))throw invalid();
        String text=new String(bytes,StandardCharsets.US_ASCII);if(!text.endsWith("\n"))throw invalid();
        Map<String,String> values=new HashMap<>();
        for(String line:text.split("\n")){
            int equals=line.indexOf('=');if(equals<1)throw invalid();
            String key=line.substring(0,equals),value=line.substring(equals+1);
            if(!key.matches("[a-z0-9.]+")||values.putIfAbsent(key,value)!=null)throw invalid();
        }
        if(!"1".equals(values.get("format"))||!API.equals(values.get("api"))||!platform.equals(values.get("platform"))||!ENGINE.equals(values.get("engine")))throw invalid();
        int count=(int)number(values.get("files"),MAX_FILES);if(count<1||values.size()!=5+count*4)throw invalid();
        Map<String,Entry> files=new LinkedHashMap<>();Set<String> folded=new HashSet<>();long total=0;String previous="";
        for(int i=0;i<count;i++){
            String prefix="file."+i+".",path=values.get(prefix+"path"),hash=values.get(prefix+"sha256"),mode=values.get(prefix+"mode");
            if(path==null||!namespace(path,platform)||path.compareTo(previous)<=0||!folded.add(path.toLowerCase(Locale.ROOT))
                    ||hash==null||!hash.matches("[a-f0-9]{64}")||!Set.of("0644","0755").contains(mode==null?"":mode))throw invalid();
            long length=number(values.get(prefix+"bytes"),MAX_FILE);total+=length;if(total>MAX_TOTAL)throw invalid();
            files.put(path,new Entry(length,hash,Integer.parseInt(mode,8)));previous=path;
        }
        Set<String> keys=new HashSet<>(Set.of("format","api","platform","engine","files"));
        for(int i=0;i<count;i++)for(String field:List.of("path","bytes","sha256","mode"))keys.add("file."+i+"."+field);
        if(!keys.equals(values.keySet()))throw invalid();
        return new Map3DRuntimeManifest(files,bytes,platform);
    }
    static void regular(Path path)throws IOException{
        if(Files.isSymbolicLink(path)||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw invalid();
    }
    public static Map3DRuntimeManifest read(Path root,String platform)throws IOException{
        Path manifest=root.resolve(NAME);regular(manifest);
        try(InputStream in=Files.newInputStream(manifest,LinkOption.NOFOLLOW_LINKS)){return parse(bounded(in,MAX_MANIFEST),platform);}
    }
    /** Exact inventory and bytes checked again immediately before any optional code loads. */
    public void verify(Path root)throws IOException{
        if(Files.isSymbolicLink(root)||!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw invalid();
        Set<String> actual=new HashSet<>(),directories=new HashSet<>();directories.add("");
        for(String name:files.keySet())for(Path parent=Path.of(name).getParent();parent!=null;parent=parent.getParent())directories.add(parent.toString().replace('\\','/'));
        try(var paths=Files.walk(root)){
            var iterator=paths.iterator();while(iterator.hasNext()){
                Path path=iterator.next();if(Files.isSymbolicLink(path))throw invalid();
                String name=root.relativize(path).toString().replace('\\','/');
                if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)){
                    if(!directories.contains(name))throw invalid();checkMode(path,0755,name.isEmpty());continue;
                }
                regular(path);if(name.equals(NAME)){checkMode(path,0644,false);continue;}
                Entry entry=files.get(name);if(entry==null||!actual.add(name)||Files.size(path)!=entry.bytes)throw invalid();
                MessageDigest digest=digest();byte[] buffer=new byte[1024*1024];long size=0;
                try(InputStream in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){
                    int n;while((n=in.read(buffer))!=-1){size+=n;if(size>entry.bytes)throw invalid();digest.update(buffer,0,n);}
                }
                if(size!=entry.bytes||!HexFormat.of().formatHex(digest.digest()).equals(entry.hash))throw invalid();
                checkMode(path,entry.mode,false);
            }
        }
        if(!actual.equals(files.keySet()))throw invalid();
        Path manifest=root.resolve(NAME);regular(manifest);
        try(InputStream in=Files.newInputStream(manifest,LinkOption.NOFOLLOW_LINKS)){
            if(!Arrays.equals(encoded,bounded(in,MAX_MANIFEST)))throw invalid();
        }
    }
    private static void checkMode(Path path,int mode,boolean root)throws IOException{
        if(Files.getFileAttributeView(path,PosixFileAttributeView.class,LinkOption.NOFOLLOW_LINKS)==null)return;
        var actual=Files.getPosixFilePermissions(path,LinkOption.NOFOLLOW_LINKS);
        if(root&&actual.equals(PosixFilePermissions.fromString("rwx------")))return;
        if(!actual.equals(PosixFilePermissions.fromString(mode==0755?"rwxr-xr-x":"rw-r--r--")))throw invalid();
    }
}
