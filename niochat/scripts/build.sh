#!/bin/bash
# Owner: Member 1, Build Script | Lecture topic: Java Compilation & Classpaths
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -d "$HOME/.local/jdk/current/bin" ]; then
    export PATH="$HOME/.local/jdk/current/bin:$PATH"
fi

cd "$ROOT_DIR"

OUT_DIR="$ROOT_DIR/out"
mkdir -p "$OUT_DIR"

echo "[BUILD] Compiling all Java source files and tools..."
find "$ROOT_DIR/src" "$ROOT_DIR/tools" -name "*.java" > "$OUT_DIR/sources.txt"

javac -encoding UTF-8 -d "$OUT_DIR" @"$OUT_DIR/sources.txt"
rm -f "$OUT_DIR/sources.txt"

echo "[BUILD] Compilation successful. Output in $OUT_DIR"
