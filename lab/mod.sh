#!/bin/sh
# Compiles the mod with plain javac against the class path that `./gradlew modPath` wrote. Nothing of the game is started.
set -e
cd "$(dirname "$0")/.."; sh lab/quick.sh build; O=out/mod; rm -rf $O; mkdir -p $O
javac -proc:none -nowarn -Xmaxerrs ${ERRS:-30} -d $O -cp "out/quick/classes:$(cat out/mod.cp)" $(find src/main/java -name '*.java'); echo "the mod compiles: $(find $O -name '*.class' | wc -l | tr -d ' ') classes"
L=out/lattice; rm -rf $L; mkdir -p $L
javac -nowarn -d $L -cp "$O:out/quick/classes:$(ls libs/singularity-iteration-core-*.jar | tail -1):$(cat out/mod.cp)" $(find src/lattice/java -name '*.java'); echo "the lattice part compiles"
