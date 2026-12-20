#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
# Run in isolation, reversing order on the second pass to limit time drift.
for round in 1 2; do
  variants=(typeparam trackedparam)
  if [[ $round == 2 ]]; then variants=(trackedparam typeparam); fi
  for v in "${variants[@]}"; do
    dest="$PWD/jvm/$v/app/jmh"
    mkdir -p "$dest"
    "${MILL:-mill}" "$v.bench.runJmh" -foe true -prof gc -t 1 -f 2 \
      -wi 3 -i 5 -w 300ms -r 300ms -jvmArgs '-Xms512m -Xmx512m' \
      -rf json -rff "$dest/$round.json" >"$dest/$round.log" 2>&1 || {
        tail -40 "$dest/$round.log"; exit 1;
      }
    echo "$v round $round finished"
  done
done
