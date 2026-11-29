@echo off
setlocal
rem pushd, not cd /d: cmd cannot cd into a UNC path (network share)
pushd "%~dp0"

rem Builds the distributable single-file (fat) jar: app classes + FlatLaf merged.
rem Usage: build-release.bat <version>   e.g. build-release.bat 0.0.1
rem The version must match src\AppVersion.java (the GitHub release workflow
rem enforces the same rule for tagged builds).

set "VER=%~1"
if "%VER%"=="" (
  echo Usage: build-release.bat ^<version^>     e.g. build-release.bat 0.0.1
  exit /b 1
)
findstr /c:"\"%VER%\"" src\AppVersion.java >nul 2>nul
if errorlevel 1 (
  echo src\AppVersion.java does not contain "%VER%" - bump it there first
  exit /b 1
)

rem --- the jar targets Java 17: fail fast when PATH java is older ----------
rem javac and java can resolve to different installs (Oracle's java8path is
rem often first on PATH), and the self-test below uses java from PATH.
set "JV="
java -version > "%TEMP%\strikescope-jvm.txt" 2>&1
for /f "usebackq tokens=3" %%v in ("%TEMP%\strikescope-jvm.txt") do if not defined JV set "JV=%%~v"
del "%TEMP%\strikescope-jvm.txt" 2>nul
set "JMAJOR="
for /f "tokens=1 delims=._-" %%m in ("%JV%") do set "JMAJOR=%%m"
if not defined JMAJOR (echo Could not read the java version on PATH. & exit /b 1)
if %JMAJOR% LSS 17 (
  echo java on PATH is version %JV% - this build needs Java 17 or newer.
  echo Put a JDK 17+ first on PATH or set JAVA_HOME to it, then retry.
  exit /b 1
)

echo Compiling...
if not exist out mkdir out
javac -encoding UTF-8 -cp "lib\flatlaf.jar" -d out src\*.java
if errorlevel 1 (echo BUILD FAILED & exit /b 1)

echo Merging FlatLaf into fat jar...
rem Stage on the local temp drive, not inside the project: unpacking 400+ class
rem files onto a network share fails intermittently with "could not create
rem directory", and a fresh folder per run rules out leftovers as well.
set "STAGE=%TEMP%\strikescope-staging-%RANDOM%%RANDOM%"
mkdir "%STAGE%"
pushd "%STAGE%"
jar xf "%~dp0lib\flatlaf.jar"
if errorlevel 1 (
  popd
  rmdir /s /q "%STAGE%" 2>nul
  echo JAR EXTRACT FAILED - could not unpack lib\flatlaf.jar
  exit /b 1
)
rem a fat jar must stay a plain classpath jar: no manifest/module descriptor of its own
del META-INF\MANIFEST.MF 2>nul
del module-info.class 2>nul
popd

if not exist dist mkdir dist
jar --create --file "dist\StrikeScope-%VER%.jar" --main-class StrikeScopeApp -C out . -C "%STAGE%" .
if errorlevel 1 (rmdir /s /q "%STAGE%" 2>nul & echo JAR FAILED & exit /b 1)
rmdir /s /q "%STAGE%" 2>nul

rem A partly unpacked staging folder still produces a valid jar that passes the
rem headless self-test, and only fails once the UI starts - so look inside.
jar tf "dist\StrikeScope-%VER%.jar" | findstr /i "com/formdev/flatlaf/FlatDarkLaf.class" >nul
if errorlevel 1 (echo JAR IS MISSING FlatLaf - the merge failed & exit /b 1)

echo.
echo Headless self-test:
java -jar "dist\StrikeScope-%VER%.jar" --selftest
if errorlevel 1 (echo SELFTEST FAILED & exit /b 1)

echo.
echo OK: dist\StrikeScope-%VER%.jar  (double-click to run; self-updating)
popd