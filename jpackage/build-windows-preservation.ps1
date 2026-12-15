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
$commandFile = Join-Path $objectDirectory 'compile.cmd'
$commands = @(
    '@echo off',
    ('call "{0}" -no_logo -arch=x64 >nul' -f $developerCommand),
    'if errorlevel 1 exit /b 1',
    ('cl /nologo /LD /std:c++17 /EHsc /W4 /WX /MT /DUNICODE /D_UNICODE /Fo"{0}\PreserveUserData.obj" /Fe"{1}\CounselorPreserveData.dll" "{2}" /link msi.lib bcrypt.lib shell32.lib ole32.lib uuid.lib' -f $objectDirectory,$output,$source),
    'exit /b %errorlevel%'
)
[IO.File]::WriteAllLines($commandFile, $commands, [Text.Encoding]::Default)
& $commandFile
if ($LASTEXITCODE -ne 0) { throw 'Native preservation helper compilation failed.' }
