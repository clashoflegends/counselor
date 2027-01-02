"""Development preview only. Serves an explicit allowlist on IPv4 loopback."""
import argparse
import hashlib
import json
import os
import queue
import re
import subprocess
import sys
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer as HttpServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ROUTES = {
    '/': ('index.html', 'text/html; charset=utf-8'),
    '/index.html': ('index.html', 'text/html; charset=utf-8'),
    '/viewer.js': ('viewer.js', 'text/javascript; charset=utf-8'),
    '/scene.js': ('scene.js', 'text/javascript; charset=utf-8'),
    '/topology.js': ('topology.js', 'text/javascript; charset=utf-8'),
    '/artwork.js': ('artwork.js', 'text/javascript; charset=utf-8'),
    '/tactical.js': ('tactical.js', 'text/javascript; charset=utf-8'),
    '/planning.js': ('planning.js', 'text/javascript; charset=utf-8'),
    '/live.js': ('live.js', 'text/javascript; charset=utf-8'),
    '/interactions.js': ('interactions.js', 'text/javascript; charset=utf-8'),
    '/appearance.js': ('appearance.js', 'text/javascript; charset=utf-8'),
    '/markers.js': ('markers.js', 'text/javascript; charset=utf-8'),
    '/viewer.css': ('viewer.css', 'text/css; charset=utf-8'),
    '/favicon.svg': ('favicon.svg', 'image/svg+xml'),
    '/vendor/three.module.js': ('vendor/three.module.js', 'text/javascript; charset=utf-8'),
    '/vendor/three.core.js': ('vendor/three.core.js', 'text/javascript; charset=utf-8'),
    '/vendor/OrbitControls.js': ('vendor/OrbitControls.js', 'text/javascript; charset=utf-8'),
    '/local/scene.json': ('local/scene.json', 'application/json; charset=utf-8'),
}


class RangeFailure(Exception):
    def __init__(self, status):
        self.status = status


