"""Set C, the hard and overdriven sound of missiles and explosions. Runs last, after recorded_missiles.py and recorded_blasts.py:

  python3 tools/military_audio.py folder

The same CC0 sources as before and a few made by sound designers, see docs/missile-audio-sources.md. Every shot is built from
a crack, a synthesised low thump and a roar, driven together into soft saturation. Bigger rounds play slower and deeper.
"""
import sys
from pathlib import Path
text = (Path(__file__).parent/'recorded_missiles.py').read_text(encoding='utf-8'); exec(compile(text[:text.index('# ---- The shot, close by')], 'kit', 'exec'))
HUGE, DOD, TAPE, FIREWORK, MINES, FOREST, QUARRY, MOUNTAIN = '259300 182429 774245 587180 165808 530163 475780 251401'.split()


def hit(n, s, k=1., lo=None, hi=None, start=0.):
    """A recording from its first loud sample on."""
    x = cut(n, start, .6); y = cut(n, start+max(0, np.argmax(np.abs(x) > .35*np.abs(x).max())/RATE-.002), s, k); return norm(band(y, lo, hi) if lo or hi else y)
def thump(high, low, s, drop=.07):
    t = np.arange(N(s))/RATE; return np.sin(2*np.pi*np.cumsum(low+(high-low)*np.exp(-t/drop))/RATE)*np.minimum(1, t/.002)*np.exp(-t/(s/4.5))
def drive(x, k): x = x/np.quantile(np.abs(x), .998); return np.tanh(x*k)/np.tanh(k)
def loudest(x): return np.sqrt(np.convolve(band(x, 60)**2, np.ones(N(.4))/N(.4), 'same')).max()
def put(name, x, loud, tail=True):
    """Even loudness, so that the balance of the layers in the game stays right."""
    x = x-x.mean(); x = np.tanh(x*loud*(1.35 if tail else 1)/loudest(x)); save(name, x, min(.97, np.abs(x).max()), tail)
env = lambda s, attack, decay, hold=0.: ramp(N(s), attack, decay, hold)
S = 5.9
def roar(size, k, grit, bright, low=None):
    """An endless overdriven motor: tape noise for the body, a real rocket for the detail."""
    x = texture(TAPE, 2, 18, S, size)+.6*texture(CHARGE, .1, 1.7, S, k)
    if bright: x = x+bright*band(texture(HELLFIRE, .1, 2, S, k), 2500)
    if low: x = x+low*band(texture(TITAN, 7, 16, S, .85), None, 420)
    return drive(x, grit)

# ---- Burning motors
MOTORS = dict(small=roar(2.0, 1.25, 1.5, .5), medium=roar(1.7, 1.1, 1.6, .35), large=roar(1.35, .95, 1.7, .2, .3), heavy=roar(1.05, .82, 1.8, 0, .6), dart=roar(2.2, 1.4, 1.7, .6), cell=roar(1.6, 1.0, 1.7, .3, .2))
for n, x in MOTORS.items(): put(f'missile/motor_{n}', loop(x), .26, False)
put('missile/motor_far', loop(band(roar(1.1, .8, 1.6, 0, .5), 28, 560), .9), .27, False)

# ---- The shot, close by
def shot(s, motor, crack, high, low, body, body_gain, grit, decay):
    x = MOTORS[motor]; n = N(s)
    return drive(mix(s, (1, 0, hit(FIREWORK, .62, crack)*env(.62, .0005, .12+.10*(1.2-crack), .05)), (.9, 0, thump(high, low, .45+.3*(1.2-crack))), (body_gain, .02, body), (.85, .015, norm(np.resize(x, n))*env(s, .02, decay, .25))), grit)
