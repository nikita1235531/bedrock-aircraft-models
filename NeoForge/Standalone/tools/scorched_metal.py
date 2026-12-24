"""Bake the repeatable pixel texture shared by crashed aircraft."""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

SIZE = 256
RNG = np.random.default_rng(240917)
OUT = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks/textures/bedrock/wreck/scorched_metal.png'


def periodic_noise(cells):
    grid = RNG.random((cells, cells))
    t = np.arange(SIZE) * cells / SIZE
    a = t.astype(int)
    b = (a + 1) % cells
    w = t - a
    w = w*w*(3-2*w)
    horizontal = grid[:, a]*(1-w) + grid[:, b]*w
    return horizontal[a, :]*(1-w[:, None]) + horizontal[b, :]*w[:, None]


def tiled_line(draw, vertices, ink, width):
    for dx in (-SIZE, 0, SIZE):
        for dy in (-SIZE, 0, SIZE):
            draw.line([(x+dx, y+dy) for x, y in vertices], fill=ink, width=width)


def make_texture():
    broad = periodic_noise(6)
    ash = periodic_noise(13)
    pitting = periodic_noise(37)
    grain = RNG.integers(-4, 5, size=(SIZE, SIZE))
    heat = np.clip((broad*.76+ash*.24-.28)*2.3, 0, 1)
    soot = np.array([27, 25, 24])
    oxide = np.array([101, 63, 40])
    intensity = (pitting-.48)*31+(ash-.49)*22+grain
    color = soot + (oxide-soot)*heat[:, :, None] + intensity[:, :, None]
    image = Image.fromarray(np.clip(color, 12, 160).astype(np.uint8))
    draw = ImageDraw.Draw(image)

    for _ in range(22):
        x,y = RNG.integers(0, SIZE, 2)
        run = [(int(x),int(y))]
        for _ in range(int(RNG.integers(3,8))):
            dx,dy = RNG.integers(-5,9,2)
            run.append((run[-1][0]+int(dx),run[-1][1]+int(dy)))
        tiled_line(draw, [(px+1,py+1) for px,py in run], (104,74,53), 1)
        tiled_line(draw, run, (21,18,17), 1)
        if len(run)>4:
            px,py=run[2]
            tiled_line(draw,[(px,py),(px-3,py+4),(px-7,py+7)],(28,22,19),1)

    for _ in range(80):
        x,y = (int(p) for p in RNG.integers(0,SIZE,2))
        length = int(RNG.integers(2,15))
        grey = int(RNG.integers(91,151))
        tiled_line(draw, [(x,y),(x+length,y+length//4)], (grey,grey-7,grey-15), 1)
        if length>10:
            tiled_line(draw, [(x+2,y+2),(x+length,y+length//4+1)], (48,45,41), 1)

    return image


if __name__ == '__main__':
    OUT.parent.mkdir(parents=True, exist_ok=True)
    make_texture().save(OUT, optimize=True)
