#!/usr/bin/env sh
set -eu
mkdir -p out
javac -d out src/main/java/HeartAsciiServer.java
exec java -cp out HeartAsciiServer "${1:-8080}"
