#!/bin/sh
# Compiles and runs the LHM console application (needs JDK 17 or later).
# Usage: ./run.sh          -> interactive menu
#        ./run.sh --all    -> run every scenario
set -e
cd "$(dirname "$0")"
rm -rf build/classes
mkdir -p build/classes
javac --release 17 -d build/classes $(find src/main/java -name "*.java")
java -cp build/classes lhm.app.Main "$@"
