@echo off
cd /d "%~dp0"
if exist "runtime\bin\javaw.exe" (
  start "" "runtime\bin\javaw.exe" -cp "lib\*" com.osumania.core.Main
  exit /b 0
)
where javaw >nul 2>nul
if errorlevel 1 (
  echo Java was not found on this computer.
  echo Install Java 17 or newer, or put a Java folder named "runtime" next to this file.
  pause
  exit /b 1
)
start "" javaw -cp "lib\*" com.osumania.core.Main
