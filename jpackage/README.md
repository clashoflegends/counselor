# Windows installer

Normal installation or upgrade: double-click the MSI, click **Install / Update**, then **Finish**.
Windows administrator approval and exceptional file-in-use/error dialogs remain Windows Installer's
responsibility. Setup does not automatically launch Counselor or restart Windows.

**Customize** opens the folder picker and returns to the first page. An upgrade searches the
registered launcher component for the existing folder before removing the old product. An explicit
`INSTALLDIR` takes priority. Fresh installations use the usual Program Files default.

Older MSI releases recursively remove their installation folder during uninstall. The new installer
first copies files not owned by the old package to a verified backup outside that folder, then
restores them after installation. This preserves `properties.config` byte for byte, along with nested
player files. A custom destination receives those files too. Configuration files are never bundled
in the MSI. An existing, different file in the destination causes the upgrade to fail safely rather
than overwrite it.

Backups remain in `%LOCALAPPDATA%\Clash of Legends\Counselor\Upgrade backups\` for recovery. Their
inventory and files are verified before restoration; file contents are never logged. Backup failure
stops before old-version removal. Rollback restores data to its old location. Future uninstallers
remove application-owned files without recursively removing extra player files.

Unattended installation remains available:

```powershell
msiexec /i "Counselor-version.msi" /passive /norestart
# Use /quiet instead of /passive to also hide the progress window.
```

`win-resources/main.wxs.stock` is the untouched JDK template used by the upstream drift guard.
`main.wxs` adds artwork and includes `CounselorUI.wxi` and `PreserveUserData.wxi`. Keep `--win-dir-chooser` in the build: it
enables linking the WiX UI extension; the generated stock wizard itself is not referenced.

Windows packaging also builds the small preservation DLL with Visual C++ Build Tools (already
installed on the hosted Windows runner). Run `./jpackage/build-windows-preservation.ps1` before
jpackage when building locally. This does not change the Ant/Maven application build or add a
runtime dependency to Counselor.

Read-only validation of a built MSI (Windows PowerShell or PowerShell 7):

```powershell
./jpackage/verify-windows-installer.ps1 -Msi ./installer/Counselor-version.msi
```

The packaging workflow also tests fresh install/uninstall, upgrading release 2.1.952 in a custom
folder, preserving exact config/order bytes, retaining data after new-version uninstall, changing
the target folder, and recovering after an injected upgrade failure. These installation
tests run only on disposable GitHub Actions runners; their script deliberately refuses local use.

Visual QA before release: normal fresh installation and an older-version upgrade must each require
only Install / Update and Finish. Check Customize/back/folder changes, Cancel, standard repair/remove,
UAC, and file-in-use handling. Check Windows display scaling and confirm that no preparation window
flashes before the first page. Silent smoke tests and MSI table checks do not prove visual behavior.
