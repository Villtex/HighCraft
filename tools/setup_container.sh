#!/usr/bin/env bash
# Prepares a fresh cloud container for the Fabric version. Run once per session, only what is missing gets installed.
#   tools/setup_container.sh            Maven mirror (Maven Central answers 429 there) and Python packages of the generators
#   tools/setup_container.sh --client   also what the headless client needs (about half a minute)
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p ~/.gradle/init.d
cp tools/central-mirror.gradle ~/.gradle/init.d/
python3 -c 'import PIL, numpy' 2>/dev/null || pip install -q pillow numpy
if [ "${1:-}" = --client ] && ! { command -v xdotool && ldconfig -p | grep libEGL_mesa; } >/dev/null; then
    apt-get update -qq
    apt-get install -y -qq xvfb xdotool imagemagick libegl1 libegl-mesa0 libgl1-mesa-dri libglx-mesa0
fi
echo "container ready"