put('missile/ignite_small', shot(2.6, 'small', 1.18, 150, 58, hit(RPG, 2, 1.1, start=3.9)*env(2, .003, .3, .1), .5, 1.6, .50), .30)
put('missile/ignite_medium', shot(4.4, 'medium', 1.08, 140, 50, hit(HIMARS, 2.6, 1.05)*env(2.6, .004, .5, .2), .5, 1.7, .75), .31)
put('missile/ignite_large', shot(4.6, 'large', .94, 125, 44, hit(HIMARS, 3.4, .94)*env(3.4, .004, .7, .35), .65, 1.8, .85), .32)
put('missile/ignite_heavy', shot(5.6, 'heavy', .80, 110, 36, hit(HIMARS, 4, .82)*env(4, .004, .9, .5), .75, 1.9, 1.1), .33)
put('missile/ignite_dart', shot(3.0, 'dart', 1.12, 150, 55, hit(ANTITANK, 2.4, 1.05, start=9.9)*env(2.4, .003, .45, .15), .7, 1.8, .55), .31)
put('missile/ignite_cell', shot(3.0, 'cell', .98, 130, 46, hit(CHARGE, 2.6, .95)*env(2.6, .006, .6, .4), .7, 1.8, .7), .31)
put('fleet/eject', drive(mix(1.0, (1, 0, hit(FIREWORK, .5, .62, None, 1800)*env(.5, .001, .10, .04)), (1, 0, thump(120, 48, .5))), 1.6), .28)
put('missile/ignite_far', drive(mix(6.5, (1, .02, hit(HIMARS, 6.4, .82, 28, 620)*env(6.4, .012, 2.2, .8)), (.7, 0, thump(75, 34, 1.0, .12)), (.6, .05, norm(band(np.resize(MOTORS['heavy'], N(6.4)), 28, 480))*env(6.4, .15, 2.4, .8))), 1.6), .27)

# ---- Turbines of the cruise missiles: a whine on top, torn air underneath
def turbine(n, a, k, lo, hi, size, air): return drive(band(texture(n, a, 7, S, k, 1.1), lo, hi)+air*band(texture(TAPE, 2, 18, S, size), 70, 2600), 1.5)
put('missile/jet_storm', loop(turbine(TURBINE, 20, .92, 160, 7000, 1.5, .55), .9), .24, False)
put('missile/jet_scalp', loop(turbine(TURBINE, 39, 1.06, 180, 7600, 1.7, .5), .9), .24, False)
put('missile/jet_kh59', loop(turbine(F22, 2, .84, 110, 5200, 1.15, .75), .9), .25, False)
put('missile/jet_kh69', loop(turbine(J79, 60, .92, 150, 6600, 1.4, .6), .9), .24, False)
put('missile/jet_far', loop(band(turbine(TURBINE, 27, .8, 60, 900, 1.1, .8), 40, 800), .9), .24, False)
fast = subprocess.run(['ffmpeg', '-v', 'error', '-ss', '7', '-t', '25', '-i', str(SRC/f'{J79}.wav'), '-af', 'atempo=2,atempo=2,atempo=2.1', '-f', 's16le', '-'], capture_output=True, check=True).stdout
up = np.frombuffer(fast, '<i2')/32768; up = norm(up*np.linspace(.3, 1, len(up))); air = norm(np.resize(band(texture(TAPE, 2, 18, S, 1.5), 70, 2600), len(up)))*np.linspace(0, 1, len(up))**1.5
put('missile/spool', drive(mix(3.3, (1, 0, up), (.6, 0, air), (.8, 0, thump(120, 50, .4)), (.6, 0, hit(FIREWORK, .5, .9)*env(.5, .001, .08, .02))), 1.4), .27)

# ---- Going by: the tear of the air and the crack of the shock
t = np.arange(N(1.9))/RATE; shape = np.where(t < .2, np.exp(-(.2-t)/.06), np.exp(-(t-.2)/.40)); at = np.cumsum(1.25-.45*np.clip((t-.12)/.25, 0, 1)); tear = np.interp(at, np.arange(2*len(MOTORS['dart'])), np.tile(MOTORS['dart'], 2))
i = np.abs(cut(BOOM, 0, 9.5)).argmax()/RATE; crack = cut(BOOM, max(0, i-.03), .6)
put('missile/pass', drive(mix(1.9, (1, 0, norm(tear)*shape), (.9, .16, norm(crack)*ramp(len(crack), .002, .12, .05))), 1.6), .29)

