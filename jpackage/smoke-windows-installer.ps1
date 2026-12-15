param(
    [Parameter(Mandatory = $true)][string]$Msi,
    [Parameter(Mandatory = $true)][string]$BaselineMsi
)
$ErrorActionPreference = 'Stop'
# This test installs/uninstalls packages. Never run it on a developer/player's machine.
if ($env:GITHUB_ACTIONS -ne 'true' -or -not $env:RUNNER_TEMP) {
    throw 'Installation smoke tests are restricted to disposable GitHub Actions runners.'
}
$installer = New-Object -ComObject WindowsInstaller.Installer
$workspace = Join-Path $env:RUNNER_TEMP ('counselor-msi-' + [guid]::NewGuid())
$null = New-Item -ItemType Directory -Path $workspace
$Msi = (Resolve-Path -LiteralPath $Msi).Path
$BaselineMsi = (Resolve-Path -LiteralPath $BaselineMsi).Path

function Product-Code([string]$Package) {
    $database = $installer.OpenDatabase($Package, 0)
    $view = $database.OpenView('SELECT `Value` FROM `Property` WHERE `Property`=''ProductCode''')
    try { $null = $view.Execute(); $record = $view.Fetch(); $record.StringData(1) }
    finally { $null = $view.Close() }
}
function Run-Msi([string]$Operation, [string]$Package, [string]$Name, [string[]]$Properties = @()) {
    Write-Output "Running MSI scenario: $Name"
    $log = Join-Path $workspace ($Name + '.log')
    $arguments = @($Operation, ('"' + $Package + '"'), '/qn', '/norestart', '/L*v', ('"' + $log + '"')) + $Properties
    $process = Start-Process msiexec.exe -ArgumentList $arguments -WindowStyle Hidden -Wait -PassThru
    if ($process.ExitCode -notin @(0, 3010)) { throw "MSI $Name failed with $($process.ExitCode); see $log" }
}
function Assert-Location([string]$Code, [string]$Expected) {
    $location = $installer.ProductInfo($Code, 'InstallLocation')
    if ($location.TrimEnd('\') -ne $Expected.TrimEnd('\')) { throw "Installation folder mismatch. Expected '$Expected'; registered '$location'." }
    if (-not (Test-Path -LiteralPath (Join-Path $location 'Counselor.exe'))) { throw 'Installed launcher missing' }
}
$currentCode = Product-Code $Msi
$baselineCode = Product-Code $BaselineMsi
try {
    # First install with no properties: defaults, normal uninstall.
    Run-Msi '/i' $Msi 'fresh-default'
    Assert-Location $currentCode (Join-Path $env:ProgramFiles 'Counselor')
    Run-Msi '/x' $currentCode 'remove-default'

    # Upgrade an older release in a custom folder without supplying INSTALLDIR again.
    $custom = Join-Path $workspace 'Previous custom folder'
    Run-Msi '/i' $BaselineMsi 'baseline-custom' @('INSTALLDIR="' + $custom + '"')
    Assert-Location $baselineCode $custom
    $sentinel = Join-Path $custom 'player-orders-sentinel.txt'
    Set-Content -LiteralPath $sentinel -Value 'Keep player files'
    Run-Msi '/i' $Msi 'upgrade-reuse'
    Assert-Location $currentCode $custom
    if ($installer.ProductState($baselineCode) -ne -1) { throw 'Old product registration survived the upgrade' }
    if ((Get-Content -LiteralPath $sentinel -Raw).Trim() -ne 'Keep player files') { throw 'Player file changed during upgrade' }
    Run-Msi '/x' $currentCode 'remove-upgrade'

    # An explicitly requested folder takes priority over the remembered one.
    Run-Msi '/i' $BaselineMsi 'baseline-override' @('INSTALLDIR="' + $custom + '"')
    $override = Join-Path $workspace 'Explicit new folder'
    Run-Msi '/i' $Msi 'upgrade-override' @('INSTALLDIR="' + $override + '"')
    Assert-Location $currentCode $override
    Run-Msi '/x' $currentCode 'remove-override'
    Write-Output "PASS: default install, older-release custom-folder upgrade, player-file retention, explicit folder override and uninstall. Logs: $workspace"
} finally {
    foreach ($code in @($currentCode, $baselineCode)) {
        if ($installer.ProductState($code) -ne -1) { Run-Msi '/x' $code ('cleanup-' + $code.Trim('{}')) }
    }
}
