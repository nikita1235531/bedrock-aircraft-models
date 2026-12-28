"""Warhead blasts from field recordings:

  dyn      Exploding dynamite, Mazaugues (Vincent Duseigne, CC BY 3.0)             archive.org/details/aporee_34293_39423
  cannon   Cannon fire at Gianicolo hill, Rome (maciej janasik, public domain)     archive.org/details/aporee_24933_28927
  thunder  Continuous thunder, Poznan (maciej janasik, public domain)              archive.org/details/aporee_10272_16622
  dam      Blasting at the Beauregard dam (brunobaratti, public domain)            archive.org/details/aporee_18327_21289

Extract mono 44.1 kHz WAV files and pass their folder:  python3 tools/blast_audio.py folder
Four layers by distance (near, mid, far, bass), air bursts, and the answer of the land: open field, forest, houses, indoors.
"""
import sys, json, types
from pathlib import Path
import numpy as np
from scipy.io import wavfile
from scipy.signal import fftconvolve

folder = Path(sys.argv[1]); here = Path(__file__).parent
text = (here/'missile_audio.py').read_text(encoding='utf-8'); m = types.ModuleType('bank'); m.__file__ = str(here/'missile_audio.py')
exec(compile(text[:text.index('# ---- Solid motor')], 'bank', 'exec'), m.__dict__)
RATE, t, band, drive, white, room, crackle, save, rng = m.RATE, m.t, m.band, m.drive, m.white, m.room, m.crackle, m.save, m.rng
SRC = {k: wavfile.read(folder/(k+'.wav'))[1].astype(float)/32768 for k in ('dyn', 'cannon', 'thunder', 'dam')}
unit = lambda x: x/(x.std()+1e-9)


def take(k, at, s, speed=1.):
    """Seconds s of the recording from at. A lower speed makes the charge heavier."""
    x = SRC[k][int(at*RATE):int((at+s*speed+.05)*RATE)]; n = int(s*RATE); return np.interp(np.arange(n)*speed, np.arange(len(x)), x)


def level(x, w=.35):
    """Take the slow level changes of the recording out, the envelope below replaces them."""
    n = int(w*RATE); return x/(np.sqrt(np.convolve(x*x, np.ones(n)/n, 'same'))+.02*x.std()+1e-9)


def fall(s, fast, slow, share, attack=.004, late=0.):
    x = np.maximum(0, t(s)-late); return np.minimum(1, x/attack)*((1-share)*np.exp(-x/fast)+share*np.exp(-x/slow))


def front(s, width=.011):
    """The pressure wave itself: up at once, down below zero, back."""
    x = t(s); return np.where(x < width*5, (1-x/width)*np.exp(-x/width), 0)


def sub(s, top, low, tau):
    x = t(s); return np.sin(2*np.pi*(low*x+(top-low)*.09*(1-np.exp(-x/.09))))*np.exp(-x/tau)*np.minimum(1, x/.003)


def thunder(at, s, speed=1.): return unit(band(take('thunder', at, s, speed), 45, 1500))


def ground(s, at, speed, crack, roll, k):
    body = level(take('dyn', at, s, speed))*fall(s, .42, 1.7, .30)
    l = min(s, 2.6); snap = unit(band(take('cannon', 163.985, l, speed*1.05), 60))*fall(l, .13, .7, .22, .0005); snap = np.pad(snap, (0, len(body)-len(snap)))
    dirt = band(crackle(s, 420, .003), 500, 7000); dirt = unit(dirt)*fall(s, .30, 1.1, .3, .05, .06)
    body = unit(band(body, 42, None, 3)+1.5*band(body, 110, 1400))*.50
    x = 1.05*body+2.1*crack*snap+3.4*front(s)+1.05*sub(s, 104, 46, .50)+.17*dirt+.16*thunder(roll, s, speed)*fall(s, .9, 2.2, .6, .5, .35)
    return drive(band(x, 32, 9500), k)


for i, (at, speed, crack, roll) in enumerate(((174.72, .92, .85, 66.7), (176.10, .78, .75, 190.0), (175.40, 1.04, .95, 347.6)), 1):
    s = 7.6; near = ground(s, at, speed, crack, roll, 1.5); save(f'blast_{i}', near, .97)
    x = band(near, 26, 1500, 1)*np.minimum(1, t(s)/.012); save(f'blast_mid_{i}', drive(room(x, 2.2, .55, 800, .34)/.9, 1.0), .96, high=2300)
