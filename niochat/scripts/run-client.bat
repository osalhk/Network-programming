@echo off
REM Owner: Member 2, Run Client | Lecture topic: Java GUI & Socket Client Execution
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..

cd /d "%ROOT_DIR%"
java -cp "%ROOT_DIR%\out" com.niochat.client.ClientMain %*
