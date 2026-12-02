#!/usr/bin/env bash
# Checks that every JVM Downgrader stub the built mod jar calls exists in the jvmdowngrader-java-api that the
# TEOF modpack's GTNHLib (0.12.11) downloads at launch (1.3.5, downgraded-8). The build compiles against a newer
# API (2.0.1); a stub missing from 1.3.5 would be a NoClassDefFoundError / NoSuchMethodError in game.
#   scripts/check-jvmdg-stubs.sh [mod jar]   (default: the reobfuscated jar in build/libs)
set -euo pipefail
JAR="${1:-$(ls -t build/libs/*.jar | grep -vE -- '-(dev|sources|predowngrade|dev-preshadow)\.jar$' | head -1)}"
API_URL="https://maven.wagyourtail.xyz/releases/xyz/wagyourtail/jvmdowngrader/jvmdowngrader-java-api/1.3.5/jvmdowngrader-java-api-1.3.5-downgraded-8.jar"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
curl -sSfL -o "$WORK/api.jar" "$API_URL"
mkdir -p "$WORK/mod" "$WORK/api"
unzip -q "$JAR" -d "$WORK/mod"
unzip -q "$WORK/api.jar" -d "$WORK/api"
# Java 8 classes only (META-INF/versions/* are for newer JVMs and call the real JDK).
find "$WORK/mod" -name '*.class' -not -path '*/META-INF/*' > "$WORK/classes.txt"
if [ ! -s "$WORK/classes.txt" ]; then echo "no classes in $JAR" >&2; exit 1; fi
missing=0
# Every "xyz/wagyourtail/jvmdg/...Class.member:descriptor" the mod references.
xargs -a "$WORK/classes.txt" javap -c -p 2>/dev/null | tr -d '"' > "$WORK/javap.txt"
grep -oE 'xyz/wagyourtail/jvmdg/[A-Za-z0-9_/$]+\.[A-Za-z0-9_<>$]+:[^ ]+' "$WORK/javap.txt" | sort -u > "$WORK/refs.txt" || true
# Classes named anywhere (superclasses, casts, field types), dotted or slashed.
grep -oE 'xyz[./]wagyourtail[./]jvmdg[./][A-Za-z0-9_./$]+' "$WORK/javap.txt" | tr . / | sed -E 's|/[a-z_<>]+[A-Za-z0-9_<>$]*$||; s|/$||' \
  | grep -E '/[A-Z][A-Za-z0-9_$]*$' | sort -u > "$WORK/classrefs.txt" || true
while IFS= read -r cls; do
  [ -f "$WORK/api/$cls.class" ] || { echo "MISSING CLASS  $cls"; missing=1; }
done < "$WORK/classrefs.txt"
while IFS= read -r ref; do
  cls="${ref%%.*}"; rest="${ref#*.}"; member="${rest%%:*}"; desc="${rest#*:}"
  file="$WORK/api/$cls.class"
  if [ ! -f "$file" ]; then echo "MISSING CLASS  $cls"; missing=1; continue; fi
  # javap names a constructor after its class, and prints "name(" for methods and "name;" for fields.
  if [ "$member" = "<init>" ]; then name="${cls##*/}"; else name="$member"; fi
  if ! javap -p -s "$file" 2>/dev/null | grep -A1 -F -e " $name(" -e ".$name(" -e " $name;" | grep -qF -- "descriptor: $desc"; then
    echo "MISSING MEMBER $ref"; missing=1
  fi
done < "$WORK/refs.txt"
echo "$(wc -l < "$WORK/refs.txt") stub members and $(wc -l < "$WORK/classrefs.txt") stub classes checked in $(basename "$JAR")"
exit $missing
