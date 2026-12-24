@echo off
rem ============================================================
rem  RPG Maker MV -> OUYA : makes a signed APK of your game
rem
rem  Put these next to this file, then double-click it:
rem
rem    www\             NEEDED. The folder made by RPG Maker MV:
rem                     File > Deployment > Web browsers.
rem    banner.png       The big picture of the game in the OUYA
rem                     menu. PNG, 732x412.
rem                     Without it: a plain "MV" picture.
rem    icon.png         The small icon. PNG, square, 192x192.
rem                     Without it: the project's icon
rem                     (www\icon\icon.png).
rem
rem  It then asks the name, version, build number and package
rem  name of your game. The answers are already filled in: press
rem  Enter. They are kept in settings\ for your next update.
rem
rem  Music and sounds come from www\audio. They must be .m4a,
rem  which RPG Maker MV exports (.rpgmvm if encrypted). This
rem  tool lists the sounds that are only there as .ogg.
rem
rem  The APK goes to out\, your signing key to signing\
rem  (keep a copy of that folder and of settings\!).
rem  You can also drop an export folder on this file: the
rem  pictures are then read from there.
rem ============================================================
setlocal
chcp 65001 >nul
title RPG Maker MV to OUYA
set "HOME_DIR=%~dp0."
"%~dp0runtime\bin\java" -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8 -cp "%~dp0lib\make-apk.jar;%~dp0lib\apksig.jar" MakeApk "%~1" "%HOME_DIR%"
set "RESULT=%ERRORLEVEL%"
if not defined MVOUYA_NO_PAUSE pause
exit /b %RESULT%
