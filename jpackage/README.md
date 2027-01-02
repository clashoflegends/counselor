# Windows installer

## Bundled optional3D

Windows MSI/portable and the current Apple Silicon DMG build include a sealed,
verified3D runtime archive in a fresh packaging input. Players do not install a
second ZIP, Python, Maven or Java runtime.3D remains off by default and the usual
map-style selection enables it after restart. The separate ZIP-install controls
are hidden in bundled applications; source/manual installations retain them.

Runtime API3 includes ten pinned Java libraries and the extracted Chromium files.
The native distribution JAR is verified and retained only in the build cache,
avoiding a second copy of the native payload in player packages. Python files,
desktop probes and companion launchers are not shipped. API1/API2 runtime add-ons
must be updated together with the matching core; source/NetBeans startup is unchanged.

The archive is intentional: jpackage recursively adds input JARs to the launch
classpath, and Mac app packaging signs native content. Keeping the native payload
sealed preserves child-loader isolation and its verified bytes. The normal MSI/DMG
authoring, file associations and Windows quick-install UI remain in place.

On a3D-enabled startup, Counselor verifies the package binding and archive hash,
then materializes the exact runtime into a dedicated per-user cache. It writes
nothing into Program Files/the application bundle. Warm starts reuse verified
immutable generations; damaged cache files are left untouched and a fresh verified
generation is used instead. A lock bounds concurrent initialization. Missing or
damaged bundled files fall back to2D; old manual runtimes cannot override them.
Cache retention is conservative; no automatic deletion of older generations.

Build with `python jpackage/prepare_map3d.py --input dist --output build/jpackage-input`
after the normal Ant JAR build. `--prepared` reuses verified native dependencies;
compilation still happens in private build directories. `--runtime-zip` accepts a
trusted matching payload for offline packaging. The original dist stays unchanged.
Use that new input for Windows/macOS jpackage. Linux and the platform-independent
JAR ZIP keep their current2D contents. Runtime selection follows Java's architecture;
no new Intel-Mac runner or native Linux support is introduced here.

`verify_map3d_image.py --image <app-image>` checks generated launcher/manifest
classpaths and the full sealed payload without loading Chromium. On macOS,
`--dmg <dmg>` mounts the final disk image read-only, verifies the packaged bytes
and EGF association, and detaches it. Actual Mac rendering/signing/Gatekeeper/Retina
and Cmd-Q still need player QA. These build helpers never publish a release.

## Existing installer flow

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
./jpackage/verify-windows-installer.ps1 -Msi ./installer/Counselor-version.msi -RequireBundled3D
```

The bundle check requires exactly one archive/binding at the application paths,
and only the15 core application JARs outside it. Omit `-RequireBundled3D` when
checking an older2D-only installer. The baseline upgrade comparison remains valid
for those older releases. This check only reads MSI tables; it runs no installer
or custom action.

The packaging workflow also tests fresh install/uninstall, upgrading release 2.1.952 in a custom
folder, preserving exact config/order bytes, retaining data after new-version uninstall, changing
the target folder, and recovering after an injected upgrade failure. These installation
tests run only on disposable GitHub Actions runners; their script deliberately refuses local use.

Visual QA before release: normal fresh installation and an older-version upgrade must each require
only Install / Update and Finish. Check Customize/back/folder changes, Cancel, standard repair/remove,
UAC, and file-in-use handling. Check Windows display scaling and confirm that no preparation window
flashes before the first page. Silent smoke tests and MSI table checks do not prove visual behavior.
