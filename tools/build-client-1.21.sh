#!/usr/bin/env bash
# Builds the Nelian 1.21 client jar and obfuscates Nelian's own classes with ProGuard.
#   <OUT>/1.21/output/Nelian.jar            = ./gradlew nelianJar (classes + client-extra assets/data)
#   <OUT>/1.21/output_obfuscated/Nelian.jar = ProGuard with tools/proguard-1.21.pro
#   <OUT>/1.21/output_obfuscated/mapping.txt  keep it: the only way to read a crash report from this build
#   <OUT>/1.21/output_obfuscated/Client.hash  SHA-256 (uppercase hex, no newline) of the obfuscated jar
#   <OUT>/1.21/output(_obfuscated)/celeritas.jar  the Celeritas renderer (LGPL-3.0), never obfuscated, same file
#   <OUT>/1.21/output_obfuscated/celeritas.hash   its SHA-256
# Usage: tools/build-client-1.21.sh [--no-obfuscate]. Bump BLD/VER in Nelianinfo.java first.
set -euo pipefail
export MSYS_NO_PATHCONV=1

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${NELIAN_SOURCE_FILES:-C:/Users/fixzy/Desktop/Development/Nelian Source Files}/1.21"
PG="${NELIAN_PROGUARD:-C:/Users/fixzy/Desktop/Development/proguard-7.10.0}"
JDK="${NELIAN_JDK21:-C:/Program Files/Eclipse Adoptium/jdk-21.0.13.1+2}"
export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

cd "$ROOT"
./gradlew nelianJar celeritasJar nelianLibraries --no-daemon -q
mkdir -p "$OUT/output" "$OUT/output_obfuscated"
cp build/nelian/Nelian-1.21.jar "$OUT/output/Nelian.jar"
cp build/nelian/celeritas.jar "$OUT/output/celeritas.jar"
echo "built $OUT/output/Nelian.jar ($(du -h "$OUT/output/Nelian.jar" | cut -f1))"
[[ "${1:-}" == --no-obfuscate ]] && exit 0

CFG="$ROOT/build/nelian/proguard.pro"
{
  echo "-injars '$(cygpath -w "$OUT/output/Nelian.jar")'"
  echo "-outjars '$(cygpath -w "$OUT/output_obfuscated/Nelian.jar")'"
  echo "-libraryjars '$(cygpath -w "$JDK/jmods")'(!**.jar;!module-info.class)"
  echo "-libraryjars '$(cygpath -w "$OUT/output/celeritas.jar")'"
  while IFS= read -r lib; do [[ -n "$lib" ]] && echo "-libraryjars '${lib//$'\r'/}'"; done < build/nelian/libraries.txt
  echo "-printmapping '$(cygpath -w "$OUT/output_obfuscated/mapping.txt")'"
  cat "$ROOT/tools/proguard-1.21.pro"
} > "$CFG"
rm -f "$OUT/output_obfuscated/Nelian.jar"
java -jar "$PG/lib/proguard.jar" @"$(cygpath -w "$CFG")" > build/nelian/proguard.log 2>&1 || { tail -40 build/nelian/proguard.log; echo "ProGuard failed"; exit 1; }
grep -iE "^(warning|error)" build/nelian/proguard.log && { echo "ProGuard reported problems"; exit 1; } || true
OBF="$OUT/output_obfuscated/Nelian.jar"
HASH="$(sha256sum "$OBF" | cut -c1-64 | tr a-f A-F)"
printf '%s' "$HASH" > "$OUT/output_obfuscated/Client.hash"
echo "obfuscated $OBF ($(du -h "$OBF" | cut -f1))"
echo "sha256: $HASH"

# Celeritas: copied as is (LGPL: users must be able to replace it), with its own hash
cp "$OUT/output/celeritas.jar" "$OUT/output_obfuscated/celeritas.jar"
CHASH="$(sha256sum "$OUT/output_obfuscated/celeritas.jar" | cut -c1-64 | tr a-f A-F)"
printf '%s' "$CHASH" > "$OUT/output_obfuscated/celeritas.hash"
echo "celeritas.jar ($(du -h "$OUT/output_obfuscated/celeritas.jar" | cut -f1)) sha256: $CHASH"
