"""Generate the standalone plume atlas from deterministic value noise. No input images."""
from pathlib import Path
import numpy as np
from PIL import Image

rng = np.random.default_rng(945)
size = 128
y, x = np.mgrid[:size, :size] / (size - 1) * 2 - 1
atlas = np.zeros((size * 4, size * 4, 4), dtype=np.uint8)

def noise(n):
    field = rng.uniform(-1, 1, (n + 2, n + 2))
    u, v = (x + 1) * n / 2, (y + 1) * n / 2
    i, j = u.astype(int), v.astype(int)
    a, b = u - i, v - j
    a, b = a*a*(3-2*a), b*b*(3-2*b)
    return ((1-a)*field[j,i] + a*field[j,i+1])*(1-b) + ((1-a)*field[j+1,i] + a*field[j+1,i+1])*b

for i in range(16):
    tile = atlas[i//4*size: (i//4+1)*size, i%4*size:(i%4+1)*size]
    n = sum(noise(k)*w for k,w in [(4,.58),(9,.35),(19,.21),(38,.12),(76,.055)])
    radius = np.hypot(x,y)
    density = np.clip((.78-radius+.25*n)*2.65,0,1)*np.clip((1-radius)*6,0,1)
    shade = .8 + .17*n - .12*y
    if i == 0: # soft cross section for the fine, continuous strand
        density = np.exp(-3.9*y*y)*(1-y*y)
        shade = 1.
    tile[:,:,:3] = np.clip(shade*255,0,255).astype(np.uint8)[...,None]
    tile[:,:,3] = np.clip(255*density*(1 if i==0 else .87+.2*n),0,255)
out=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/textures/entity'
Image.fromarray(atlas).save(out/'round_smoke.png')
(out/'round_smoke.png.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n')
