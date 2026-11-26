@echo off
setlocal
cd /d "%~dp0"

if not exist "frontend\package-lock.json" (
  echo Frontend lockfile missing. Run npm install inside frontend first.
  pause
  exit /b 1
)

pushd frontend
call npm ci
if errorlevel 1 goto frontend_fail
popd

call scripts\process-osm.bat
if errorlevel 1 goto backend_fail

pushd frontend
call npm run build
if errorlevel 1 goto frontend_fail
popd

call mvnw.cmd clean package
if errorlevel 1 goto backend_fail
call mvnw.cmd exec:java
if errorlevel 1 goto backend_fail
exit /b 0

:frontend_fail
popd
pause
exit /b 1

:backend_fail
pause
exit /b 1
