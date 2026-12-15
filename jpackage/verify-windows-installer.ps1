param(
    [Parameter(Mandatory = $true)][string]$Msi,
    [string]$BaselineMsi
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
