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
function Run-Msi([string]$Operation, [string]$Package, [string]$Name, [string[]]$Properties = @(), [int[]]$ExpectedCodes = @(0, 3010)) {
    Write-Output "Running MSI scenario: $Name"
    $log = Join-Path $workspace ($Name + '.log')
    $arguments = @($Operation, ('"' + $Package + '"'), '/qn', '/norestart', '/L*v', ('"' + $log + '"')) + $Properties
    $process = Start-Process msiexec.exe -ArgumentList $arguments -WindowStyle Hidden -Wait -PassThru
    if ($process.ExitCode -notin $ExpectedCodes) { throw "MSI $Name failed with $($process.ExitCode); see $log" }
}
function Write-PlayerFiles([string]$Folder) {
    # Synthetic data only: tests encoding, exact bytes and multiple files without logging contents.
    [IO.File]::WriteAllBytes((Join-Path $Folder 'properties.config'), [byte[]](239,187,191,108,97,110,103,117,97,103,101,61,112,116,13,10,35,32,195,167))
    $orders = Join-Path $Folder 'My orders/subfolder'
    $null = New-Item -ItemType Directory -Force -Path $orders
    [IO.File]::WriteAllBytes((Join-Path $orders 'saved-orders.egf'), [byte[]](0,1,2,3,128,255))
    Set-Content -LiteralPath (Join-Path $Folder 'player-orders-sentinel.txt') -Value 'Keep player files'
    $hashes = @{}
    foreach ($relative in @('properties.config','My orders/subfolder/saved-orders.egf','player-orders-sentinel.txt')) {
        $hashes[$relative] = (Get-FileHash -LiteralPath (Join-Path $Folder $relative) -Algorithm SHA256).Hash
    }
    return $hashes
}
function Assert-PlayerFiles([string]$Folder, [hashtable]$Hashes) {
    foreach ($relative in $Hashes.Keys) {
        if ((Get-FileHash -LiteralPath (Join-Path $Folder $relative) -Algorithm SHA256).Hash -ne $Hashes[$relative]) {
            throw 'Player file contents changed during upgrade/uninstall/rollback'
        }
    }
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
    $hashes = Write-PlayerFiles $custom
    Run-Msi '/i' $Msi 'upgrade-reuse'
    Assert-Location $currentCode $custom
    if ($installer.ProductState($baselineCode) -ne -1) { throw 'Old product registration survived the upgrade' }
    Assert-PlayerFiles $custom $hashes
    Run-Msi '/x' $currentCode 'remove-upgrade'
    Assert-PlayerFiles $custom $hashes

    # An explicitly requested folder takes priority over the remembered one.
    Run-Msi '/i' $BaselineMsi 'baseline-override' @('INSTALLDIR="' + $custom + '"')
    $hashes = Write-PlayerFiles $custom
    $override = Join-Path $workspace 'Explicit new folder'
    Run-Msi '/i' $Msi 'upgrade-override' @('INSTALLDIR="' + $override + '"')
    Assert-Location $currentCode $override
    Assert-PlayerFiles $override $hashes
    Run-Msi '/x' $currentCode 'remove-override'
    Assert-PlayerFiles $override $hashes

    # Inject a failure into a disposable copy only, after old removal/file installation but before
    # forward restore. This exercises rollback recovery without shipping a test-only failure switch.
    $failureMsi = Join-Path $workspace 'failure.msi'
    Copy-Item -LiteralPath $Msi -Destination $failureMsi
    $failureDb = $installer.OpenDatabase($failureMsi, 1)
    foreach ($sql in @(
        'INSERT INTO `CustomAction` (`Action`,`Type`,`Target`) VALUES (''CounselorInjectedFailure'',19,''CI injected failure'')',
        'INSERT INTO `InstallExecuteSequence` (`Action`,`Condition`,`Sequence`) VALUES (''CounselorInjectedFailure'',''1'',6598)'
    )) {
        $view=$failureDb.OpenView($sql)
        try { $null=$view.Execute() }
        finally { $null=$view.Close(); $null=[Runtime.InteropServices.Marshal]::FinalReleaseComObject($view) }
    }
    $null = $failureDb.Commit()
    $null = [Runtime.InteropServices.Marshal]::FinalReleaseComObject($failureDb)
    Run-Msi '/i' $BaselineMsi 'baseline-rollback' @('INSTALLDIR="' + $custom + '"')
    $hashes = Write-PlayerFiles $custom
    Run-Msi '/i' $failureMsi 'injected-failure' @() @(1603)
    Assert-PlayerFiles $custom $hashes
    Assert-Location $baselineCode $custom
    Run-Msi '/x' $baselineCode 'remove-rollback-baseline'
    Write-Output "PASS: default install, legacy custom-folder upgrade, byte-identical properties.config/player files, explicit folder override, non-destructive new uninstall and rollback recovery. Logs: $workspace"
} finally {
    foreach ($code in @($currentCode, $baselineCode)) {
        if ($installer.ProductState($code) -ne -1) { Run-Msi '/x' $code ('cleanup-' + $code.Trim('{}')) }
    }
}
