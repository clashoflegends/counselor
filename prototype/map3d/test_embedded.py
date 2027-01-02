"""Windows embedded proof-of-concept checks. Hidden real Swing peers, isolated profile, owned processes only."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess
import shutil
import time
import os

ROOT=Path(__file__).resolve().parent


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--egf',type=Path,required=True)
    parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--software',action='store_true')
    parser.add_argument('--fault',choices=['engine','startupClient','sessionClient'])
    parser.add_argument('--regular',action='store_true')
    parser.add_argument('--no-turn',action='store_true')
    parser.add_argument('--highlight-only',action='store_true')
    parser.add_argument('--file-drop-only',action='store_true')
    parser.add_argument('--java',default='java')
    parser.add_argument('--package-root',type=Path)
    parser.add_argument('--app-image',type=Path,help='Test the managed runtime in a generated jpackage image')
    args=parser.parse_args()
    if args.app_image and (args.package_root or not args.regular):parser.error('--app-image requires --regular and cannot combine with --package-root')
    work=args.output.resolve();work.mkdir(parents=True,exist_ok=True)
    client=ROOT.parent.parent;fixture=client/'test/resources/egf/game_88_20.rr.egf'
    watched=[args.egf.resolve(),fixture,*[p for p in [client/'properties.config',client.parent/'properties.config'] if p.exists()]]
    before=[hashlib.sha256(p.read_bytes()).hexdigest() for p in watched]
    spec=importlib.util.spec_from_file_location('owned_processes',ROOT/'desktop/owned_processes.py')
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
    cp=';'.join(str(client/p) for p in ['prototype/map3d/.classes','build/classes','dist/lib/*',
        'prototype/map3d/local/desktop-classes','prototype/map3d/local/desktop-libs/*'])
    opens=['--add-opens=java.base/'+name+'=ALL-UNNAMED' for name in ['java.util','java.lang','java.lang.reflect','java.text','java.util.concurrent']]
    command=['java','-Dsun.java2d.d3d=false','-Dsun.java2d.noddraw=true',*opens,'-cp',cp,'EmbeddedCheck',str(ROOT),str(args.egf.resolve()),str(fixture),str(work)]
    if args.regular:
        support=work/'support';support.mkdir(exist_ok=True);shutil.copy2(ROOT/'.classes/RegularStartupCheck.class',support/'RegularStartupCheck.class')
        checks=work/'extension-checks';checks.mkdir(exist_ok=True)
        for file in (ROOT/'.classes').glob('EmbeddedCheck*.class'):shutil.copy2(file,checks/file.name)
        cp=';'.join(map(str,[support,client/'build/classes',client/'dist/lib/*']))
        assets=ROOT
        if args.package_root:
            package=args.package_root.resolve();assets=(package/'map3d' if (package/'map3d').is_dir() else package)/'assets'
            cp=';'.join(map(str,[support,package/'dist/*',package/'dist/lib/*']))
        if args.app_image:
            image=args.app_image.resolve();application=image/'Contents/app' if image.suffix=='.app' else image/'app'
            assets=application/'map3d/assets';cp=';'.join(map(str,[support,application/'PbmCounselor.jar',application/'lib/*']))
        command=['java','-Dsun.java2d.d3d=false','-Dsun.java2d.noddraw=true','-Dcounselor.map3d.software='+str(args.software).lower(),*opens,
            '-cp',cp,'RegularStartupCheck',str(assets),str(args.egf.resolve()),str(fixture),str(work)]
    if args.fault:command=['java',*opens,'-cp',cp,'EmbeddedFailureCheck',str(ROOT),str(work),args.fault]
    if args.software:command.append('software')
    if args.no_turn:command.append('no-turn')
    if args.highlight_only:command.append('highlight-only')
    if args.file_drop_only:command.append('file-drop-only')
    environment=None
    if args.app_image:
        options=[line.split('=',1)[1].replace('$APPDIR',str(application)) for line in (application/'Counselor.cfg').read_text().splitlines()
                 if line.startswith('java-options=') and not line.startswith('java-options=-splash:')]
        private_home=work/'user';private_home.mkdir(exist_ok=True);private_temp=work/'tmp';private_temp.mkdir(exist_ok=True)
        command[1:1]=[*options,'-Duser.home='+str(private_home),'-Djava.io.tmpdir='+str(private_temp)]
        environment=os.environ.copy();environment['APPDATA']=str(private_home/'AppData/Roaming');environment['LOCALAPPDATA']=str(private_home/'AppData/Local')
    command[0]=args.java
    with (work/'process.log').open('w') as log:
        process=subprocess.Popen(command,cwd=work,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW,env=environment)
        owned=module.OwnedProcesses(process.pid)
        try:
            deadline=time.monotonic()+180
            while process.poll() is None:
                owned.sample();assert time.monotonic()<deadline,'Embedded integration timeout; see private process.log';time.sleep(.1)
            assert process.returncode==0,'Embedded process failed; see private process.log'
            result={'passed':True,'fault':args.fault} if args.fault else json.loads((work/'result.json').read_text())
            for _ in range(30):
                if owned.sample()['remainingHelpers']==0:break
                time.sleep(.1)
            assert owned.sample()['remainingHelpers']==0,'Embedded helpers remained after shutdown'
            logs=(work/'process.log').read_text(errors='replace')
            assert not any(marker in logs for marker in ['JNI DETECTED ERROR','FATAL ERROR in native method','WARNING in native method','Exception in thread']), 'Native/JNI failure; see private process.log'
            after=[hashlib.sha256(p.read_bytes()).hexdigest() for p in watched]
            (work/'input-audit.json').write_text(json.dumps([{'file':path.name,'unchanged':old==new}
                for path,old,new in zip(watched,before,after)],indent=2))
            assert before==after,'Source report or user settings changed'
            result.update(remainingHelpers=0,sourceAndSettingsUnchanged=True,software=args.software)
            (work/'result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result))
        finally:
            if process.poll() is None:process.kill();process.wait(timeout=5)
            cleanup=owned.close();assert cleanup['failures']==0


if __name__=='__main__':main()
