#!/bin/bash
# go.sh last_shot < commands : appends to the console and waits for the last picture
R=/home/claude/rebuild-rome; cat > /tmp/go.in; for n in $(grep "^shot " /tmp/go.in | awk '{print $2}'); do rm -f $R/run/screenshots/$n.png; done; cat /tmp/go.in >> $R/run/autotest.cmd
for i in $(seq 1 ${T:-110}); do [ -f $R/run/screenshots/$1.png ] && break; pgrep -f fml.modFolders >/dev/null || { echo CLIENT GONE; break; }; sleep 5; done; sleep 2
grep -a "RebuildRome.*ERROR\|Unreported\|Encountered an unexp" $R/build/autotest.log | tail -3 | cut -c1-240
