# Embedded renderer build support

The player path is the embedded map in ordinary Counselor. See the
[parent README](../README.md). The standalone companion and multi-mode desktop
probe have been retired.

- `Setup-Desktop.ps1`: verify Windows build inputs, extract native files offline
  with the Windows-only `NativeRuntimeSetup`, then collect exact-runtime notices.
- `Setup-Mac.sh`: verify native extraction and file modes for the Java architecture
  without invoking upstream quarantine removal.
- `EmbeddedEngine`, `NativePlatform`, `HostPolicy`: installed runtime classes.
- `JcefCredits`, `HiddenBrowserWindow`: build-only license extraction using hidden
  peers; the helper remains necessary for this purpose.
- `HostPolicyCheck`, `NativePlatformCheck`: build/platform checks.
- `owned_processes.py`: test-only Windows descendant tracking and cleanup;
  never inspect command lines or terminate unrelated processes.

The distribution JAR remains a setup-cache input. Runtime packages carry the
extracted native files and ten pinned Java libraries instead of duplicating the
archive. Python/Maven are build tools, not player prerequisites.

Use the parent `test_embedded.py --regular` for actual integrated startup,
interaction and shutdown checks. There is no desktop-probe UI.
