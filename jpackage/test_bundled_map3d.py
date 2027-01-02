import importlib.util
from pathlib import Path
import tempfile
import types
import unittest
from unittest.mock import patch
import zipfile

def module(name):
    spec=importlib.util.spec_from_file_location(name,Path(__file__).parent/(name+'.py'));result=importlib.util.module_from_spec(spec);spec.loader.exec_module(result);return result
prepare=module('prepare_map3d');verify=module('verify_map3d_image')


class BundledMap3DTest(unittest.TestCase):
    def input(self,root):
        source=root/'dist';source.mkdir();(source/'lib').mkdir()
        (source/'PbmCounselor.jar').write_bytes(b'core')
        for name in prepare.CLIENT_JARS:(source/'lib'/name).write_bytes(b'dependency')
        return source

    def test_fresh_input_copies_known_core_files_and_never_arbitrary_user_files(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);source=self.input(root);(source/'properties.config').write_text('CANARY');(source/'secret.egf').write_bytes(b'CANARY')
            with patch.object(prepare,'run',return_value=types.SimpleNamespace(stdout=b'')):prepare.copy_core(source,root/'output')
            self.assertEqual({'lib','PbmCounselor.jar','teaser_whs01.png'},{p.name for p in (root/'output').iterdir()})
            self.assertEqual('CANARY',(source/'properties.config').read_text())

    def test_unexpected_core_libraries_or_existing_output_fail_closed(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);source=self.input(root);(source/'lib/unexpected.jar').write_bytes(b'no')
            with self.assertRaises(ValueError):prepare.copy_core(source,root/'output')
            with self.assertRaises(ValueError):prepare.build(source,source)

    def application(self,root,extra='',manifest_extra=''):
        root.mkdir(exist_ok=True)
        (root/'Counselor.cfg').write_text('[Application]\napp.classpath=$APPDIR/PbmCounselor.jar\n'+extra)
        manifest='Manifest-Version: 1.0\nClass-Path: '+' '.join('lib/'+name for name in sorted(prepare.CLIENT_JARS))+manifest_extra+'\n'
        with zipfile.ZipFile(root/'PbmCounselor.jar','w') as archive:archive.writestr('META-INF/MANIFEST.MF',manifest)
        return root

    def test_core_manifest_and_launcher_keep_native_jars_off_system_classpath(self):
        with tempfile.TemporaryDirectory() as temporary:
            app=self.application(Path(temporary));self.assertEqual(15,len(verify.launcher_classpath(app)))

    def test_native_wildcards_or_external_paths_in_launcher_are_rejected(self):
        for value in ['map3d/assets/local/desktop-libs/native.jar','map3d/*','../outside.jar','lib/unexpected.jar']:
            with self.subTest(value=value),tempfile.TemporaryDirectory() as temporary:
                app=self.application(Path(temporary),'app.classpath=$APPDIR/'+value+'\n')
                with self.assertRaises(ValueError):verify.launcher_classpath(app)

    def test_optional_jars_in_manifest_are_also_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            app=self.application(Path(temporary),manifest_extra=' map3d/assets/local/desktop-libs/native.jar')
            with self.assertRaises(ValueError):verify.launcher_classpath(app)
    def test_mac_associations_keep_egf_direct_or_declared_type_metadata(self):
        self.assertTrue(verify.has_egf_association({'CFBundleDocumentTypes':[{'CFBundleTypeExtensions':['egf']}]}))
        self.assertTrue(verify.has_egf_association({'CFBundleDocumentTypes':[{'LSItemContentTypes':['game.egf']}],
            'UTExportedTypeDeclarations':[{'UTTypeIdentifier':'game.egf','UTTypeTagSpecification':{'public.filename-extension':['egf']}}]}))
        self.assertFalse(verify.has_egf_association({'CFBundleDocumentTypes':[{'LSItemContentTypes':['game.egf']}]}))


if __name__=='__main__':unittest.main()
