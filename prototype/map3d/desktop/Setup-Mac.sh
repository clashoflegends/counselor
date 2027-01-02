#!/bin/bash
set -euo pipefail
script_dir="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)"
preview_root="$(CDPATH= cd -- "$script_dir/.." && pwd -P)"
source "$script_dir/mac-common.sh"
map3d_mac_java
platform_root="$preview_root/local/$MAP3D_PLATFORM"
mkdir -p "$platform_root"
stage="$(mktemp -d "$platform_root/.dependencies.XXXXXX")"
cleanup() {
    case "$stage" in "$platform_root"/.dependencies.*) rm -rf -- "$stage" ;; esac
}
trap cleanup EXIT
echo "Preparing pinned $MAP3D_PLATFORM dependencies; this step downloads the optional engine."
mvn -q -s "$script_dir/maven-settings.xml" "-Dmaven.repo.local=$preview_root/local/maven-cache" \
    -f "$script_dir/pom.xml" "-P$MAP3D_PLATFORM" dependency:copy-dependencies "-DoutputDirectory=$stage/libs"
python3 "$script_dir/mac_runtime.py" --platform "$MAP3D_PLATFORM" --check-libs "$stage/libs"
native_jar=("$stage/libs/jcef-natives-$MAP3D_PLATFORM-"*.jar)
[[ ${#native_jar[@]} -eq 1 && -f "${native_jar[0]}" ]] || { echo 'Expected one pinned Mac native JAR.' >&2; exit 1; }
python3 "$script_dir/mac_runtime.py" --platform "$MAP3D_PLATFORM" --jar "${native_jar[0]}" --destination "$platform_root/jcef-natives"
if [[ -e "$platform_root/desktop-libs" ]]; then
    python3 "$script_dir/mac_runtime.py" --platform "$MAP3D_PLATFORM" --check-libs "$platform_root/desktop-libs"
else
    mv -- "$stage/libs" "$platform_root/desktop-libs"
fi
mkdir -p "$platform_root/desktop-classes"
"$MAP3D_JAVAC" -encoding UTF-8 -cp "$platform_root/desktop-libs/*" -d "$platform_root/desktop-classes" "$script_dir"/src/main/java/map3d/desktop/*.java
classpath="$platform_root/desktop-classes:$platform_root/desktop-libs/*"
"$MAP3D_JAVA" -cp "$classpath" map3d.desktop.HostPolicyCheck
# Never call CefAppBuilder.install on Mac: it removes quarantine attributes.
# JcefCredits uses skipInstallation=true on the verified, already extracted bundle.
"$MAP3D_JAVA" "${MAP3D_MAC_FLAGS[@]}" -cp "$classpath" map3d.desktop.JcefCredits \
    "$platform_root/jcef-natives" "$platform_root/runtime-notices"
echo 'Mac runtime prepared. No quarantine attributes or signatures were changed.'