# ---- The launchers of the other vehicles
for n, k, m in (('rocket', 1.0, 'large'), ('buk', .80, 'heavy')):
    x = shot(4.4, m, .95*k, 120*k+10, 42*k+4, hit(HIMARS, 3.6, k)*env(3.6, .004, .8, .4), .75, 1.9, .9)
    put(f'fleet/{n}_close', x, .32); put(f'fleet/{n}_mid', drive(band(np.r_[x, np.zeros(N(.6))], 30, 2200), 1.3), .29); put(f'fleet/{n}_far', drive(mix(6, (1, .02, hit(HIMARS, 5.9, .82*k, 26, 560)*env(5.9, .012, 2.2, .8)), (.7, 0, thump(72, 32, 1.0, .12))), 1.5), .27)
put('fleet/launch', shot(4.4, 'large', .92, 122, 43, hit(HIMARS, 3.6, .95)*env(3.6, .004, .8, .4), .75, 1.9, .9), .32); put('fleet/rocket', loop(MOTORS['large']), .26, False); put('fleet/cruise', loop(turbine(TURBINE, 32, .9, 130, 6500, 1.4, .55), .9), .25, False)

# ---- Explosions, near: a dense slab with torn edges
for i, (body, start, k, low) in enumerate(((FOREST, 0, .88, 32), (MINES, 2.0, .92, 30), (FOREST, 0, .74, 28)), 1):
    put(f'missile/blast_{i}', drive(mix(4.8, (1, 0, hit(DOD, 2.6, (.85, .95, .72)[i-1])), (.8, 0, hit(body, 4.7, k, start=start)*env(4.7, .0005, .9, .3)), (1, 0, thump(95, low, 1.0, .09)), (.6, 0, hit(HUGE, 4.7, (1.05, .95, .85)[i-1])*env(4.7, .0005, 1.1, .2))), 2.1), .36)
# Middle and far: the slab loses its edge and rolls
for i, k in enumerate((.95, .82, .70), 1): put(f'missile/blast_mid_{i}', drive(mix(5.2, (1, 0, hit(DOD, 3, .8*k, 26, 1700)), (.8, .01, hit(HUGE, 5.1, k, 26, 1500)*env(5.1, .003, 1.5, .4)), (.8, 0, thump(80, 30, 1.0, .11)), (.4, .15, hit(QUARRY, 5, 1, 26, 500)*env(5, .02, 1.8, .4))), 1.8), .30)
for i, (n, k) in enumerate(((QUARRY, 1.), (MOUNTAIN, .8)), 1): put(f'missile/blast_far_{i}', drive(mix(8.5, (1, 0, hit(DOD, 3.4, .5, 26, 650)), (.8, .03, hit(n, 8.4, k, 26, 420)*env(8.4, .02, 2.8, .8)), (.8, 0, thump(70, 28, 1.2, .15)), (.4, .2, hit(HUGE, 8, .6, 26, 380)*env(8, .1, 2.6, .8))), 1.7), .27)
for i, k in enumerate((.72, .60), 1): put(f'missile/blast_bass_{i}', drive(mix(2.6, (1, 0, thump(90, 27, 1.5, .10)), (.7, 0, hit(HUGE, 2.5, k, 20, 120)*env(2.5, .003, .8, .2))), 1.6), .30)
# In the air: short, hard, nothing to throw about
for i, k in enumerate((1.12, 1.0), 1): put(f'missile/burst_{i}', drive(mix(2.8, (1, 0, hit(FIREWORK, .62, .9*k)*env(.62, .0005, .13, .04)), (.9, 0, hit(DOD, 2.4, 1.1*k)*env(2.4, .0005, .35, .08)), (.8, 0, thump(115, 40, .6)), (.35, .02, hit(HUGE, 2.7, 1.2*k)*env(2.7, .001, .7, .1))), 1.9), .33)
put('missile/burst_far', drive(mix(5, (1, 0, hit(DOD, 2.8, .8, 30, 950)*env(2.8, .004, .7, .1)), (.7, 0, thump(85, 34, .8, .1)), (.45, .05, hit(MOUNTAIN, 4.8, 1.1, 30, 800)*env(4.8, .01, 1.4, .3))), 1.6), .26)
put('missile/debris', drive(mix(4.6, (1, 0, norm(cut(MINES, 9.25, 4.6))), (.8, .1, norm(cut(FOREST, 1.0, 4.4)))), 1.5)*env(4.6, .12, 2.2, 1.6), .20)
