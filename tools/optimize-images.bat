@echo off
setlocal
REM ============================================================
REM  OUYA image optimizer (Windows) — needs pngquant in PATH
REM  (https://pngquant.org — free, offline TinyPNG equivalent)
REM  Usage: optimize-images.bat "path\to\your\game\img"
REM
REM  Quantizes every PNG to 8-bit palette (60-80%% smaller with
REM  no visible loss). Re-encodes in place (make a backup!).
REM ============================================================

where pngquant >nul 2>nul || (echo [ERROR] pngquant not found in PATH - get it at https://pngquant.org & exit /b 1)
if "%~1"=="" (echo Usage: %~nx0 "path\to\game\img" & exit /b 1)
if not exist "%~1" (echo [ERROR] Folder not found: %~1 & exit /b 1)

for /r "%~1" %%F in (*.png) do (
    pngquant --force --skip-if-larger --speed 1 --ext .png "%%F" 2>nul
    echo   %%~nxF
)
echo.
echo [OK] Done.
endlocal
