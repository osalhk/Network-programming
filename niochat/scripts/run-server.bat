@echo off
REM Owner: Member 1, Run Server | Lecture topic: JVM Execution & Server Lifecycles
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..

cd /d "%ROOT_DIR%"
java -cp "%ROOT_DIR%\target\classes" com.niochat.server.ServerMain %*
