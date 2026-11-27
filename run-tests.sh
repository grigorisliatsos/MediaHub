#!/usr/bin/env sh
# Μεταγλώττιση και εκτέλεση των tests (χωρίς εξωτερικές βιβλιοθήκες).
# Χρήση:  ./run-tests.sh            (όλα)
#         ./run-tests.sh FmtTest    (μία κλάση)
set -e
cd "$(dirname "$0")"
rm -rf build/test && mkdir -p build/test
javac -encoding UTF-8 -d build/test src/*.java test/*.java
java -Djava.awt.headless=true -Dstdout.encoding=UTF-8 -cp build/test TestRunner "$@"
