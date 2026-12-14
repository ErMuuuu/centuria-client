#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
if [[ $(uname -s) != Linux ]]; then
    echo 'This script is for Linux.' >&2
    exit 1
fi
if [[ -z ${JAVA_HOME:-} && -x /usr/lib/jvm/java-21-openjdk/bin/java ]]; then
    export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
fi
if [[ -z ${JAVA_HOME:-} ]]; then
    for candidate in "$PWD"/.tools/jdk-21*; do
        if [[ -x "$candidate/bin/javac" ]]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}java
if ! command -v "$java_bin" >/dev/null 2>&1; then
    echo 'JDK 21 is required: sudo pacman -S --needed jdk21-openjdk' >&2
    exit 1
fi
java_version=$("$java_bin" -version 2>&1)
if [[ ! $java_version =~ version\ \"21[.\"] ]]; then
    echo 'JDK 21 is required. Set JAVA_HOME to a JDK 21 installation.' >&2
    exit 1
fi
export GRADLE_USER_HOME=${GRADLE_USER_HOME:-"$PWD/.gradle-user-home"}
exec ./gradlew :features-runtime:build :launcher:installDist :launcher:jpackage --configure-on-demand --console=plain "$@"
