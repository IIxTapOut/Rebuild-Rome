#!/bin/bash
# gt.sh pattern classes… : runs game tests, prints a short summary only
cd /home/claude/rebuild-rome; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; pat=$1; shift
: > /tmp/gametests.log; setsid tools/gametests.sh "$@" > /tmp/gt.out 2>&1 &
sleep 4; for i in $(seq 1 114); do pgrep -f tools/gametests.sh >/dev/null || break; sleep 5; done
grep -a "$pat" /tmp/gametests.log | sed 's/.*RebuildRome\/\]: //' | awk '!s[$0]++' | cut -c1-300 | tail -${N:-25}
grep -a "failed at\|required tests\|error:" /tmp/gametests.log | awk '!s[$0]++' | cut -c1-330 | tail -12; date +%T
