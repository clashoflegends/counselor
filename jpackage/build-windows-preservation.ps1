param([string]$ResourceDirectory = "$PSScriptRoot/win-resources")
$ErrorActionPreference = 'Stop'
$vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio/Installer/vswhere.exe'
$visualStudio = & $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
if (-not $visualStudio) { throw 'Visual C++ build tools are required for the installer preservation helper.' }
$developerCommand = Join-Path $visualStudio 'Common7/Tools/VsDevCmd.bat'
$output = (Resolve-Path -LiteralPath $ResourceDirectory).Path
$source = Join-Path $PSScriptRoot 'PreserveUserData.cpp'
$objectDirectory = Join-Path $PSScriptRoot '../build/installer-native'
$null = New-Item -ItemType Directory -Force -Path $objectDirectory
$objectDirectory = (Resolve-Path -LiteralPath $objectDirectory).Path
$command = '""{0}" -no_logo -arch=x64 >nul && cl /nologo /LD /std:c++17 /EHsc /W4 /WX /MT /DUNICODE /D_UNICODE /Fo"{1}\PreserveUserData.obj" /Fe"{2}\CounselorPreserveData.dll" "{3}" /link msi.lib bcrypt.lib shell32.lib ole32.lib"' -f $developerCommand,$objectDirectory,$output,$source
& $env:ComSpec /d /s /c $command
if ($LASTEXITCODE -ne 0) { throw 'Native preservation helper compilation failed.' }
