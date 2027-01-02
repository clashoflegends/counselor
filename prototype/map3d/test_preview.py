"""Headless integration checks. Requires Python Playwright and a local Chromium browser."""
import argparse
import hashlib
import http.client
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
    parser.add_argument('--screenshot', type=Path, required=True)
    parser.add_argument('--scene', choices=['current', '925', 'historical'], default='current')
    args = parser.parse_args()
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    origin = f'http://127.0.0.1:{port}'
    process = subprocess.Popen([sys.executable, str(ROOT / 'serve.py'), '--port', str(port), '--scene', args.scene, '--stop-on-stdin'],
                               stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        for _ in range(100):
            try:
                with urlopen(origin, timeout=1) as response:
                    assert response.headers['Cache-Control'] == 'no-store'
                    assert response.headers.get('Access-Control-Allow-Origin') is None
                break
            except OSError:
                time.sleep(.05)
        else:
            raise AssertionError('Local server did not start')
        for path, host, method, expected in [
            ('/local/scene.json', f'127.0.0.1:{port}', 'GET', 200),
            ('/../ExportMapScene.java', f'127.0.0.1:{port}', 'GET', 404),
            ('/local/other.json', f'127.0.0.1:{port}', 'GET', 404),
            ('/properties.config', f'127.0.0.1:{port}', 'GET', 404),
            ('/', 'example.com', 'GET', 403),
            ('/', f'127.0.0.1:{port}', 'POST', 405),
        ]:
            connection = http.client.HTTPConnection('127.0.0.1', port)
            connection.request(method, path, headers={'Host': host})
            response = connection.getresponse()
            assert response.status == expected, (path, response.status)
            response.read()
            connection.close()
        errors, external = [], []
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path=args.browser, headless=True,
                args=['--use-angle=swiftshader', '--enable-unsafe-swiftshader'])
            page = browser.new_page(viewport={'width': 1440, 'height': 1000}, device_scale_factor=1)
            page.on('pageerror', lambda error: errors.append(str(error)))

            def intercept(route):
                if route.request.url.startswith(origin + '/'):
                    route.continue_()
                else:
                    external.append(route.request.url)
                    route.abort()

            page.route('**/*', intercept)
            page.goto(origin)
            page.wait_for_function("document.documentElement.dataset.ready === 'true'", timeout=60000)
            page.wait_for_timeout(500)
            original = page.evaluate('mapPreview.snapshot()')
            topology = page.evaluate((ROOT / 'test_topology.js').read_text(encoding='utf-8'))
            tactical = page.evaluate((ROOT / 'test_tactical.js').read_text(encoding='utf-8'))
            planning = page.evaluate((ROOT / 'test_planning.js').read_text(encoding='utf-8'))
            live = page.evaluate((ROOT / 'test_live_client.js').read_text(encoding='utf-8'))
            interactions = page.evaluate((ROOT / 'test_interactions.js').read_text(encoding='utf-8'))
            features = page.evaluate((ROOT / 'test_features.js').read_text(encoding='utf-8'))
            expected_tiles = len(original['tiles'])
            assert page.evaluate('mapPreview.state().tiles') == expected_tiles
            # Real report, both row parities, unknown and visible-city picking.
            candidates = [next(t for t in original['tiles'] if t['row'] % 2 == parity and t['terrain'] != '?')
                          for parity in (0, 1)]
            unknown = next((t for t in original['tiles'] if t['terrain'] == '?'), None)
            if unknown:
                candidates.append(unknown)
            candidates.append(next(t for t in original['tiles'] if t['visible'] and t['settlement']))
            for tile in candidates:
                page.evaluate('(id)=>mapPreview.focus(id, 1.8)', tile['id'])
                page.wait_for_timeout(100)
                for dx, dz in [(0, 0), (-.55, 0), (.55, 0), (0, -.4), (0, .4)]:
                    point = page.evaluate('([id,x,z])=>mapPreview.screenPoint(id,x,z)', [tile['id'], dx, dz])
                    actual = page.evaluate('p=>mapPreview.pick(p.x,p.y)', point)
                    assert actual == tile['id'], (tile['id'], dx, dz, actual)
                point = page.evaluate('id=>mapPreview.screenPoint(id)', tile['id'])
                page.mouse.click(point['x'], point['y'])
                assert page.evaluate('mapPreview.state().selected') == tile['id']
                page.wait_for_function("id=>document.querySelector('.selection-outline')?.dataset.selected===id",arg=tile['id'])
                assert page.locator('.selection-outline path').count()==2
                assert page.locator('.selection-outline path').nth(1).get_attribute('stroke-width')=='3'
                assert page.evaluate("getComputedStyle(document.querySelector('.selection-outline')).pointerEvents")== 'none'
            # Genuine mouse pan and wheel zoom, followed by actual projected-hex click.
            page.mouse.move(800, 400)
            page.mouse.down()
            page.mouse.move(865, 445, steps=8)
            page.mouse.up()
            page.mouse.wheel(0, -220)
            page.wait_for_timeout(300)
            point = page.evaluate('id=>mapPreview.screenPoint(id)', candidates[-1]['id'])
            page.mouse.click(point['x'], point['y'])
            assert page.evaluate('mapPreview.state().selected') == candidates[-1]['id']
            # Invalid snapshots retain the current map; coercible terrain codes are rejected.
            rejected = page.evaluate('''() => {
              const source = mapPreview.snapshot();
              const mutations = [s=>s.tiles[0].terrain=['P'],s=>s.tiles.push({...s.tiles[0]}),
                s=>s.tiles[0].col=Infinity,s=>s.tiles[0].fort=6,s=>s.extra=true,
                s=>{s.tiles[0].terrain='?';s.tiles[0].visible=true;}];
              return mutations.every(mutate=>{const s=structuredClone(source);mutate(s);
                try{mapPreview.load(s);return false;}catch{return mapPreview.state().tiles===source.tiles.length;}});
            }''')
            assert rejected
            # Repeated rebuilds release GPU resources and do not install rendering loops.
            page.wait_for_timeout(200)
            before = page.evaluate('mapPreview.state()')
            for _ in range(3):
                page.evaluate('()=>mapPreview.load(mapPreview.snapshot())')
                page.wait_for_timeout(150)
            after = page.evaluate('mapPreview.state()')
            assert after['geometries'] == before['geometries'], (before, after)
            assert after['textures'] == before['textures'], (before, after)
            count = after['renderCount']
            page.wait_for_timeout(400)
            assert page.evaluate('mapPreview.state().renderCount') == count
            # Synthetic unknown tile and full coordinate extent; not real-report evidence.
            page.evaluate('''()=>mapPreview.load({schema:1,layout:'counselor-odd-r',tiles:[
              {id:'0101',col:0,row:0,terrain:'?',visible:false,settlement:0,fort:0},
              {id:'9999',col:98,row:98,terrain:'P',visible:true,settlement:0,fort:0}]})''')
            page.evaluate("()=>mapPreview.focus('0101',1)")
            point = page.evaluate("()=>mapPreview.screenPoint('0101')")
            assert page.evaluate('p=>mapPreview.pick(p.x,p.y)', point) == '0101'
            page.evaluate('()=>mapPreview.overview()')
            for coordinate in ['0101', '9999']:
                point = page.evaluate('id=>mapPreview.screenPoint(id)', coordinate)
                assert 0 < point['x'] < 1440 and 84 < point['y'] < 1000, point
            page.evaluate('s=>mapPreview.load(s)', original)
            # Separate synthetic contact sheet: all city/fort levels plus known terrain.
            styles = []
            terrain_types = ['P','F','H','M','L','S','D','W']
            for row in range(4):
                for col in range(8):
                    styles.append({'id': f'{col+31:02}{row+31:02}', 'col': col+30, 'row': row+30,
                                   'terrain': terrain_types[col], 'visible': True,
                                   'settlement': min(5, col) if row == 0 else 0,
                                   'fort': min(5, col) if row in (0, 1) else 0,
                                   'roads': '36' if row == 2 else '', 'rivers': '34' if row == 2 else '',
                                   'streams': '12' if row == 3 else '', 'bridges': '3' if row == 2 and col % 2 == 0 else '',
                                   'crossings': '3' if row == 2 and col % 2 else ''})
            styles[-2].update(terrain='C', settlement=3, fort=2)
            styles[-1].update(terrain='K', fort=3)
            page.evaluate('tiles=>{mapPreview.load({schema:2,layout:"counselor-odd-r",tiles});mapPreview.focus("3432",1.5);}', styles)
            page.wait_for_timeout(250)
            args.screenshot.parent.mkdir(parents=True, exist_ok=True)
            page.screenshot(path=str(args.screenshot.with_name(args.screenshot.stem+'-styles.png')))
            page.evaluate('s=>mapPreview.load(s)', original)
            page.evaluate('''()=>{const tiles=mapPreview.snapshot().tiles;
              const city=tiles.filter(t=>t.visible&&t.settlement);
              const cx=tiles.reduce((s,t)=>s+t.col,0)/tiles.length,cy=tiles.reduce((s,t)=>s+t.row,0)/tiles.length;
              const t=city.reduce((a,b)=>(b.col-cx)**2+(b.row-cy)**2<(a.col-cx)**2+(a.row-cy)**2?b:a);
              mapPreview.focus(t.id,.95);mapPreview.select(t.id);}''')
            page.wait_for_timeout(250)
            args.screenshot.parent.mkdir(parents=True, exist_ok=True)
            page.evaluate('''()=>{for(const key of ['ranges','travel','trails'])document.querySelector('#layer-'+key).click();
              const mode=document.querySelector('#development-mode');mode.value='all';mode.dispatchEvent(new Event('change'));}''')
            page.evaluate('''()=>new Promise((resolve,reject)=>{let n=0;const poll=()=>{
              if(mapPreview.state().planning.rings===5)resolve(true);else if(++n>160)reject(Error('Range screenshot timed out'));
              else setTimeout(poll,100);};poll();})''')
            page.evaluate('()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))')
            page.screenshot(path=str(args.screenshot))
            assert not external, 'Unexpected external runtime requests'
            assert not errors, errors
            browser.close()
        print(json.dumps({'passed': True, 'tiles': expected_tiles, 'picking_cases': len(candidates)*5,
                          'idle_rendering': False, 'external_requests': len(external),
                          'gpu_geometries': after['geometries'], 'draw_calls': after['drawCalls'],
                          'triangles': after['triangles'], 'screenshot_sha256':
                          hashlib.sha256(args.screenshot.read_bytes()).hexdigest(),
                          'networks': after['networks'], 'topology': topology, 'tactical': tactical, 'planning': planning, 'live': live, 'interactions':interactions,'features':features}))
    finally:
        process.stdin.close()
        try:
            process.wait(timeout=10)
        except subprocess.TimeoutExpired:
            process.terminate()
            process.wait(timeout=5)


if __name__ == '__main__':
    main()
