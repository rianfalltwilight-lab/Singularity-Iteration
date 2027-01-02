#!/bin/bash
# Exports buildings with a run each, several at a time.   works.sh [NAME ...]
cd "$(dirname "$0")/.."; lab/quick.sh build || exit 1
all=("helios 0 190 1:start 100:demand=1e9 150:stop" "combine 0 80 1:start 0:capacity=4e6 0:stored=1e5 0:demand=9000" "combine:combine2 1 100 1:start 0:capacity=8e6 0:stored=1e5 0:demand=24000" "garden 1 80 0:capacity=1e9" "pillar 0 120 0:capacity=5e10 0:stored=5e9 0:feed=3e7 60:feed=0 60:demand=3e7" "prometheus 0 90 1:start 0:stored=1e10" "piston 0 20 0:capacity=1e6 0:stored=0" "daedalus 0 90 1:start 0:stored=1e9" "hyperion 0 60 1:start 0:stored=1e9" "vulcan 0 80 1:start 0:capacity=2e7 0:stored=1e6 0:demand=40000" "hermes 0 60 1:start 0:stored=1e9" "tethys 0 90 0:capacity=4e9 0:stored=2.6e9 0:feed=3e6 50:feed=0 50:demand=3e6")
for w in "${all[@]}"; do set -- $w; n=${1%%:*} o=${1##*:} l=$2 s=$3; shift 3; [ ${#PICK} -gt 0 ] && [[ " $PICK " != *" $o "* ]] && continue; [ -f "src/engine/java/com/miophas/atlas/engine/works/$(tr a-z A-Z <<<${n:0:1})${n:1}.java" ] || continue
  lab/quick.sh lab export $n $l out/lab/$o & lab/quick.sh lab run $n $l "$*" $s out/lab/$o > /dev/null & done; wait
