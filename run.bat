@echo off
setlocal enabledelayedexpansion

rem --- pick a Java 17 or newer runtime -----------------------------------
rem The app is compiled for Java 17. On machines where an older JRE sits
rem first on PATH (Oracle's java8path, for example), java.exe dies with
rem UnsupportedClassVersionError and javaw shows nothing at all. So check
rem every candidate's real version instead of trusting PATH order.
rem Launched without arguments the app runs without a console; --console
rem (used by debug.bat) keeps a window with the stack traces.
set "CONSOLE="
if /i "%~1"=="--console" set "CONSOLE=1"

set "JAVA="
set "JAVAW="

call :probe "%JAVA_HOME%"
if not defined JAVA for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-*") do call :probe "%%~D"
if not defined JAVA for /d %%D in ("%ProgramFiles%\Java\jdk-*") do call :probe "%%~D"
if not defined JAVA for /f "delims=" %%P in ('where java 2^>nul') do call :probe "%%~dpP.."

if not defined JAVAW (
  echo Could not find a Java 17 or newer runtime.
  echo Install Eclipse Temurin JDK 17+ ^(https://adoptium.net^) or point
  echo JAVA_HOME at an existing one, then run this file again.
  pause
  exit /b 1
)

rem Absolute paths from %~dp0, never bare "out": when this folder is a network
rem share, cmd cannot hold it as a working directory, and a drive mapped by
rem pushd disappears as soon as this script ends - which killed the JVM
rem before it could load a single class.
set "CP=%~dp0out;%~dp0lib\flatlaf.jar"

if defined CONSOLE (
  echo Java: "%JAVA%"
  "%JAVA%" -cp "%CP%" StrikeScopeApp
  echo.
  echo Exited. Any uncaught exception is also appended to strikescope-error.log.
  pause
  exit /b 0
)

start "StrikeScope" /D "%~dp0" "%JAVAW%" -cp "%CP%" StrikeScopeApp
exit /b 0

rem ---------------------------------------------------------------- helpers

rem :probe <jdk-home> - sets JAVA and JAVAW when that home holds Java 17+
:probe
if defined JAVA exit /b 0
if "%~1"=="" exit /b 0
if not exist "%~1\bin\java.exe" exit /b 0

rem read the version from a file: a quoted path cannot be piped inside for /f
set "VER="
"%~1\bin\java.exe" -version > "%TEMP%\strikescope-jvm.txt" 2>&1
for /f "usebackq tokens=3" %%v in ("%TEMP%\strikescope-jvm.txt") do if not defined VER set "VER=%%~v"
del "%TEMP%\strikescope-jvm.txt" 2>nul

if not defined VER exit /b 0
set "MAJOR="
for /f "tokens=1 delims=._-" %%m in ("!VER!") do set "MAJOR=%%m"
if not defined MAJOR exit /b 0
if !MAJOR! GEQ 17 (
  set "JAVA=%~1\bin\java.exe"
  set "JAVAW=%~1\bin\javaw.exe"
)
exit /b 0
