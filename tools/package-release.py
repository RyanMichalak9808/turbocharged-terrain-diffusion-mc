#!/usr/bin/env python3
"""Builds a release: one cpu, one cuda and one windows jar, each for every supported Minecraft version.

Usage: tools/package-release.py [--no-build]

The mod version comes from gradle.properties. Each variant is built once per Minecraft version and merged into one jar
(tools/merge_versions.py). This fills releases/<mod version>/26.2-26.3/ with the jars (split into parts where GitHub's
100 MB limit needs it), the Windows download scripts, a join script and the checksums. Any other version at the top of
releases/ is moved to "releases/archived releases/" and the links in its download scripts are updated. The joined jars
are left in build/release/ for tools/check-merged-jar.py. releases/README.md, README.md and CHANGELOG.md are yours to
update. Needs Java 25 (JAVA_HOME).
"""
import hashlib, pathlib, re, shutil, subprocess, sys

from merge_versions import merge_jars

ROOT = pathlib.Path(__file__).resolve().parent.parent
RELEASES = ROOT / "releases"
ARCHIVE = RELEASES / "archived releases"
SUPPORTED = ["26.3", "26.2"]  # newest first
MC = f"{SUPPORTED[-1]}-{SUPPORTED[0]}"
VARIANTS = {"cpu": ["-PuseCpu=true"], "cuda": ["-PuseCuda=true"], "windows": []}
PART = 99_614_720
RAW = "https://raw.githubusercontent.com/RyanMichalak9808/terrain-diffusion-mc/master/releases"

BAT = r'''@echo off
setlocal
rem Downloads (if needed) the parts of the {version} -{variant} jar for Minecraft {mc}, joins them and checks the result.
rem Double-click this file. The finished jar appears next to it.
cd /d "%~dp0"
set "JAR={jar}"
set "URL={raw}/{version}/{mc}/{variant}/{jar_url}"
set "SHA={sha}"

for %%P in ({parts}) do (
  if not exist "%JAR%.%%P" (
    echo Downloading %JAR%.%%P ...
    curl -L --fail -o "%JAR%.%%P" "%URL%.%%P" || goto :fail
  )
)

echo Joining parts...
copy /b /y {join} "%JAR%" >nul || goto :fail

echo Checking file...
certutil -hashfile "%JAR%" SHA256 | findstr /i "%SHA%" >nul || (
  echo ERROR: the joined jar is corrupted. Delete the .part files and run this again.
  goto :fail
)

echo.
echo Done! Copy "%JAR%" into your Minecraft mods folder.
echo (You can delete the .part files now.)
pause
exit /b 0

:fail
echo Something went wrong.
pause
exit /b 1
'''

JOIN = '''#!/bin/sh
# Joins the {version} jar parts for Minecraft {mc} in cuda/ and cpu/ (Linux/macOS) and checks them against SHA256SUMS-{version}.txt.
cd "$(dirname "$0")" || exit 1
for v in cuda cpu; do
  J="terrain-diffusion-mc-{version}-$v+{mc}.jar"
  ls "$v/$J".part* >/dev/null 2>&1 || continue
  cat "$v/$J".part* > "$J" && echo "joined $J"
done
sha256sum -c --ignore-missing SHA256SUMS-{version}.txt
'''


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def build_variant(version, variant, flags, build):
    """One jar for all supported Minecraft versions."""
    jars = []
    for mc in SUPPORTED:
        if build:
            subprocess.run([str(ROOT / "gradlew"), "build", "-q", f"-Pmc={mc}", *flags], cwd=ROOT, check=True)
        libs = ROOT / ("build/libs" if mc == "26.3" else f"build/mc{mc}/libs")
        jars.append(libs / f"terrain-diffusion-mc-{version}-{variant}+{mc}.jar")
    merged = ROOT / "build/release" / f"terrain-diffusion-mc-{version}-{variant}+{MC}.jar"
    merged.parent.mkdir(parents=True, exist_ok=True)
    merge_jars(merged, jars)
    return merged


def package(version, build):
    folder = RELEASES / version / MC
    if folder.exists():
        shutil.rmtree(folder)
    folder.mkdir(parents=True)
    sums = []
    for variant, flags in VARIANTS.items():
        jar = build_variant(version, variant, flags, build)
        name, data = jar.name, jar.read_bytes()
        digest = sha256(data)
        sums.append(f"{digest}  {name}\n")
        if len(data) <= PART:
            (folder / name).write_bytes(data)
            continue
        target = folder / variant
        target.mkdir()
        parts = [f"part{i}" for i in range((len(data) + PART - 1) // PART)]
        for i, part in enumerate(parts):
            (target / f"{name}.{part}").write_bytes(data[i * PART:(i + 1) * PART])
        joined = b"".join((target / f"{name}.{part}").read_bytes() for part in parts)
        (target / f"get-{version}-{variant}-jar.bat").write_text(BAT.format(
            version=version, variant=variant, mc=MC, jar=name, jar_url=name.replace("+", "%%2B"), raw=RAW, sha=sha256(joined),
            parts=" ".join(parts), join="+".join(f'"%JAR%.{p}"' for p in parts)))
        print(f"{name}: {len(data) / 1e6:.0f} MB in {len(parts)} parts", flush=True)
    (folder / f"SHA256SUMS-{version}.txt").write_text("".join(sums))
    join = folder / f"join-{version}-jars.sh"
    join.write_text(JOIN.format(version=version, mc=MC))
    join.chmod(0o755)
    print(f"releases/{version}/{MC}: {len(sums)} jars", flush=True)


def archive(current):
    for old in sorted(RELEASES.iterdir()):
        if not old.is_dir() or old.name in (current, ARCHIVE.name):
            continue
        target = ARCHIVE / old.name
        if target.exists():
            sys.exit(f"{target} already exists")
        shutil.move(old, target)
        for bat in target.rglob("*.bat"):
            text = bat.read_text()
            bat.write_text(text.replace(f"/releases/{old.name}/", f"/releases/archived%%20releases/{old.name}/"))
        print(f"archived {old.name}")


def main():
    if set(sys.argv[1:]) - {"--no-build"}:
        sys.exit(__doc__)
    version = re.search(r"^mod_version=(.+)$", (ROOT / "gradle.properties").read_text(), re.M).group(1).strip()
    package(version, "--no-build" not in sys.argv)
    archive(version)


if __name__ == "__main__":
    main()
