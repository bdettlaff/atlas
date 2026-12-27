"""Prepare the offline Android bundle shipped with Atlas (FR-009).

Exam stations never have internet, so the bundled Android template must build with an empty Gradle home. This script
runs on a machine WITH internet, Android SDK and Android Studio, and writes ``offline/android`` (tracked in git, so
nobody needs to run it to build Atlas):

* ``repo/`` - a local Maven repository with every artifact the template needs (built from an isolated Gradle cache),
* ``gradle-<version>-bin.zip.001``, ``.002`` - the Gradle distribution, checked against its published sha256 and
  split into parts under GitHub's 100 MB file limit.

Maven joins the parts, checks the sha256 (``gradle.dist.sha256`` in ``pom.xml``) and packs ``offline/android`` into
Atlas as the ``android-offline`` template. Run it only after changing the template's dependencies or Gradle version,
then update ``gradle.dist.sha256`` and commit ``offline/android``.

Usage:  py tools\\prepare_android_offline.py [--sdk C:\\AndroidStudio] [--jbr "C:\\Program Files\\Android\\Android Studio\\jbr"]
"""

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

GRADLE_VERSION = "8.13"
GRADLE_URL = f"https://services.gradle.org/distributions/gradle-{GRADLE_VERSION}-bin.zip"
TASKS = ["assembleDebug", "assembleDebugAndroidTest", "testDebugUnitTest"]
PART_SIZE = 70_000_000  # GitHub rejects files over 100 MB

ROOT = Path(__file__).resolve().parent.parent
TEMPLATE = ROOT / "src" / "main" / "resources" / "atlas-templates" / "mobilna"
OUTPUT = ROOT / "offline" / "android"


def download_gradle(target: Path) -> None:
    expected = urllib.request.urlopen(GRADLE_URL + ".sha256").read().decode().strip()
    print(f"Pobieranie {GRADLE_URL} ...")
    urllib.request.urlretrieve(GRADLE_URL, target)
    actual = hashlib.sha256(target.read_bytes()).hexdigest()
    if actual != expected:
        sys.exit(f"Niezgodna suma sha256 dystrybucji Gradle: {actual} (oczekiwano {expected})")


def prepare_project(project: Path, sdk: Path, gradle_zip: Path) -> None:
    shutil.copytree(TEMPLATE, project)
    settings = project / "settings.gradle.kts"
    # The online collection build uses the public repositories only
    settings.write_text(re.sub(r"\s*maven \{ url = uri\(\"@ATLAS_ANDROID_REPO@\"\) \}", "",
                               settings.read_text(encoding="utf-8")), encoding="utf-8")
    wrapper = project / "gradle" / "wrapper" / "gradle-wrapper.properties"
    wrapper.write_text(wrapper.read_text(encoding="utf-8").replace("@ATLAS_GRADLE_DIST@", gradle_zip.as_uri()),
                       encoding="utf-8")
    (project / "local.properties").write_text(
        "sdk.dir=" + str(sdk).replace("\\", "\\\\").replace(":", "\\:") + "\n", encoding="utf-8")
    if "@ATLAS_" in settings.read_text(encoding="utf-8") + wrapper.read_text(encoding="utf-8"):
        sys.exit("W szablonie zostały nieobsłużone znaczniki @ATLAS_")


def build(project: Path, gradle_home: Path, jbr: Path) -> None:
    env = dict(os.environ, JAVA_HOME=str(jbr), GRADLE_USER_HOME=str(gradle_home))
    gradlew = str(project / "gradlew.bat")
    try:
        subprocess.run([gradlew, *TASKS, "--console=plain"], cwd=project, env=env, check=True)
    finally:
        subprocess.run([gradlew, "--stop"], cwd=project, env=env, check=False, capture_output=True)


def convert_cache(gradle_home: Path, repo: Path) -> int:
    """Gradle cache layout files-2.1/<group>/<module>/<version>/<sha1>/<file> -> Maven layout."""
    cache = gradle_home / "caches" / "modules-2" / "files-2.1"
    count = 0
    for file in cache.rglob("*"):
        if not file.is_file():
            continue
        group, module, version = file.relative_to(cache).parts[:3]
        target = repo.joinpath(*group.split("."), module, version, file.name)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(file, target)
        count += 1
    # The cache keeps a file under its Gradle Module Metadata "name"; a repository must serve it under its "url"
    for module_file in repo.rglob("*.module"):
        meta = json.loads(module_file.read_text(encoding="utf-8"))
        for variant in meta.get("variants", []):
            for entry in variant.get("files", []):
                name, url = entry.get("name"), entry.get("url")
                if url and "/" not in url and name != url:
                    source, target = module_file.parent / name, module_file.parent / url
                    if source.exists() and not target.exists():
                        shutil.copyfile(source, target)
    return count


def split(source: Path, out_dir: Path) -> int:
    data = source.read_bytes()
    parts = 0
    for start in range(0, len(data), PART_SIZE):
        parts += 1
        (out_dir / f"{source.name}.{parts:03d}").write_bytes(data[start:start + PART_SIZE])
    return parts


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--sdk", type=Path, default=Path(r"C:\AndroidStudio"))
    parser.add_argument("--jbr", type=Path, default=Path(r"C:\Program Files\Android\Android Studio\jbr"))
    args = parser.parse_args()
    if not (args.sdk / "platforms").is_dir():
        sys.exit(f"Nie znaleziono Android SDK: {args.sdk}")
    if not (args.jbr / "bin" / "java.exe").is_file():
        sys.exit(f"Nie znaleziono JDK Android Studio: {args.jbr}")

    # AAPT2 fails under long paths, so everything runs in a short temporary folder
    work = Path(tempfile.mkdtemp(prefix="aa", dir=Path(os.environ.get("TEMP", tempfile.gettempdir()))))
    try:
        gradle_zip = work / f"gradle-{GRADLE_VERSION}-bin.zip"
        download_gradle(gradle_zip)
        prepare_project(work / "p", args.sdk, gradle_zip)
        build(work / "p", work / "gh", args.jbr)

        if OUTPUT.exists():
            shutil.rmtree(OUTPUT)
        OUTPUT.mkdir(parents=True)
        count = convert_cache(work / "gh", OUTPUT / "repo")
        parts = split(gradle_zip, OUTPUT)
        sha = hashlib.sha256(gradle_zip.read_bytes()).hexdigest()
        print(f"Gotowe: {OUTPUT} ({count} plików w repo + {parts} części {gradle_zip.name}, sha256 {sha})")
    finally:
        shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    main()
