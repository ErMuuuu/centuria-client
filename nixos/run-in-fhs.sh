set -euo pipefail
mode=launch
case ${1:-} in
    --help|-h|'')
        echo 'Usage: centuria-nixos [--check|--install-shortcuts] /absolute/path/to/extracted/Centuria [launcher arguments]'
        echo 'Keep the complete Linux or NixOS archive extracted. No user data is copied into the Nix store.'
        exit 0 ;;
    --check) mode=check; shift ;;
    --install-shortcuts) mode=shortcuts; shift ;;
esac
if [[ $# -lt 1 || $1 != /* ]]; then
    echo 'An absolute path to the extracted Centuria folder is required.' >&2
    exit 2
fi
root=$(realpath -e -- "$1")
shift
if [[ -x "$root/app/bin/Centuria Launcher" ]]; then
    image="$root/app"
elif [[ -x "$root/bin/Centuria Launcher" ]]; then
    image="$root"
else
    echo 'No Centuria application image was found. Extract the entire archive first.' >&2
    exit 2
fi
if [[ ! -x "$image/lib/runtime/bin/java" || ! -f "$image/lib/app/Centuria Launcher.cfg" ]]; then
    echo 'The Centuria application image is incomplete.' >&2
    exit 2
fi
case $mode in
    check)
        "$image/lib/runtime/bin/java" -version
        for native in "$image/bin/Centuria Launcher" "$image/lib/runtime/lib/libawt_xawt.so" "$image/lib/runtime/lib/libfontmanager.so"; do
            if [[ ! -f $native ]]; then echo 'A required runtime library is missing.' >&2; exit 1; fi
            result=$(LD_LIBRARY_PATH="$image/lib/runtime/lib/server:$image/lib/runtime/lib:${LD_LIBRARY_PATH:-}" ldd "$native" 2>&1) || { echo "$result" >&2; exit 1; }
            if [[ $result == *'not found'* ]]; then echo "$result" >&2; exit 1; fi
        done
        echo 'Centuria bundled Java, native executable, X11 and font linkage checks passed inside the NixOS runtime.'
        exit 0 ;;
    shortcuts)
        if [[ ! -f "$root/Install-Shortcuts.sh" || ! -f "$root/Centuria-Client.sh" ]]; then
            echo 'Shortcut installation requires the complete portable archive.' >&2
            exit 2
        fi
        exec bash "$root/Install-Shortcuts.sh" "$@" ;;
esac
if [[ -z ${DISPLAY:-} ]]; then
    echo 'Centuria needs an X11 or XWayland desktop session. Enable XWayland in your compositor.' >&2
    exit 1
fi
# JavaFX 21 uses the GTK/X11 path. Minecraft inherits the display and FHS namespace.
export GDK_BACKEND=x11
unset _JPACKAGE_LAUNCHER
cd -- "$image"
exec "$image/bin/Centuria Launcher" "$@"
