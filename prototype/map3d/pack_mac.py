"""Offline embedded Mac evaluation packager. Requires an exact prepared Mac runtime and its credits."""
import argparse
import hashlib
import io
import json
from pathlib import Path,PurePosixPath
import sys
import tarfile
import zipfile
from pack_optional import ASSETS,CLIENT_JARS,PREFIXES
from runtime_bundle import descriptor,write_runtime,NAME as RUNTIME_MANIFEST

ROOT=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'desktop'))
from mac_runtime import pins,verify_libraries,verify_tree,prepared_mode


def verify_jar(path):
    with zipfile.ZipFile(path) as archive:
        for name in archive.namelist():
            if Path(name).name.lower()=='properties.config' or name.lower().endswith(('.egf','.cha','.log','.pem','.pfx','.p12','.key')):
                raise ValueError('Private data or key-like file inside a runtime JAR')


def compiled_classes(directory,prefix):
    return [p for p in directory.glob('*.class') if p.name.split('$')[0].removesuffix('.class')==prefix]


def write_bundle(files,generated,output):
    if set(files)&set(generated):raise ValueError('Duplicate package entries')
    entries={};modes={}
    for name,(path,mode) in files.items():
        if path.is_symlink() or not path.is_file():raise ValueError('Unexpected package link or non-file')
        entries[name]=path;modes[name]=mode
    for name,(data,mode) in generated.items():entries[name]=data;modes[name]=mode
    def digest(data):
        result=hashlib.sha256()
        with data.open('rb') if isinstance(data,Path) else io.BytesIO(data) as content:
            while block:=content.read(1024*1024):result.update(block)
        return result.hexdigest()
    manifest={name:{'sha256':digest(data),'mode':modes[name]} for name,data in entries.items()}
    entries['SHA256.json']=json.dumps(manifest,sort_keys=True,indent=2).encode();modes['SHA256.json']=0o644
    for name in entries:
        p=PurePosixPath(name)
        if p.is_absolute() or '..' in p.parts or '\\' in name or ':' in name or name.lower().endswith(('.egf','.cha','.log','properties.config','.pem','.pfx','.key')):
            raise ValueError('Unsafe or private package entry')
    output=Path(output);output.parent.mkdir(parents=True,exist_ok=True)
    directories=set()
    for name in entries:
        directories.update(p.as_posix() for p in PurePosixPath(name).parents if p.as_posix()!='.')
    with tarfile.open(output,'w:gz') as archive:
        for name in sorted(directories):
            item=tarfile.TarInfo(name);item.type=tarfile.DIRTYPE;item.mode=0o755;archive.addfile(item)
        for name in sorted(entries):
            data=entries[name];item=tarfile.TarInfo(name);item.mode=modes[name];item.size=data.stat().st_size if isinstance(data,Path) else len(data);item.mtime=0
            with data.open('rb') if isinstance(data,Path) else io.BytesIO(data) as content:archive.addfile(item,content)
    with tarfile.open(output,'r|gz') as archive:
        seen=set()
        for item in archive:
            if item.name in seen:raise ValueError('Duplicate package entry')
            seen.add(item.name)
            if item.name in directories:
                if not item.isdir() or item.mode!=0o755:raise ValueError('Package directory changed')
            elif item.name in entries:
                if not item.isfile() or item.mode!=modes[item.name] or digest(archive.extractfile(item).read())!=digest(entries[item.name]):raise ValueError('Package verification failed')
            else:raise ValueError('Unexpected package entry')
        if seen!=set(entries)|directories:raise ValueError('Missing package entry')
    return dict(files=len(entries),bytes=output.stat().st_size,sha256=hashlib.sha256(output.read_bytes()).hexdigest())


