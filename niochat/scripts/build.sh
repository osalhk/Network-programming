#!/bin/bash
# Owner: Member 1, Build Script | Lecture topic: Java Compilation & Classpaths
# Compiles everything with Maven (downloads JavaFX for the client on first run).
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -d "$HOME/.local/jdk/current/bin" ]; then
    export PATH="$HOME/.local/jdk/current/bin:$PATH"
fi

cd "$ROOT_DIR"

echo "[BUILD] Compiling all Java sources and tools with Maven..."
mvn -q -DskipTests compile

echo "[BUILD] Compilation successful. Classes in target/classes, JavaFX jars in target/lib"