for i, (at, speed, roll) in enumerate(((175.0, .70, 187.5), (176.4, .62, 345.4)), 1):
    s = 8.6; x = band(level(take('dyn', at, s, speed), .5), 38, 300)*fall(s, .9, 2.0, .5, .11); x = unit(x)*.5+.34*thunder(roll, s, .7)*fall(s, .9, 1.7, .5, 1.0, .5)+.6*sub(s, 60, 41, .8)*np.minimum(1, t(s)/.08)
    save(f'blast_far_{i}', drive(room(x, 3.0, 1.1, 280, .7), .8), .95, high=460)
    s = 3.0; save(f'blast_bass_{i}', drive(1.3*sub(s, 92-10*i, 45-3*i, .58)+.7*band(level(take('dyn', at, s, speed)), 40, 120)*fall(s, .45, .9, .4), 1.6), .97, high=150)

# In the air there is no ground to shake: a hard crack, a short body, then splinters.
for i, (at, speed) in enumerate(((175.9, 1.35), (177.2, 1.18)), 1):
    s = 3.8; snap = unit(band(take('cannon', 163.985, s, speed*1.25), 90))*fall(s, .11, .6, .3, .0005)
    x = 1.5*snap+2.4*front(s, .006)+.75*band(level(take('dyn', at, s, speed)), 60)*fall(s, .26, .8, .25)+.8*sub(s, 120, 48, .24)+.10*thunder(190.0, s, 1.2)*fall(s, .6, 1.0, .5, .3, .2)
    save(f'burst_{i}', drive(x, 1.5), .96)
s = 5.0; x = band(level(take('dyn', 176, s, .95), .4), 34, 520)*fall(s, .5, 1.7, .4, .03)+.35*thunder(347.6, s, .9)*fall(s, 1.2, 2.2, .7, .5, .2)+.6*sub(s, 70, 40, .4)
save('burst_far', drive(room(x, 2.4, .8, 500, .6), .8), .93, high=900)


# ---- What the land sends back. Played after the blast.
def scatter(s, count, first, tau, low, high):
    """Many small reflections instead of one smooth reverb."""
    ir = np.zeros(int(s*RATE)); at = first+rng.exponential(tau, count); at = at[at < s-.05]
    ir[(at*RATE).astype(int)] = rng.standard_normal(len(at))*np.exp(-at/tau*.7); return band(ir, low, high)


def answer(ir, hit): x = fftconvolve(hit, ir)[:len(ir)]; return x


hit = unit(ground(1.6, 175.0, .95, .9, 190.0, 1.2))*fall(1.6, .14, .4, .2, .001)
for i, (roll, speed) in enumerate(((66.8, .80), (347.7, .72)), 1):
    s = 9.0; x = thunder(roll, s, speed)*fall(s, 2.4, 4.2, .6, .25)+.55*unit(answer(scatter(s, 26, .30, 1.7, 40, 900), hit))+.35*unit(band(take('dam', 5.9, s, .9), 60, 900))*fall(s, 2, 3.5, .5, .8)
    save(f'echo_open_{i}', drive(x*.42, .8), .80, high=2200)
    s = 5.6; x = unit(answer(scatter(s, 2600, .04, .85, 130, 1500), hit))*fall(s, 1.1, 2.2, .4, .06); save(f'echo_forest_{i}', drive(x*.5, .8), .80, high=2600)
    s = 5.0; ir = scatter(s, 380, .10, .55, 90, 3000); tap = (np.array([.09, .17, .24, .38, .55, .80, 1.12])*(1+.13*i)*RATE).astype(int); ir[tap] += np.array([1, -.9, .8, .65, -.5, .36, .22])*np.abs(ir).max()*5
    save(f'echo_town_{i}', drive(unit(answer(ir, hit))*fall(s, .9, 1.7, .4, .02)*.5, .8), .82, high=4200)
    s = 2.4; x = unit(answer(scatter(s, 9000, .004, .32, 110, 3600), hit))*fall(s, .5, .9, .3, .004); save(f'echo_inside_{i}', drive(x*.55, 1), .84, high=5000)

path = m.ROOT/'resources/assets/flightblocks/sounds.json'; bank = json.loads(path.read_text(encoding='utf-8'))
for name, files in {'blast': 3, 'blast_mid': 3, 'blast_far': 2, 'blast_bass': 2, 'burst': 2, 'echo_open': 2, 'echo_forest': 2, 'echo_town': 2, 'echo_inside': 2}.items():
    bank['missile_'+name] = {'sounds': [f'flightblocks:missile/{name}_{i}' for i in range(1, files+1)]}
path.write_text(json.dumps(bank, indent=2, ensure_ascii=False)+'\n', encoding='utf-8')
