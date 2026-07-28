@echo off
echo Building Metrolist WebView2 Helper...
dotnet publish -c Release -r win-x64 --self-contained true /p:PublishSingleFile=false /p:PublishTrimmed=false
if %ERRORLEVEL% equ 0 (
    echo Build successful!
    echo Copying all files to external folder...
    if not exist "..\external" mkdir "..\external"
    xcopy /Y /S "bin\Release\net8.0-windows\win-x64\publish\*.*" "..\external\"
    echo Done! All dependencies copied to external folder.
) else (
    echo Build failed. Please ensure .NET 8 SDK is installed.
)
pause
