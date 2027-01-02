"""Bounded, synthetic full-grid rendering check. No user configuration or report writes."""
import argparse
import json
from pathlib import Path
import socket
import subprocess
import sys
import time
from urllib.request import urlopen
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--browser', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    work = args.output.resolve(); work.mkdir(parents=True, exist_ok=True)
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0)); port = sock.getsockname()[1]
    origin = f'http://127.0.0.1:{port}'
    server = subprocess.Popen([sys.executable, str(ROOT/'serve.py'), '--port', str(port), '--scene', 'historical', '--stop-on-stdin'],
                              stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        for _ in range(100):
            try:
                urlopen(origin, timeout=1).close(); break
            except OSError:
                time.sleep(.05)
        else:
            raise AssertionError('Preview server unavailable')
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path=args.browser, headless=True,
                args=['--use-angle=swiftshader', '--enable-unsafe-swiftshader'])
            page = browser.new_page(viewport={'width':1440, 'height':1000}); page.set_default_timeout(60000)
            errors = []; external = []
            page.on('pageerror', lambda error: errors.append(str(error)))
            def intercept(route):
                if route.request.url.startswith(origin+'/'): route.continue_()
                else: external.append('blocked'); route.abort()
            page.route('**/*', intercept); page.goto(origin)
            page.wait_for_function('window.mapPreview?.state().tiles>0')
            result = page.evaluate('''async()=>{
              const wait=()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)));
              const {LANDMARK_KINDS}=await import('./scene.js');
              const terrain=['P','F','H','M','S','D','W','C','E','L','K'];
              const tiles=[];
              for(let col=0;col<99;col++)for(let row=0;row<99;row++){
                const n=col*99+row,id=String(col+1).padStart(2,'0')+String(row+1).padStart(2,'0');
                const city=n%17===0,unknown=n%29===0,t=unknown?'?':terrain[n%terrain.length];
                tiles.push({id,col,row,terrain:t,visible:!unknown,settlement:city&&!unknown?1+n%5:0,fort:city&&!unknown?n%6:0,
                  roads:!unknown&&n%3===0?'123456':'',rivers:!unknown&&n%7===0?'124':'',streams:!unknown&&n%11===0?'356':'',
                  bridges:!unknown&&n%7===0?'1':'',crossings:!unknown&&n%11===0?'3':'',landings:!unknown&&n%23===0?'2':'',
                  markers:unknown?[]:[...(n%19===0?[{kind:LANDMARK_KINDS[n%LANDMARK_KINDS.length],spent:n%2===0}]:[]),...(n%7===0?[{kind:'item-ground',spent:false}]:[])],
                  city:city&&!unknown?{name:'Synthetic city '+id,nation:'Synthetic nation',fill:'#6ea4cb',border:'#222222',capital:n%51===0,docks:n%3,hidden:false}:null,
                  forces:!unknown&&n%13===0?[{nation:'Synthetic nation',fill:'#6ea4cb',border:'#222222',kind:n%2?'army':'navy',count:1}]:[]});
              }
              const snapshot={schema:5,layout:'counselor-odd-r',tiles,planning:null,appearance:mapPreview.snapshot().appearance},loads=[],resources=[];
              for(let i=0;i<3;i++){
                const start=performance.now();mapPreview.load(snapshot);await wait();loads.push(performance.now()-start);
                resources.push(mapPreview.state().geometries);
              }
              const overview=mapPreview.state(),samples=[];
              for(const id of ['5050','5051','5150','5151','4950','4951']){
                const start=performance.now();mapPreview.focus(id);mapPreview.select(id);await wait();
                const point=mapPreview.screenPoint(id);if(mapPreview.pick(point.x,point.y)!==id)throw Error('Full-grid picking mismatch');
                samples.push(performance.now()-start);
              }
              const state=mapPreview.state(),canvas=document.querySelector('canvas'),gl=canvas.getContext('webgl2');
              const debug=gl.getExtension('WEBGL_debug_renderer_info');
              return {synthetic:true,tiles:tiles.length,loadMillis:loads,interactionMillis:samples,resources,
                renderer:debug?gl.getParameter(debug.UNMASKED_RENDERER_WEBGL):'unavailable',overview,state};
            }''')
            assert result['tiles'] == 9801
            assert len(set(result['resources'])) == 1, 'Geometry resources grow across reloads'
            assert result['state']['annotations']['nodes'] <= 2048
            count = page.evaluate('mapPreview.state().renderCount'); page.wait_for_timeout(700)
            assert page.evaluate('mapPreview.state().renderCount') == count, 'Idle rendering'
            page.screenshot(path=str(work/'full-grid.png'))
            assert not errors, errors
            assert not external, 'External requests'
            page.evaluate('mapPreview.clear()'); page.wait_for_timeout(100)
            assert page.evaluate('mapPreview.state().tiles') == 0
            result.update(passed=True, idleRendering=False, externalRequests=0)
            (work/'result.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
            print(json.dumps({key:result[key] for key in ['passed','tiles','loadMillis','interactionMillis','resources','renderer']}))
            browser.close()
    finally:
        server.stdin.close()
        try: server.wait(timeout=5)
        except subprocess.TimeoutExpired: server.terminate(); server.wait(timeout=5)


if __name__ == '__main__':
    main()