def build(platform,output=None,runtime_output=None,extension_classes=None,desktop_classes=None):
    if output is None and runtime_output is None:raise ValueError('Choose a runtime or evaluation output')
    expected=pins(platform);local=ROOT/'local'/platform;client=ROOT.parent.parent
    verify_libraries(local/'desktop-libs',platform);verify_tree(local/'jcef-natives',expected['entries'])
    files={};generated={}
    def add(path,name,mode=0o644):
        if name in files or name in generated:raise ValueError('Duplicate package entry')
        files[name]=(path,mode)
    add(client/'dist/PbmCounselor.jar','dist/PbmCounselor.jar');add(client/'LICENSE','LICENSE')
    if {p.name for p in (client/'dist/lib').iterdir()}!=CLIENT_JARS:raise ValueError('Unexpected client runtime')
    for name in CLIENT_JARS:add(client/'dist/lib'/name,'dist/lib/'+name)
    for name in [n for n in ASSETS if n!='desktop/WINDOWS_RUNTIME.json']+['desktop/MACOS_RUNTIME.json','desktop/mac-common.sh']:
        add(ROOT/name,'assets/'+name)
    for prefix in PREFIXES:
        classes=compiled_classes(Path(extension_classes or ROOT/'.classes'),prefix)
        if not any(p.name==prefix+'.class' for p in classes):raise ValueError('Compile embedded extension first')
        for cls in classes:add(cls,'extension/'+cls.name)
    desktop=Path(desktop_classes or local/'desktop-classes')/'map3d/desktop'
    for prefix in ['EmbeddedEngine','NativePlatform','HostPolicy']:
        classes=compiled_classes(desktop,prefix)
        if not any(p.name==prefix+'.class' for p in classes):raise ValueError('Prepare Mac desktop classes first')
        for cls in classes:add(cls,f'assets/local/{platform}/desktop-classes/map3d/desktop/'+cls.name)
    components=[]
    for jar in (local/'desktop-libs').iterdir():
        if not jar.name.startswith('jcef-natives-'):
            add(jar,f'assets/local/{platform}/desktop-libs/'+jar.name)
            components.append({'artifact':jar.name,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest()})
        with zipfile.ZipFile(jar) as archive:
            for item in archive.infolist():
                if not item.is_dir() and item.filename.upper().startswith('META-INF/') and any(n in item.filename.upper() for n in ['LICENSE','NOTICE','COPYING','POM.XML']):
                    generated['notices/'+jar.stem+'/'+item.filename]=(archive.read(item),0o644)
    for item in expected['entries']:
        if item['type']=='file':add(local/'jcef-natives'/item['file'],f'assets/local/{platform}/jcef-natives/'+item['file'],prepared_mode(item))
    credits=local/'runtime-notices/CHROMIUM-CREDITS.txt'
    if not credits.is_file() or credits.stat().st_size<100000:raise ValueError('Extract credits using this exact Mac runtime first')
    add(credits,'notices/CHROMIUM-CREDITS.txt')
    generated['notices/COMPONENTS.json']=(json.dumps({'platform':platform,'artifacts':components,'native':expected['artifact'],'credits':'Extracted offline from the included Mac Chromium runtime.'},indent=2).encode(),0o644)
    runtime={name:(path,0o755 if mode&0o111 else 0o644) for name,(path,mode) in files.items() if name.startswith(('assets/','extension/','notices/')) or name=='LICENSE'}
    runtime.update({name:value for name,value in generated.items() if name.startswith('notices/')})
    manifest=descriptor(runtime,platform)
    for name,(path,mode) in files.items():
        if name.endswith('.jar'):verify_jar(path)
    runtime_result=write_runtime(runtime,manifest,runtime_output) if runtime_output else None
    if output is None:return runtime_result
    files={('map3d/'+name if name.startswith(('assets/','extension/','notices/')) else name):value for name,value in files.items()}
    generated={('map3d/'+name if name.startswith('notices/') else name):value for name,value in generated.items()}
    add(client/'LICENSE','map3d/LICENSE');generated['map3d/'+RUNTIME_MANIFEST]=(manifest,0o644)
    opens=' '.join('--add-opens java.base/'+name+'=ALL-UNNAMED' for name in ['java.util','java.lang','java.lang.reflect','java.text','java.util.concurrent'])
    launcher='''#!/bin/bash
set -euo pipefail
root="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)"
source "$root/map3d/assets/desktop/mac-common.sh"
map3d_mac_java
[[ "$MAP3D_PLATFORM" == "@TARGET@" ]] || { echo 'This package does not match this Java architecture.' >&2; exit 1; }
cd -- "$root"
exec "$MAP3D_JAVA" "${MAP3D_MAC_FLAGS[@]}" @OPENS@ -cp "$root/dist/*:$root/dist/lib/*" client.Main "$@"
'''.replace('@TARGET@',platform).replace('@OPENS@',opens)
    generated['Launch-3D.command']=(launcher.encode(),0o755)
    generated['README.txt']=(('Experimental embedded Counselor 3D evaluation: '+platform+'.\nRequires matching JDK21; no Python/compiler is needed to run.\nExtract the full tar.gz preserving permissions and run Launch-3D.command.\nIn Settings select 3D view (experimental), save and restart Counselor. Once initialized, view changes are immediate.\nNo quarantine removal or signing changes are performed. If macOS blocks the engine, use normal2D Counselor; report the rejection for packaging QA.\nIn-process native crashes may terminate Counselor. No real-Mac QA or notarized-distribution claim is implied.\n').encode(),0o644)
    for name,(path,mode) in files.items():
        if name.endswith('.jar'):verify_jar(path)
    return write_bundle(files,generated,output)


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--platform',choices=['macosx-amd64','macosx-arm64'],required=True)
    parser.add_argument('--output',type=Path);parser.add_argument('--runtime-output',type=Path)
    parser.add_argument('--extension-classes',type=Path);parser.add_argument('--desktop-classes',type=Path)
    args=parser.parse_args();print(json.dumps(build(args.platform,args.output,args.runtime_output,args.extension_classes,args.desktop_classes)))
