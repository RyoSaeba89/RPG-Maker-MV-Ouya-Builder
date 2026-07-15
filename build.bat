@echo off
setlocal
REM ============================================================
REM  One-button OUYA APK build (Windows)
REM  Needs: JDK 11 or 17 (JAVA_HOME set) + Android SDK (ANDROID_HOME
REM  set, or sdk.dir in local.properties) with platform 30 and
REM  build-tools 30.0.3 installed.
REM ============================================================

cd /d "%~dp0"

if not exist "app\src\main\assets\www\index.html" (
    echo [ERROR] No game found!
    echo Paste your RPG Maker MV "Web browsers" export into:
    echo   app\src\main\assets\www\
    echo so that index.html sits directly in that folder.
    exit /b 1
)

if exist "keystore.properties" (
    echo [INFO] keystore.properties found - building a SIGNED RELEASE APK...
    call gradlew.bat assembleRelease
    if errorlevel 1 exit /b 1
    if not exist dist mkdir dist
    copy /y "app\build\outputs\apk\release\app-release.apk" "dist\game-release.apk" >nul
    echo.
    echo [OK] dist\game-release.apk is ready. Sideload it with:
    echo   adb connect ^<ouya-ip^>:5555 ^&^& adb install -r dist\game-release.apk
) else (
    echo [INFO] No keystore.properties - building a DEBUG APK (installs fine on the OUYA)...
    call gradlew.bat assembleDebug
    if errorlevel 1 exit /b 1
    if not exist dist mkdir dist
    copy /y "app\build\outputs\apk\debug\app-debug.apk" "dist\game-debug.apk" >nul
    echo.
    echo [OK] dist\game-debug.apk is ready. Sideload it with:
    echo   adb connect ^<ouya-ip^>:5555 ^&^& adb install -r dist\game-debug.apk
)
endlocal
