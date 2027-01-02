param([switch]$Setup)
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Use the platform setup/build pipeline on this system.' }
$previewRoot = $PSScriptRoot
$clientRoot = (Resolve-Path (Join-Path $previewRoot '../..')).Path
if ($Setup) {
    & (Join-Path $previewRoot 'desktop/Setup-Desktop.ps1')
    if ($LASTEXITCODE -ne 0) { throw 'Optional renderer setup failed.' }
}
$libraries = Join-Path $previewRoot 'local/desktop-libs'
$desktopClasses = Join-Path $previewRoot 'local/desktop-classes'
$extensionClasses = Join-Path $previewRoot '.classes'
& python (Join-Path $previewRoot 'desktop/verify_windows.py') $libraries
if ($LASTEXITCODE -ne 0) { throw 'Pinned renderer build inputs are missing or changed.' }
New-Item -ItemType Directory -Force -Path $desktopClasses,$extensionClasses | Out-Null
$desktopSources = Get-ChildItem -LiteralPath (Join-Path $previewRoot 'desktop/src/main/java/map3d/desktop') -Filter '*.java'
& javac -encoding UTF-8 -cp "$libraries/*" -d $desktopClasses $desktopSources.FullName
if ($LASTEXITCODE -ne 0) { throw 'Embedded desktop compilation failed.' }
$classpath = "$clientRoot/build/classes;$clientRoot/lib/*;$libraries/*;$desktopClasses"
$extensionSources = 'RangeBackend','MapLiveData','LiveMapServer','LiveCounselor','EmbeddedCounselor' | ForEach-Object { Join-Path $previewRoot "$_.java" }
& javac -encoding UTF-8 -cp $classpath -d $extensionClasses $extensionSources
if ($LASTEXITCODE -ne 0) { throw 'Embedded bridge compilation failed.' }
Write-Output 'Embedded renderer compiled. Use the normal Counselor or NetBeans entry point.'
