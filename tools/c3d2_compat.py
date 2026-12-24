"""C3B1 adapter for current CovertOps3D-RE's renamed level-core module.

Older compiler checkouts expose the LEGACY/dump_c3b API directly.  The
upstream refactor retains the BSP builder as ``co3d_level_core``; this adapter
serializes its rebuilt level into Chasm's compact C3B1 runtime format.
"""
import struct

import co3d_level_core as LEGACY


def _c3b_child(child):
    child = int(child)
    # The legacy builder marks leaf children with bit 15. C3B stores a leaf as
    # the negative complement of its zero-based leaf index.
    return -(child & 0x7FFF) - 1 if child & 0x8000 else child


def dump_c3b(level, material_path, output_path, unused=None):
    material = material_path.encode('utf-8')
    sector_count = len(level.sectors)
    leaf_sectors = LEGACY.leaf_sectors(level)
    if len(leaf_sectors) != len(level.leaves) or any(s < 0 for s in leaf_sectors):
        raise ValueError('BSP leaf is missing its owning sector')

    data = bytearray(struct.pack(
        '<4sBBh8HH', b'C3B1', 1, 0, len(level.nodes) - 1,
        len(level.vertices), len(level.walls), len(level.objects),
        len(level.surfaces), sector_count, len(level.nodes),
        len(level.leaves), len(level.segments), len(material)))
    data.extend(material)

    for x, z in level.vertices:
        data.extend(struct.pack('<hh', x, z))
    for wall in level.walls:
        data.extend(struct.pack('<hhhhBBBB', wall['sv'], wall['ev'],
                                wall['front'], wall['back'],
                                wall['flags'] & 255, wall['type'] & 255,
                                wall['special'] & 255, 0))
    for obj in level.objects:
        data.extend(struct.pack('<hhhhh', obj['x'], obj['z'], obj['angle'],
                                obj['type'], obj['param']))
    for surface in level.surfaces:
        data.extend(struct.pack('<hhBBBBH', surface['ox'], surface['oy'],
                                surface['upper'] & 255, surface['lower'] & 255,
                                surface['main'] & 255, 0, surface['sector']))
    for sector in level.sectors:
        flags = (1 if sector['ceil_tex'] == 51 else 0) | (2 if sector['floor_tex'] == 51 else 0)
        data.extend(struct.pack('<hhBBBBhh', sector['floor'], sector['ceil'],
                                sector['floor_tex'] & 255, sector['ceil_tex'] & 255,
                                (sector['light_packed'] >> 4) & 255, flags,
                                sector['tag'], sector['type']))
    for sx, sz, dx, dz, front, back in level.nodes:
        data.extend(struct.pack('<hhhhhh', sx, sz, dx, dz,
                                _c3b_child(front), _c3b_child(back)))
    for index, (count, offset) in enumerate(level.leaves):
        data.extend(struct.pack('<HHH', leaf_sectors[index], offset, count))
    for start, end, wall, front, texture_offset in level.segments:
        data.extend(struct.pack('<hhhBh', start, end, wall, front & 255,
                                texture_offset))

    # C3B stores visible pairs; the BSP builder's PVS matrix stores hidden pairs.
    pvs = bytearray((sector_count * sector_count + 7) >> 3)
    for source in range(sector_count):
        for target in range(sector_count):
            if not level.pvs[source][target]:
                bit = source * sector_count + target
                pvs[bit >> 3] |= 1 << (bit & 7)
    data.extend(struct.pack('<I', len(pvs)))
    data.extend(pvs)
    with open(output_path, 'wb') as output:
        output.write(data)
