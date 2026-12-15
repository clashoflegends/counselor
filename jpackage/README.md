# Windows installer

Normal installation or upgrade: double-click the MSI, click **Install / Update**, then **Finish**.
Windows administrator approval and exceptional file-in-use/error dialogs remain Windows Installer's
responsibility. Setup does not automatically launch Counselor or restart Windows.

**Customize** opens the folder picker and returns to the first page. An upgrade searches the
registered launcher component for the existing folder before removing the old product. An explicit
`INSTALLDIR` takes priority. Fresh installations use the usual Program Files default.

Release gate: an actual upgrade from 2.1.952 retains the custom folder but fails the player-file
retention check. The older MSI recursively removes extra files inside its installation folder during
uninstall. This includes settings if stored there. Keep the smoke test failing until preservation is
resolved; files outside the installation folder are outside that removal scope. The new wizard is
not release-ready on the strength of its UI/table checks alone.

Unattended installation remains available:

```powershell
msiexec /i "Counselor-version.msi" /passive /norestart
# Use /quiet instead of /passive to also hide the progress window.
```

`win-resources/main.wxs.stock` is the untouched JDK template used by the upstream drift guard.
`main.wxs` adds artwork and includes `CounselorUI.wxi`. Keep `--win-dir-chooser` in the build: it
enables linking the WiX UI extension; the generated stock wizard itself is not referenced.

Read-only validation of a built MSI (Windows PowerShell or PowerShell 7):

```powershell
./jpackage/verify-windows-installer.ps1 -Msi ./installer/Counselor-version.msi
```

The packaging workflow also tests fresh install/uninstall, upgrading release 2.1.952 in a custom
folder, retaining an unowned player file, and overriding the previous folder. These installation
tests run only on disposable GitHub Actions runners; their script deliberately refuses local use.

Visual QA before release: normal fresh installation and an older-version upgrade must each require
only Install / Update and Finish. Check Customize/back/folder changes, Cancel, standard repair/remove,
UAC, and file-in-use handling. Check Windows display scaling and confirm that no preparation window
flashes before the first page. Silent smoke tests and MSI table checks do not prove visual behavior.
