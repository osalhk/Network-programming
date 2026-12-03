@echo off
REM Owner: Member 1, Build Script | Lecture topic: Java Compilation & Classpaths
REM Compiles everything with Maven (downloads JavaFX for the client on first run).
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..

cd /d "%ROOT_DIR%"
echo [BUILD] Compiling all Java sources and tools with Maven...
call mvn -q -DskipTests compile
if errorlevel 1 (
    echo [BUILD] Compilation FAILED.
    exit /b 1
)
echo [BUILD] Compilation successful. Classes in target\classes, JavaFX jars in target\lib
