param(
    [Parameter(Mandatory = $true)][string]$Msi,
    [string]$BaselineMsi,
    [switch]$RequireBundled3D
)
$ErrorActionPreference = 'Stop'
$installer = New-Object -ComObject WindowsInstaller.Installer
$database = $installer.OpenDatabase((Resolve-Path -LiteralPath $Msi).Path, 0)

function Read-Rows($Db, [string]$Sql, [int]$Columns) {
    $view = $Db.OpenView($Sql)
    try {
        $null = $view.Execute()
        while ($record = $view.Fetch()) {
            $values = @(for ($i = 1; $i -le $Columns; $i++) { $record.StringData($i) })
            ,$values
        }
    } finally { $null = $view.Close() }
}
function Assert-Count([string]$Sql, [int]$Expected, [string]$Message) {
    $rows = @(Read-Rows $database $Sql 1)
    if ($rows.Count -ne $Expected) { throw "$Message (expected $Expected, found $($rows.Count))" }
}

# Inspect the real MSI, not just the source XML. Never starts an installation or opens UI.
Assert-Count "SELECT ``Action`` FROM ``InstallUISequence`` WHERE ``Action``='CounselorWelcomeDlg' AND ``Condition``='NOT Installed'" 1 'Welcome page missing'
Assert-Count "SELECT ``Action`` FROM ``InstallUISequence`` WHERE ``Action``='PrepareDlg'" 0 'Preparation flash returned'
Assert-Count "SELECT ``Dialog_`` FROM ``ControlEvent`` WHERE ``Dialog_``='CounselorWelcomeDlg' AND ``Control_``='Install'" 1 'Install must have exactly one event'
Assert-Count "SELECT ``Dialog_`` FROM ``ControlEvent`` WHERE ``Dialog_``='CounselorWelcomeDlg' AND ``Control_``='Install' AND ``Event``='EndDialog' AND ``Argument``='Return'" 1 'Install must start execution directly'
Assert-Count "SELECT ``Dialog_`` FROM ``ControlEvent`` WHERE ``Dialog_``='CounselorWelcomeDlg' AND ``Control_``='Customize' AND ``Event``='NewDialog' AND ``Argument``='InstallDirDlg'" 1 'Customize unavailable'
Assert-Count "SELECT ``Dialog_`` FROM ``ControlEvent`` WHERE ``Dialog_``='InstallDirDlg' AND ``Control_``='Next' AND ``Event``='NewDialog' AND ``Argument``='CounselorWelcomeDlg'" 1 'Custom folder must return to welcome'
Assert-Count "SELECT ``Dialog_`` FROM ``ControlEvent`` WHERE ``Dialog_``='ExitDialog' AND ``Control_``='Finish' AND ``Event``='EndDialog' AND ``Argument``='Return'" 1 'Finish must close directly'
Assert-Count "SELECT ``Property`` FROM ``Property`` WHERE ``Property``='REBOOT' AND ``Value``='ReallySuppress'" 1 'Automatic reboots must be suppressed'
foreach ($table in @('InstallUISequence', 'InstallExecuteSequence')) {
    Assert-Count "SELECT ``Action`` FROM ``$table`` WHERE ``Action``='CounselorUsePreviousDirectory' AND ``Condition``='NOT INSTALLDIR AND COUNSELOR_PREVIOUS_DIR'" 1 'Folder reuse must respect explicit INSTALLDIR'
    $sequence = @(Read-Rows $database "SELECT ``Action``, ``Sequence`` FROM ``$table``" 2)
    $order = @{}
    foreach ($row in $sequence) { $order[$row[0]] = [int]$row[1] }
    if ($order.CounselorUsePreviousDirectory -le $order.AppSearch -or
        $order.CounselorUsePreviousDirectory -ge $order.CostInitialize) { throw 'Folder lookup must precede directory costing' }
    if ($table -eq 'InstallExecuteSequence' -and $order.CounselorUsePreviousDirectory -ge $order.RemoveExistingProducts) {
        throw 'Previous folder must be read before uninstalling the old version'
    }
}
$locator = @(Read-Rows $database "SELECT ``ComponentId``, ``Type`` FROM ``CompLocator`` WHERE ``Signature_``='CounselorPreviousDirectory'" 2)
Assert-Count "SELECT ``Name`` FROM ``Binary`` WHERE ``Name``='CounselorPreserveData'" 1 'Preservation helper missing'
foreach ($file in @(Read-Rows $database 'SELECT `FileName` FROM `File`' 1)) {
    if (($file[0] -split '\|')[-1] -ieq 'properties.config') { throw 'The installer must never package a player configuration file' }
}
if ($RequireBundled3D) {
    $directories = @{}
    foreach ($row in @(Read-Rows $database 'SELECT `Directory`, `Directory_Parent`, `DefaultDir` FROM `Directory`' 3)) {
        $directories[$row[0]] = @($row[1], $row[2])
    }
    $componentDirectories = @{}
    foreach ($row in @(Read-Rows $database 'SELECT `Component`, `Directory_` FROM `Component`' 2)) { $componentDirectories[$row[0]] = $row[1] }
    $applicationFiles = @{}
    $bundleArchiveCount = 0; $bundleBindingCount = 0
    foreach ($row in @(Read-Rows $database 'SELECT `FileName`, `Component_`, `FileSize` FROM `File`' 3)) {
        $fileName = ($row[0] -split '\|')[-1]
        if ($fileName -ieq 'map3d-runtime.zip') { $bundleArchiveCount++ }
        if ($fileName -ieq 'map3d-bundled.txt') { $bundleBindingCount++ }
        $parts = @(); $directory = $componentDirectories[$row[1]]; $visited = @{}
        while ($directory -and $directory -ne 'INSTALLDIR') {
            if ($visited.ContainsKey($directory) -or !$directories.ContainsKey($directory)) { throw 'Invalid MSI directory hierarchy' }
            $visited[$directory] = $true
            $entry = $directories[$directory]
            $targetName = (($entry[1] -split ':')[0] -split '\|')[-1]
            if ($targetName -ne '.') { $parts = @($targetName) + $parts }
            $directory = $entry[0]
        }
        if ($directory -ne 'INSTALLDIR') { continue }
        $relative = (@($parts) + @(($row[0] -split '\|')[-1])) -join '/'
        if ($relative.StartsWith('app/', [StringComparison]::OrdinalIgnoreCase)) {
            if ($applicationFiles.ContainsKey($relative)) { throw 'Duplicate application file in MSI' }
            $applicationFiles[$relative] = [long]$row[2]
        }
    }
    if ($bundleArchiveCount -ne 1 -or $bundleBindingCount -ne 1) { throw 'The MSI must contain exactly one sealed 3D archive and binding' }
    if (!$applicationFiles.ContainsKey('app/map3d-runtime.zip') -or $applicationFiles['app/map3d-runtime.zip'] -le 0) {
        throw 'Bundled 3D archive missing from the application directory'
    }
    if (!$applicationFiles.ContainsKey('app/map3d-bundled.txt') -or $applicationFiles['app/map3d-bundled.txt'] -ne 130) {
        throw 'Bundled 3D binding missing or malformed in the application directory'
    }
    $expectedJars = @('app/PbmCounselor.jar', 'app/lib/apache-mime4j-core-0.8.13.jar', 'app/lib/commons-logging-1.3.4.jar',
        'app/lib/flatlaf-3.7.1.jar', 'app/lib/flatlaf-extras-3.7.1.jar', 'app/lib/httpclient-4.5.14.jar',
        'app/lib/httpcore-4.4.16.jar', 'app/lib/httpmime-4.5.14.jar', 'app/lib/jfreechart-1.5.6.jar',
        'app/lib/jsvg-2.0.0.jar', 'app/lib/PbmCommons.jar', 'app/lib/PbmPersistenceCommons.jar',
        'app/lib/reload4j-1.2.26.jar', 'app/lib/xpp3-1.1.4c.jar', 'app/lib/xstream-1.4.21.jar')
    $actualJars = @($applicationFiles.Keys | Where-Object { $_.EndsWith('.jar', [StringComparison]::OrdinalIgnoreCase) })
    if (@(Compare-Object ($expectedJars | Sort-Object) ($actualJars | Sort-Object)).Count) {
        throw 'Unexpected application JARs: optional runtime dependencies must remain inside the sealed archive'
    }
    Write-Output 'PASS: bundled 3D archive/binding at app paths; only the 15 core application JARs outside the archive.'
}
Assert-Count "SELECT ``Action`` FROM ``CustomAction`` WHERE ``Action``='CounselorBackupUserData' AND ``Target``='BackupUserData'" 1 'Upgrade backup missing'
$execute = @{}
foreach ($row in @(Read-Rows $database 'SELECT `Action`, `Sequence` FROM `InstallExecuteSequence`' 2)) {
    $execute[$row[0]] = [int]$row[1]
}
if ($execute.CounselorBackupUserData -le $execute.CostFinalize -or $execute.CounselorBackupUserData -ge $execute.RemoveExistingProducts) {
    throw 'Backup must follow costing and precede old-product removal'
}
if ($execute.RemoveExistingProducts -le $execute.InstallInitialize -or $execute.CounselorRollbackUserData -le $execute.RemoveExistingProducts) {
    throw 'Upgrade removal and data recovery must participate in rollback'
}
if ($execute.CounselorRestoreUserData -le $execute.InstallFiles -or $execute.CounselorRestoreUserData -ge $execute.InstallFinalize) {
    throw 'Restore must follow file installation and precede transaction completion'
}
if ($execute.CounselorKeepPlayerFiles -ge $execute.WixRemoveFoldersEx) { throw 'Recursive removal must be disabled before scheduling it' }
$clear = @(Read-Rows $database "SELECT ``Source``, ``Target`` FROM ``CustomAction`` WHERE ``Action``='CounselorKeepPlayerFiles'" 2)
$recursive = @(Read-Rows $database 'SELECT `Property` FROM `WixRemoveFolderEx`' 1)
if ($clear.Count -ne 1 -or $recursive.Count -ne 1 -or $clear[0][0] -ne $recursive[0][0] -or $clear[0][1] -ne '[COUNSELOR_EMPTY]') {
    throw 'jpackage changed its recursive-removal property; update preservation before shipping'
}
if ($locator.Count -ne 1 -or [int]$locator[0][1] -ne 1) { throw 'The launcher component key path is a file; its parent directory must be returned' }
# A Signature row would change this from returning the parent folder to searching for a file.
$signatureTable = @(Read-Rows $database 'SELECT `Name` FROM `_Tables` WHERE `Name`=''Signature''' 1)
if ($signatureTable.Count) {
    Assert-Count "SELECT ``Signature`` FROM ``Signature`` WHERE ``Signature``='CounselorPreviousDirectory'" 0 'Folder lookup must not have a file signature'
}
$guid = $locator[0][0]
Assert-Count "SELECT ``Component`` FROM ``Component`` WHERE ``ComponentId``='$guid' AND ``Directory_``='INSTALLDIR'" 1 'Launcher component identity changed; update the legacy folder lookup'
Assert-Count "SELECT ``Property`` FROM ``AppSearch`` WHERE ``Property``='COUNSELOR_PREVIOUS_DIR' AND ``Signature_``='CounselorPreviousDirectory'" 1 'Folder lookup is not connected to AppSearch'
$secure = @(Read-Rows $database "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='SecureCustomProperties'" 1)
if ('INSTALLDIR' -notin ($secure[0][0] -split ';') -or 'COUNSELOR_PREVIOUS_DIR' -notin ($secure[0][0] -split ';')) {
    throw 'Upgrade folder must survive elevation'
}
if ($BaselineMsi) {
    $baseline = $installer.OpenDatabase((Resolve-Path -LiteralPath $BaselineMsi).Path, 0)
    $oldComponent = @(Read-Rows $baseline "SELECT ``Component`` FROM ``Component`` WHERE ``ComponentId``='$guid' AND ``Directory_``='INSTALLDIR'" 1)
    if ($oldComponent.Count -ne 1) { throw 'Previous MSI does not contain the expected launcher identity' }
    $upgrade = @(Read-Rows $database "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='UpgradeCode'" 1)
    $oldUpgrade = @(Read-Rows $baseline "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='UpgradeCode'" 1)
    if ($upgrade[0][0] -ne $oldUpgrade[0][0]) { throw 'UpgradeCode changed: the old MSI would not be upgraded' }
}
Write-Output 'PASS: direct Install/Finish, optional customization, no preparation flash, upgrade-folder lookup and reboot policy.'
