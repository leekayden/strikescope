@echo off
rem pushd, not cd /d: cmd cannot cd into a UNC path (network share)
pushd "%~dp0"
javac -encoding UTF-8 -cp "lib\flatlaf.jar" -d out src\*.java
if errorlevel 1 (echo BUILD FAILED) else (echo Build OK - run.bat to start the app)
popd
