#!/bin/sh
# The quick loop: engine, tests and laboratory with plain javac, no Gradle.   quick.sh build | test [Class ...] | lab ARGS
set -e
cd "$(dirname "$0")/.."
LIB="${ATLAS_LIB:-$HOME/.gradle/caches/modules-2/files-2.1/org.junit.jupiter/junit-jupiter-api/5.10.2/fb55d6e2bce173f35fd28422e7975539621055ef/junit-jupiter-api-5.10.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.junit.jupiter/junit-jupiter-engine/5.10.2/f1f8fe97bd58e85569205f071274d459c2c4f8cd/junit-jupiter-engine-5.10.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.junit.platform/junit-platform-commons/1.10.2/3197154a1f0c88da46c47a9ca27611ac7ec5d797/junit-platform-commons-1.10.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.junit.platform/junit-platform-engine/1.10.2/d53bb4e0ce7f211a498705783440614bfaf0df2e/junit-platform-engine-1.10.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.junit.platform/junit-platform-launcher/1.10.2/8125dd29e847ca274dd1a7a9ca54859acc284cb3/junit-platform-launcher-1.10.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.opentest4j/opentest4j/1.3.0/152ea56b3a72f655d4fd677fc0ef2596c3dd5e6e/opentest4j-1.3.0.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.apiguardian/apiguardian-api/1.1.2/a231e0d844d2721b0fa1b238006d15c6ded6842a/apiguardian-api-1.1.2.jar:$HOME/.gradle/caches/modules-2/files-2.1/org.joml/joml/1.10.5/22566d58af70ad3d72308bab63b8339906deb649/joml-1.10.5.jar}"
O=out/quick; mkdir -p $O; SRC="src/engine src/lab ${NOTEST-src/test}"
if [ ! -f $O/.stamp ] || [ -n "$(find src/engine src/lab src/test -name '*.java' -newer $O/.stamp | head -1)" ]; then
  rm -rf $O/classes; javac -nowarn -Xmaxerrs 8 -d $O/classes -cp "$LIB" $(find $SRC -name '*.java'); touch $O/.stamp
fi
case "$1" in
  test) shift; exec java -Xmx1500m -cp "$O/classes:$LIB" com.miophas.atlas.QuickTests "$@" ;;
  lab) shift; exec java -Xmx${HEAP:-2g} -cp "$O/classes:$LIB" com.miophas.atlas.lab.Lab "$@" ;;
esac
