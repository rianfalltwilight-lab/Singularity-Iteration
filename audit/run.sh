#!/bin/sh
# The energy account and the building survey of the mod, looked at from outside. Reads the core JARs in libs; starts no game.   audit/run.sh
cd "$(dirname "$0")/.."; R=$PWD; [ -f out/mod.cp ] || ./gradlew --offline -q modPath; J=${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}/bin
for v in 0.1.11.479 0.1.11.487; do
  cp="$R/libs/singularity-iteration-core-$v.jar:$(tr ':' '\n' < out/mod.cp | grep -v singularity-iteration-core | paste -sd: -)"; d=out/audit/$v; mkdir -p $d
  $J/javac -proc:none -nowarn -cp "$cp" -d $d $(find audit -name '*.java') || exit 1; echo "== $v"
  for m in runtime.energy.facility.LedgerAudit api.multiblock.mega.SurveyAudit; do (cd out/audit && $J/java -Xmx600m -cp "$R/$d:$cp" com.miophas.singularity_iteration.core.$m) || exit 1; done
done
