@echo off
setlocal
REM ============================================================
REM  One-button OUYA APK build (Windows)
REM  Needs: JDK 11 or 17 (JAVA_HOME set) + Android SDK (ANDROID_HOME
REM  set, or sdk.dir in local.properties) with platform 30 and
REM  build-tools 30.0.3 installed.
REM
REM  build.bat "C:\path\to\export"  (or drop the export folder on it)
REM  builds that folder. Without a folder: app\src\main\assets\www.
REM ============================================================

set "GAME="
if not "%~1"=="" set GAME="-Pgame=%~f1"
cd /d "%~dp0"

REM This Gradle only works with Java 11 to 17: look for one if JAVA_HOME is something else.
echo "%JAVA_HOME%" | findstr /r "jdk-1[1-7]" >nul || for /d %%J in ("%ProgramFiles%\Microsoft\jdk-17*" "%ProgramFiles%\Eclipse Adoptium\jdk-17*" "%ProgramFiles%\Java\jdk-17*") do set "JAVA_HOME=%%~J"

if "%~1"=="" if not exist "app\src\main\assets\www\index.html" (
    echo [ERROR] No game found!
    echo Paste your RPG Maker MV "Web browsers" export into:
    echo   app\src\main\assets\www\
    echo so that index.html sits directly in that folder,
    echo or run: build.bat "C:\path\to\your\export"
    exit /b 1
)

if exist "keystore.properties" (
    echo [INFO] keystore.properties found - building a SIGNED RELEASE APK...
    call "%~dp0gradlew.bat" assembleRelease %GAME%
    if errorlevel 1 exit /b 1
    if not exist dist mkdir dist
    copy /y "app\build\outputs\apk\release\app-release.apk" "dist\game-release.apk" >nul
    echo.
    echo [OK] dist\game-release.apk is ready. Sideload it with:
    echo   adb connect ^<ouya-ip^>:5555 ^&^& adb install -r dist\game-release.apk
) else (
    echo [INFO] No keystore.properties - building a DEBUG APK (installs fine on the OUYA^)...
    call "%~dp0gradlew.bat" assembleDebug %GAME%
    if errorlevel 1 exit /b 1
    if not exist dist mkdir dist
    copy /y "app\build\outputs\apk\debug\app-debug.apk" "dist\game-debug.apk" >nul
    echo.
    echo [OK] dist\game-debug.apk is ready. Sideload it with:
    echo   adb connect ^<ouya-ip^>:5555 ^&^& adb install -r dist\game-debug.apk
)
endlocal
