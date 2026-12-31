#!/usr/bin/env python3
"""Builds tools/megascan/TTD-Megascan.bat, one file for Windows, from the template and the Java files in src/.

Usage: tools/megascan/build.py <classpath>
The classpath holds the mod's jar (or build/classes/java/main), its Minecraft 26.3 part, gson and slf4j-api.
JAVA_HOME must be a Java 25 JDK.
"""
import base64, io, os, pathlib, subprocess, sys, tempfile, textwrap, zipfile

here = pathlib.Path(__file__).resolve().parent
src = here / "src"
with tempfile.TemporaryDirectory() as tmp:
    javac = pathlib.Path(os.environ["JAVA_HOME"]) / "bin" / "javac"
    subprocess.run([javac, "--release", "25", "-g:source,lines", "-d", tmp, "-cp", sys.argv[1], *sorted(map(str, src.rglob("*.java")))], check=True)
    files = {p.relative_to(tmp).as_posix(): p.read_bytes() for p in pathlib.Path(tmp).rglob("*.class")}
files.update({p.relative_to(src).as_posix(): p.read_bytes() for p in (src / "META-INF").rglob("*") if p.is_file()})
jar = io.BytesIO()
with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for name in sorted(files):
        info = zipfile.ZipInfo(name, (1980, 2, 1, 0, 0, 0))
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, files[name])
text = (here / "TTD-Megascan.template.ps1").read_text("ascii")
text = text.replace("@@JAR@@", "\n".join(textwrap.wrap(base64.b64encode(jar.getvalue()).decode(), 160)))
(here / "TTD-Megascan.bat").write_bytes(text.replace("\n", "\r\n").encode("ascii"))
print(f"TTD-Megascan.bat: {len(text) // 1024} KB, scanner {len(jar.getvalue()) // 1024} KB")
