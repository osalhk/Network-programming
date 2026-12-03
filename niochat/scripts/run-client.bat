@echo off
REM Owner: Member 2, Run Client | Lecture topic: JavaFX GUI & Socket Client Execution
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..

cd /d "%ROOT_DIR%"
java --module-path "%ROOT_DIR%\target\lib" --add-modules javafx.controls,javafx.fxml -cp "%ROOT_DIR%\target\classes" com.niochat.client.ClientMain %*
