#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

if ! command -v javac >/dev/null || ! command -v java >/dev/null; then
    echo 'Java 17 (JDK) não encontrado. Instale com: sudo apt install openjdk-17-jdk-headless' >&2
    exit 1
fi

mkdir -p out
javac --release 17 -encoding UTF-8 -d out src/hardware/*.java src/so/*.java
exec java -cp out so.MarcOS "$@"
