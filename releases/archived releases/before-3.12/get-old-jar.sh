#!/usr/bin/env bash
# Downloads a version from before 3.12, joins its parts and checks the result.
# Usage: ./get-old-jar.sh <version> <cuda|cpu|windows>
set -euo pipefail
list="$(dirname "$0")/builds.txt"
line=$(awk -v v="${1:-}" -v b="${2:-}" '$1 == v && $2 == b' "$list")
if [ -z "$line" ]; then
  echo "Usage: $0 <version> <cuda|cpu|windows>. Available builds:"
  awk '!/^#/ { print "  " $1, $2 }' "$list"
  exit 1
fi
read -r version build parts sha url <<< "$line"
jar=$(basename "$url"); jar=${jar//%2B/+}
trap 'rm -f "$jar.tmp"' EXIT
if [ "$parts" -eq 0 ]; then
  curl -L --fail --retry 3 -o "$jar.tmp" "$url"
else
  : > "$jar.tmp"
  for ((i = 0; i < parts; i++)); do
    echo "Downloading part $((i + 1)) of $parts..."
    curl -L --fail --retry 3 "$url.part$i" >> "$jar.tmp"
  done
fi
if command -v sha256sum > /dev/null; then sum=$(sha256sum "$jar.tmp"); else sum=$(shasum -a 256 "$jar.tmp"); fi
if [ "${sum%% *}" != "$sha" ]; then echo "ERROR: checksum mismatch, run this again."; exit 1; fi
mv "$jar.tmp" "$jar"
echo "Done: $jar"
