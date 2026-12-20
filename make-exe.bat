@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"

rem ======================================================================
rem  make-exe.bat  -  turns the project into  dist\Crania\Crania.exe
rem  The result contains its own Java, so it runs on a PC without Java.
rem  Needs: a JDK 17 or newer on this PC, and the libs folder (66 jars).
rem  By default the build has NO songs, scores, replays or settings, so it is safe to share.
rem  Run with the word withdata  (make-exe.bat withdata)  to copy your own songs, scores, replays and settings into it.
rem  Run with the word debug  (make-exe.bat debug)  to get a console window
rem  that shows error messages when the game does not start.
rem ======================================================================

set "APPNAME=Crania"
set "APPVERSION=1.0.21.0"
set "VENDOR=daNuubie Workz"
set "CREATOR=daNuubie"
set "DESCRIPTION=Crania - a rhythm game by %CREATOR%"
set "MAINCLASS=com.osumania.core.Main"
set "OUT=build\exe"
set "CONSOLE="
set "COPYDATA="
if /i "%~1"=="debug" set "CONSOLE=--win-console"
if /i "%~1"=="withdata" set "COPYDATA=1"
if /i "%~1"=="nodata" set "COPYDATA="
if /i "%~2"=="withdata" set "COPYDATA=1"
if /i "%~2"=="nodata" set "COPYDATA="
if /i "%~2"=="debug" set "CONSOLE=--win-console"

rem ---- use the newest version from the update log (assets\changelog.txt, line like  ## v1.0.21.0 | ...) ----
set "VERFOUND="
if exist "assets\changelog.txt" (
  for /f "tokens=2 delims= " %%V in ('findstr /b /c:"## v" "assets\changelog.txt"') do (
    if not defined VERFOUND (
      set "VERFOUND=1"
      set "APPVERSION=%%V"
    )
  )
)
if defined VERFOUND set "APPVERSION=!APPVERSION:~1!"

echo.
echo === Building %APPNAME%.exe  version %APPVERSION%  by %CREATOR% / %VENDOR% ===
echo.

rem ---- find a JDK with jpackage ----
set "JBIN="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jpackage.exe" set "JBIN=%JAVA_HOME%\bin\"
if not defined JBIN (
  where jpackage >nul 2>nul
  if errorlevel 1 (
    echo ERROR: no JDK with jpackage was found on this PC.
    echo Install a JDK 21, for example Eclipse Temurin 21 from https://adoptium.net
    echo then open a NEW command window and run this file again.
    goto :fail
  )
)

if not exist "src\main\java" (
  echo ERROR: run this file from the project folder, next to the src and assets folders.
  goto :fail
)
dir /b "libs\*.jar" >nul 2>nul
if errorlevel 1 (
  echo ERROR: the libs folder is missing or empty.
  echo Run  gradlew exportLibs  once with internet, or copy libs from your working project.
  goto :fail
)

rem ---- 1. compile ----
echo [1/4] Compiling the game...
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%\classes" "%OUT%\app"
if exist "%OUT%\sources.txt" del "%OUT%\sources.txt"
for /r "src\main\java" %%F in (*.java) do (
  set "P=%%F"
  set "P=!P:\=/!"
  >>"%OUT%\sources.txt" echo "!P!"
)
"%JBIN%javac" -encoding UTF-8 --release 17 -cp "libs\*" -d "%OUT%\classes" @%OUT%\sources.txt
if errorlevel 1 goto :fail

rem ---- 2. add the assets and make the jar ----
echo [2/4] Packing the game jar...
xcopy "assets" "%OUT%\classes" /e /y /q >nul
"%JBIN%jar" --create --file "%OUT%\app\crania.jar" --main-class %MAINCLASS% -C "%OUT%\classes" .
if errorlevel 1 goto :fail

rem ---- 3. copy only the Windows 64 bit libraries ----
echo [3/4] Copying libraries...
for %%J in (libs\*.jar) do (
  set "N=%%~nxJ"
  set "SKIP="
  echo !N!| findstr /i /c:"linux" /c:"macos" /c:"natives-windows-x86.jar" /c:"arm32" /c:"arm64" >nul && set "SKIP=1"
  if not defined SKIP copy /y "%%J" "%OUT%\app\" >nul
)

rem ---- 4. make the exe with its own Java ----
echo [4/4] Creating %APPNAME%.exe with jpackage, this takes a minute...
if exist "dist\%APPNAME%" rmdir /s /q "dist\%APPNAME%"
"%JBIN%jpackage" --type app-image --name %APPNAME% --app-version %APPVERSION% ^
  --input "%OUT%\app" --main-jar crania.jar --main-class %MAINCLASS% ^
  --icon "packaging\crania.ico" ^
  --vendor "%VENDOR%" --description "%DESCRIPTION%" ^
  --add-modules java.base,java.desktop,java.logging,java.management,java.naming,java.xml,jdk.unsupported ^
  --java-options "-Dfile.encoding=UTF-8" %CONSOLE% ^
  --dest dist
if errorlevel 1 goto :fail

mkdir "dist\%APPNAME%\songs" 2>nul

rem ---- same data as the game: songs, scores, replays, voice lines and your settings (only with:  make-exe.bat withdata) ----
if defined COPYDATA (
  echo Copying your songs, scores, replays, voice lines and settings...
  for %%D in (songs scores replays voice) do (
    if exist "%%D" xcopy "%%D" "dist\%APPNAME%\%%D\" /e /y /q /i >nul
  )
  if exist "%USERPROFILE%\.prefs\osumania" (
    mkdir "dist\%APPNAME%\.prefs" 2>nul
    copy /y "%USERPROFILE%\.prefs\osumania" "dist\%APPNAME%\.prefs\osumania" >nul
  )
)
powershell -NoProfile -Command "Compress-Archive -Path 'dist\%APPNAME%' -DestinationPath 'dist\%APPNAME%.zip' -Force"
if errorlevel 1 (
  echo WARNING: the zip file could not be made. The folder dist\%APPNAME% is fine, zip it yourself.
)

echo.
echo ===========================================================
echo  Done.   dist\%APPNAME%\%APPNAME%.exe
echo  Zip to share:   dist\%APPNAME%.zip
echo  Keep the whole %APPNAME% folder together, put it somewhere you can write
echo  to, such as Desktop or Documents, not Program Files.
echo ===========================================================
echo.
explorer "dist\%APPNAME%"
pause
exit /b 0

:fail
echo.
echo Build failed. Read the messages above.
pause
exit /b 1
