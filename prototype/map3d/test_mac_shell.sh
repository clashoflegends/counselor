#!/bin/bash
# Tests only shell policy using fake JVM output; does not claim a Mac runtime test.
set -euo pipefail
root="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)"
source "$root/desktop/mac-common.sh"
unset JAVA_HOME
uname() { if [[ "${1:-}" == -s ]]; then printf 'Darwin\n'; else printf 'arm64\n'; fi; }
java() { printf '    os.arch = %s\n    java.specification.version = %s\n' "$MAP3D_TEST_ARCH" "$MAP3D_TEST_VERSION"; }
MAP3D_TEST_VERSION=21
MAP3D_TEST_ARCH=x86_64
map3d_mac_java
[[ "$MAP3D_PLATFORM" == macosx-amd64 ]] # Intel JVM on an ARM machine (Rosetta).
MAP3D_TEST_ARCH=aarch64
map3d_mac_java
[[ "$MAP3D_PLATFORM" == macosx-arm64 ]]
[[ ${#MAP3D_MAC_FLAGS[@]} -eq 6 ]]
MAP3D_TEST_ARCH=ppc
if map3d_mac_java 2>/dev/null; then echo 'Unsupported Java architecture accepted' >&2; exit 1; fi
MAP3D_TEST_ARCH=arm64
MAP3D_TEST_VERSION=17
if map3d_mac_java 2>/dev/null; then echo 'Unsupported JDK accepted' >&2; exit 1; fi
echo 'Mac shell policy checks passed: Rosetta, ARM, JVM flags, unsupported architecture/JDK.'