class RangeService:
    """One bounded geometry-only child per server. No World, EGF or orders enter its protocol."""
    def __init__(self):
        self.slot = threading.BoundedSemaphore(1)
        self.closed = threading.Event()
        self.lifecycle = threading.RLock()
        self.process = None
        self.key = None
        self.lines = None
        self.work = ROOT / 'local' / ('range-work-' + uuid.uuid4().hex)

    def stop(self):
        with self.lifecycle:
            process, self.process = self.process, None
            if process is None:
                return
            try:
                if process.stdin:
                    process.stdin.close()
                try:
                    process.wait(timeout=1)
                except subprocess.TimeoutExpired:
                    process.terminate()
                    try:
                        process.wait(timeout=1)
                    except subprocess.TimeoutExpired:
                        process.kill()
                        process.wait(timeout=2)
            finally:
                if process.stdout:
                    process.stdout.close()


    def close(self):
        self.closed.set()
        self.stop()

    def ranges(self, snapshot, expected, origin):
        started = time.monotonic()
        if self.closed.is_set() or not self.slot.acquire(blocking=False):
            raise RangeFailure(503)
        try:
            if self.closed.is_set() or not snapshot.resolve().is_relative_to(ROOT) or snapshot.stat().st_size > 12_000_000:
                raise RangeFailure(503)
            source = json.loads(snapshot.read_text(encoding='utf-8'))
            ids = [tile['id'] for tile in source['tiles']]
            if not 1 <= len(ids) <= 9801 or len(set(ids)) != len(ids) or any(
                    not isinstance(code, str) or not re.fullmatch(r'[0-9]{4}', code)
                    or code[:2] == '00' or code[2:] == '00' for code in ids):
                raise RangeFailure(503)
            grid = ','.join(sorted(ids))
            key = hashlib.sha256(grid.encode('ascii')).hexdigest()  # Consistency key, not authentication.
            if key != expected or origin not in ids:
                raise RangeFailure(409)
            if self.process is None or key != self.key or self.process.poll() is not None:
                self.stop()
                if not (ROOT / '.classes/RangeBackend.class').is_file():
                    raise RangeFailure(503)
                with self.lifecycle:
                    if self.closed.is_set():
                        raise RangeFailure(503)
                    self.work.mkdir(parents=True, exist_ok=True)
                    client = ROOT.parent.parent
                    classpath = os.pathsep.join([str(ROOT / '.classes'), str(client / 'build/classes'), str(client / 'dist/lib/*')])
                    self.process = subprocess.Popen(['java', '-cp', classpath, 'RangeBackend'], cwd=self.work,
                        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True,
                        encoding='ascii', bufsize=1, creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
                    self.key = key
                    self.lines = queue.Queue(maxsize=4)
                    process, lines = self.process, self.lines

                def read():
                    try:
                        while True:
                            value = process.stdout.readline(1_000_001)
                            if not value or len(value) > 1_000_000:
                                break
                            lines.put_nowait(value)
                    except (OSError, ValueError, queue.Full):
                        pass
                    finally:
                        try:
                            lines.put_nowait(None)
                        except queue.Full:
                            pass

                threading.Thread(target=read, daemon=True).start()
                process.stdin.write(grid + '\n')
                process.stdin.flush()
                if self.lines.get(timeout=max(.01, 8 - (time.monotonic() - started))) != 'READY\n':
                    raise RangeFailure(503)
            self.process.stdin.write(origin + '\n')
            self.process.stdin.flush()
            line = self.lines.get(timeout=max(.01, 8 - (time.monotonic() - started)))
            if not line or not line.startswith('{') or time.monotonic() - started > 8:
                raise RangeFailure(503)
            return line.encode('ascii')
        except RangeFailure as failure:
            if failure.status == 503:
                self.stop()
            raise
        except (OSError, ValueError, KeyError, TypeError, AttributeError, queue.Empty, subprocess.SubprocessError):
            self.stop()
            raise RangeFailure(503) from None
        finally:
            self.slot.release()


class ThreadingHTTPServer(HttpServer):
    daemon_threads = True

    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self.range_service = RangeService()

    def server_close(self):
        self.range_service.close()
        super().server_close()

    def shutdown(self):
        try:
            super().shutdown()
        finally:
            self.range_service.close()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass  # Do not log URLs or private file names.

    def end_headers(self):
        self.send_header('Cache-Control', 'no-store')
        self.send_header('X-Content-Type-Options', 'nosniff')
        self.send_header('Permissions-Policy', 'camera=(), microphone=(), geolocation=(), display-capture=(), usb=(), serial=(), hid=(), payment=()')
        self.send_header('Content-Security-Policy', "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'")
        super().end_headers()

    def do_GET(self):
        port = self.server.server_address[1]
        if self.headers.get('Host') not in (f'127.0.0.1:{port}', f'localhost:{port}'):
            self.send_error(403)
            return
        origin = self.headers.get('Origin')
        if origin is not None and origin not in (f'http://127.0.0.1:{port}', f'http://localhost:{port}'):
            self.send_error(403)
            return
        if self.headers.get('Sec-Fetch-Site') not in (None, 'none', 'same-origin'):
            self.send_error(403)
            return
        match = re.fullmatch(r'/ranges/([0-9a-f]{64})/([0-9]{4})', self.path)
        if match:
            try:
                data = self.server.range_service.ranges(ROOT / ROUTES['/local/scene.json'][0], *match.groups())
            except RangeFailure as failure:
                self.send_error(failure.status)
                return
            self.send_response(200)
            self.send_header('Content-Type', 'application/json; charset=utf-8')
            self.send_header('Content-Length', str(len(data)))
            self.end_headers()
            try:
                self.wfile.write(data)
            except (BrokenPipeError, ConnectionResetError):
                pass
            return
        route = ROUTES.get(self.path)
        if route is None:
            self.send_error(404)
            return
        target = ROOT / route[0]
        # Also reject symlinks/junctions escaping the prototype directory.
        if not target.resolve().is_relative_to(ROOT) or not target.is_file():
            self.send_error(404)
            return
        data = target.read_bytes()
        self.send_response(200)
        self.send_header('Content-Type', route[1])
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        self.send_error(405)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--port', type=int, default=8765)
    parser.add_argument('--scene', choices=['current', '925', 'historical'], default='current')
    parser.add_argument('--stop-on-stdin', action='store_true')
    args = parser.parse_args()
    if args.scene != 'current':
        filename = 'scene-925.json' if args.scene == '925' else 'historical.json'
        ROUTES['/local/scene.json'] = ('local/' + filename, 'application/json; charset=utf-8')
    with ThreadingHTTPServer(('127.0.0.1', args.port), Handler) as server:
        if args.stop_on_stdin:
            def parent_input():
                sys.stdin.buffer.read()
                server.shutdown()
            threading.Thread(target=parent_input, daemon=True).start()
        print(f'Preview: http://127.0.0.1:{server.server_address[1]}/ (Ctrl+C to stop)', flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
