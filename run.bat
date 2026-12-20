@echo off
REM Compiles and runs the LHM console application (needs JDK 17 or later).
REM Usage: run.bat          -> interactive menu
REM        run.bat --all    -> run every scenario
cd /d "%~dp0"
if exist build\classes rmdir /s /q build\classes
mkdir build\classes
dir /s /b src\main\java\*.java > build\sources.txt
javac --release 17 -d build\classes @build\sources.txt
if errorlevel 1 exit /b 1
java -cp build\classes lhm.app.Main %*
