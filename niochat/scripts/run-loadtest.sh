#!/bin/bash
# Owner: Member 1, Run Load Test | Lecture topic: Concurrency & Stress Testing
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -d "$HOME/.local/jdk/current/bin" ]; then
    export PATH="$HOME/.local/jdk/current/bin:$PATH"
fi

cd "$ROOT_DIR"
exec java -cp "$ROOT_DIR/target/classes" com.niochat.tools.LoadTestClient "$@"
