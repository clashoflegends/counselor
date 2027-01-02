"""Small background regressions for the optional bundle's exact-inventory boundary."""
import hashlib
from pathlib import Path
import tempfile
import unittest
from pack_optional import inventory
from runtime_bundle import descriptor,write_runtime,NAME,API,ENGINE


class PackagingTest(unittest.TestCase):
    def test_runtime_zip_contains_only_declared_payload_and_manifest(self):
        with tempfile.TemporaryDirectory() as work:
            root=Path(work);payload=root/'helper';payload.write_bytes(b'compiled-runtime')
            entries={'extension/EmbeddedCounselor.class':(payload,0o644),'notices/LICENSE':(b'license',0o644)}
            manifest=descriptor(entries,'windows-amd64');output=root/'runtime.zip';result=write_runtime(entries,manifest,output)
            self.assertEqual(hashlib.sha256(manifest).hexdigest(),result['runtimeId'])
            with __import__('zipfile').ZipFile(output) as archive:
                self.assertEqual(set(entries)|{NAME},set(archive.namelist()));self.assertEqual(manifest,archive.read(NAME))
            java=(Path(__file__).resolve().parent.parent.parent/'src/control/services/map3d/Map3DRuntimeManifest.java').read_text()
            self.assertIn('API="'+API+'"',java);self.assertIn('ENGINE="'+ENGINE+'"',java)
            desktop=Path(__file__).resolve().parent/'desktop'
            for name in ['WINDOWS_RUNTIME.json','MACOS_RUNTIME.json']:
                self.assertEqual(ENGINE,__import__('json').loads((desktop/name).read_text())['build'])
            self.assertIn('BUILD="'+ENGINE+'"',(desktop/'src/main/java/map3d/desktop/NativePlatform.java').read_text())

    def test_inventory_rejects_extra_private_files(self):
        with tempfile.TemporaryDirectory() as work:
            root=Path(work);(root/'approved.dll').write_bytes(b'prepared-runtime')
            entry={'file':'approved.dll','bytes':16,'sha256':hashlib.sha256(b'prepared-runtime').hexdigest()}
            self.assertEqual([root/'approved.dll'],inventory(root,[entry]))
            (root/'profile.json').write_text('CANARY_PRIVATE')
            with self.assertRaises(ValueError):inventory(root,[entry])

    def test_inventory_rejects_binary_changes_and_missing_files(self):
        with tempfile.TemporaryDirectory() as work:
            root=Path(work);entry={'file':'approved.dll','bytes':4,'sha256':hashlib.sha256(b'good').hexdigest()}
            with self.assertRaises(ValueError):inventory(root,[entry])
            (root/'approved.dll').write_bytes(b'evil')
            with self.assertRaises(ValueError):inventory(root,[entry])


if __name__=='__main__':unittest.main()
