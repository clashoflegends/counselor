# Optional embedded 3D map

Counselor's experimental 3D map uses Three.js/WebGL2 inside an isolated JCEF
component in the existing map slot. It shares the application's Java runtime,
map selection, order pickers and game rules. The normal 2D map remains the default
and fallback. Choose **3D view (experimental)** in the map-style setting and
restart once when requested. F10 switches between the integrated view and 2D.

## Player installation

Supported Windows and macOS packages bundle the matching native renderer.
Players do not need Python, Maven, a separately installed browser or another Java
runtime. The verified runtime is extracted to a per-user cache. Normal installs
hide the developer runtime-install controls. There is no companion application.

Chromium renders the current 3D view. Browser extensions, external navigation and
runtime downloads are unnecessary. JavaScript receives a validated visible-map
snapshot and sends semantic hex IDs back; Java validates all order input.

## Development

Use JDK21 and the ordinary Counselor Ant or Maven build. Keep NetBeans Run/Debug
and project settings unchanged. Optional classes remain isolated from the core.
From the project root on Windows:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File prototype/map3d/desktop/Setup-Desktop.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File prototype/map3d/Build-Embedded.ps1
```

Setup verifies pinned downloads, extracts native files offline and collects
notices from that exact Chromium build. The native distribution JAR stays in the
verified build cache; it is not shipped beside the extracted files. Compilation
does not launch a window. Use normal Counselor startup or NetBeans afterward.

On Mac, run `bash prototype/map3d/desktop/Setup-Mac.sh` followed by
`bash prototype/map3d/Build-Embedded.sh`. Setup selects the Java
architecture and verifies extraction, modes and native links without removing
quarantine. Use existing launcher/module flags; Windows extraction is not a Mac
setup substitute. Actual Mac/Gatekeeper/Retina/Cmd-Q QA still needs a Mac.

Python is only for development, packaging and tests. Browser tests additionally
use Playwright and Pillow. None of these tools is shipped to players.

## Packaging

`jpackage/prepare_map3d.py` compiles fresh optional classes and builds the sealed
platform runtime for the normal installer pipeline, separate from the core build.
`pack_optional.py`, `pack_mac.py` and `runtime_bundle.py` provide shared verified
packaging. Legacy evaluation ZIP output is developer tooling, not the normal
player installation flow.

Runtime API3 requires ten exact pinned Java libraries and the verified extracted
native files. Older API1/API2 add-ons need an update with the matching core.
The source/build cache retains eleven artifacts for offline setup; its native
archive is also excluded from the running renderer classloader. Hashes, platform
checks and third-party notices remain mandatory. Never package reports, orders,
credentials or player configuration.

## Regression tools

- `test_embedded.py --regular`: ordinary bootstrap, isolated native renderer,
  hidden Swing peers, shared selection/Hex Info, reload and shutdown.
- `test_embedded.py --regular --highlight-only`: multi-character location cells
  and shared map events, using a suitable private fixture.
- `test_live.py --interactive`: headless browser/Java protocol, picker changes,
  replay, suspension and rejected-input feedback.
- `test_preview.py`: picking, pan/zoom, terrain, markers, planning and appearance.
- `test_packaging.py`, `test_mac_runtime.py`, `test_mac_shell.sh`: packaging and
  platform contracts.

`serve.py`, `ExportMapScene.java` and `Start-Preview.ps1` remain developer-only
snapshot/browser tools used by the tests. Exact-runtime credits still use a
small hidden-window helper, not a separate player viewer. Native tests track
only their own helper processes and never show windows without authorization.

Three.js **0.183.0**, MIT, is vendored unmodified for offline use. Keep
`vendor/LICENSE` and `vendor/SOURCES.json`. Artwork is original procedural
geometry. The map uses no art packs, remote fonts, analytics or CDNs.

Visual inspiration: https://felixturner.github.io/hex-map-wfc/article/.
Its map-generation algorithm is not used; reports remain authoritative.
