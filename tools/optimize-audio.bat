@echo off
setlocal enabledelayedexpansion
REM ============================================================
REM  OUYA audio optimizer (Windows) — needs ffmpeg in PATH
REM  Usage: optimize-audio.bat "path\to\your\game\audio"
REM
REM  SE / ME / BGS are decoded ENTIRELY into RAM by the engine:
REM  mono 22.05 kHz cuts that memory by 4x with no audible loss
REM  on TV speakers. BGM is streamed, so it just gets a sane
REM  bitrate. Re-encodes in place (make a backup first!).
REM ============================================================

where ffmpeg >nul 2>nul || (echo [ERROR] ffmpeg not found in PATH & exit /b 1)
if "%~1"=="" (echo Usage: %~nx0 "path\to\game\audio" & exit /b 1)
set "AUDIO=%~1"
if not exist "%AUDIO%" (echo [ERROR] Folder not found: %AUDIO% & exit /b 1)

for %%D in (se me bgs) do (
    if exist "%AUDIO%\%%D" (
        echo === %%D: mono 22.05kHz ===
        for %%F in ("%AUDIO%\%%D\*.ogg") do (
            ffmpeg -v error -y -i "%%F" -ac 1 -ar 22050 -c:a libvorbis -q:a 3 "%%F.tmp.ogg" && move /y "%%F.tmp.ogg" "%%F" >nul
            echo   %%~nxF
        )
        for %%F in ("%AUDIO%\%%D\*.m4a") do (
            ffmpeg -v error -y -i "%%F" -ac 1 -ar 22050 -c:a aac -b:a 64k "%%F.tmp.m4a" && move /y "%%F.tmp.m4a" "%%F" >nul
            echo   %%~nxF
        )
    )
)

if exist "%AUDIO%\bgm" (
    echo === bgm ===
    for %%F in ("%AUDIO%\bgm\*.m4a") do (
        ffmpeg -v error -y -i "%%F" -ar 44100 -c:a aac -b:a 128k "%%F.tmp.m4a" && move /y "%%F.tmp.m4a" "%%F" >nul
        echo   %%~nxF
    )
    for %%F in ("%AUDIO%\bgm\*.ogg") do (
        ffmpeg -v error -y -i "%%F" -ar 44100 -c:a libvorbis -q:a 4 "%%F.tmp.ogg" && move /y "%%F.tmp.ogg" "%%F" >nul
        echo   %%~nxF
    )
)

echo.
echo [OK] Done. With OuyaAudioFix's default formats (BGM=m4a, SFX=ogg) you can
echo      now DELETE audio\bgm\*.ogg and audio\se^|me^|bgs\*.m4a as well.
endlocal
