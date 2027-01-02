$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT' -or [System.Runtime.InteropServices.RuntimeInformation]::OSArchitecture -ne 'X64') {
    throw 'This evaluation setup currently supports Windows x64 only.'
}
$previewRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$cacheDir = Join-Path $previewRoot 'local/maven-cache'
$libDir = Join-Path $previewRoot 'local/desktop-libs'
$classDir = Join-Path $previewRoot 'local/desktop-classes'
New-Item -ItemType Directory -Force -Path $libDir,$classDir | Out-Null
Write-Host 'Preparing the optional desktop engine (about 180 MB of downloads).'
& mvn -q -s (Join-Path $PSScriptRoot 'maven-settings.xml') "-Dmaven.repo.local=$cacheDir" -f (Join-Path $PSScriptRoot 'pom.xml') -Pwindows-amd64 dependency:copy-dependencies "-DoutputDirectory=$libDir"
if ($LASTEXITCODE -ne 0) { throw 'Desktop dependency download failed.' }
& python (Join-Path $PSScriptRoot 'verify_windows.py') $libDir
if ($LASTEXITCODE -ne 0) { throw 'Pinned desktop dependency verification failed.' }
$sources = Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/main/java/map3d/desktop') -Filter '*.java' | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -cp "$libDir/*" -d $classDir @sources
if ($LASTEXITCODE -ne 0) { throw 'Desktop prototype compilation failed.' }
& java -cp "$classDir;$libDir/*" map3d.desktop.HostPolicyCheck
if ($LASTEXITCODE -ne 0) { throw 'Desktop policy checks failed.' }
& java -cp "$classDir;$libDir/*" map3d.desktop.NativeRuntimeSetup (Join-Path $previewRoot 'local/jcef-natives')
if ($LASTEXITCODE -ne 0) { throw 'Offline native preparation failed.' }
& java -cp "$classDir;$libDir/*" map3d.desktop.JcefCredits (Join-Path $previewRoot 'local/jcef-natives') (Join-Path $previewRoot 'local/runtime-notices')
if ($LASTEXITCODE -ne 0) { throw 'Offline runtime notice extraction failed.' }
Write-Host 'Desktop prototype prepared. Native libraries and their licenses remain in the ignored local folder.'
