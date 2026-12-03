#!/bin/bash
# Owner: Member 1, Run Server | Lecture topic: JVM Execution & Server Lifecycles
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -d "$HOME/.local/jdk/current/bin" ]; then
    export PATH="$HOME/.local/jdk/current/bin:$PATH"
fi

cd "$ROOT_DIR"
exec java -cp "$ROOT_DIR/target/classes" com.niochat.server.ServerMain "$@"
