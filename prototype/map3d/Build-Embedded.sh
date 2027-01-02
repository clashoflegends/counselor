#!/bin/bash
# Compile the optional embedded renderer; launch Counselor normally afterward.
set -euo pipefail
preview_root="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)"
client_root="$(CDPATH= cd -- "$preview_root/../.." && pwd -P)"
source "$preview_root/desktop/mac-common.sh"
map3d_mac_java
platform_root="$preview_root/local/$MAP3D_PLATFORM"
libraries="$platform_root/desktop-libs"
desktop_classes="$platform_root/desktop-classes"
extension_classes="$preview_root/.classes"
python3 "$preview_root/desktop/mac_runtime.py" --platform "$MAP3D_PLATFORM" --check-libs "$libraries"
mkdir -p "$desktop_classes" "$extension_classes"
"$MAP3D_JAVAC" -encoding UTF-8 -cp "$libraries/*" -d "$desktop_classes" \
    "$preview_root"/desktop/src/main/java/map3d/desktop/*.java
classpath="$client_root/build/classes:$client_root/lib/*:$libraries/*:$desktop_classes"
"$MAP3D_JAVAC" -encoding UTF-8 -cp "$classpath" -d "$extension_classes" \
    "$preview_root/RangeBackend.java" "$preview_root/MapLiveData.java" \
    "$preview_root/LiveMapServer.java" "$preview_root/LiveCounselor.java" \
    "$preview_root/EmbeddedCounselor.java"
echo 'Embedded renderer compiled. Use the normal Counselor or NetBeans entry point.'
