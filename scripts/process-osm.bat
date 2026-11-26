@echo off
setlocal
cd /d "%~dp0\.."
rem The fourth input is display-only context and never enters nodes.json, edges.json, or GraphManager.
call mvnw.cmd compile "-Dexec.args=data/raw/srm-neerukonda-osm-20261111.osm data/processed frontend/public/map-data data/raw/srm-neerukonda-visual-context-20261111.osm 5.0" exec:java@process-osm
if errorlevel 1 exit /b %errorlevel%
endlocal
