"""Build an offline Windows evaluation ZIP from explicit runtime inputs, never user data."""
import argparse
import hashlib
import json
from pathlib import Path
import zipfile
from runtime_bundle import descriptor,write_runtime,NAME as RUNTIME_MANIFEST

ROOT=Path(__file__).resolve().parent
ASSETS=['index.html','viewer.js','scene.js','topology.js','artwork.js','tactical.js','planning.js','live.js','appearance.js','markers.js',
        'interactions.js','viewer.css','favicon.svg','vendor/three.module.js','vendor/three.core.js',
        'vendor/OrbitControls.js','vendor/LICENSE','vendor/SOURCES.json','desktop/pom.xml','desktop/WINDOWS_RUNTIME.json']
PREFIXES=('LiveCounselor','LiveMapServer','MapLiveData','RangeBackend','EmbeddedCounselor')
CLIENT_JARS={'apache-mime4j-core-0.8.13.jar','commons-logging-1.3.4.jar','flatlaf-3.7.1.jar','flatlaf-extras-3.7.1.jar',
 'httpclient-4.5.14.jar','httpcore-4.4.16.jar','httpmime-4.5.14.jar','jfreechart-1.5.6.jar','jsvg-2.0.0.jar',
 'PbmCommons.jar','PbmPersistenceCommons.jar','reload4j-1.2.26.jar','xpp3-1.1.4c.jar','xstream-1.4.21.jar'}


def inventory(directory,entries,ignored=()):
    expected={r['file']:r for r in entries}
    actual={p.relative_to(directory).as_posix() for p in directory.rglob('*') if p.is_file()}-set(ignored)
    if actual!=set(expected):raise ValueError('Unexpected or missing prepared runtime files')
    for name,entry in expected.items():
        file=directory/name
        if file.stat().st_size!=entry['bytes'] or hashlib.sha256(file.read_bytes()).hexdigest()!=entry['sha256']:raise ValueError('Prepared runtime differs from pinned inventory')
    return [directory/name for name in sorted(expected)]


