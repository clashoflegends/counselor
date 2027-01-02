#!/bin/bash
# Sourced by the opt-in Mac development scripts; no system configuration changes.
map3d_mac_java() {
    if [[ "$(uname -s)" != Darwin ]]; then echo 'This script requires macOS.' >&2; return 1; fi
    if [[ -n "${JAVA_HOME:-}" ]]; then
        MAP3D_JAVA="$JAVA_HOME/bin/java"
        MAP3D_JAVAC="$JAVA_HOME/bin/javac"
    else
        MAP3D_JAVA="$(command -v java)"
        MAP3D_JAVAC="$(command -v javac)"
    fi
    local properties arch version
    properties="$("$MAP3D_JAVA" -XshowSettings:properties -version 2>&1)"
    arch="$(printf '%s\n' "$properties" | awk '$1=="os.arch" && $2=="=" {print $3}')"
    version="$(printf '%s\n' "$properties" | awk '$1=="java.specification.version" && $2=="=" {print $3}')"
    if [[ "$version" != 21 ]]; then echo 'Use a JDK21 installation (JAVA_HOME).' >&2; return 1; fi
    case "$arch" in
        aarch64|arm64) MAP3D_PLATFORM=macosx-arm64 ;;
        amd64|x86_64) MAP3D_PLATFORM=macosx-amd64 ;;
        *) echo 'Unsupported Java architecture.' >&2; return 1 ;;
    esac
    MAP3D_MAC_FLAGS=(--add-opens java.desktop/sun.awt=ALL-UNNAMED
        --add-opens java.desktop/sun.lwawt=ALL-UNNAMED --add-opens java.desktop/sun.lwawt.macosx=ALL-UNNAMED)
}
