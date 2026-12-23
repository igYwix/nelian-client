#!/usr/bin/env bash
# Makes the client file that is published: Nelian's own files plus patches, no Minecraft code or assets.
#   make-overlay.sh 1.8.9   <full jar with MCP names>                      <out dir>
#   make-overlay.sh 1.21.11 <full jar, obfuscated by proguard-1.21.pro> <out dir> <libraries.txt> <celeritas.jar>
# Called by build-1.8.9.sh and Client-1.21/tools/build-client-1.21.sh.
#   <out dir>/Nelian-overlay.jar   publish this
#   <out dir>/Overlay.hash         its SHA-256 (uppercase hex, no newline)
#   <out dir>/mapping.txt          1.8.9: ProGuard's names; the only way to read a crash report from this build
#   <out dir>/overlay-report.txt   what is patched and how much of it is new
#   build/<version>/Nelian-game.jar  the jar the launcher makes from it (has Minecraft in it: never publish)
set -euo pipefail
export MSYS_NO_PATHCONV=1
VERSION="$1"; FULL="$(cygpath -m "$2")"; OUT="$(cygpath -m "$3")"
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
JDK="${NELIAN_JDK21:-C:/Program Files/Eclipse Adoptium/jdk-21.0.13.1+2}"
JDK8="${NELIAN_JDK8:-C:/Program Files/Eclipse Adoptium/jdk-1.8.0}"
PG="${NELIAN_PROGUARD:?folder of ProGuard 7.10}"
CLIENT="${NELIAN_CLIENT_DIR:?MCP 1.8.9 folder, with conf/ and jars/libraries/}"
MC="${NELIAN_MINECRAFT_DIR:-$(cygpath -m "$APPDATA")/.minecraft}"
CACHE="$HERE/cache"; WORK="$HERE/build/$VERSION"
mkdir -p "$CACHE" "$OUT" "$WORK/classes"
ASM="$HERE/lib/asm-9.7.jar;$HERE/lib/asm-tree-9.7.jar;$HERE/lib/asm-commons-9.7.jar"

# Mojang's files, by SHA-1: a copy of the local one when it is there and unchanged, else from Mojang
mojang() { # file sha1 name-on-server local-candidate
  local f="$CACHE/$1"
  [[ -f "$f" && "$(sha1sum < "$f" | cut -c1-40)" == "$2" ]] && return
  if [[ -f "$4" && "$(sha1sum < "$4" | cut -c1-40)" == "$2" ]]; then cp "$4" "$f"; return; fi
  echo "downloading $1 from Mojang"
  curl -sfL -o "$f" "https://piston-data.mojang.com/v1/objects/$2/$3"
  [[ "$(sha1sum < "$f" | cut -c1-40)" == "$2" ]] || { echo "$1: wrong SHA-1"; exit 1; }
}
mojang 1.21.11.jar ba2df812c2d12e0219c489c4cd9a5e1f0760f5bd client.jar "$MC/versions/1.21.11/1.21.11.jar"

