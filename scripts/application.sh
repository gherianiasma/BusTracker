#!/bin/sh
# Application unique BusTracker FSS (après scripts/build.sh)
cd "$(dirname "$0")/.." || exit 1
[ -f bustracker-app/target/BusTracker.jar ] || { echo "Lancez d'abord scripts/build.sh"; exit 1; }
exec java -jar bustracker-app/target/BusTracker.jar "$@"
