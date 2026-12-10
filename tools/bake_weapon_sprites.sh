#!/usr/bin/env bash
# Generate the checked-in weapon sprites. Python must have Pillow installed.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PYTHON="${1:-python3}"
JDK="/tmp/jdk8"
SUITE="/tmp/LLM-J2ME-SUITE"
WORK="$(mktemp -d /tmp/chasm-weapon-sprites.XXXXXX)"
trap 'rm -rf "$WORK"' EXIT
cd "$ROOT"
"$PYTHON" -c 'import PIL'
./build.sh
CP="$SUITE/uei/cldc11.jar:$SUITE/uei/midp21.jar:$SUITE/uei/nokiaui.jar:$SUITE/uei/jsr135.jar"
mkdir -p "$WORK/classes" "$WORK/png"
# The suite API stubs cannot decode the editable PNG atlases: use the
# desktop-only ImageIO shim, just like the regression tests. The source res/
# precedes the JAR so the offline baker can see its unshipped weapon meshes.
"$JDK/bin/javac" -d "$WORK/classes" tests/stubs/javax/microedition/lcdui/Image.java
"$JDK/bin/javac" -cp "$WORK/classes:releases/ChasmTheRift.jar:$CP" -d "$WORK/classes" tools/WeaponSpriteBake.java
"$JDK/bin/java" -Djava.awt.headless=true -cp "$WORK/classes:res:releases/ChasmTheRift.jar:$CP" chasm.WeaponSpriteBake "$WORK/png"
"$PYTHON" tools/pack_weapon_sprites.py "$WORK/png" res/weapon_sprites
echo 'Sprites generated. Run ./build.sh again to package them.'
