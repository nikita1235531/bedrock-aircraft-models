"""Rebuild the three physical control banks using solid swatches shared by both liveries."""
from pathlib import Path
import json
import numpy as np
from PIL import Image

assets = Path(__file__).resolve().parents[1] / "resources/assets/flightblocks"
skins = assets / "textures/bedrock/vehicle"


def swatches(name, accent):
    # Reuse opaque, uniform 2x2 tiles. Some old switch UVs were transparent on two planes.
    rgb = np.asarray(Image.open(skins / f"{name}.png").convert("RGBA"))
    valid = rgb[:, :, 3] == 255
    alt = skins / f"{name}_ua.png"
    if alt.exists():
        ua = np.asarray(Image.open(alt).convert("RGBA"))
        for j in range(2):
            for i in range(2):
                valid &= np.all(ua[j::2, i::2] == rgb, axis=2)
    for j, i in [(1, 0), (0, 1), (1, 1)]:
        valid[:-1, :-1] &= np.all(rgb[j:j+1023, i:i+1023] == rgb[:-1, :-1], axis=2)
    valid[639:897, :257] = False
    y, x = np.where(valid[:-1, :-1])
    colors = rgb[y, x, :3].astype(int)
    tiles = []
    for color in [(20, 32, 38), (62, 78, 88), (176, 193, 184), accent, (212, 122, 49)]:
        k = np.argmin(((colors - color) ** 2).sum(axis=1))
        tiles.append([int(x[k]), int(y[k])])
    return tiles


def rebuild(name, accent):
    path = assets / f"models/bedrock/vehicle/{name}.geo.json"
    data = json.loads(path.read_text())
    bones = {b["name"]: b for b in data["minecraft:geometry"][0]["bones"]}
    bank = bones["move_fb_switches"]["cubes"]
    bank.clear()
    palette = swatches(name, accent)
    for index, face in enumerate(bones["move_fb_displays"]["cubes"][:4]):
        x, y, z = face["origin"]
        size = face["size"][0]

        def block(u, v, d, w, h, depth, tile):
            bank.append(dict(origin=[round(a+b*size, 6) for a,b in zip((x,y,z),(u,v,d))],
                             size=[round(a*size, 6) for a in (w,h,depth)],
                             pivot=face["pivot"], rotation=face["rotation"],
                             uv={side:dict(uv=palette[tile], uv_size=[2,2])
                                 for side in ("up","down","north","south","east","west")}))

        # In display-local coordinates, clear the original bezel and leave the LCD uncovered.
        if name == "mig_29":
            block(-.04, 1.014, .01, 1.08, .069, .24, 0)
            for u in (-.078, 1.014):
                block(u, .79, .04, .064, .22, .074, 1)
            block(.06, -.22, .06, .88, .18, .11, 0)
            for i in range(3):
                u=.18+i*.28
                block(u-.079, -.208, .17, .158, .157, .08, 1)
                block(u-.035, -.178, .25, .07, .096, .075, 2 if i!=1 else 3)
        elif name == "su_33":
            block(-.03, 1.01, .02, 1.06, .08, .13, 1)
            block(.06, 1.032, .15, .88, .027, .025, 3)
            block(-.02, -.22, .06, 1.04, .18, .105, 0)
            for i in range(5):
                block(.024+.199*i, -.182, .165, .15, .105, .055, 3 if i==index else 1)
                block(.056+.199*i, -.145, .22, .085, .021, .01, 2)
        else:
            # Mechanical pilot toggles and a separate two-row navigator keyboard.
            block(-.04, 1.012, .015, 1.08, .09, .175, 0)
            for i in range(4):
                block(.05+.235*i, 1.034, .19, .18, .048, .015, 4 if i==index else 1)
            block(.015, -.29, .035, .97, .25, .13, 0)
            if x < 0:  # pilot stick is at x=-5.6 in the unmirrored geometry
                for i in range(4):
                    block(.09+.229*i, -.252, .165, .13, .17, .06, 1)
                    block(.121+.229*i, -.21+.056*(i%2), .225, .066, .08, .088, 4 if i==3 else 2)
            else:
                for row in range(2):
                    for i in range(6):
                        block(.055+.152*i, -.26+.106*row, .165, .126, .079, .032, 3 if i==5 else 1+row)
    path.write_text(json.dumps(data, separators=(",", ":"), ensure_ascii=False))


if __name__ == "__main__":
    rebuild("mig_29", (58, 148, 112))
    rebuild("su_33", (44, 131, 171))
    rebuild("su_24m", (80, 155, 154))
