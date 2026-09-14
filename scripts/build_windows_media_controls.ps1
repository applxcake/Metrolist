$ErrorActionPreference = "Stop"
$vswhere = Join-Path ${env:ProgramFiles(x86)} "Microsoft Visual Studio\Installer\vswhere.exe"
$vs = & $vswhere -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
if (-not $vs) { throw "MSVC C++ build tools were not found" }
$source = (Resolve-Path "desktopApp/src/windowsMain/cpp/metrolist_media_controls.cpp").Path
$external = Join-Path (Get-Location).Path "external/windows"
$resources = Join-Path (Resolve-Path "desktopApp/src/desktopMain/resources").Path "windows"
New-Item -ItemType Directory -Force -Path $external, $resources | Out-Null
$output = Join-Path $external "metrolist-media-controls.dll"
$symbols = Join-Path $external "metrolist-media-controls.pdb"
$command = "`"$vs\Common7\Tools\VsDevCmd.bat`" -arch=x64 && cl.exe /nologo /LD /EHsc /O2 /Zi /std:c++17 /DUNICODE /D_UNICODE `"$source`" /Fe:`"$output`" runtimeobject.lib ole32.lib /link /DEBUG:FULL /PDB:`"$symbols`""
cmd.exe /d /s /c $command
if ($LASTEXITCODE -ne 0) { throw "Windows media controls bridge compilation failed with exit code $LASTEXITCODE" }
if (-not (Test-Path $output -PathType Leaf)) { throw "Windows media controls bridge was not produced" }
if (-not (Test-Path $symbols -PathType Leaf)) { throw "Windows media controls symbols were not produced" }
Copy-Item $output (Join-Path $resources "metrolist-media-controls.dll") -Force

$library = [System.Runtime.InteropServices.NativeLibrary]::Load($output)
try {
    foreach ($symbol in @("metrolist_smtc_start", "metrolist_smtc_stop", "metrolist_smtc_update")) {
        [void][System.Runtime.InteropServices.NativeLibrary]::GetExport($library, $symbol)
    }
} finally {
    [System.Runtime.InteropServices.NativeLibrary]::Free($library)
}
