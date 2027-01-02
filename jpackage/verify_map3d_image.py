"""Check the generated launcher and verify its managed native payload without loading Chromium."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile
import plistlib
import tempfile
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'prototype/map3d'))
from pack_optional import CLIENT_JARS


def launcher_classpath(application):
    application=Path(application)
    cfg=(application/'Counselor.cfg').read_text(encoding='utf-8')
    values=[]
    for line in cfg.splitlines():
        if line.startswith('app.classpath='):
            value=line.split('=',1)[1].replace('\\','/')
            for item in value.split(';'):
                if not item.startswith('$APPDIR/'):raise ValueError('Unexpected generated classpath')
                values.append(item.removeprefix('$APPDIR/'))
    allowed={'PbmCounselor.jar'}|{'lib/'+name for name in CLIENT_JARS}
    if not values or 'PbmCounselor.jar' not in values or not set(values)<=allowed:
        raise ValueError('Optional or unexpected JAR on the application classpath')
    with zipfile.ZipFile(application/'PbmCounselor.jar') as archive:
        manifest=archive.read('META-INF/MANIFEST.MF').decode('utf-8').replace('\r\n','\n').replace('\n ','')
    declared=[]
    for line in manifest.splitlines():
        if line.startswith('Class-Path: '):declared.extend(line.removeprefix('Class-Path: ').split())
    if not set(declared)<=allowed or not allowed<=set(declared)|set(values):raise ValueError('Invalid core JAR manifest classpath')
    return sorted(set(values)|set(declared))


def verify(image,java='java'):
    image=Path(image).resolve();application=image/'Contents/app' if image.suffix=='.app' else image/'app'
    entries=launcher_classpath(application)
    cp=os.pathsep.join(map(str,[application/'PbmCounselor.jar',application/'lib/*']))
    subprocess.run([java,'-cp',cp,'control.services.map3d.Map3DBundledRuntime','verify',str(application)],check=True)
    return {'passed':True,'classpathEntries':len(entries),'optionalJarsOnCoreClasspath':False,'runtimeId':(application/'map3d-bundled.txt').read_text().splitlines()[0]}

def verify_dmg(dmg,java='java'):
    with tempfile.TemporaryDirectory(prefix='counselor-dmg-check-') as work:
        mount=Path(work)/'mount';mount.mkdir()
        subprocess.run(['hdiutil','attach','-readonly','-nobrowse','-mountpoint',str(mount),str(Path(dmg).resolve())],check=True)
        try:
            application=mount/'Counselor.app'
            with (application/'Contents/Info.plist').open('rb') as source:metadata=plistlib.load(source)
            if not has_egf_association(metadata):
                raise ValueError('Counselor EGF file association missing')
            return verify(application,java)
        finally:subprocess.run(['hdiutil','detach',str(mount)],check=True)

def has_egf_association(metadata):
    documents=metadata.get('CFBundleDocumentTypes',[])
    if any('egf' in entry.get('CFBundleTypeExtensions',[]) for entry in documents):return True
    declared=metadata.get('UTExportedTypeDeclarations',[])+metadata.get('UTImportedTypeDeclarations',[])
    matching={entry.get('UTTypeIdentifier') for entry in declared if 'egf' in entry.get('UTTypeTagSpecification',{}).get('public.filename-extension',[])}
    return any(matching.intersection(entry.get('LSItemContentTypes',[])) for entry in documents)


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument('--image',type=Path);group.add_argument('--dmg',type=Path);parser.add_argument('--java',default='java');args=parser.parse_args()
    print(json.dumps(verify_dmg(args.dmg,args.java) if args.dmg else verify(args.image,args.java)))
