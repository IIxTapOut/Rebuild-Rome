#!/usr/bin/env bash
# Runs the client autotest headless: ensures Xvfb on :99, software GL, no stdin (error dialogs must not loop).
#   tools/autotest.sh -Pscene=growth -Pculture=greek -Ptier=1      → screenshots in run/screenshots/
set -u
cd "$(dirname "$0")/.."
if ! pgrep -x Xvfb >/dev/null; then
  (Xvfb :99 -screen 0 1600x900x24 >/dev/null 2>&1 &)
  sleep 2
fi
rm -f run/screenshots/autotest_*.png
# fresh clone: no options yet → the first start would wait at the accessibility welcome screen
mkdir -p run build
[ -f run/options.txt ] || printf 'version:3955\nonboardAccessibility:false\nlang:de_de\nskipMultiplayerWarning:true\ntutorialStep:none\nguiScale:2\nmaxFps:60\n' > run/options.txt
DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 timeout "${AUTOTEST_TIMEOUT:-1500}" ./gradlew runClient -Pautotest "$@" \
  --no-daemon --console=plain < /dev/null > build/autotest.log 2>&1
code=$?
if grep -q "glfwInit failed" build/autotest.log; then echo "autotest: display failed (Xvfb?)"; exit 2; fi
ls run/screenshots/autotest_*.png 2>/dev/null
grep -E "\[Autotest\] (finished|no settlement)" build/autotest.log | tail -1
exit $code
