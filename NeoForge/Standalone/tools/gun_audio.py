"""Voices of the cannons, built from recordings: python3 tools/gun_audio.py folder. Sources: docs/missile-audio-sources.md.

The M61 is one long recording. The Russian and French 30 mm guns are single shots of a 25 mm autocannon and a heavy machine
gun, laid out at the real rate of fire with the small unevenness of a real gun. Every voice has a loop close by, a loop from
far away, a loop as the crew hears it through the airframe, and the tail after the last shell.
"""
import sys
from pathlib import Path
text = (Path(__file__).parent/'recorded_missiles.py').read_text(encoding='utf-8'); exec(compile(text[:text.index('# ---- The shot, close by')], 'kit', 'exec'))
AUTO, HEAVY, M61, HITS, WHINE, RICO, FLYBY = '854186 239138 611449 148840 187533 148827 855248'.split()

def hit(n, s, k=1., lo=None, hi=None, start=0.):
    x = cut(n, start, .3); y = cut(n, start+max(0, np.argmax(np.abs(x) > .4*np.abs(x).max())/RATE-.0015), s, k); return norm(band(y, lo, hi) if lo or hi else y)
def thump(high, low, s): t = np.arange(N(s))/RATE; return np.sin(2*np.pi*np.cumsum(low+(high-low)*np.exp(-t/.02))/RATE)*np.minimum(1, t/.0015)*np.exp(-t/(s/4))
def drive(x, k): x = x/np.quantile(np.abs(x), .998); return np.tanh(x*k)/np.tanh(k)
def loudest(x): return np.sqrt(np.convolve(band(x, 60)**2, np.ones(N(.3))/N(.3), 'same')).max()
def put(name, x, loud, tail=True): x = x-x.mean(); x = np.tanh(x*loud/loudest(x)); save(name, x, min(.97, np.abs(x).max()), tail)

def shots(k, low):
    """A few different shells of the same gun."""
    out = []
    for i, at in enumerate((.24, .52, .24, .52)):
        s = .17; e = ramp(N(s), .0004, .030, .012); body = hit(AUTO, s, k*(1+.02*i), start=at)*e
        crack = hit(HEAVY, s, k*(1.05-.02*i), 500, None, start=(0, 1.1, 2.68, 1.35)[i])*ramp(N(s), .0003, .016, .004)
        out.append(body+.75*crack+.95*thump(150*k, low, s))
    return out
def gun(rate, k, low, seconds=2.4, twin=False):
    """Endless fire: the pattern wraps round, so the loop has no seam."""
    n = int(seconds*RATE); y = np.zeros(n); S = shots(k, low); count = round(rate*seconds)
    for i in range(count):
        at = int((i+rng.normal(0, .035))*n/count); x = S[rng.integers(4)]*rng.uniform(.84, 1.08)*(.92 if twin and i % 2 else 1); idx = (at+np.arange(len(x))) % n; y[idx] += x
    return y
def room(x, wet, hi, s=.5):
    """Air around the gun, wrapped round like the loop itself."""
    n = len(x); t = np.arange(N(s))/RATE; ir = band(rng.standard_normal(len(t))*np.exp(-t/(s/5)), 80, hi); ir /= np.sqrt((ir**2).sum()); w = np.real(np.fft.ifft(np.fft.fft(x)*np.fft.fft(ir, n))); return x+wet*w
def around(x, lo, hi): y = np.tile(x, 3); return band(y, lo, hi)[len(x):2*len(x)]
def voice(name, x, grit, last):
    x = room(x, .45, 3500); near = drive(x, grit); put(f'gun/{name}_near', near, .30, False)
    put(f'gun/{name}_far', drive(around(room(x, 1.4, 900, .9), 45, 900), 1.3), .25, False)
    put(f'gun/{name}_cabin', drive(around(x, 38, 620)+.18*around(x, 1800, 5200), 1.6), .27, False)
    tail = np.zeros(N(1.7)); a = last*ramp(len(last), .0004, .05, .02); tail[:len(a)] += a; ring = hit(HEAVY, 1.5, .85, 40, 2600, start=3.2)*ramp(N(1.5), .01, .38, .05); tail[N(.01):N(.01)+len(ring)] += .55*ring; put(f'gun/{name}_tail', drive(tail, 1.5), .26)

for name, rate, k, low, twin in (('gsh', 25, .92, 46, False), ('giat', 42, 1.04, 54, False), ('twin', 38, .96, 48, True)): voice(name, gun(rate, k, low, twin=twin), 1.9, shots(k, low)[1])
m = texture(M61, .25, 2.7, 3.0, .97, .5); m = m+.35*around(gun(100, 1.1, 60, len(m)/RATE), 60, 1600); m = loop(m, .5); voice('vulcan', m, 1.6, shots(1.12, 60)[0])

# ---- Shells arriving
for i, (n, at, s) in enumerate(((HITS, .0, .40), (HITS, .41, .42), (WHINE, .42, .5), (WHINE, 4.28, .6), (HITS, .83, .5), (RICO, .39, .5)), 1):
    x = norm(band(cut(n, at, s, .92), 350, None)); put(f'gun/ricochet_{i}', mix(s, (1, 0, x*ramp(len(x), .002, .30, .12))), .20)
for i in range(3):
    b = hit(AUTO, .22, (.62, .55, .70)[i], None, 900, start=(.24, .52, .24)[i])*ramp(N(.22), .001, .045, .01); g = band(rng.standard_normal(N(.30)), 300, 2600)*ramp(N(.30), .004, .055, .01)
    put(f'gun/earth_{i+1}', drive(mix(.32, (1, 0, b), (.35, .006, norm(g))), 1.4), .19); put(f'gun/water_{i+1}', mix(.55, (.7, 0, b), (.8, .015, norm(band(rng.standard_normal(N(.5)), 500, 5200))*ramp(N(.5), .03, .12, .03))), .16)
    c = hit(HEAVY, .2, 1.3+.1*i, 700, None, start=(0, 1.1, 2.68)[i])*ramp(N(.2), .0004, .028, .006); put(f'gun/hard_{i+1}', drive(mix(.3, (1, 0, c), (.6, 0, b)), 1.5), .20)
w = cut(FLYBY, 0, .12); put('gun/pass_1', mix(.22, (1, 0, norm(w)), (.4, .01, norm(band(rng.standard_normal(N(.2)), 900, 6000))*ramp(N(.2), .002, .035)))*1., .22); put('gun/pass_2', mix(.22, (1, 0, norm(cut(FLYBY, 0, .11, 1.12))), (.3, .01, norm(band(rng.standard_normal(N(.2)), 1200, 7000))*ramp(N(.2), .002, .028))), .22)

import json
f = ROOT/'resources/assets/flightblocks/sounds.json'; d = json.loads(f.read_text(encoding='utf-8')); proto = d['missile_motor_small']['sounds'][0]
def entry(names): return {'sounds': [{**(proto if isinstance(proto, dict) else {}), 'name': 'flightblocks:gun/'+n} for n in names]}
for g in ('gsh', 'giat', 'twin', 'vulcan'):
    for p in ('near', 'far', 'cabin', 'tail'): d[f'gun_{g}_{p}'] = entry([f'{g}_{p}'])
d['bullet_ricochet'] = entry([f'ricochet_{i}' for i in range(1, 7)]); d['bullet_pass'] = entry(['pass_1', 'pass_2'])
for k in ('earth', 'water', 'hard'): d['bullet_'+k] = entry([f'{k}_{i}' for i in (1, 2, 3)])
f.write_text(json.dumps(d, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
