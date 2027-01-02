#!/bin/sh
# Pictures without the game.   shoot.sh still OUTDIR SPEC.json | film OUT.mp4 RATE SPEC.json | eval CODE
cd "$(dirname "$0")/.."; mkdir -p out/lab
[ out/lab/studio -nt lab/studio.swift ] || swiftc -O -o out/lab/studio lab/studio.swift 2>/dev/null || exit 1
exec out/lab/studio "lab/web:src/main/resources/assets/si_atlas/shaders/atlas:out/lab" studio.html "$@"