def build(output=None,runtime_output=None,extension_classes=None,desktop_classes=None):
    if output is None and runtime_output is None:raise ValueError('Choose a runtime or evaluation output')
    client=ROOT.parent.parent;files={};generated={}
    def add(source,target):
        source=source.resolve()
        if not source.is_file():raise ValueError('A required prepared runtime file is missing')
        if target in files or target in generated:raise ValueError('Duplicate package entry')
        files[target]=source
    add(client/'dist/PbmCounselor.jar','dist/PbmCounselor.jar')
    if {p.name for p in (client/'dist/lib').iterdir()}!=CLIENT_JARS:raise ValueError('Unexpected client runtime files')
    for name in sorted(CLIENT_JARS):add(client/'dist/lib'/name,'dist/lib/'+name)
    add(client/'LICENSE','LICENSE')
    for name in ASSETS:add(ROOT/name,'assets/'+name)
    for cls in Path(extension_classes or ROOT/'.classes').glob('*.class'):
        if cls.name.split('$')[0].split('.')[0] in PREFIXES:add(cls,'extension/'+cls.name)
    for required in PREFIXES:
        if 'extension/'+required+'.class' not in files:raise ValueError('Compile the live extension first')
    for cls in (Path(desktop_classes or ROOT/'local/desktop-classes')/'map3d/desktop').glob('*.class'):
        if cls.name.split('$')[0].split('.')[0] in ['EmbeddedEngine','NativePlatform','HostPolicy']:add(cls,'assets/local/desktop-classes/map3d/desktop/'+cls.name)
    for required in ['EmbeddedEngine','NativePlatform','HostPolicy']:
        if 'assets/local/desktop-classes/map3d/desktop/'+required+'.class' not in files:raise ValueError('Compile the embedded desktop runtime first')
    pinned=json.loads((ROOT/'desktop/WINDOWS_RUNTIME.json').read_text())
    jars=inventory(ROOT/'local/desktop-libs',pinned['binaries'])
    for jar in jars:
        if not jar.name.startswith('jcef-natives-'):add(jar,'assets/local/desktop-libs/'+jar.name)
        with zipfile.ZipFile(jar) as archive:
            for item in archive.infolist():
                name=item.filename.upper()
                if not item.is_dir() and name.startswith('META-INF/') and any(x in name for x in ['LICENSE','NOTICE','COPYING']):
                    safe=Path(item.filename).as_posix()
                    if '..' in Path(safe).parts:raise ValueError('Unsafe notice path')
                    generated['notices/'+jar.stem+'/'+safe]=archive.read(item)
    # Some API jars omit license resources. Keep their declared license metadata plus
    # the common Apache text, the JCEF/JOGL/GlueGen notices and exact-runtime Chromium credits.
    with zipfile.ZipFile(ROOT/'local/desktop-libs/commons-codec-1.19.0.jar') as archive:
        generated['notices/APACHE-2.0.txt']=archive.read('META-INF/LICENSE.txt')
    credits=ROOT/'local/runtime-notices/CHROMIUM-CREDITS.txt'
    if not credits.is_file() or credits.stat().st_size<100000:raise ValueError('Extract exact-runtime Chromium credits first')
    add(credits,'notices/CHROMIUM-CREDITS.txt')
    components=[]
    for jar in jars:
        pom=next(iter((ROOT/'local/maven-cache').rglob(jar.stem+'.pom')),None)
        if pom is not None:add(pom,'notices/metadata/'+jar.stem+'.pom')
        if not jar.name.startswith('jcef-natives-'):components.append({'artifact':jar.name,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest()})
    generated['notices/COMPONENTS.json']=json.dumps({'artifacts':components,'jcefBuild':'jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83',
        'nativeDistribution':[entry for entry in pinned['binaries'] if entry['file'].startswith('jcef-natives-')],
        'chromiumCredits':'Extracted offline from chrome://credits in the exact included native runtime.',
        'libcefSha256':hashlib.sha256((ROOT/'local/jcef-natives/libcef.dll').read_bytes()).hexdigest(),
        'source':['https://github.com/jcefmaven/jcefmaven','https://github.com/chromiumembedded/java-cef/tree/17e805a',
                  'https://chromium.googlesource.com/chromium/src/+/refs/tags/152.0.7977.83/']},indent=2).encode()
    natives=ROOT/'local/jcef-natives'
    for file in inventory(natives,pinned['nativeFiles'],ignored=['install.lock']):
        add(file,'assets/local/jcef-natives/'+file.relative_to(natives).as_posix())
    for name,file in files.items():
        if name.endswith('.jar'):
            with zipfile.ZipFile(file) as archive:
                if any(Path(entry).name.lower()=='properties.config' or entry.lower().endswith(('.egf','.cha','.log','.pem','.pfx','.p12','.key')) for entry in archive.namelist()):
                    raise ValueError('User-data or key-like file inside a runtime JAR')
    for required in ['libcef.dll','jcef.dll','jcef_helper.exe','icudtl.dat','LICENSE.txt','jogl.LICENSE.txt','gluegen.LICENSE.txt']:
        if 'assets/local/jcef-natives/'+required not in files:raise ValueError('Native files/notices incomplete')
    runtime={name:(path,0o644) for name,path in files.items() if name.startswith(('assets/','extension/','notices/')) or name=='LICENSE'}
    runtime.update({name:(data,0o644) for name,data in generated.items() if name.startswith('notices/')})
    manifest=descriptor(runtime,'windows-amd64')
    runtime_result=write_runtime(runtime,manifest,runtime_output) if runtime_output else None
    if output is None:return runtime_result
    files={('map3d/'+name if name.startswith(('assets/','extension/','notices/')) else name):path for name,path in files.items()}
    generated={('map3d/'+name if name.startswith('notices/') else name):data for name,data in generated.items()}
    add(client/'LICENSE','map3d/LICENSE');generated['map3d/'+RUNTIME_MANIFEST]=manifest
    generated['Launch-3D.cmd']=b'@echo off\r\nset "ROOT=%~dp0"\r\npushd "%ROOT%"\r\nstart "" javaw -Dsun.java2d.d3d=false -Dsun.java2d.noddraw=true --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.lang.reflect=ALL-UNNAMED --add-opens java.base/java.text=ALL-UNNAMED --add-opens java.base/java.util.concurrent=ALL-UNNAMED -cp "%ROOT%dist\\*;%ROOT%dist\\lib\\*" client.Main %*\r\npopd\r\n'
    generated['README.txt']=('Optional Counselor 3D evaluation for Windows amd64. Not a published release.\n'
        'Requires an installed Java21 runtime including java.desktop and jdk.httpserver. No downloads at runtime.\n'
        'Extract into a NEW writable folder. Double-click Launch-3D.cmd, then open your results in Counselor.\n'
        'In Settings choose 3D view (experimental), save, close and restart Counselor. It opens in the existing map area.\n'
        'The same active map pickers apply; a click may save/advance an order when that option is enabled.\n'
        'Right-click for existing map actions. The 2D button/F10 switches views; Settings selects the saved view.\n'
        'Once initialized, Settings switches immediately; the paused engine stays loaded until Counselor exits.\n'
        'If native startup fails, 2D remains available. An in-process native crash may terminate Counselor.\n'
        'No EGF, orders, properties.config, credentials or logs are included. Your existing installation is untouched.\n'
        'Normal Counselor saves in this separate evaluation instance still work. Close other instances before editing the same orders.\n'
        'Manual interaction, monitor/GPU and non-Windows validation remain release gates.\n'
        'Keep every notices/ file, vendor license and native LICENSE file with this package.\n').encode()
    output=output.resolve();output.parent.mkdir(parents=True,exist_ok=True)
    digest={}
    with zipfile.ZipFile(output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=1) as package:
        for name in sorted(files):
            data=files[name].read_bytes();package.writestr(name,data);digest[name]=hashlib.sha256(data).hexdigest()
        for name,data in sorted(generated.items()):package.writestr(name,data);digest[name]=hashlib.sha256(data).hexdigest()
        package.writestr('SHA256.json',json.dumps(digest,sort_keys=True,indent=2))
    verify(output)
    return {'files':len(digest),'bytes':output.stat().st_size,'sha256':hashlib.sha256(output.read_bytes()).hexdigest(),'runtime':runtime_result}


def verify(output):
    with zipfile.ZipFile(output) as package:
        names=package.namelist();assert len(names)==len(set(names))
        manifest=json.loads(package.read('SHA256.json'))
        assert set(names)==set(manifest)|{'SHA256.json'}
        for name,digest in manifest.items():
            assert not name.startswith(('/','\\')) and '..' not in Path(name).parts
            assert not name.lower().endswith(('.egf','.cha','.log','properties.config'))
            assert '/scene' not in name.lower() or name=='map3d/assets/scene.js'
            assert hashlib.sha256(package.read(name)).hexdigest()==digest


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--output',type=Path)
    parser.add_argument('--runtime-output',type=Path)
    parser.add_argument('--extension-classes',type=Path);parser.add_argument('--desktop-classes',type=Path)
    args=parser.parse_args();print(json.dumps(build(args.output,args.runtime_output,args.extension_classes,args.desktop_classes)))
