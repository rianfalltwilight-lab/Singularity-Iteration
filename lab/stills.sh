#!/bin/sh
# Pictures of large scenes, each in a page of its own so that no memory piles up.   stills.sh OUTDIR SPEC.json
cd "$(dirname "$0")/.."; n=$(python3 -c "import json,sys;d=json.load(open(sys.argv[1]));[json.dump([e],open('%s.%d'%(sys.argv[1],i),'w')) for i,e in enumerate(d)];print(len(d))" "$2")
i=0; while [ $i -lt $n ]; do sh lab/shoot.sh still "$1" "$2.$i" || exit 1; i=$((i+1)); done
