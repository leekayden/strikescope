@echo off
rem Console launcher: same app and the same Java 17+ detection as run.bat,
rem but keeps a console window so stack traces show up immediately.
call "%~dp0run.bat" --console
