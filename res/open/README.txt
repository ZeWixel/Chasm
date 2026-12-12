EDITING THE JAR RESOURCES
=========================
A JAR is a ZIP archive. Unpack it, edit files, then rezip all files at the root
(including META-INF and chasm/) as a JAR; do not add an extra outer directory.
Reinstall/restart the application to reload cached images. Updating the JAR can
invalidate its JAD size: either install the JAR directly or update MIDlet-Jar-Size.

weapon_sprites/{0,1}/   Weapon animation PNGs: 0=240x288, 1=120x144 render.
                       Names are SLOT_FRAME.png; alpha is supported. Runtime sector light is applied through palettes.
                       Images are anchored to the viewport centre and bottom,
                       without scaling, at all screen sizes and orientations.
                       Idle is frame 0; animation uses sampled source frame
                       numbers and holds each selected pose for two game ticks.
weapon_sprites/offsets.txt  Five numbers: size slot frame x y. Change x/y
                       if you change the image crop. Keep dimensions at most
                       256x304 (size 0) or 136x160 (size 1).
open/graphics/effects/ blood.png, flash.png, energy.png, transparent PNGs.
open/graphics/hud/     hp, armor, ammo (16x16 PNG).
open/graphics/ui/      logo, menu tile and HUD strip (sizes in the names).
briefing/              Portrait PNGs from screenshots; see SOURCES.txt.
open/textures/models/  Editable PNG texture atlases for monsters, world
                       pickups and props. model_NN corresponds to model id NN.
                       First-person weapon models and atlases are not in the
                       game; only their baked weapon_sprites PNGs are shipped.
                       Keep the PNG's dimensions: atlases originally taller
                       than 256 pixels are 32-wide and half as tall; smaller
                       atlases remain 64-wide and unchanged. Transparent
                       pixels below alpha 128 become holes. Up to 254 colours
                       are exact; additional colours are mapped to the closest
                       palette entry. Select TEXTURE in 3D SHADING to see them.
textures/       Existing BMP textures, directly loaded by the game.
                       Preserve their 4-bit BMP format and original dimensions;
                       wall source proportions are retained by the renderer.
                       Material manifests (*.c3m) are text. The JAR includes
                       only manifests used by campaign levels and their BMPs;
                       extra source textures remain in the project repository.
sfx_*.wav / mus_*.mid  Sound effects and music, directly editable formats.
open/levels/levels.json  Editable authored campaign data. Binary .c3b geometry
                       and entities*.bin are generated from it for the phone;
                       editing JSON alone does not rebuild them. Regenerate
                       after copying this JSON to tools/campaign/levels.json
                       in the source repository. For entity placement only,
                       run python3 tools/build_campaign.py --entities-only.
                       Then rebuild the JAR (./build.sh).
open/palette.txt       RGB values of the legacy 256-colour fallback palette;
                       rebuild the binary after editing with:
                         python3 open/tools/palette_txt.py import open/palette.txt pal.bin
                       PNGs have their own colours and are unaffected.
open/models/models.json  Editable runtime 3D mesh, animation frames, UVs and
                       detached submodels, indexed by id. IDs 11..16 are empty
                       placeholders for unshipped first-person weapon meshes.
                       models.bin is the
                       runtime-compiled model pack; editing JSON alone does not
                       affect the game. To rebuild it after unpacking the JAR:
                         python3 open/tools/models_json.py import open/models/models.json models.bin
                       The JSON records atlas_width (32 or 64) and height,
                       including reduced fallback data. UVs use the original
                       64-wide coordinate space even for 32-wide atlases; edit
                       PNG atlases instead for live texture changes. More than
                       256 vertices per mesh is not supported by the renderer.

The binary files models.bin, pal.bin, levels/*.c3b and levels/entities*.bin
remain as runtime data or fallbacks, not as the only copies of the editable
artwork. Legacy UI/weapon sprite packs are not packaged in the JAR. Java
classes are compiled program code, not assets.
