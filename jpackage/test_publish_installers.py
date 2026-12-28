from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from publish_installers import mac_unavailable, release_args


class PublicationTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        (self.folder / "counselor_version.txt").write_text("2.963\n")
        self.dmg = self.folder / "Counselor-2.1.963-apple-silicon.dmg"
        self.portable = self.folder / "Counselor-portable-2.1.963.zip"
        for name in ("Counselor-2.1.963.msi", "counselor_2.1.963_amd64.deb",
                     "Counselor-windows-portable-2.1.963.zip"):
            (self.folder / name).write_bytes(b"test")
        with ZipFile(self.portable, "w") as z:
            for path in ("Counselor.command", "run.sh", "dist/PbmCounselor.jar"):
                z.writestr("Counselor/" + path, b"test")
        self.mac = dict(id=2, name="build (macos-latest, dmg, icns)", labels=["macos-latest"],
                        conclusion="cancelled", runner_id=0, runner_name="", steps=[])
        self.jobs = [dict(name=f"build ({os})", labels=[os], conclusion="success")
                     for os in ("windows-latest", "ubuntu-latest")] + [self.mac]

    def outage(self):
        def annotations(job):
            self.assertEqual(2, job)
            return [dict(annotation_level="failure",
                         message="The job was not acquired by Runner of type hosted even after multiple attempts")]
        return mac_unavailable(self.jobs, annotations)

    def args(self, result):
        return release_args(self.folder, "v2.1.963", result, self.outage)

    def test_normal_release_requires_five(self):
        with self.assertRaises(ValueError):
            self.args("success")
        self.dmg.write_bytes(b"dmg")
        cmd = self.args("success")
        self.assertIn(str(self.dmg), cmd)
        self.assertNotIn("--notes", cmd)
        self.assertEqual(5, sum(Path(a).parent == self.folder for a in cmd))

    def test_unassigned_mac_only(self):
        cmd = self.args("failure")
        self.assertEqual(4, sum(Path(a).parent == self.folder for a in cmd))
        self.assertIn(self.portable.name, cmd[cmd.index("--notes") + 1])
        self.assertIn(str(self.portable), cmd)
        self.assertNotIn(str(self.dmg), cmd)
        self.assertFalse(mac_unavailable(self.jobs, lambda _: []))
        for key, value in (("runner_id", 123), ("runner_name", "hosted"), ("steps", [{}]),
                           ("conclusion", "skipped")):
            old = self.mac[key]
            self.mac[key] = value
            with self.assertRaises(ValueError):
                self.args("failure")
            self.mac[key] = old

    def test_other_failures_block(self):
        for job in self.jobs[:2]:
            job["conclusion"] = "failure"
            with self.assertRaises(ValueError):
                self.args("failure")
            job["conclusion"] = "success"
        with self.assertRaises(ValueError):
            release_args(self.folder, "v2.1.964", "failure", self.outage)
        (self.folder / "Counselor-2.1.963.msi").write_bytes(b"")
        with self.assertRaises(ValueError):
            self.args("failure")

    def test_no_fallback_without_mac_launcher(self):
        with ZipFile(self.portable, "w") as z:
            z.writestr("unrelated", b"file")
        with self.assertRaises(KeyError):
            self.args("failure")
