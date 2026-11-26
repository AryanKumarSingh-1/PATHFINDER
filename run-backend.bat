@echo off
setlocal
cd /d "%~dp0"
call scripts\process-osm.bat
if errorlevel 1 goto failed
call mvnw.cmd compile exec:java
if errorlevel 1 goto failed
exit /b 0
:failed
pause
exit /b 1
