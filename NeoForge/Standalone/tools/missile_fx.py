"""Draw the sprite sheet of Flight Blocks smoke, fire and blasts. Requires NumPy and Pillow.

Cells of 32 by 32 pixels with few tones and few steps of opacity, so the clouds sit well next to the blocks. Every cloud
is a torn heap of lumps lit from above. Fire carries its own colours: white inside, orange around, dark cracks where it
goes out.
"""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
CELL, COLS, ROWS = 32, 8, 5
rng = np.random.default_rng(311)
axis = (np.arange(CELL)+.5)/CELL*2-1
X, Y = np.meshgrid(axis, axis); R = np.hypot(X, Y)
sheet = np.zeros((ROWS*CELL, COLS*CELL, 4))
SMOKE, FIRE, OLD, GLOW, STAR, RING, DUST, WISP, CLOUD = 0, 8, 16, 24, 25, 26, 27, 32, 36


def noise(*octaves):
    out, total = np.zeros((CELL, CELL)), 0
    for step, weight in octaves:
        grid = rng.random((step+1, step+1)); a = np.linspace(0, step, CELL, endpoint=False); i = a.astype(int); f = a-i; f = f*f*(3-2*f)
        p = grid[i][:, i]*(1-f)+grid[i][:, i+1]*f; q = grid[i+1][:, i]*(1-f)+grid[i+1][:, i+1]*f; out += weight*(p*(1-f[:, None])+q*f[:, None]); total += weight
    return out/total


def heap(count, spread, small, large):
    """Lumps thrown on a heap: lit side, height and depth inside the outline."""
    z = np.full((CELL, CELL), -9.); n = np.zeros((CELL, CELL, 3)); inside = np.zeros((CELL, CELL)); wx, wy = ((noise((5, 1), (11, .8), (20, .4))-.5)*.56 for _ in range(2))
    for _ in range(count):
        a, d = rng.random()*2*np.pi, spread*np.sqrt(rng.random()); r = small+(large-small)*rng.random()*(1-d*.6); cz = (rng.random()-.4)*.35
        dx, dy = X+wx-np.cos(a)*d, Y+wy-np.sin(a)*d; q = 1-(dx*dx+dy*dy)/(r*r); h = np.sqrt(np.maximum(q, 0))*r; top = (q > 0) & (cz+h > z)
        z[top] = (cz+h)[top]; n[top] = np.stack([dx/r, dy/r, h/r], -1)[top]; inside = np.maximum(inside, q)
    return np.clip(.5+.5*(n@np.array([-.34, -.80, .50])), 0, 1), np.clip((z-z[z > -9].mean())*1.6+.5, 0, 1), np.clip(inside, 0, 1)


def put(index, light, alpha, levels):
    r, c = divmod(index, COLS); alpha = np.round(np.clip(alpha, 0, 1)*np.clip((.98-R)*9, 0, 1)*levels)/levels; alpha[[0, -1], :] = 0; alpha[:, [0, -1]] = 0
    cell = sheet[r*CELL:(r+1)*CELL, c*CELL:(c+1)*CELL]; light = np.clip(light, 0, 1); cell[..., :3] = light[..., None] if light.ndim == 2 else light; cell[..., 3] = alpha


step = lambda v, k: np.round(v*k)/k
for i in range(8):                                  # loose smoke: ragged edge, holes
    light, hollow, inside = heap(26, .56, .15, .38); n = noise((5, 1), (11, .8), (20, .4))
    put(SMOKE+i, step(.54+.36*light+.12*hollow-.04+.14*(n-.5), 9), np.clip(inside*2.3, 0, 1)*np.clip(.62+(n-.32)*2.0, 0, 1), 4)
for i in range(4):                                  # dense billows: hard edge, deep folds
    light, hollow, inside = heap(40, .62, .13, .31); n = noise((6, 1), (13, .8))
    put(CLOUD+i, step(.40+.42*light+.24*hollow+.16*(n-.5), 9), np.clip(inside*5-.6*(1-n), 0, 1), 3)
HEAT = np.array([[.10, .07, .07], [.36, .09, .04], [.80, .22, .04], [1., .50, .09], [1., .80, .28], [1., .96, .74]])
def heat(v): v = np.clip(v, 0, 1)*(len(HEAT)-1); i = np.minimum(v.astype(int), len(HEAT)-2); return HEAT[i]+(HEAT[i+1]-HEAT[i])*(v-i)[..., None]
for i in range(8):
    light, hollow, inside = heap(22, .52, .17, .39); n = noise((4, 1), (9, 1), (16, .6)); core = np.clip(1-R*1.05, 0, 1)
    put(FIRE+i, heat(step(.42+.42*core+.30*(hollow-.4)+.34*(n-.45)+.10*light, 9)), np.clip(inside*5-.3*(1-n), 0, 1), 3)
    light, hollow, inside = heap(22, .56, .16, .37); n = noise((5, 1), (11, 1), (19, .6)); crack = np.clip(1-np.abs(n-.5)*7, 0, 1)*np.clip(1.15-R, 0, 1)
    smoke = (.10+.20*light)[..., None]*np.array([1.06, .98, .94]); glow = heat(step(.30+.42*crack+.20*core, 9)); put(OLD+i, step(smoke+(glow-smoke)*np.clip(crack*1.5+core*.35-.12, 0, 1)[..., None], 12), np.clip(inside*5-.3*(1-n), 0, 1), 3)
put(GLOW, np.ones((CELL, CELL)), np.clip(1-R, 0, 1)**2.2, 12)
ang = np.arctan2(Y, X); rays = np.abs(np.cos(ang*1.5+.4))**30*.8+np.abs(np.cos(ang*3.5+1.1))**36*.5; put(STAR, np.ones((CELL, CELL)), np.clip(1-R, 0, 1)**1.2*(rays+np.clip(1-R*2.1, 0, 1)*2), 6)
put(RING, np.ones((CELL, CELL)), np.clip(1.3-np.abs(R-.86)/.07, 0, 1)*.9, 4)
for i in range(4):                                  # torn dust and soil
    light, hollow, inside = heap(20, .60, .11, .31); n = noise((8, 1), (16, 1)); put(DUST+i, step(.50+.42*light+.24*(n-.5), 8), np.clip(inside*2.6, 0, 1)*np.clip((n-.30)*3.6, 0, 1), 3)
for i in range(4):                                  # a length of a trail, drawn along U: billows on a bright spine
    n = noise((4, 1), (10, .9), (18, .5)); line = .07*np.sin(X*(2.4+i*.7)+i*1.7); wide = .44+.24*(noise((7, 1), (14, .6))-.5); body = np.clip(1-((Y-line)/wide)**2, 0, 1)
    put(WISP+i, step(.66+.30*np.clip(.5-(Y-line)*1.25, 0, 1)+.14*(n-.5), 9), np.clip(body*1.9, 0, 1)*np.clip((1-np.abs(X))*3.6, 0, 1)*np.clip(.66+(n-.36)*1.7, 0, 1), 4)

target = ROOT/'resources/assets/flightblocks/textures/fx/missile_fx.png'
Image.fromarray(np.round(np.clip(sheet, 0, 1)*255).astype(np.uint8), 'RGBA').save(target, optimize=True); print(target.relative_to(ROOT), target.stat().st_size, 'bytes')
