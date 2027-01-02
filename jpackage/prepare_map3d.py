"""Build-only: stage an offline native runtime beside core files in a fresh jpackage input."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

CLIENT=Path(__file__).resolve().parent.parent
PREVIEW=CLIENT/'prototype/map3d'
sys.path.insert(0,str(PREVIEW))
from pack_optional import CLIENT_JARS,PREFIXES


def run(command,**kwargs):
    return subprocess.run(list(map(str,command)),check=True,cwd=CLIENT,**kwargs)


def regular(path):
    if path.is_symlink() or not path.is_file():raise ValueError('Missing or linked build input')
    return path


def copy_core(source,destination):
    if source.is_symlink() or not source.is_dir():raise ValueError('Invalid core build input')
    libs=source/'lib'
    if libs.is_symlink() or not libs.is_dir() or {p.name for p in libs.iterdir()}!=CLIENT_JARS:
        raise ValueError('Unexpected core dependency inventory')
    destination.mkdir();(destination/'lib').mkdir()
    shutil.copy2(regular(source/'PbmCounselor.jar'),destination/'PbmCounselor.jar')
    for name in sorted(CLIENT_JARS):shutil.copy2(regular(libs/name),destination/'lib'/name)
    # Fixed public artwork and only versioned public examples, never arbitrary dist/user files.
    shutil.copy2(regular(CLIENT/'splash/teaser_whs01.png'),destination/'teaser_whs01.png')
    examples=run(['git','ls-files','-z','--','examples/*.egf'],stdout=subprocess.PIPE).stdout.decode('utf-8').split('\0')
    for name in filter(None,examples):
        path=Path(name)
        if path.parent!=Path('examples') or path.suffix!='.egf':raise ValueError('Invalid public example path')
        (destination/'examples').mkdir(exist_ok=True);shutil.copy2(regular(CLIENT/path),destination/'examples'/path.name)


def build(source,output,prepared=False,runtime_zip=None,java='java',javac='javac'):
    source=Path(source).absolute();output=Path(output).absolute()
    if output.exists() or output.is_symlink():raise ValueError('Choose a fresh output directory')
    if output==source or source in output.parents:raise ValueError('Keep packaging input separate from the core build')
    output.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='.counselor-map3d-build-',dir=output.parent) as temporary:
        work=Path(temporary);application=work/'input';copy_core(source,application)
        cp=os.pathsep.join(map(str,[application/'PbmCounselor.jar',application/'lib/*']))
        platform=run([java,'-cp',cp,'control.services.map3d.Map3DBundledRuntime','platform'],stdout=subprocess.PIPE).stdout.decode('ascii').strip()
        if platform not in {'windows-amd64','macosx-amd64','macosx-arm64'}:raise ValueError('Unsupported Java platform')
        if runtime_zip is None:
            if not prepared:
                setup=PREVIEW/'desktop'/('Setup-Desktop.ps1' if platform=='windows-amd64' else 'Setup-Mac.sh')
                run(['powershell.exe','-NoProfile','-ExecutionPolicy','Bypass','-File',setup] if platform=='windows-amd64' else ['bash',setup])
            native=PREVIEW/'local' if platform=='windows-amd64' else PREVIEW/'local'/platform
            if platform=='windows-amd64':run([sys.executable,PREVIEW/'desktop/verify_windows.py',native/'desktop-libs'])
            else:run([sys.executable,PREVIEW/'desktop/mac_runtime.py','--platform',platform,'--check-libs',native/'desktop-libs'])
            desktop=work/'desktop';extension=work/'extension';desktop.mkdir();extension.mkdir()
            run([javac,'-encoding','UTF-8','-cp',native/'desktop-libs/*','-d',desktop,
                 *[PREVIEW/f'desktop/src/main/java/map3d/desktop/{name}.java' for name in ['EmbeddedEngine','NativePlatform','HostPolicy']]])
            compile_cp=os.pathsep.join([cp,str(native/'desktop-libs/*'),str(desktop)])
            run([javac,'-encoding','UTF-8','-cp',compile_cp,'-d',extension,*[PREVIEW/(name+'.java') for name in PREFIXES]])
            runtime_zip=work/'runtime.zip'
            packer='pack_optional.py' if platform=='windows-amd64' else 'pack_mac.py'
            run([sys.executable,PREVIEW/packer,*(['--platform',platform] if platform!='windows-amd64' else []),
                 '--runtime-output',runtime_zip,'--extension-classes',extension,'--desktop-classes',desktop])
        run([java,'-cp',cp,'control.services.map3d.Map3DBundledRuntime','stage',Path(runtime_zip).absolute(),application])
        runtime_id=(application/'map3d-bundled.txt').read_text(encoding='ascii').splitlines()[0]
        # Keep native JARs opaque to jpackage's recursive classpath and Mac signing.
        # Counselor extracts the sealed payload only when3D is enabled.
        application.rename(output)
    return {'platform':platform,'runtimeId':runtime_id,'bundled':True,'oneJavaRuntime':True}


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input',type=Path,default=CLIENT/'dist');parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--prepared',action='store_true',help='Reuse already verified native dependencies/credits; compile into private build staging')
    parser.add_argument('--runtime-zip',type=Path,help='Use a trusted matching runtime ZIP instead of preparing/building it')
    parser.add_argument('--java',default='java');parser.add_argument('--javac',default='javac')
    args=parser.parse_args()
    try:print(json.dumps(build(args.input,args.output,args.prepared,args.runtime_zip,args.java,args.javac)))
    except (OSError,ValueError,subprocess.CalledProcessError):
        print('Bundled3D preparation failed; no application package was published.',file=sys.stderr);sys.exit(1)
