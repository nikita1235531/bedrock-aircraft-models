"""Draw the four hit marks of the aircraft skin: a torn hole, bare metal around it and soot. NumPy and Pillow."""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/textures/bedrock/wreck/impact.png'
N = 16; rng = np.random.default_rng(77); sheet = np.zeros((N, 4*N, 4), np.uint8)
for t in range(4):
    y, x = np.mgrid[:N, :N]+.5; x -= N/2; y -= N/2; a = np.arctan2(y, x); r = np.hypot(x, y)
    edge = 2.3+.35*t+sum(rng.uniform(.25, .7)*np.sin(k*a+rng.uniform(0, 6.3)) for k in (2, 3, 5, 7)); noise = rng.random((N, N))
    soot = np.clip(1-(r-edge)/(3.6+.5*t), 0, 1)*(1 if t == 3 else .8)
    cell = np.zeros((N, N, 4), np.uint8)
    # Soot thins out in single pixels: the skin shows through, no half-tones.
    k = noise < soot*.85; cell[k] = [44, 41, 42, 255]; k &= noise < soot*.35; cell[k] = [27, 25, 26, 255]
    rim = (r >= edge-.2) & (r < edge+1.15); cell[rim] = [118, 120, 124, 255]; cell[rim & (noise > .55)] = [168, 171, 175, 255]; cell[rim & (noise < .2)] = [72, 70, 72, 255]
    hole = r < edge-.2; cell[hole] = [13, 12, 14, 255]; cell[hole & (noise > .82)] = [38, 33, 32, 255]
    sheet[:, t*N:(t+1)*N] = cell
Image.fromarray(sheet, 'RGBA').save(OUT, optimize=True); print(OUT.name, sheet.shape)
