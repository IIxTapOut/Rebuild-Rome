#!/bin/bash
# restart.sh [world] : quits the client, compiles, starts it in a new drawn world (or opens the world given)
cd /home/claude/rebuild-rome; pkill -f fml.modFolders; for i in $(seq 1 40); do pgrep -f fml.modFolders >/dev/null || break; sleep 1; done; pkill -9 -f fml.modFolders
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; ./gradlew classes testClasses --no-daemon -q 2>&1 | grep -A3 "error:" && exit 1
pkill -f GradleDaemon; : > run/autotest.cmd; : > build/autotest.log
(setsid nohup python3 /tmp/client.py "$1" 4600m -Drebuildrome.autotest.mare=true > /tmp/client.out 2>&1 &)
for i in $(seq 1 100); do grep -aq "logged in with entity" build/autotest.log && break; sleep 4; done
cat >> run/autotest.cmd <<'X'
wait 100
cmd time set 2500
cmd weather clear 1000000
cmd gamerule doDaylightCycle false
cmd gamerule doMobSpawning false
cmd gamemode spectator @a
far 12
X
date
