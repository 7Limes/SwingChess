#!/usr/bin/env bash
# Builds hwx.jar (self-contained, assets included). Usage: ./build.sh
set -euo pipefail
cd "$(dirname "$0")"

# Use $JAVA_HOME/bin if set, otherwise whatever is on PATH.
BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"

rm -rf build hwx.jar
"${BIN}javac" -d build src/*.java
cp -r assets build/
cp src/*.java build/        # include sources alongside the .class files
cp README.md build/
"${BIN}jar" --create --file hwx.jar --main-class Main -C build .

echo "Built hwx.jar"
