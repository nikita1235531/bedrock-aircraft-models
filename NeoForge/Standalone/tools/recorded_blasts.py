"""Explosions cut from real recordings, CC0, see docs/missile-audio-sources.md. Run after downloading them:

  python3 tools/recorded_blasts.py folder

Layers by distance as before: near, middle, far and bass, two air bursts, falling debris, and the echo of open land and forest.
"""
import sys
from pathlib import Path
text = (Path(__file__).parent/'recorded_missiles.py').read_text(encoding='utf-8'); exec(compile(text[:text.index('# ---- The shot, close by')], 'kit', 'exec'))
MINES, FOREST, MOUNTAIN, CHARGES, QUARRY, FIESTA, PINES = '165808 530163 251401 182432 475780 160798 734094'.split()
hit = lambda n, a, s, k=1., lo=None, hi=None: norm(band(cut(n, a, s, k), lo, hi)) if lo or hi else norm(cut(n, a, s, k))
soft = lambda x, a=.010, b=9: x*ramp(len(x), a, b)

# Near: the crack and the torn air of a mine clearing, with the punch of dynamite under it.
save('missile/blast_1', limit(mix(4.4, (1, 0, hit(MINES, 2.166, 4.4)*ramp(N(4.4), .0005, 1.5, .5)), (.85, 0, hit(MOUNTAIN, .056, 3, .9, None, 260)), (.45, 0, hit(CHARGES, 1.098, 1.0, .9))), 1.7), .97)
save('missile/blast_2', limit(mix(4.4, (1, 0, hit(FOREST, .0, 4.4, .92)*ramp(N(4.4), .0005, 1.3, .5)), (.9, 0, hit(MOUNTAIN, .056, 3, .8, None, 240)), (.55, 0, hit(MINES, 2.166, 1.2, .8)*ramp(N(1.2), .0005, .35))), 1.7), .97)
save('missile/blast_3', limit(mix(4.8, (1, 0, hit(MINES, 2.166, 4.8, .80)*ramp(N(4.8), .0005, 1.7, .6)), (.9, 0, hit(QUARRY, .15, 3, 1.1, None, 220)*ramp(N(3), .003, .55, .25)), (.5, 0, hit(CHARGES, 1.396, 1.2, .85))), 1.7), .97)
# Middle: the edge is gone, the body rolls.
for i, (n, a, k, h) in enumerate(((MOUNTAIN, .056, 1., 2600), (MOUNTAIN, .056, .86, 2000), (MINES, 2.166, .9, 1700)), 1):
    save(f'missile/blast_mid_{i}', limit(mix(5.2, (1, 0, soft(hit(n, a, 5.2, k, 28, h), .003)*ramp(N(5.2), .003, 2.6, .8)), (.45, .05, soft(hit(QUARRY, .15, 5, 1, 26, 420)))), 1.4), .95)
# Far: thunder behind the horizon.
save('missile/blast_far_1', limit(soft(hit(QUARRY, 0, 8.5, 1.05, 24, 420), .03)*ramp(N(8.5), .03, 5, 2), 1.2), .95); save('missile/blast_far_2', limit(mix(8.5, (1, 0, soft(hit(MOUNTAIN, .056, 8.5, .82, 24, 460), .03)), (.5, .3, soft(hit(FIESTA, .1, 8, .9, 24, 500), .05))), 1.2), .95)
save('missile/blast_bass_1', limit(mix(2.6, (1, 0, hit(MOUNTAIN, .056, 2.6, .72, 20, 110)), (.7, 0, hit(MINES, 2.166, 2.4, .7, 20, 120)))*ramp(N(2.6), .003, .9, .3), 1.3), .97); save('missile/blast_bass_2', limit(hit(QUARRY, .15, 2.6, .9, 20, 110)*ramp(N(2.6), .003, .9, .3), 1.3), .97)
# In the air there is no ground to throw: a hard dry clap.
save('missile/burst_1', limit(mix(2.8, (1, 0, hit(CHARGES, 1.396, 1.4)), (.7, 0, hit(MINES, 2.166, 2.6, 1.15)*ramp(N(2.6), .0005, .5, .12)), (.5, 0, hit(MOUNTAIN, .056, 2.4, 1.1, None, 300))), 1.5), .96)
save('missile/burst_2', limit(mix(2.8, (1, 0, hit(CHARGES, 1.098, .28, .95)), (.85, 0, hit(FOREST, 0, 2.6, 1.12)*ramp(N(2.6), .0005, .42, .12)), (.5, 0, hit(MOUNTAIN, .056, 2.4, 1.2, None, 300))), 1.5), .96)
save('missile/burst_far', limit(soft(hit(MOUNTAIN, .056, 5, 1.12, 28, 900), .006)*ramp(N(5), .006, 1.8, .6), 1.3), .94)
save('missile/debris', limit(mix(4.6, (1, 0, hit(MINES, 9.25, 4.6, 1, 180)), (.8, .1, hit(FOREST, 1.0, 4.4, 1, 220))), 1.1)*ramp(N(4.6), .12, 2.2, 1.6), .9)
save('missile/echo_open_1', limit(soft(hit(FIESTA, .9, 6, 1, 30, 1400), .5), 1.), .85); save('missile/echo_open_2', limit(soft(hit(MOUNTAIN, 1.6, 6, 1, 30, 1500), .5), 1.), .85)
save('missile/echo_forest_1', limit(soft(hit(PINES, .30, 4, .95, 40, 2400), .12), 1.), .85); save('missile/echo_forest_2', limit(soft(hit(PINES, .45, 4, .84, 40, 2000), .15), 1.), .85)
