#!/bin/bash
# Owner: Member 2, Run Client | Lecture topic: JavaFX GUI & Socket Client Execution
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -d "$HOME/.local/jdk/current/bin" ]; then
    export PATH="$HOME/.local/jdk/current/bin:$PATH"
fi

cd "$ROOT_DIR"
exec java --module-path "$ROOT_DIR/target/lib" --add-modules javafx.controls,javafx.fxml -cp "$ROOT_DIR/target/classes" com.niochat.client.ClientMain "$@"
