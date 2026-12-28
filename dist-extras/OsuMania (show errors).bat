@echo off
cd /d "%~dp0"
echo Running OsuMania with a visible console so errors can be read...
if exist "runtime\bin\java.exe" (
  "runtime\bin\java.exe" -cp "lib\*" com.osumania.core.Main
) else (
  java -cp "lib\*" com.osumania.core.Main
)
echo.
echo OsuMania closed. Exit code: %errorlevel%
pause
