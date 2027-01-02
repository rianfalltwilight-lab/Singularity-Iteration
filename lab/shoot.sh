#!/bin/sh
# Pictures without the game.   shoot.sh still OUTDIR SPEC.json | film OUT.mp4 RATE SPEC.json | eval CODE
cd "$(dirname "$0")/.."; mkdir -p out/lab
[ out/lab/studio -nt lab/studio.swift ] || swiftc -O -o out/lab/studio lab/studio.swift 2>/dev/null || exit 1
exec out/lab/studio "lab/web:lab/web/land:src/main/resources/assets/si_atlas/textures/block:out/lab" studio.html "$@"