"$JDK/bin/javac" --release 8 -Xlint:-options -encoding UTF-8 -cp "$ASM" -d "$WORK/classes" "$HERE"/src/nelian/overlay/*.java "$HERE"/src/nelian/overlay/build/*.java
tool() { local c="$1"; shift; "$JDK/bin/java" -Xmx5g -cp "$WORK/classes;$ASM" "nelian.overlay.build.$c" "$@"; }

if [[ "$VERSION" == 1.8.9 ]]; then
  mojang 1.8.9.jar 3870888a6c3d349d3771a3e9d16c9bf5e076b908 client.jar "$MC/versions/1.8.9/1.8.9.jar"
  while IFS= read -r l; do
    [[ -f "$MC/libraries/$l" ]] || { echo "library missing: $MC/libraries/$l (start 1.8.9 once in the launcher)" >&2; exit 1; }
    echo "$MC/libraries/$l"
  done < "$HERE/1.8.9/libraries.txt" > "$WORK/libraries.txt"
  tool McpMapping "$CLIENT/conf" "$FULL" "$CACHE/1.8.9.jar" "$HERE/1.8.9/moved.txt" "$WORK/apply.txt"
  {
    echo "-injars '$FULL'(!jars/**,!logs/**,!Start.class)"
    echo "-outjars '$WORK/full.jar'"
    echo "-libraryjars '$JDK8/jre/lib/rt.jar'"
    echo "-libraryjars '$JDK8/jre/lib/jce.jar'"
    echo "-libraryjars '$CLIENT/jars/libraries'"
    echo "-applymapping '$WORK/apply.txt'"
    echo "-printmapping '$WORK/mapping.txt'"
    cat "$HERE/1.8.9/proguard.pro"
  } > "$WORK/proguard.pro"
  rm -f "$WORK/full.jar"
  "$JDK/bin/java" -jar "$PG/lib/proguard.jar" @"$WORK/proguard.pro" > "$WORK/proguard.log" 2>&1 || { tail -40 "$WORK/proguard.log"; echo "ProGuard failed"; exit 1; }
  if grep -E "^(Warning|Error)" "$WORK/proguard.log" | grep -vE "is not being kept as|kept classes and class members that were remapped anyway"; then echo "ProGuard reported problems"; exit 1; fi
  MAKE=(--full "$WORK/full.jar" --base "$CACHE/1.8.9.jar" --names "$WORK/mapping.txt" --source "1.21.11=$CACHE/1.21.11.jar")
  APPLY=(--base "$CACHE/1.8.9.jar" --source "1.21.11=$CACHE/1.21.11.jar" --objects "$MC/assets/objects")
  EXTRA=(); JAVA="$JDK8"
else
  mojang 1.21.11-mappings.txt 031a68bebf55d824f66d6573d8c752f0e1bf232a client.txt \
    "$(cygpath -m "$HOME")/.gradle/caches/forge_gradle/minecraft_repo/versions/1.21.11/client_mappings.txt"
  (tr -d '\r' < "$4"; echo; cygpath -m "$5") > "$WORK/libraries.txt"
  # --changed: every other Minecraft class is taken from vanilla, so patches/ has to be complete
  python "$HERE/../Client-1.21/tools/nelian_patches.py" check || { echo "run: python Client-1.21/tools/nelian_patches.py make"; exit 1; }
  MAKE=(--full "$FULL" --base "$CACHE/1.21.11.jar" --mappings "$CACHE/1.21.11-mappings.txt" --changed "$HERE/../Client-1.21/patches")
  APPLY=(--base "$CACHE/1.21.11.jar" --mappings "$CACHE/1.21.11-mappings.txt")
  EXTRA=("$(cygpath -m "$5")"); JAVA="$JDK"
fi

tool Make "${MAKE[@]}" --minecraft "$VERSION" --indexes "$MC/assets/indexes" --libraries "$WORK/libraries.txt" \
  --runtime "$WORK/classes" --asm "$ASM" --asm-license "$HERE/lib/LICENSE-asm.txt" --out "$WORK/Nelian-overlay.jar"

# The way the launcher does it (1.8.9: on Java 8, the result has to be the same bytes), then load every class
"$JAVA/bin/java" -Xmx1G -cp "$WORK/Nelian-overlay.jar" nelian.overlay.Main "${APPLY[@]}" --out "$WORK/Nelian-game.jar"
tool Verify "$WORK/Nelian-game.jar" "$WORK/libraries.txt" "${EXTRA[@]}"

cp "$WORK/Nelian-overlay.jar" "$OUT/Nelian-overlay.jar"
cp "$WORK/Nelian-overlay.report.txt" "$OUT/overlay-report.txt"
if [[ "$VERSION" == 1.8.9 ]]; then cp "$WORK/mapping.txt" "$OUT/mapping.txt"; fi
HASH="$(sha256sum "$OUT/Nelian-overlay.jar" | cut -c1-64 | tr a-f A-F)"
printf '%s' "$HASH" > "$OUT/Overlay.hash"
echo "overlay $OUT/Nelian-overlay.jar ($(du -h "$OUT/Nelian-overlay.jar" | cut -f1))"
echo "sha256: $HASH"
