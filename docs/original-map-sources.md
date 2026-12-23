# Original Chasm map sources

## What the original provides

The original game does not ship a separate set of per-level minimap PNGs. The in-game automap is a view of each level's `MAP.XX` geometry; in the archive, `MAP.XX` is binary level data, while `FLOORS.XX`, `RESOURCE.XX` and `PROCESS.XX` carry related data. See the [Chasm: The Rift ModdingWiki page](https://moddingwiki.shikadi.net/wiki/Chasm:_The_Rift).

The repository's `EDITDAT.zip` contains `LEVELA/B/C/MAP.XXX` editor templates, not the retail campaign's numbered MAP files. `DUNGMAP.CEL` and the similarly named `DUNGMAP.png` in `tex.zip` are texture assets, not level maps.

## Retained source-derived map grids

`tools/legacy/mapN.bin` is the old J2ME map payload: a 64x64 cell-type layer, floor/ceiling/wall heights, texture/light layers, and entity lists. The historic project notes and source history map these files to MAP resource IDs—not to the current campaign's 1-based mission numbers:

| File | Original resource ID | Name used by the old prototype | Provenance |
| --- | --- | --- | --- |
| `map1.bin` | `MAP.01` | Power Station | Restored from the repository's historical `b8d28e9` snapshot. |
| `map2.bin` | `MAP.05` | Around Pyramids | Restored from the same historical snapshot. |
| `map3.bin` | `MAP.06` | Pyramid of Shmuher | Already retained in this checkout; its Git blob matches historical `res/map3.bin`. |

These are source-derived gameplay grids, **not** raw CSM archive entries and **not** screenshot images. The suffixes `map1`/`map2`/`map3` are legacy prototype indices: `map2.bin` and `map3.bin` are **not** original `MAP.02` and `MAP.03`, so they must not be used as the reference for The Military Base or The Underground Base. `map4.bin` from the old snapshot was hand-authored, so it is intentionally not included as an original-map reference. The prior compiled `res/levels/level1.c3b` through `level3.c3b` in the base commit were also built from `MAP.01`, `MAP.05`, and `MAP.06`; inspect them without replacing current files via `git show ab6d63f:res/levels/levelN.c3b`.

The complete original `CSM.BIN` and the retail `MAP.02`/`MAP.03` resources are not present in this checkout or the searched `/tmp`/home paths. `tools/build_assets.py` expects `CSM.BIN` externally at `/tmp/ChasmTheRift/CSM.BIN`. Therefore the original layouts for The Military Base and The Underground Base cannot be recovered from the currently available map binaries; use an actual original `MAP.02`/`MAP.03` from a legitimate game installation if one becomes available rather than treating `map2.bin`/`map3.bin` or the authored plan sheets as exact originals.

## Reusable preview generation

Generate true-layout minimap references from the retained source-derived grids with:

```bash
python3 tools/legacy/render_map_previews.py
```

This writes `tools/legacy/reference_maps/map-01.png`, `map-05.png`, and `map-06.png`. The renderer crops to the connected walkable map and overlays the original start, exit, doors, enemies, and pickups. Use these references before web screenshots or hand-authored plan sheets whenever the corresponding original map is available.
