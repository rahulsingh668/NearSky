#!/usr/bin/env bash
# Install the newest NearSky test build on the TV and open it.
#
#   curl -fsSL https://raw.githubusercontent.com/rahulsingh668/NearSky/improvements-1.6/tools/update-tv.sh | bash
#
# TV address: first argument, else $NEARSKY_TV, else 192.168.1.8:5555.
# Needs only curl and adb. If the new build is signed with a different key than the installed one,
# the old app is removed first, which clears NearSky's saved settings.
set -euo pipefail

TV="${1:-${NEARSKY_TV:-192.168.1.8:5555}}"
URL="https://github.com/rahulsingh668/NearSky/releases/download/tv-latest/NearSky.apk"
PACKAGE="com.nearsky.tv"

command -v adb >/dev/null || { echo "adb not found. Install Android platform-tools first."; exit 1; }

apk="$(mktemp -d)/NearSky.apk"
echo "Downloading the latest build..."
curl -fL --progress-bar -o "${apk}" "$URL"

echo "Connecting to the TV at ${TV}..."
adb connect "${TV}" >/dev/null
adb -s "${TV}" get-state >/dev/null 2>&1 || {
  echo "Can't reach the TV at ${TV}. Check it is on (or in standby) and on the same Wi-Fi."
  exit 1
}

echo "Installing..."
if ! out="$(adb -s "${TV}" install -r "${apk}" 2>&1)"; then
  if grep -q -e INSTALL_FAILED_UPDATE_INCOMPATIBLE -e "signatures do not match" <<<"$out"; then
    echo "Different signing key: removing the old NearSky first (this clears its settings)."
    adb -s "${TV}" uninstall "$PACKAGE" >/dev/null
    adb -s "${TV}" install "${apk}"
  else
    echo "$out"
    exit 1
  fi
fi

adb -s "${TV}" shell am start -n "$PACKAGE/.MainActivity" >/dev/null
version="$(adb -s "${TV}" shell dumpsys package "$PACKAGE" | grep -m1 -o 'versionName=[^ ]*' || true)"
echo "Done: NearSky ${version#versionName=} is open on the TV. Check the footer for the build commit."
