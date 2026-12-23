#!/bin/bash
# GameTests in a copy of the repository, so that one can go on working here.
#   tools/gametests.sh                    all of them (5-7 minutes)
#   tools/gametests.sh IndustryGameTests  one class only (about 2 minutes)
#   RR_ARGS=-PcityTerrains=48 tools/gametests.sh WorldgenPreviewTests   extra Gradle arguments
# Result and log: /tmp/gametests.log. Never run it together with the client (2 cores, 8 GB).
here=$(cd "$(dirname "$0")/.." && pwd); copy=/tmp/rebuildrome-tests
mkdir -p $copy && rm -rf $copy/src $copy/pack $copy/run/world      # a fresh world: provinces and tombs of earlier runs would count
cd "$here" && tar --exclude=.git --exclude=run/screenshots --exclude=run/logs --exclude=run/saves -cf - . | tar -xf - -C $copy
if [ -n "$1" ]; then
  cd $copy/src/main/java/io/github/iixtapout/rebuildrome/gametest || exit 1
  for f in *.java; do [ "$f" = "$1.java" ] || sed -i 's/^@GameTestHolder.*$//' "$f"; done
fi
cd $copy && : > /tmp/gametests.log
timeout 3400 ./gradlew runGameTestServer --console=plain $RR_ARGS > /tmp/gametests.log 2>&1 &
job=$!
# Now and then a mod keeps the server alive after the last test: 30 s later it is stopped.
while kill -0 $job 2> /dev/null; do
  sleep 5
  if grep -aq "GAME TESTS COMPLETE" /tmp/gametests.log; then
    for i in 1 2 3 4 5 6; do kill -0 $job 2> /dev/null && sleep 5; done
    kill -0 $job 2> /dev/null && pkill -f "@$copy/build/moddev/gameTestServerRunVmArgs"
    break
  fi
done
wait $job
grep -a "required tests\|failed at\|error:" /tmp/gametests.log | tail -20
./gradlew --stop > /dev/null 2>&1
