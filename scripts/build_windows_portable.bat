@echo off
setlocal enabledelayedexpansion

set ROOT_DIR=%~dp0..
set DIST_DIR=%ROOT_DIR%\dist
set BUILD_DIR=%ROOT_DIR%\composeApp\build\compose\binaries\main\app\Metrolist
set PORTABLE_ZIP=%DIST_DIR%\Metrolist-Windows-Portable.zip

echo Building Windows distribution...
call gradlew.bat :composeApp:createWindowsPortable --no-daemon %*

if exist "%PORTABLE_ZIP%" (
    echo Windows portable package created: %PORTABLE_ZIP%
) else (
    echo Failed to create portable package
    exit /b 1
)
