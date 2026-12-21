"""Rebake legacy 1024 vehicle skins from their source revision, never from a previous bake."""
import gzip
import io
import math
from pathlib import Path
import struct
import subprocess

import numpy as np
from PIL import Image

ROOT = Path("resources/assets/flightblocks")
SKINS = ROOT / "textures/bedrock/vehicle"
SOURCE = "7a28f496a626cf4387826479542358e5dfdc1db7"


def shell_faces(model):
    """Read only painted exterior quads. UA variants share their base geometry."""
    with gzip.open(ROOT / "aircraft" / (model + ".mesh")) as f:
        def read(fmt):
            return struct.unpack(fmt, f.read(struct.calcsize(fmt)))

        for _ in range(read(">i")[0]):
            name, _parent = (f.read(read(">H")[0]).decode() for _ in range(2))
            *_, material, n = read(">fffii")
            data = f.read(36*n)
            if material == 0 and name.startswith(("pilot_shell", "pilot_wing", "pilot_intake",
                                                  "pilot_spine", "pilot_fin", "move_fb_tail")):
                yield from np.frombuffer(data, ">f4").reshape(-1, 4, 9)


def rows(model):
    if model == "f16c":
        # The upper two islands are continuous fuselage and wing skins.
        for u in (46, 99, 174, 218):
            yield (u, 42), (u, 201), 7
        for v in (74, 129, 177):
            yield (12, v), (244, v), 7
        for u in (320, 365, 402, 444, 475):
            yield (u, 77 + (u-320)*.64), (u, 238), 7
        yield (310, 117), (488, 234), 7
        return

    # Bedrock islands are packed individually. Follow the long panel edge and
    # move one texel inward, so no fastener spills into an adjacent UV island.
    for face in shell_faces(model):
        uv = face[:, 3:5].astype(float)*512
        # Legacy triangles repeat their final vertex. Skip the diagonal
        # splitting a rectangular panel into two triangles.
        if np.array_equal(uv[2], uv[3]):
            uv = uv[:3]
        edges = np.roll(uv, -1, axis=0)-uv
        lengths = np.linalg.norm(edges, axis=1)
        aligned = np.abs(edges).min(axis=1) < .6
        if not aligned.any():
            continue
        i = (lengths * aligned).argmax()
        length = lengths[i]
        if length < 16 or min(lengths) < 3.5:
            continue
        a, b = uv[i], uv[(i+1) % len(uv)]
        edge = (b-a)/length
        normal = np.array([-edge[1], edge[0]])
        depth = (uv.mean(0)-a) @ normal
        if abs(depth) < 1.15:
            continue
        offset = normal * math.copysign(1.45, depth)
        yield a+offset, b+offset, 5 if length < 32 else 6


def bake(name):
    model = name.removesuffix("_ua")
    path = SKINS / (name + ".png")
    source = subprocess.check_output(["git", "show", f"{SOURCE}:NeoForge/Standalone/{path}"])
    with Image.open(io.BytesIO(source)) as im:
        if im.size != (1024, 1024):
            raise ValueError(f"Unexpected source dimensions for {name}")
        # Retain the native paint and stencil detail. Only the rivet layout
        # uses the 512 grid, with each fastener covering a 2x2 source area.
        out = im.convert("RGBA")
    pixels = out.load()
    occupied = set()
    # Low-density islands on the Fencer and Fulcrum magnify a single texel.
    scale = {"mig_29": .86, "su_24m": .86, "su_30": .78, "su_33": .78}.get(model, .74)
    count = 0
    for a, b, step in rows(model):
        n = round(math.dist(a, b)/step)
        for i in range(1, n):
            x, y = (math.floor(u+(v-u)*i/n) for u, v in zip(a, b))
            if not (1 <= x < 511 and 1 <= y < 511) or (x, y) in occupied:
                continue
            r, g, b0, alpha = pixels[2*x, 2*y]
            # Preserve translucent borders, unit insignia and dark recesses.
            if alpha < 250 or r > g+30 or max(r, g, b0) < 56 or min(r, g, b0) > 226:
                continue
            for u in (2*x, 2*x+1):
                for v in (2*y, 2*y+1):
                    colour = pixels[u, v]
                    if colour[3] >= 250:
                        pixels[u, v] = tuple(round(c*scale) for c in colour[:3]) + (colour[3],)
            occupied.update((x+dx, y+dy) for dx in range(-2, 3) for dy in range(-2, 3))
            count += 1
    if not count:
        raise ValueError(f"No usable panel edges for {name}")
    out.resize((1028, 1028), Image.Resampling.NEAREST).save(path, optimize=True)
    print(name, count, "rivets")


if __name__ == "__main__":
    for aircraft in ("f16c", "mig_29", "mig_29_ua", "su_24m", "su_24m_ua", "su_30", "su_33", "su_34"):
        bake(aircraft)
