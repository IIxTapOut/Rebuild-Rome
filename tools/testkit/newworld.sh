#!/bin/bash
# newworld.sh : installs the pack fresh into /tmp/inst090, starts it, makes a new Mare Nostrum world, prints how long that took
cd /home/claude/rebuild-rome; rm -rf /tmp/inst090/saves /tmp/inst090/mods/rebuildrome* /tmp/inst090/journeymap
python3 /tmp/inst.py build/pack/RebuildRome-0.9.2.mrpack /tmp/inst090 /tmp/mc 2>&1 | tail -1; python3 /tmp/prod.py /tmp/inst090; for i in $(seq 1 60); do grep -q "Game took" /tmp/inst090/out.log && break; sleep 4; done; sleep 8
python3 /tmp/click.py 800 350; sleep 8; python3 /tmp/click.py 620 456; sleep 1; python3 /tmp/click.py 803 40; sleep 2; python3 /tmp/sclick.py 560 164; sleep 2; date +%T; python3 /tmp/click.py 560 852
for i in $(seq 1 90); do grep -q "logged in with entity" /tmp/inst090/out.log && break; sleep 3; done; date +%T
