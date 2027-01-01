#!/bin/sh
# Joins the 3.27.0 jar parts for Minecraft 26.2-26.3 in cuda/ and cpu/ (Linux/macOS) and checks them against SHA256SUMS-3.27.0.txt.
cd "$(dirname "$0")" || exit 1
for v in cuda cpu; do
  J="terrain-diffusion-mc-3.27.0-$v+26.2-26.3.jar"
  ls "$v/$J".part* >/dev/null 2>&1 || continue
  cat "$v/$J".part* > "$J" && echo "joined $J"
done
sha256sum -c --ignore-missing SHA256SUMS-3.27.0.txt
