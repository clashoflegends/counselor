param(
    [Parameter(Mandatory=$true)][string]$Egf,
    [int]$Port = 8765,
    [switch]$ExportOnly
)
$ErrorActionPreference = 'Stop'
$previewRoot = $PSScriptRoot
$clientRoot = (Resolve-Path (Join-Path $previewRoot '../..')).Path
$inputEgf = (Resolve-Path -LiteralPath $Egf).Path
if (-not $inputEgf.EndsWith('.egf', [StringComparison]::OrdinalIgnoreCase)) { throw 'Select an EGF results file.' }
if (-not (Test-Path (Join-Path $clientRoot 'build/classes/control/services/map3d/MapSceneSnapshot.class'))) {
    throw 'Build Counselor with ant jar first (JDK 21).'
}
$classDir = Join-Path $previewRoot '.classes'
$localDir = Join-Path $previewRoot 'local'
$workDir = Join-Path $localDir 'export-work'
New-Item -ItemType Directory -Force -Path $classDir,$workDir | Out-Null
$classpath = "$clientRoot/build/classes;$clientRoot/dist/lib/*"
& javac -encoding UTF-8 -cp $classpath -d $classDir (Join-Path $previewRoot 'ExportMapScene.java') (Join-Path $previewRoot 'RangeBackend.java')
if ($LASTEXITCODE -ne 0) { throw 'Exporter compilation failed.' }
$inputHash = (Get-FileHash -LiteralPath $inputEgf).Hash
Push-Location $workDir
try {
    & java --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.lang.reflect=ALL-UNNAMED --add-opens java.base/java.text=ALL-UNNAMED --add-opens java.base/java.util.concurrent=ALL-UNNAMED -cp "$classDir;$classpath" ExportMapScene $inputEgf (Join-Path $localDir 'scene.json')
    if ($LASTEXITCODE -ne 0) { throw 'Map export failed.' }
} finally { Pop-Location }
if ((Get-FileHash -LiteralPath $inputEgf).Hash -ne $inputHash) { throw 'Input EGF unexpectedly changed.' }
if ($ExportOnly) { return }
Write-Host 'Open the printed address in a browser. Keep this process running; Ctrl+C stops it.'
& python (Join-Path $previewRoot 'serve.py') --port $Port
