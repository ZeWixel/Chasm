#!/usr/bin/env bash
# Headless regression tests for pickups, visibility and rendering.
# Builds the suite first (releases/ChasmTheRift.jar), then runs the tests on the JDK 8
# that build.sh downloaded, with the J2ME stub classes on the classpath.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JDK_HOME="/tmp/jdk8"
SUITE_DIR="/tmp/LLM-J2ME-SUITE"
OUT_DIR="/tmp/chasm_tests"
BOOT_CP="${SUITE_DIR}/uei/cldc11.jar:${SUITE_DIR}/uei/midp21.jar:${SUITE_DIR}/uei/nokiaui.jar:${SUITE_DIR}/uei/jsr135.jar"

cd "${ROOT_DIR}"
python3 tests/test_campaign.py
python3 tests/test_door_panels.py
python3 tests/test_pvs.py
python3 tests/test_hud_icons.py
python3 tests/test_open_resources.py
python3 tests/test_texture_resources.py
python3 tests/test_tree_assets.py
python3 tests/test_model_atlas.py
./build.sh
python3 tests/test_jar_resources.py

rm -rf "${OUT_DIR}"
mkdir -p "${OUT_DIR}"
# API stubs do not decode PNG; use a desktop-only ImageIO shim during tests.
"${JDK_HOME}/bin/javac" -encoding UTF-8 -cp "releases/ChasmTheRift.jar:${BOOT_CP}" -d "${OUT_DIR}" tests/stubs/javax/microedition/lcdui/*.java
"${JDK_HOME}/bin/javac" -encoding UTF-8 \
    -cp "${OUT_DIR}:releases/ChasmTheRift.jar:${BOOT_CP}" \
    -d "${OUT_DIR}" tests/chasm/*.java
python3 tests/test_resource_overrides.py

status=0
for t in EncounterPlacementTest SoundPromptTest LanguageDifficultyTest MenuNavigationTest PolishTest PickupTest LevelItemTest KeyPosTest RenderProfileTest CanvasDisplayTest EntityBucketsTest FlatRasterTest WallFrustumTest HudIconTest WeaponSpritesTest WeaponDamageTest TurretRenderingTest PlatformJumpTest MovingPlatformTest StairFlightTest ArchitectureDetailsTest CampaignRouteTest CampaignMaterialsTest ReferenceMaterialsTest DecorativeLightTest FacadeWindowsTest PitchedRoofTest HipRoofGeometryTest DecorationPlacementTest TreeRenderingTest ModelAtlasRasterTest RoofStructureTest CoveredPassageTest DoorTest MaskedWallTest SkyDoorTest SarcophagusTest LavaTest NextMissionsTest FutureMissionTest TimeJudgeTest PhantomTest StatueModelTest SphinxTest; do
    echo "=== ${t} ==="
    if ! "${JDK_HOME}/bin/java" -cp "${OUT_DIR}:releases/ChasmTheRift.jar:${BOOT_CP}" "chasm.${t}"; then
        status=1
    fi
done
# Run the sprite/source comparison separately with source assets preceding the
# JAR; the normal run above verifies the stripped, actual runtime pack.
echo "=== WeaponSpritesTest (offline source) ==="
if ! "${JDK_HOME}/bin/java" -cp "${OUT_DIR}:res:releases/ChasmTheRift.jar:${BOOT_CP}" chasm.WeaponSpritesTest source; then
    status=1
fi
if [ "${status}" -ne 0 ]; then
    echo "=== TESTS FAILED ==="
    exit "${status}"
fi
echo "=== ALL TESTS PASSED ==="
