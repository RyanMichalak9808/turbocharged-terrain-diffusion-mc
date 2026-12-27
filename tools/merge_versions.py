#!/usr/bin/env python3
"""Merges the jars built for several Minecraft versions into one jar that runs on all of them.

Usage: tools/merge_versions.py <output.jar> <jar for the newest version> <jar for an older version> ...

Every file that is identical in all input jars is stored once, in the merged jar itself. The files that differ go into one
small nested mod per Minecraft version (META-INF/versions/<mod id>-mc<version>.jar) that only declares support for its own
version, so Fabric Loader loads the matching one and leaves the others alone. The game then sees exactly the files of the
separate jar for that version. Nested mods that differ between the inputs are merged the same way. No Java is involved.

Built-in packs (resourcepacks/<name>/) are never split: if one file differs, the whole pack goes into the nested mods, and
the mod has to look for it there (ModContainer.getContainedMods()).
"""
import io, json, pathlib, re, sys, zipfile

META = "fabric.mod.json"
MANIFEST = "META-INF/MANIFEST.MF"
CLIENT_ENTRIES = "Fabric-Loom-Client-Only-Entries"
OWN = {META, MANIFEST}


def read(data):
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        return {i.filename: z.read(i) for i in z.infolist() if not i.is_dir()}


def write(files):
    """Same input, same bytes: Fabric Loader recognises a library that is nested in several mods by its hash."""
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for name in sorted(files, key=lambda n: (n != MANIFEST, n != META, n)):
            info = zipfile.ZipInfo(name, (1980, 2, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, files[name])
    return out.getvalue()


def manifest(data, names, keep_version):
    """The jar's manifest with the client-only list cut down to the files in names."""
    lines = []
    for line in data.decode().replace("\r\n", "\n").split("\n"):
        if line.startswith(" "):
            lines[-1] += line[1:]
        elif line:
            lines.append(line)
    out = []
    for line in lines:
        key, value = line.split(": ", 1)
        if key == "Fabric-Minecraft-Version" and not keep_version:
            continue
        if key == CLIENT_ENTRIES:
            value = ";".join(e for e in value.split(";") if e in names)
            if not value:
                continue
        line = f"{key}: {value}"
        if not line.isascii():
            raise ValueError(f"non-ASCII manifest line: {key}")
        out.append(line[:70])
        out += [" " + line[i:i + 69] for i in range(70, len(line), 69)]
    return ("\n".join(out) + "\n\n").encode()


def pack_of(name):
    m = re.match(r"resourcepacks/[^/]+/", name)
    return m.group(0) if m else None


def config_name(mixin):
    return mixin if isinstance(mixin, str) else mixin["config"]


def dump(meta):
    return json.dumps(meta, indent=2, ensure_ascii=False).encode()


def merge(jars, versions):
    """jars: the files of each input, newest Minecraft first. Returns (merged jar bytes, mod id, merged version)."""
    metas = [json.loads(j[META]) for j in jars]
    mod_id = metas[0]["id"]
    bases = {m["version"].split("+")[0] for m in metas}
    if len(bases) != 1 or {m["id"] for m in metas} != {mod_id}:
        raise ValueError(f"not the same mod and version: {[(m['id'], m['version']) for m in metas]}")
    for m, v in zip(metas, versions):
        if not m["version"].endswith("+" + v):
            raise ValueError(f"{m['id']} {m['version']} is not a Minecraft {v} build")
    version = f"{bases.pop()}+{versions[-1]}-{versions[0]}"

    # Nested jars: identical ones stay as they are, different builds of the same mod are merged first.
    nested = [[e["file"] for e in m.pop("jars", [])] for m in metas]
    libraries = {f: jars[0][f] for f in nested[0] if all(f in n and j[f] == jars[0][f] for n, j in zip(nested, jars))}
    builds = []
    for files, jar in zip(nested, jars):
        mods = {}
        for f in files:
            if f not in libraries:
                inner = read(jar[f])
                mods[json.loads(inner[META])["id"]] = inner
        builds.append(mods)
    if any(b.keys() != builds[0].keys() for b in builds):
        raise ValueError(f"{mod_id}: the inputs nest different mods: {[sorted(b) for b in builds]}")
    for inner_id in sorted(builds[0]):
        data, _, inner_version = merge([b[inner_id] for b in builds], versions)
        libraries[f"META-INF/jars/{inner_id}-{inner_version}.jar"] = data
    skip = OWN.union(*nested)

    names = set().union(*jars) - skip
    differs = {n for n in names if any(j.get(n) != jars[0].get(n) for j in jars)}
    packs = {pack_of(n) for n in differs} - {None}
    differs |= {n for n in names if pack_of(n) in packs}
    shared = {n: jars[0][n] for n in names - differs}

    # The metadata may only differ in what is handled here.
    ranges, mixins, wideners = [], [], []
    for m in metas:
        ranges.append(m["depends"].pop("minecraft"))
        mixins.append(m.pop("mixins", []))
        wideners.append(m.pop("accessWidener", None))
        m["version"] = version
    if any(m != metas[0] for m in metas):
        raise ValueError(f"{mod_id}: {META} differs between the inputs in an unexpected place")
    outer = metas[0]
    shared_mixins = [x for x in mixins[0] if config_name(x) in shared]
    if any([x for x in m if config_name(x) in shared] != shared_mixins for m in mixins):
        raise ValueError(f"{mod_id}: the inputs list different shared mixin configs")
    shared_widener = wideners[0] if wideners[0] in shared and len(set(wideners)) == 1 else None
    files_id = f"{mod_id}-minecraft-files"

    result = dict(shared)
    result.update(libraries)
    jar_list = list(libraries)
    for jar, mc, mc_range, mixin_list, widener in zip(jars, versions, ranges, mixins, wideners):
        own = {n: jar[n] for n in differs if n in jar}
        if not differs:
            break
        inner = {
            "schemaVersion": 1,
            "id": f"{mod_id}-mc{mc.replace('.', '_')}",
            "version": version,
            "provides": [files_id],
            "name": f"{outer.get('name', mod_id)} (Minecraft {mc} files)",
            "description": f"The parts of {outer.get('name', mod_id)} that are specific to Minecraft {mc}.",
            "license": outer.get("license", ""),
            "environment": outer.get("environment", "*"),
            "custom": {"modmenu": {"badges": ["library"], "parent": mod_id}},
            "depends": {k: v for k, v in outer["depends"].items() if k in ("fabricloader", "java")} | {"minecraft": mc_range},
        }
        own_mixins = [x for x in mixin_list if config_name(x) not in shared]
        if own_mixins:
            inner["mixins"] = own_mixins
        if widener and widener != shared_widener:
            inner["accessWidener"] = widener
            own[widener] = jar[widener]
        own[META] = dump(inner)
        own[MANIFEST] = manifest(jar[MANIFEST], own, True)
        name = f"META-INF/versions/{inner['id']}.jar"
        result[name] = write(own)
        jar_list.append(name)

    outer["depends"]["minecraft"] = [r for value in ranges for r in (value if isinstance(value, list) else [value])]
    if differs:
        outer["depends"][files_id] = "*"
    if shared_mixins:
        outer["mixins"] = shared_mixins
    if shared_widener:
        outer["accessWidener"] = shared_widener
    if jar_list:
        outer["jars"] = [{"file": f} for f in jar_list]
    result[META] = dump(outer)
    result[MANIFEST] = manifest(jars[0][MANIFEST], result, False)
    return write(result), mod_id, version


def merge_jars(output, inputs):
    """inputs: jar paths, newest Minecraft first; the version is read from the +<version> ending of the mod version."""
    jars = [read(pathlib.Path(p).read_bytes()) for p in inputs]
    versions = [json.loads(j[META])["version"].split("+", 1)[1] for j in jars]
    data, mod_id, version = merge(jars, versions)
    pathlib.Path(output).write_bytes(data)
    return version


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    print(merge_jars(sys.argv[1], sys.argv[2:]))
