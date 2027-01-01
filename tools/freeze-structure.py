#!/usr/bin/env python3
"""Keeps the released blueprint of a structure for worlds that already have one half built.

Usage: tools/freeze-structure.py <name>        name as in gradle/world-safety.lock: underkingdom, harbor, pass, shaft, ironspire

A Terrain Diffusion structure saves only the numbers its plan is made from; today's code turns them into blocks whenever
another chunk of it is generated. So before a changed blueprint is released, the released one is kept:

  * its classes are copied from the commit that last accepted the lock into src/frozen/java, same package, with V<n>
    after every class name; they keep the piece ids that existing worlds have on disk;
  * the live code gets new piece ids, so new structures are saved as the new kind.

Classes that only choose sites, and those that run the game around a finished structure (guards, claims, commands), are
shared, not copied. Run it once per release at most; a blueprint that has not been released since the last freeze needs no copy.
"""
import hashlib, pathlib, re, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE = "src/main/java/com/github/xandergos/terraindiffusionmc"
PACKAGE = {"underkingdom": "underkingdom", "harbor": "ocean/harbor", "pass": "pass", "shaft": "shaft", "ironspire": "ironspire"}
REGISTRY = {"underkingdom": "KRegistry", "harbor": "HarborRegistry", "pass": "PassRegistry", "shaft": "ShaftRegistry", "ironspire": "SRegistry"}
LOCK = "gradle/world-safety.lock"
PIECE = re.compile(r"(\w+) = Registry\.register\(BuiltInRegistries\.STRUCTURE_PIECE,\s*"
                   r"(Identifier\.fromNamespaceAndPath\([\w.]+,\s*\"([a-z0-9_]+)\"\)),\s*(\([\w.]+\))?\s*(\w+)::new\)")


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, check=True, capture_output=True, text=True).stdout


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in PACKAGE:
        sys.exit(__doc__)
    name = sys.argv[1]
    gradle = (ROOT / "gradle/world-safety.gradle").read_text()
    shared = set(re.findall(r"'(\w+)'", re.search(r"notBlueprint = \[(.*?)\]", gradle, re.S)[1]))
    line = re.search(rf"^blueprint {name} = .*$", (ROOT / LOCK).read_text(), re.M)[0]
    commits = git("log", "--format=%H", f"-S{line}", "--", LOCK).split()
    if not commits:
        sys.exit(f"'{line}' was never committed, so it was never released: run ./gradlew worldSafetyAccept instead.")
    ref, folder = commits[0], f"{BASE}/{PACKAGE[name]}"
    files = [f for f in git("ls-tree", "--name-only", ref, folder + "/").split() if f.endswith(".java") and pathlib.Path(f).stem not in shared]
    source = {pathlib.Path(f).stem: git("show", f"{ref}:{f}") for f in files}
    digest = hashlib.sha256()
    for f in sorted(files):
        digest.update(f.encode())
        digest.update(source[pathlib.Path(f).stem].replace("\r\n", "\n").encode())
    if not line.endswith(digest.hexdigest()[:24]):
        sys.exit(f"The code at {ref[:9]} is not the one in the lock. Was the lock committed together with the code?")

    target = ROOT / "src/frozen/java" / folder.removeprefix("src/main/java/")
    n = 1
    while list(target.glob(f"*V{n}.java")):
        n += 1
    registry = REGISTRY[name]
    pieces = PIECE.findall(source[registry])
    classes = [c for c in source if c != registry]
    names = re.compile(r"\b(" + "|".join(sorted(classes, key=len, reverse=True)) + r")\b")
    field = re.compile(rf"\b{registry}\.({'|'.join(p[0] for p in pieces)})\b")
    target.mkdir(parents=True, exist_ok=True)
    for c in classes:
        text = names.sub(rf"\1V{n}", field.sub(rf"{registry}V{n}.\1", source[c]))
        (target / f"{c}V{n}.java").write_text(text)
    package = "com.github.xandergos.terraindiffusionmc." + PACKAGE[name].replace("/", ".")
    fields = "\n".join(f"    static StructurePieceType {p[0]};" for p in pieces)
    lines = "\n".join(f"        {p[0]} = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,\n                "
                      f"Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, \"{p[2]}\"), {p[3]} {p[4]}V{n}::new);" for p in pieces)
    (target / f"{registry}V{n}.java").write_text(f"""package {package};

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The pieces of the {name} as released before {ref[:9]} was changed; written by tools/freeze-structure.py. */
public final class {registry}V{n} {{
{fields}

    private {registry}V{n}() {{
    }}

    public static void register() {{
{lines}
    }}
}}
""")
    # today's pieces get new names
    live = ROOT / folder / f"{registry}.java"
    text = live.read_text()
    for p in pieces:
        found = next((q for q in PIECE.finditer(text) if q[1] == p[0]), None)
        if not found or found[3] != p[2]:
            continue  # already renamed by hand
        new = re.sub(r"_v\d+$", "", p[2]) + f"_v{n + 1}"
        text = text[:found.start()] + found[0].replace(f'"{p[2]}"', f'"{new}"') + text[found.end():]
    live.write_text(text)
    frozen = ROOT / BASE / "continuity/FrozenStructures.java"
    text = frozen.read_text()
    frozen.write_text(text.replace("        // next", f"        {package}.{registry}V{n}.register();\n        // next"))
    print(f"Kept {len(classes)} classes of {name} as V{n} (from {ref[:9]}). Now: ./gradlew worldSafetyAccept build -PuseCpu=true, and the same with -Pmc=26.2.\n"
          "If a frozen class does not compile, a shared class it uses has changed: give the shared class back what is missing.\n"
          "If saved numbers changed meaning, the frozen classes already read the old ones; the live ones need not.")


main()
