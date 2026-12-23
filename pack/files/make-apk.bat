@echo off
setlocal
chcp 65001 >nul
rem Put your export's www folder next to this file and double-click it (or drop an export folder on it).
set "HOME_DIR=%~dp0."
"%~dp0runtime\bin\java" -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8 -cp "%~dp0lib\make-apk.jar;%~dp0lib\apksig.jar" MakeApk "%~1" "%HOME_DIR%"
set "RESULT=%ERRORLEVEL%"
if not defined MVOUYA_NO_PAUSE pause
exit /b %RESULT%
