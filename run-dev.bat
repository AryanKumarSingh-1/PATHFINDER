@echo off
setlocal
call "%~dp0scripts\process-osm.bat"
if errorlevel 1 exit /b %errorlevel%
start "PATHFINDER X - Java API" cmd /k "cd /d ""%~dp0"" && mvnw.cmd compile exec:java"
start "PATHFINDER X - Vite UI" cmd /k "cd /d ""%~dp0frontend"" && npm run dev"
