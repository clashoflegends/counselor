"""Publish the complete installer set, or four verified files on a Mac runner outage."""
import json
import os
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile


def api(path):
    return json.loads(subprocess.check_output(["gh", "api", path]))


def mac_unavailable(jobs, annotations):
    builds = [job for job in jobs if job["name"].startswith("build (")]
    if len(builds) != 3:
        return False
    by_os = {job["labels"][0]: job for job in builds if len(job["labels"]) == 1}
    if set(by_os) != {"windows-latest", "ubuntu-latest", "macos-latest"}:
        return False
    if any(by_os[os_name]["conclusion"] != "success" for os_name in ("windows-latest", "ubuntu-latest")):
        return False
    mac = by_os["macos-latest"]
    if (mac["conclusion"] not in ("cancelled", "failure") or mac["runner_id"] != 0
            or mac["runner_name"] or mac["steps"] != []):
        return False
    # A cancellation, timeout or packaging error alone is never grounds to drop the DMG.
    return any(a["annotation_level"] == "failure"
               and a["message"].startswith("The job was not acquired by Runner of type hosted")
               for a in annotations(mac["id"]))


def confirmed_outage():
    repo = "repos/" + os.environ["GITHUB_REPOSITORY"]
    run = os.environ["GITHUB_RUN_ID"]
    attempt = os.environ["GITHUB_RUN_ATTEMPT"]
    jobs = api(f"{repo}/actions/runs/{run}/attempts/{attempt}/jobs")["jobs"]
    return mac_unavailable(jobs, lambda job: api(f"{repo}/check-runs/{job}/annotations"))


def release_args(folder, tag, result, outage=confirmed_outage):
    if not re.fullmatch(r"v2\.1\.\d+", tag):
        raise ValueError("Unexpected release tag")
    version = tag[1:]
    title = (folder / "counselor_version.txt").read_text().strip()
    if title != "2." + tag.split(".")[-1]:
        raise ValueError("Tag and Counselor build disagree")
    portable = f"Counselor-portable-{version}.zip"
    dmg = f"Counselor-{version}-apple-silicon.dmg"
    files = [f"Counselor-{version}.msi", f"counselor_{version}_amd64.deb",
             portable, f"Counselor-windows-portable-{version}.zip"]
    args = ["gh", "release", "create", tag, "--verify-tag", "--title", f"Counselor {title}"]
    if result == "success":
        files.append(dmg)
    elif result in ("failure", "cancelled") and not (folder / dmg).exists() and outage():
        with ZipFile(folder / portable) as bundle:
            if bundle.testzip() or any(bundle.getinfo(name).file_size == 0 for name in
                    ("Counselor/Counselor.command", "Counselor/run.sh", "Counselor/dist/PbmCounselor.jar")):
                raise ValueError("Invalid Mac portable package")
        args += ["--notes", f"**Mac users** can use the portable ZIP. GitHub could not provide a macOS runner for this release. "
                 f"Install Temurin Java 21, download `{portable}`, unzip it and open `Counselor.command`."]
    else:
        raise ValueError("Build failed without a confirmed macOS runner outage")
    for name in files:
        path = folder / name
        if not path.is_file() or not path.stat().st_size:
            raise ValueError(f"Missing or empty installer {name}")
        args.append(str(path))
    return args


if __name__ == "__main__":
    command = release_args(Path("installers"), os.environ["GITHUB_REF_NAME"], os.environ["BUILD_RESULT"])
    if "--notes" in command:
        print("::warning::No macOS runner available. Publishing the portable ZIP for Mac users.")
    subprocess.run(command + ["--repo", os.environ["GITHUB_REPOSITORY"]], check=True)
