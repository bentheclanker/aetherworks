#!/usr/bin/env bash
# Fast type-check of the whole source tree without Gradle. Safe to run while other builds are running.
# Usage: tools/check.sh [path-fragment]   Only errors whose path contains the fragment are listed (others are counted).
cd "$(dirname "$0")/.." || exit 1
JAVAC=$(cat build/check/javac.txt 2>/dev/null)
[ -f build/check/classpath.txt ] && [ -n "$JAVAC" ] || { echo "Run: ./gradlew writeCheckClasspath"; exit 2; }
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
find src/main/java -name '*.java' | sed 's/.*/"&"/' > "$OUT/sources.txt"
{ printf -- '-proc:none\n-nowarn\n-Xmaxerrs\n2000\n--release\n21\n-encoding\nUTF-8\n-d\n"%s"\n-cp\n"%s"\n' "$(cygpath -m "$OUT/classes")" "$(tr '\\' '/' < build/check/classpath.txt)"; } > "$OUT/args.txt"
mkdir -p "$OUT/classes"
"$JAVAC" -J-Xmx700m "@$(cygpath -m "$OUT/args.txt")" "@$(cygpath -m "$OUT/sources.txt")" > "$OUT/log.txt" 2>&1
STATUS=$?
FRAG=${1:-.java}
grep -A4 -F "$FRAG" "$OUT/log.txt" | grep -v '^Note:' | head -150
TOTAL=$(grep -c ': error:' "$OUT/log.txt"); MINE=$(grep ': error:' "$OUT/log.txt" | grep -c -F "$FRAG")
echo "javac exit $STATUS: $TOTAL errors in total, $MINE matching '$FRAG'"
[ "$MINE" -eq 0 ]
