#!/usr/bin/env bash
# Runs all game tests and prints a short summary. Usage: tools/gametest.sh [none|core|all]   (which Modular Arms jars to load)
cd "$(dirname "$0")/.." || exit 1
mkdir -p build
LOG=build/gametest-${1:-none}.log
./gradlew runGameTestServer -PwithModularArms=${1:-none} --console=plain > "$LOG" 2>&1; STATUS=$?
grep -oE "(LogTestReporter\]: .*|All [0-9]+ required.*|[0-9]+ required tests failed.*|[0-9]+ tests are now running|[^ ]+\.java:[0-9]+: error.*)" "$LOG" | sort -u | cut -c1-260
grep -E "/ERROR\]|/FATAL\]|Couldn't parse|Parsing error|crash report" "$LOG" | grep -vE "LogTestReporter|server.properties" | cut -c1-300 | sort | uniq -c | sort -rn | head -15
echo "gradle exit $STATUS, full log $LOG"; exit $STATUS
