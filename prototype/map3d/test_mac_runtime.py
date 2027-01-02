"""Mac packaging/policy regressions runnable without loading a Mac native library."""
import io
import importlib.util
import json
from pathlib import Path
import sys
import tarfile
import tempfile
import unittest
import zipfile
from unittest.mock import patch

ROOT=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'desktop'))
import mac_runtime as native
import pack_mac


class MacRuntimeTest(unittest.TestCase):
    def test_packager_excludes_similarly_named_test_helpers(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary)
            for name in ['HostPolicy.class','HostPolicy$1.class','HostPolicyCheck.class']:(root/name).write_bytes(b'class')
            self.assertEqual({'HostPolicy.class','HostPolicy$1.class'},{p.name for p in pack_mac.compiled_classes(root,'HostPolicy')})
    def test_staged_extraction_preserves_bytes_and_refuses_to_overwrite_a_changed_tree(self):
        import hashlib
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);jar=root/'fixture.jar';payload=io.BytesIO()
            with tarfile.open(fileobj=payload,mode='w:gz') as archive:
                item=tarfile.TarInfo('Framework');item.type=tarfile.DIRTYPE;item.mode=0o777;archive.addfile(item)
                for name,data in [('Framework/helper',b'unchanged signed bytes'),('build_meta.json',json.dumps({'platform':'macosx-arm64','release_tag':native.BUILD}).encode())]:
                    item=tarfile.TarInfo(name);item.mode=0o777;item.size=len(data);archive.addfile(item,io.BytesIO(data))
            with zipfile.ZipFile(jar,'w') as archive:archive.writestr('native.tar.gz',payload.getvalue())
            entries=native.archive_inventory(jar,'macosx-arm64')
            pin={'entries':entries,'artifact':{'file':jar.name,'bytes':jar.stat().st_size,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest()}}
            verify=native.verify_tree
            # Windows does not expose POSIX executable modes. Hashes/types still undergo real validation.
            with patch.object(native,'pins',return_value=pin),patch.object(native,'verify_tree',side_effect=lambda r,e:verify(r,e,check_modes=False)):
                target=root/'prepared';native.prepare(jar,target,'macosx-arm64')
                self.assertEqual(b'unchanged signed bytes',(target/'Framework/helper').read_bytes())
                native.prepare(jar,target,'macosx-arm64')
                (target/'Framework/helper').write_bytes(b'changed')
                with self.assertRaises(ValueError):native.prepare(jar,target,'macosx-arm64')
                self.assertEqual(b'changed',(target/'Framework/helper').read_bytes())

    def test_private_files_inside_client_jars_are_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            jar=Path(temporary)/'runtime.jar'
            with zipfile.ZipFile(jar,'w') as archive:archive.writestr('reports/game.rr.egf',b'private')
            with self.assertRaises(ValueError):pack_mac.verify_jar(jar)
    def test_reject_traversal_links_devices_duplicate_and_file_parents(self):
        for name,kind,target in [('x/../outside',tarfile.REGTYPE,''),('/outside',tarfile.REGTYPE,''),('x\\outside',tarfile.REGTYPE,''),
            ('link',tarfile.SYMTYPE,'../../outside'),('hard',tarfile.LNKTYPE,'/outside'),('pipe',tarfile.FIFOTYPE,''),('device',tarfile.CHRTYPE,'')]:
            with self.subTest(name=name):
                item=tarfile.TarInfo(name);item.type=kind;item.linkname=target
                with self.assertRaises(ValueError):native.members(type('Archive',(),{'getmembers':lambda self:[item]})())
        item=tarfile.TarInfo('same')
        with self.assertRaises(ValueError):native.members(type('Archive',(),{'getmembers':lambda self:[item,item]})())
        child=tarfile.TarInfo('same/child')
        with self.assertRaises(ValueError):native.members(type('Archive',(),{'getmembers':lambda self:[item,child]})())

    def test_pins_match_architectures_and_modes_keep_exec_without_shared_write(self):
        for platform in ['macosx-amd64','macosx-arm64']:
            values=native.pins(platform)
            self.assertIn(platform,values['artifact']['file']);self.assertEqual(503,len(values['entries']))
            self.assertEqual(259,sum(e['type']=='file' for e in values['entries']))
            for item in values['entries']:
                self.assertEqual(item['mode']&0o111,native.prepared_mode(item)&0o111)
                self.assertEqual(0,native.prepared_mode(item)&0o022)
        with self.assertRaises(ValueError):native.pins('windows-amd64')

    def test_native_tree_and_dependencies_fail_closed(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);file=root/'helper';file.write_bytes(b'helper')
            entries=[{'file':'helper','type':'file','mode':0o755,'bytes':6,'sha256':__import__('hashlib').sha256(b'helper').hexdigest()}]
            native.verify_tree(root,entries,check_modes=False)
            file.write_bytes(b'changed')
            with self.assertRaises(ValueError):native.verify_tree(root,entries,check_modes=False)
            with self.assertRaises(ValueError):native.verify_libraries(root,'macosx-arm64')
            (root/'extra').write_bytes(b'extra')
            with self.assertRaises(ValueError):native.verify_tree(root,entries,check_modes=False)

    def test_tar_preserves_executable_launchers_and_has_verified_manifest(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);file=root/'helper';file.write_bytes(b'native')
            output=root/'evaluation.tar.gz'
            pack_mac.write_bundle({'assets/helper':(file,0o755)}, {'Launch.command':(b'#!/bin/bash\nexit 0\n',0o755)},output)
            with tarfile.open(output) as archive:
                self.assertEqual(0o755,archive.getmember('assets').mode)
                self.assertEqual(0o755,archive.getmember('assets/helper').mode)
                manifest=json.load(archive.extractfile('SHA256.json'))
                self.assertEqual(0o755,manifest['Launch.command']['mode'])
            with self.assertRaises(ValueError):pack_mac.write_bundle({'properties.config':(file,0o600)},{},output)
            with self.assertRaises(ValueError):pack_mac.write_bundle({'/outside':(file,0o600)},{},output)

    def test_setup_and_runtime_do_not_bypass_platform_security(self):
        setup=(ROOT/'desktop/Setup-Mac.sh').read_text();engine=(ROOT/'desktop/src/main/java/map3d/desktop/EmbeddedEngine.java').read_text()
        self.assertNotIn('NativeRuntimeSetup',setup);self.assertIn('setSkipInstallation(true)',engine)
        for text in [setup,(ROOT/'desktop/mac-common.sh').read_text()]:
            self.assertNotIn('xattr -',text);self.assertNotIn('codesign --',text);self.assertNotIn('spctl --',text)


if __name__=='__main__':unittest.main()
