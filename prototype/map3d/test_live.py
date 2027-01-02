"""Headless live-companion integration. Never starts Counselor's real UI or changes orders."""
import argparse
import hashlib
import http.client
import json
import io
from pathlib import Path
import queue
import shutil
import subprocess
import threading
import time
import uuid
from urllib.request import urlopen
from playwright.sync_api import sync_playwright
from PIL import Image

ROOT = Path(__file__).resolve().parent


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--browser', required=True)
    parser.add_argument('--egf', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--interactive', action='store_true')
    parser.add_argument('--java', default='java')
    parser.add_argument('--package-root',type=Path)
    args = parser.parse_args()
    client = ROOT.parent.parent
    fixture = client / 'test/resources/egf/game_88_20.rr.egf'
    work = args.output.resolve(); work.mkdir(parents=True, exist_ok=True)
    watched = [args.egf.resolve(), fixture, *[p for p in [client/'properties.config', client.parent/'properties.config'] if p.exists()]]
    hashes = lambda: [hashlib.sha256(p.read_bytes()).hexdigest() for p in watched]
    before = hashes()
    cp = ';'.join(str(client/p) for p in ['prototype/map3d/.classes', 'build/classes', 'dist/lib/*'])
    assets=ROOT
    if args.package_root:
        package=args.package_root.resolve();runtime=package/'map3d' if (package/'map3d').is_dir() else package
        pointer=runtime/'active-runtime.txt'
        if pointer.exists():
            version=pointer.read_text().strip()
            if len(version)!=64 or any(c not in '0123456789abcdef' for c in version):raise ValueError('Invalid selected runtime')
            runtime=runtime/'runtimes'/version
        assets=runtime/'assets';support=work/'test-support';support.mkdir(exist_ok=True)
        for prefix in ['LivePreviewCheck']:
            for file in (ROOT/'.classes').glob(prefix+'*.class'):shutil.copy2(file,support/file.name)
        cp=';'.join(map(str,[support,runtime/'extension',package/'dist/*',package/'dist/lib/*']))
    opens = ['--add-opens=java.base/'+name+'=ALL-UNNAMED' for name in ['java.util','java.lang','java.lang.reflect','java.text','java.util.concurrent']]
    process = subprocess.Popen([args.java, '-Djava.awt.headless=true', *opens, '-cp', cp, 'LivePreviewCheck', str(assets),
                                str(args.egf.resolve()), str(fixture), *(['interactive'] if args.interactive else [])], cwd=work, stdin=subprocess.PIPE,
                               stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, bufsize=1,
                               creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
    lines = queue.Queue()
    def reader():
        for line in process.stdout: lines.put(line.strip())
    threading.Thread(target=reader, daemon=True).start()
    timings = []
    try:
        origin = lines.get(timeout=20)
        assert origin.startswith('http://127.0.0.1:') and origin.endswith('/'), 'Test server failed to start'
        port = int(origin.split(':')[-1].strip('/'))
        def status():
            with urlopen(origin+'live/status', timeout=10) as response:
                assert response.headers['Cache-Control'] == 'no-store'
                assert response.headers.get('Access-Control-Allow-Origin') is None
                return json.load(response)
        def command(value):
            process.stdin.write(value+'\n'); process.stdin.flush()
            reply=lines.get(timeout=15); assert reply.startswith('ACK '), 'Unexpected test driver output'
            timings.append({'command':value,'captureMillis':int(reply.split()[1])})
        def ready():
            deadline=time.monotonic()+15
            while time.monotonic()<deadline:
                value=status()
                if value['phase']=='ready': return value
                time.sleep(.03)
            raise AssertionError('Live scene did not publish')
        assert status()['phase']=='waiting'
        policy=[('live/status',{},'GET',200),('live/status',{'Origin':'https://example.com'},'GET',403),
                ('live/status',{'Sec-Fetch-Site':'cross-site'},'GET',403),('live/status',{},'POST',405),
                ('live/status?file=x',{},'GET',400),('../properties.config',{},'GET',404),
                ('live/scene/999999',{},'GET',409),('LiveCounselor.java',{},'GET',404)]
        for path,headers,method,expected in policy:
            connection=http.client.HTTPConnection('127.0.0.1',port,timeout=10)
            connection.request(method,'/'+path,headers=headers);response=connection.getresponse()
            assert response.status==expected,(path,response.status);response.read();connection.close()
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path=args.browser,headless=True,
                args=['--use-angle=swiftshader','--enable-unsafe-swiftshader'])
            page=browser.new_page(viewport={'width':1440,'height':1000})
            errors=[];external=[]
            page.on('pageerror',lambda error:errors.append(str(error)))
            page.on('console',lambda message:errors.append(message.text) if message.type=='error' else None)
            def intercept(route):
                if route.request.url.startswith(origin): route.continue_()
                else: external.append('blocked');route.abort()
            page.route('**/*',intercept)
            page.goto(origin)
            if not args.interactive:assert page.locator('meta[name="map-capability"]').count()==0,'Read-only server exposed commands'
            def until(expression):
                page.evaluate('''expression=>new Promise((resolve,reject)=>{let n=0;const poll=()=>{
                  const s=mapPreview.state();let okay=false;
                  if(expression.kind==='count')okay=s.tiles===expression.value;
                  if(expression.kind==='selected')okay=s.selected===expression.value;
                  if(expression.kind==='rings')okay=s.planning.rings===expression.value;
                  if(okay)resolve(true);else if(++n>300)reject(Error('Live view timeout'));else setTimeout(poll,50);};poll();})''',expression)
            until({'kind':'count','value':0})
            assert page.locator('#open').is_disabled()
            command('a');a=ready()
            with urlopen(origin+'live/scene/'+str(a['mapVersion'])) as response: scene_a=json.load(response)
            command('verify')
            until({'kind':'count','value':len(scene_a['tiles'])})
            ids=[tile['id'] for tile in scene_a['tiles'] if tile['visible']][:2]
            command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
            if args.interactive:
                page.wait_for_timeout(800)
                # Use the actual pointer/raycast path, not a synthetic map-input event.
                page.evaluate('id=>mapPreview.focus(id,1)',ids[1])
                point=page.evaluate('id=>mapPreview.screenPoint(id)',ids[1])
                page.mouse.click(point['x'],point['y'])
                deadline=time.monotonic()+5
                while status()['selected']!=ids[1]:
                    assert time.monotonic()<deadline,'Real map click did not update Counselor selection'
                    page.wait_for_timeout(30)
                command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
                assert page.evaluate("""() => {
                  const z=selector=>Number(getComputedStyle(document.querySelector(selector)).zIndex);
                  return z('.selection')>z('.live-overlay')&&z('.selection')>z('.selection-outline');
                }"""),'Map drawing must remain behind the Selected Hex panel'
                appearance=page.evaluate('mapPreview.snapshot().appearance')
                for dark in [False,True]:
                    page.evaluate("""async style=>{
                      const {applyAppearance}=await import('./appearance.js');applyAppearance(style);
                      const card=document.querySelector('.selection').getBoundingClientRect(),viewport=document.querySelector('#viewport');
                      const bounds=viewport.getBoundingClientRect(),ns='http://www.w3.org/2000/svg',svg=document.createElementNS(ns,'svg');
                      svg.classList.add('planning-overlay','live-overlay','visual-probe');
                      svg.setAttribute('viewBox',`0 0 ${bounds.width} ${bounds.height}`);
                      const rect=document.createElementNS(ns,'rect');
                      for(const[key,value]of Object.entries({x:card.left-bounds.left,y:card.top-bounds.top+30,width:card.width,height:40,fill:'#ff0000'}))rect.setAttribute(key,value);
                      svg.append(rect);viewport.append(svg);
                    }""",{**appearance,'dark':dark,'panel':'#303438' if dark else '#f8f8ef'})
                    screenshot=page.locator('.selection').screenshot()
                    (work/('panel-dark.png' if dark else 'panel-light.png')).write_bytes(screenshot)
                    pixels=Image.open(io.BytesIO(screenshot)).convert('RGB')
                    rgb=pixels.tobytes()
                    assert not any(rgb[i]>245 and rgb[i+1]<8 and rgb[i+2]<8 for i in range(0,len(rgb),3)),'Route overlay painted above the information panel'
                    page.evaluate("document.querySelector('.visual-probe').remove()")
                page.evaluate("async style=>(await import('./appearance.js')).applyAppearance(style)",appearance)
                capability=page.locator('meta[name="map-capability"]').get_attribute('content')
                def post(action='SELECT',hexid=ids[1],metadata=None,requestid=None,token=capability):
                    current=metadata or status();connection=http.client.HTTPConnection('127.0.0.1',port,timeout=8)
                    body='|'.join(map(str,[current['session'],current['mapVersion'],current['gesture'],requestid or uuid.uuid4(),action,hexid]))
                    connection.request('POST','/live/command',body=body,headers={'Origin':origin.rstrip('/'),'Content-Type':'text/plain','X-Map-Capability':token})
                    response=connection.getresponse();code=response.status;response.read();connection.close();return code
                assert post(token='not-the-capability')==403
                replay=str(uuid.uuid4());assert post(requestid=replay)==200
                assert post(requestid=replay)==409
                assert post(metadata={**status(),'gesture':999999})==409
                assert post(metadata={**status(),'mapVersion':999999})==409
                assert post(action='UNSUPPORTED')==400
                assert post(action='RADIAL_RANGE_PLOT')==200
                assert post(action='RETURN_2D',hexid='none')==200
                command('blockshort');command('queued-slot')
                old=status();assert post(metadata=old)==409,'Queued input must reject programmatic slot changes'
                selected_before_timeout=status()['selected'];command('block')
                assert post(hexid=ids[0])==504
                page.wait_for_timeout(900);assert status()['selected']==selected_before_timeout,'Timed-out queued input must never run later'
                command('blockshort');old=status();rejected=[]
                queued=threading.Thread(target=lambda:rejected.append(post(metadata=old)));queued.start()
                page.wait_for_timeout(100);command('suspend');queued.join(timeout=5)
                assert rejected==[409],'Suspension must revoke already queued EDT commands'
                assert status()['phase']=='waiting' and status()['mapVersion']>old['mapVersion']
                assert post(metadata=old)==405,'Suspended view must accept no input'
                page.reload()
                assert page.locator('meta[name="map-capability"]').get_attribute('content')==capability,'Reload during suspension permanently disabled map input'
                command('resume');ready();until({'kind':'count','value':len(scene_a['tiles'])})
                command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
                # Delay just the command's status request across a routine poll. Polling
                # must not cancel a valid click; a real picker/slot change still must.
                page.wait_for_timeout(800)
                page.evaluate("""() => {
                  const original=window.fetch.bind(window);
                  window.inputCheck={posts:0,polls:0,hold:false,holding:false};
                  window.fetch=async(...args)=>{
                    const check=window.inputCheck,url=String(args[0]);
                    if(url.endsWith('/live/command'))check.posts++;
                    if(url.endsWith('/live/status')){
                      check.polls++;
                      if(check.hold){check.hold=false;check.holding=true;
                        await new Promise(resolve=>check.release=resolve);check.holding=false;}
                    }
                    return original(...args);
                  };
                }""")
                def hold_click(hexid):
                    page.evaluate("id=>{inputCheck.hold=true;mapPreview.select(id);window.dispatchEvent(new CustomEvent('map-input',{detail:{id}}));}",hexid)
                    page.wait_for_function('()=>inputCheck.holding')
                hold_click(ids[1]);polls=page.evaluate('inputCheck.polls')
                page.wait_for_function('n=>inputCheck.polls>n',arg=polls)
                page.evaluate('inputCheck.release()')
                page.wait_for_function('()=>inputCheck.posts===1')
                deadline=time.monotonic()+5
                while status()['selected']!=ids[1]:
                    assert time.monotonic()<deadline,'Click crossing a poll was dropped'
                    page.wait_for_timeout(30)
                page.wait_for_timeout(800)
                page.set_viewport_size({'width':650,'height':1000})
                hold_click(ids[0]);command('queued-slot');page.wait_for_timeout(800)
                page.evaluate('inputCheck.release()');page.wait_for_timeout(700)
                assert page.evaluate('inputCheck.posts')==1,'Changed order context must not submit the old click'
                assert page.evaluate('mapPreview.state().selected')==status()['selected'],'Rejected local selection must return to Counselor selection'
                assert page.locator('#live-status').is_visible(),'Rejected input must be visible in the narrow embedded map'
                page.set_viewport_size({'width':1440,'height':1000})
                command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
            page.evaluate('id=>mapPreview.select(id)',ids[1])
            page.wait_for_timeout(650);assert status()['selected']==ids[0], '3D must not mutate Counselor selection'
            command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
            page.evaluate("()=>document.querySelector('#layer-ranges').click()")
            until({'kind':'rings','value':5})
            # Unchanged status polling must not rebuild or render the map.
            idle=page.evaluate('''()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(()=>{
              const count=mapPreview.state().renderCount;setTimeout(()=>resolve({before:count,after:mapPreview.state().renderCount}),1300);
            })))''');assert idle['before']==idle['after'],idle
            stable=status()['mapVersion'];command('orders');page.wait_for_timeout(800)
            assert status()['mapVersion']==stable,'Order-entry redraw bursts must not rebuild a report-only map'
            command('refresh');ready();until({'kind':'count','value':len(scene_a['tiles'])})
            command('b');b=ready()
            with urlopen(origin+'live/scene/'+str(b['mapVersion'])) as response: scene_b=json.load(response)
            command('verify')
            until({'kind':'count','value':len(scene_b['tiles'])})
            assert page.evaluate('mapPreview.state().selected') is None, 'Old-world Local identity cannot carry selection'
            assert b['mapVersion']>a['mapVersion']
            # Hold an old-report response while the model moves to another World.
            command('none');until({'kind':'count','value':0})
            held=[]
            def hold(route): held.append(route)
            page.route('**/live/scene/*',hold)
            command('a');old=ready()
            deadline=time.monotonic()+5
            while not held and time.monotonic()<deadline: page.wait_for_timeout(30)
            assert held,'Scene request not intercepted'
            command('b');ready()
            page.unroute('**/live/scene/*',hold)
            held[0].fulfill(status=200,content_type='application/json',body=json.dumps(scene_a))
            until({'kind':'count','value':len(scene_b['tiles'])})
            command('failure')
            deadline=time.monotonic()+5
            while status()['phase']!='unavailable' and time.monotonic()<deadline:time.sleep(.03)
            assert status()['phase']=='unavailable';until({'kind':'count','value':0})
            # Full coordinate extent, separately identified as synthetic, exercises the EDT capture bound.
            command('large');large=ready()
            assert large['phase']=='ready'
            command('a');ready();until({'kind':'count','value':len(scene_a['tiles'])})
            command('select '+ids[0]);until({'kind':'selected','value':ids[0]})
            page.screenshot(path=str(work/'live-companion.png'))
            assert not errors,errors
            assert not external
            process.stdin.write('exit\n');process.stdin.flush();process.wait(timeout=10)
            until({'kind':'count','value':0})
            browser.close()
        assert process.returncode==0
        stderr=process.stderr.read();assert 'Exception' not in stderr,'Java callback failure'
        after=hashes()
        (work/'input-audit.json').write_text(json.dumps([{'file':p.name,'unchanged':a==b} for p,a,b in zip(watched,before,after)],indent=2))
        assert after==before,'Source results or user settings changed'
        result=dict(passed=True,policyChecks=len(policy),interactive=args.interactive,fixtureHexes=[len(scene_a['tiles']),len(scene_b['tiles'])],
            idleRendering=False,externalRequests=0,maxEdtCaptureMillis=max(t['captureMillis'] for t in timings),sourceAndSettingsUnchanged=True)
        (work/'result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result))
    finally:
        (work/'capture-timings.json').write_text(json.dumps(timings))
        if process.poll() is None:
            process.kill();process.wait(timeout=10)
        process.stdin.close();process.stdout.close();process.stderr.close()


if __name__=='__main__': main()
