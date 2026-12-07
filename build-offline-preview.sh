#!/usr/bin/env sh
# Experimental signature-only compilation. The normal Gradle build is preferred.
set -eu
cd "$(dirname "$0")"
mkdir -p build/offline/classes
find offline-signatures src/main/java -name '*.java' > build/offline/sources.txt
javac --release 21 -encoding UTF-8 -d build/offline/classes @build/offline/sources.txt
mkdir -p build/libs
jar --create --file build/libs/MuteMobs-0.1.0+26.2-EXPERIMENTAL.jar -C build/offline/classes dev/mutemobs -C src/main/resources .
