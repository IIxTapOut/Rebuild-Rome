#!/bin/bash
# GameTests in a copy of the repository, so that one can go on working here.
#   tools/gametests.sh                    all of them (5-7 minutes)
#   tools/gametests.sh IndustryGameTests  one class only (about 2 minutes), or several: A B C
#   RR_ARGS=-PcityTerrains=48 tools/gametests.sh WorldgenPreviewTests   extra Gradle arguments
#   RR_COPY=b tools/gametests.sh …        a second one beside the first, with its own copy and log (/tmp/gametests-b.log)
# Result and log: /tmp/gametests.log. Never run it together with the client (2 cores, 8 GB).
here=$(cd "$(dirname "$0")/.." && pwd); copy=/tmp/rebuildrome-tests${RR_COPY:+-$RR_COPY}; log=/tmp/gametests${RR_COPY:+-$RR_COPY}.log
mkdir -p $copy && rm -rf $copy/src $copy/pack $copy/run/world      # a fresh world: provinces and tombs of earlier runs would count
cd "$here" && tar --exclude=.git --exclude=run/screenshots --exclude=run/logs --exclude=run/saves --exclude=run/journeymap --exclude=build/pack --exclude=build/libs -cf - . | tar -xf - -C $copy
if [ -n "$1" ]; then
  cd $copy/src/main/java/io/github/iixtapout/rebuildrome/gametest || exit 1
  for f in *.java; do case " $* " in *" ${f%.java} "*) ;; *) sed -i 's/^@GameTestHolder.*$//' "$f";; esac; done
fi
cd $copy && : > $log
timeout 3400 ./gradlew runGameTestServer --console=plain $RR_ARGS > $log 2>&1 &
job=$!
# Now and then a mod keeps the server alive after the last test: 30 s later it is stopped.
while kill -0 $job 2> /dev/null; do
  sleep 5
  if grep -aq "GAME TESTS COMPLETE" $log; then
    for i in 1 2 3 4 5 6; do kill -0 $job 2> /dev/null && sleep 5; done
    kill -0 $job 2> /dev/null && pkill -f "@$copy/build/moddev/gameTestServerRunVmArgs"
    break
  fi
done
wait $job
grep -a "required tests\|failed at\|error:" $log | tail -20
pgrep -f 'gameTestServerRunVmArgs|GradleWrapperMain|gradle-wrapper.jar' > /dev/null || ./gradlew --stop > /dev/null 2>&1      # not while another one is running
