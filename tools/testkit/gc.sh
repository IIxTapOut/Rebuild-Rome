#!/bin/bash
# gc.sh "message" : commit and push everything but pyc
cd /home/claude/rebuild-rome; git status --short | grep "^ M.*pyc" | awk '{print $2}' | xargs -r git checkout -q --; rm -rf tools/world/__pycache__
git add -A -- . ':!*.pyc'; git -c user.name="Claude" -c user.email="noreply@anthropic.com" commit -q -m "$1

Co-Authored-By: Claude <noreply@anthropic.com>"; git fetch -q origin main; git push -q origin HEAD:main; git status -sb | head -2; git log --oneline -1
