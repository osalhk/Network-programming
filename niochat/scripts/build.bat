@echo off
REM Owner: Member 1, Build Script | Lecture topic: Java Compilation & Classpaths
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..
set OUT_DIR=%ROOT_DIR%\out

cd /d "%ROOT_DIR%"
if not exist "%OUT_DIR%" mkdir "%OUT_DIR%"

echo [BUILD] Compiling all Java source files and tools...
dir /s /b src\*.java tools\*.java > "%OUT_DIR%\sources.txt"
javac -encoding UTF-8 -d "%OUT_DIR%" @"%OUT_DIR%\sources.txt"
del "%OUT_DIR%\sources.txt"

echo [BUILD] Compilation successful. Output in %OUT_DIR%
