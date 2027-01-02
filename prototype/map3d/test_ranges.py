"""Background range protocol, request boundary and owned-process lifecycle checks."""
import hashlib
import http.client
import json
from pathlib import Path
import queue
import subprocess
import tempfile
import threading
import unittest
from unittest.mock import patch
import serve

ROOT = Path(__file__).resolve().parent


class RangeTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=ROOT / 'local', prefix='range-test-')
        self.snapshot = Path(self.temp.name) / 'scene.json'
        self.ids = [f'{x:02}{y:02}' for x in range(8, 22) for y in range(8, 22) if (x, y) != (12, 12)]
        self.snapshot.write_text(json.dumps({'tiles': [{'id': code} for code in self.ids]}))
        self.key = hashlib.sha256(','.join(sorted(self.ids)).encode()).hexdigest()
        self.service = serve.RangeService()

    def tearDown(self):
        self.service.close()
        self.temp.cleanup()

    def test_existing_geometry_both_parities_holes_colors_corners_and_cache(self):
        for origin in ['1514', '1515']:
            value = self.service.ranges(self.snapshot, self.key, origin)
            result = json.loads(value)
            self.assertEqual(origin, result['origin'])
            self.assertEqual([8, 12, 16, 20, 24], [r['distance'] for r in result['rings']])
            self.assertEqual(['#50e66e', '#ffffff', '#ffc341', '#46dcff', '#c896ff'], [r['color'] for r in result['rings']])
            self.assertEqual(2, len(result['rings'][-1]['loops']), 'map hole stays a separate closed contour')
            for ring in result['rings']:
                for loop in ring['loops']:
                    self.assertGreaterEqual(len(loop), 3)
                    self.assertTrue(all(len(point) == 2 for point in loop))
                for corner in ring['corners']:
                    self.assertIn(corner['id'], self.ids)
                    col, row = int(corner['id'][:2])-1, int(corner['id'][2:])-1
                    self.assertEqual(col*2+row % 2, corner['x'])
                    self.assertEqual(row*1.5, corner['z'])
            self.assertEqual(value, self.service.ranges(self.snapshot, self.key, origin))
        process = self.service.process
        self.service.close()
        self.assertIsNotNone(process.poll())

    def test_disjoint_islands_and_restart_after_child_failure(self):
        self.ids = ['0101', '0201', '0501', '9999']
        self.snapshot.write_text(json.dumps({'tiles': [{'id': code} for code in self.ids]}))
        self.key = hashlib.sha256(','.join(self.ids).encode()).hexdigest()
        value = json.loads(self.service.ranges(self.snapshot, self.key, '0101'))
        # The distant island is outside every radius; the nearby island stays separate.
        self.assertTrue(all(len(r['loops']) == 2 for r in value['rings']))
        old = self.service.process
        old.kill(); old.wait(timeout=5)
        self.assertEqual('0101', json.loads(self.service.ranges(self.snapshot, self.key, '0101'))['origin'])
        self.assertIsNot(old, self.service.process)

    def test_busy_stale_grid_and_queue_timeout_are_bounded_and_retryable(self):
        self.service.ranges(self.snapshot, self.key, '1514')
        self.service.slot.acquire()
        try:
            with self.assertRaises(serve.RangeFailure) as caught:
                self.service.ranges(self.snapshot, self.key, '1514')
            self.assertEqual(503, caught.exception.status)
        finally:
            self.service.slot.release()
        for key, origin in [('0'*64, '1514'), (self.key, '9999')]:
            with self.assertRaises(serve.RangeFailure) as caught:
                self.service.ranges(self.snapshot, key, origin)
            self.assertEqual(409, caught.exception.status)
        old = self.service.process
        with patch.object(self.service.lines, 'get', side_effect=queue.Empty):
            with self.assertRaises(serve.RangeFailure) as caught:
                self.service.ranges(self.snapshot, self.key, '1514')
            self.assertEqual(503, caught.exception.status)
        self.assertIsNotNone(old.poll())
        self.assertEqual('1514', json.loads(self.service.ranges(self.snapshot, self.key, '1514'))['origin'])

    def test_http_origin_path_methods_and_shutdown_only_reap_child(self):
        with patch.dict(serve.ROUTES, {'/local/scene.json': (str(self.snapshot.relative_to(ROOT)), 'application/json')}):
            server = serve.ThreadingHTTPServer(('127.0.0.1', 0), serve.Handler)
            thread = threading.Thread(target=server.serve_forever, daemon=True); thread.start()
            port = server.server_address[1]
            path = f'/ranges/{self.key}/1514'
            try:
                cases = [(path, {}, 'GET', 200), (path, {'Origin': 'https://example.com'}, 'GET', 403),
                         (path, {'Sec-Fetch-Site': 'cross-site'}, 'GET', 403),
                         (path+'?file=x', {}, 'GET', 404), (path, {}, 'POST', 405),
                         ('/ranges/'+'0'*64+'/1514', {}, 'GET', 409)]
                for url, headers, method, status in cases:
                    connection = http.client.HTTPConnection('127.0.0.1', port, timeout=12)
                    connection.request(method, url, headers=headers)
                    response = connection.getresponse()
                    self.assertEqual(status, response.status)
                    self.assertIsNone(response.headers.get('Access-Control-Allow-Origin'))
                    response.read(); connection.close()
                child = server.range_service.process
                server.shutdown(); thread.join(timeout=5)
                self.assertIsNotNone(child.poll(), 'shutdown alone must reap its helper')
            finally:
                if thread.is_alive(): server.shutdown()
                server.server_close()


if __name__ == '__main__':
    unittest.main()
