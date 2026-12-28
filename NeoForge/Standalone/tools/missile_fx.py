"""Draw the sprite sheet of Flight Blocks missile effects. Requires NumPy and Pillow."""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
CELL, COLS, ROWS = 32, 8, 4
rng = np.random.default_rng(24)


def noise(size, octaves):
    """Value noise in 0..1 with hard pixel steps in the finest octave."""
    out, total = np.zeros((size, size)), 0
    for step, weight in octaves:
        grid = rng.random((step + 1, step + 1))
        axis = np.linspace(0, step, size, endpoint=False)
        i = axis.astype(int)
        f = axis - i
        f = f * f * (3 - 2 * f)
        a = grid[i][:, i] * (1 - f) + grid[i][:, i + 1] * f
        b = grid[i + 1][:, i] * (1 - f) + grid[i + 1][:, i + 1] * f
        out += weight * (a * (1 - f[:, None]) + b * f[:, None])
        total += weight
    return out / total


axis = (np.arange(CELL) + .5) / CELL * 2 - 1
X, Y = np.meshgrid(axis, axis)
R = np.hypot(X, Y)
sheet = np.zeros((ROWS * CELL, COLS * CELL, 4))


def put(index, light, alpha, levels=6):
    r, c = divmod(index, COLS)
    # Few alpha steps read as pixels next to Minecraft textures. The edge stays empty.
    alpha = np.round(np.clip(alpha, 0, 1) * levels) / levels
    alpha[R > .98] = 0
    alpha[[0, -1], :] = alpha[:, [0, -1]] = 0
    cell = sheet[r * CELL:(r + 1) * CELL, c * CELL:(c + 1) * CELL]
    light = np.clip(light, 0, 1)
    cell[..., :3] = light[..., None] if light.ndim == 2 else light
    cell[..., 3] = alpha


def puff(seed_octaves, edge):
    n = noise(CELL, seed_octaves)
    lobes = np.zeros((CELL, CELL))
    for _ in range(9):
        a, d, s = rng.random() * 2 * np.pi, rng.random() * .45, .30 + rng.random() * .24
        lobes = np.maximum(lobes, 1 - np.hypot(X - np.cos(a) * d, Y - np.sin(a) * d) / s)
    body = np.clip(lobes * 1.25 + (n - .5) * 1.1, 0, 1)
    alpha = np.clip(body * edge, 0, 1) * np.clip((1 - R) * 5, 0, 1)
    shade = .80 + .20 * np.clip(-Y * .55 - X * .25 + (n - .5) * 1.7 + .35, 0, 1)
    return np.round(shade * 14) / 14, alpha


for i in range(8):
    put(i, *puff(((3, 1), (7, .8), (16, .5)), 1.7))
for i in range(8):
    light, alpha = puff(((4, 1), (9, .9), (16, .6)), 2.1)
    put(8 + i, .72 + .28 * light, alpha, 5)

put(16, np.ones((CELL, CELL)), np.clip(1 - R, 0, 1) ** 2.2, 24)
ang = np.arctan2(Y, X)
rays = np.abs(np.cos(ang * 2)) ** 26 * .95 + np.abs(np.cos(ang * 4 + .5)) ** 30 * .45
put(17, np.ones((CELL, CELL)), np.clip(1 - R, 0, 1) * (rays + np.clip(1 - R * 2.4, 0, 1) * 1.8), 10)
put(18, np.ones((CELL, CELL)), np.clip(1 - np.abs(R - .80) / .13, 0, 1) * .9 + .12 * np.clip(.8 - R, 0, 1), 10)
for i in range(4):
    light, alpha = puff(((5, 1), (11, 1), (16, .9)), 1.35)
    put(19 + i, light, alpha, 4)

# Streaks for reduced-smoke motors, drawn along U.
for i in range(4):
    n = noise(CELL, ((2, 1), (6, .8), (14, .7)))
    line = .16 * np.sin(X * (2.2 + i * .5) + i) * (.4 + .6 * np.abs(X))
    body = np.clip(1 - np.abs(Y - line) / (.34 + .16 * n), 0, 1) ** .8 * np.clip((1 - np.abs(X)) * 2.2, 0, 1)
    body *= np.clip(.55 + (n - .35) * 1.5, 0, 1)
    put(24 + i, .86 + .14 * n, body * 1.15, 7)
# Dense clouds with hard billows for heavy motors.
for i in range(4):
    light, alpha = puff(((4, 1), (8, 1.1), (18, .8)), 2.6)
    billow = noise(CELL, ((5, 1), (10, 1)))
    put(28 + i, np.clip(light * (.70 + .42 * billow), 0, 1), alpha, 5)

target = ROOT / 'resources/assets/flightblocks/textures/fx/missile_fx.png'
target.parent.mkdir(parents=True, exist_ok=True)
Image.fromarray(np.round(sheet * 255).astype(np.uint8), 'RGBA').save(target, optimize=True)
print(target.relative_to(ROOT), target.stat().st_size, 'bytes')
