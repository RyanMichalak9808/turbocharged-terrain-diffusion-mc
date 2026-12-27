#!/usr/bin/env python3
"""Boots real Fabric servers with the given mod jars, one per Minecraft version, and checks that they load and generate.

Usage: tools/check-merged-jar.py <work dir> <version>[,<version>] <jar> [<jar> ...]

A Terrain Diffusion world is used when terrain-diffusion-mc is among the jars. Every version gets its own folder in the
work dir; the AI models are downloaded once and kept in <work dir>/models. Servers run one after the other when Terrain
Diffusion is included, because each needs about 7 GB. Needs Java 25 (JAVA_HOME) and internet.
Running a server means accepting the Minecraft EULA (https://aka.ms/MinecraftEULA).
"""
import concurrent.futures, json, os, pathlib, re, shutil, subprocess, sys, time, urllib.request, zipfile

FABRIC_API = {"26.2": "0.161.2+26.2", "26.3": "0.167.0+26.3"}
BAD = re.compile(r"/ERROR\]|/FATAL\]|Exception|NoSuchMethod|NoClassDef|Mixin apply .* failed|Couldn't parse")
IGNORE = re.compile(r"exceptionally|Error loading class: ca/spottedleaf|Failed to retrieve profile")


def fetch(url, target=None):
    request = urllib.request.Request(url, headers={"User-Agent": "minecraft-server-check"})
    with urllib.request.urlopen(request, timeout=300) as response:
        data = response.read()
    return target.write_bytes(data) if target else json.loads(data)


def check(version, jars, work):
    ids = set()
    for jar in jars:
        with zipfile.ZipFile(jar) as z:
            ids.add(json.loads(z.read("fabric.mod.json"))["id"])
    ttd = "terrain-diffusion-mc" in ids
    expeditions = bool(ids & {"td_mods_bundle", "td_expeditions"})
    vast = bool(ids & {"td_mods_bundle", "td_vast_structures"})
    folder = work / f"{version}-{'ttd' if ttd else 'vanilla'}"
    if folder.exists():
        shutil.rmtree(folder)
    (folder / "mods").mkdir(parents=True)
    meta = "https://meta.fabricmc.net/v2/versions"
    loader, installer = fetch(f"{meta}/loader")[0]["version"], fetch(f"{meta}/installer")[0]["version"]
    fetch(f"{meta}/loader/{version}/{loader}/{installer}/server/jar", folder / "server.jar")
    api = FABRIC_API[version].replace("+", "%2B")
    fetch(f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/fabric-api-{api}.jar", folder / "mods/fabric-api.jar")
    for jar in jars:
        shutil.copy(jar, folder / "mods")
    if ttd:
        (work / "models").mkdir(exist_ok=True)
        (folder / "terrain-diffusion-models").symlink_to(work / "models")
    (folder / "eula.txt").write_text("eula=true\n")
    level = "level-type=terrain-diffusion-mc\\:terrain_diffusion\n" if ttd else ""
    (folder / "server.properties").write_text(f"server-port={25600 + int(version[-1]) + 10 * ttd}\nonline-mode=false\nlevel-seed=12345\n"
                                              f"pause-when-empty-seconds=-1\nmax-tick-time=-1\n{level}")
    # (command, text to wait for, seconds)
    steps = [("forceload add 0 0 48 48", "force loaded", 900), ("execute positioned 40 0 40 if loaded ~ ~ ~ run say chunk-ready", "chunk-ready", 900)]
    if ttd:
        steps += [("loot spawn 8 200 8 loot terrain-diffusion-mc:underkingdom/forge_legend", "Dropped", 60)]
    if expeditions:
        steps += [("loot spawn 8 200 8 loot td_expeditions:chests/great_hall_vault", "Dropped", 60),
                  # Its generator may refuse the spot; that it answers shows that the feature is registered and runs.
                  ("place feature td_expeditions:highland_cairn 24 220 24", "lace", 120)]
    if vast:  # the camp needs level ground
        steps += [("datapack list enabled", "td_vast_structures", 60), ("fill 8 249 8 40 249 40 grass_block", "filled", 60),
                  ("place feature td_vast_structures:explorer_camp 24 250 24", "Placed", 60)]
    java = os.path.join(os.environ.get("JAVA_HOME", "/usr"), "bin", "java")
    log_path = folder / "check.log"
    start = time.time()
    with open(log_path, "w") as log:
        server = subprocess.Popen([java, "-Xmx3500m" if ttd else "-Xmx1600m", "-jar", "server.jar", "nogui"], cwd=folder, text=True,
                                  stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT)

        def wait(text, seconds, command=None):
            seen, end, next_try = log_path.stat().st_size if command else 0, time.time() + seconds, 0
            while time.time() < end and server.poll() is None:
                if command and time.time() >= next_try:  # conditions are asked again until they hold
                    server.stdin.write(command + "\n")
                    server.stdin.flush()
                    next_try = time.time() + (3 if command.startswith("execute") else seconds)
                if text in log_path.read_bytes()[seen:].decode(errors="replace"):
                    return
                time.sleep(0.5)
            raise RuntimeError(f"'{text}' did not appear in {log_path}")

        problem = None
        try:
            wait("Done (", 1200)
            for command, answer, seconds in steps:
                wait(answer, seconds, command)
            server.stdin.write("stop\n")
            server.stdin.flush()
            server.wait(180)
        except (RuntimeError, OSError, subprocess.TimeoutExpired) as e:
            problem = str(e)
        finally:
            if server.poll() is None:
                server.kill()
    lines = log_path.read_text(errors="replace").splitlines()
    mods = [l.strip() for l in lines if re.search(r"^\s*(- |\\-- |\|-- )?.*(terrain-diffusion-mc|td_)", l) and re.search(r"-- |\t- ", l)]
    errors = [l for l in lines if BAD.search(l) and not IGNORE.search(l)]
    text = f"{time.time() - start:.0f} s" + "".join("\n    " + l for l in mods) + "".join("\n    ! " + e[:300] for e in errors[:12])
    return version, not (problem or errors), text + (f"\n    ! {problem}" if problem else "")


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    work, versions, jars = pathlib.Path(sys.argv[1]).resolve(), sys.argv[2].split(","), [pathlib.Path(p).resolve() for p in sys.argv[3:]]
    parallel = 1 if any("terrain-diffusion-mc" in j.name for j in jars) else 2
    failed = False
    with concurrent.futures.ThreadPoolExecutor(parallel) as pool:
        for version, ok, text in pool.map(lambda v: check(v, jars, work), versions):
            print(f"{'OK  ' if ok else 'FAIL'} {version}: {text}", flush=True)
            failed |= not ok
    sys.exit(failed)


if __name__ == "__main__":
    main()
