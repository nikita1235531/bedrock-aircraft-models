"""Missile sounds cut from real recordings. All of them are CC0 or public domain, see docs/missile-audio-sources.md.

Download the sounds listed there from freesound.org as mono 44.1 kHz WAV files named by their number, then run
  python3 tools/recorded_missiles.py folder
The recordings stay what they are: trimmed, levelled, tuned to the size of the motor, faded and looped. Nothing is synthesised.
"""
import json, subprocess, sys
from pathlib import Path
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfiltfilt

RATE = 44100; ROOT = Path(__file__).resolve().parents[1]; OUT = ROOT/'resources/assets/flightblocks/sounds'; SRC = Path(sys.argv[1]); rng = np.random.default_rng(5); cache = {}
HIMARS, HELLFIRE, ANTITANK, BAZOOKA, CHARGE, TITAN, RPG, ROCKET, TURBINE, F22, J79, FLYBY, BOOM = '854476 162368 184274 438531 854511 675750 249298 182794 205581 187734 704945 189446 182050'.split()


def cut(n, a, s, k=1.):
    """s seconds from a, played k times faster."""
    if n not in cache: cache[n] = wavfile.read(SRC/f'{n}.wav')[1].astype(float)/32768
    x = cache[n][int(a*RATE):]; m = int(s*RATE); at = np.arange(m)*k; y = np.interp(at, np.arange(len(x)), x, right=0); e = min(m, int(len(x)/k)); q = min(e//3, int(.35*RATE)); y[e-q:e] *= np.linspace(1, 0, q) if e < m else 1; return y
def band(x, lo=None, hi=None, order=3):
    if lo: x = sosfiltfilt(butter(order, lo, 'hp', fs=RATE, output='sos'), x)
    if hi: x = sosfiltfilt(butter(order, hi, 'lp', fs=RATE, output='sos'), x)
    return x
def level(x): return x/(np.sqrt(np.mean(x*x))+1e-12)
def ramp(n, a, b, hold=0.): t = np.arange(n)/RATE; return np.minimum(1, t/max(a, 1e-4))*np.exp(-np.maximum(0, t-hold)/b)
def limit(x, k=1.): x = x/np.quantile(np.abs(x), .998)*k; return np.tanh(x*1.1)
def texture(n, a, s, seconds, k=1., grain=.62):
    """An endless roar out of a short steady stretch: overlapping pieces from random places, so no rhythm repeats."""
    src = cut(n, a, s/k, k); g = int(grain*RATE); h = g//2; m = int(seconds*RATE); y = np.zeros(m+2*g); w = np.sin(np.pi*(np.arange(g)+.5)/g); last = -1
    env = np.sqrt(np.convolve(src**2, np.ones(4410)/4410, 'same'))+1e-6; src = src/env
    for p in range(0, m+g, h):
        i = rng.integers(0, len(src)-g)
        while last >= 0 and abs(i-last) < g//3: i = rng.integers(0, len(src)-g)
        y[p:p+g] += src[i:i+g]*w; last = i
    return level(y[h:h+m])
def loop(x, fade=.5):
    n = int(fade*RATE); w = np.linspace(0, np.pi/2, n); y = x[:-n].copy(); y[:n] = x[:n]*np.sin(w)+x[-n:]*np.cos(w); return y
def save(name, x, peak=.92, tail=True):
    x = x-x.mean()
    if tail: n = min(len(x)//3, int(.4*RATE)); x[-n:] *= np.linspace(1, 0, n)**1.6
    x = x/np.abs(x).max()*peak
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '5', str(OUT/f'{name}.ogg')], input=(x*32767).astype('<i2').tobytes(), check=True)


def mix(s, *parts):
    y = np.zeros(int(s*RATE))
    for gain, at, x in parts: i = int(at*RATE); x = x[:len(y)-i]; y[i:i+len(x)] += gain*x
    return y
norm = lambda x: x/np.quantile(np.abs(x), .999)
N = lambda s: int(s*RATE)

# ---- The shot, close by
rip = level(cut(HELLFIRE, .05, 2.1))
save('missile/ignite_small', limit(mix(2.6, (1.0, 0, norm(cut(RPG, 3.955, 2.5, 1.12))), (.30, .03, rip*ramp(len(rip), .05, .40, .55))), 1.2))
save('missile/ignite_medium', limit(cut(ROCKET, 7.262, 4.4), 1.3))
save('missile/ignite_large', limit(mix(4.6, (1.0, 0, norm(cut(HIMARS, .004, 4.6, 1.08))), (.55, 0, norm(cut(RPG, .108, 2, .85)))), 1.3))
save('missile/ignite_heavy', limit(mix(5.6, (1.0, 0, norm(cut(HIMARS, .004, 5.6, .84))), (.75, 0, norm(band(cut(ANTITANK, 0, 2.4, .72), None, 1800)))), 1.35))
save('missile/ignite_dart', limit(cut(ANTITANK, 10.0, 3.0, 1.05), 1.2))
save('missile/ignite_cell', limit(cut(CHARGE, .016, 3.0)*ramp(N(3.0), .012, .75, 1.3), 1.25))
save('fleet/eject', limit(band(cut(RPG, .108, 1.0, .80), 40, 1500)*ramp(N(1.0), .002, .20, .10)))
# ---- and from far away: the same launches behind kilometres of air
save('missile/ignite_far', limit(mix(6.5, (1.0, .02, norm(band(cut(HIMARS, .004, 6.4, .9), 28, 620)*ramp(N(6.4), .012, 9))), (.55, 0, norm(band(cut(BAZOOKA, 2.38, 6.3), 28, 900)*ramp(N(6.3), .012, 9)))), 1.15))

# ---- Burning motors
S = 5.9
save('missile/motor_small', loop(limit(texture(HELLFIRE, .1, 2.0, S, 1.12)+.42*band(texture(CHARGE, .1, 1.7, S, 1.25), 4200), .62)), .8, False)
save('missile/motor_medium', loop(limit(texture(HIMARS, .05, 1.5, S, 1.14)+.55*texture(CHARGE, .1, 1.7, S), .62)), .82, False)
save('missile/motor_large', loop(limit(texture(CHARGE, .1, 1.7, S, .92)+.5*band(texture(TITAN, 7, 16, S), None, 400), .62)), .84, False)
save('missile/motor_heavy', loop(limit(texture(HIMARS, .05, 1.5, S, .82)+.8*band(texture(TITAN, 7, 16, S, .85), None, 420), .64)), .86, False)
save('missile/motor_dart', loop(limit(texture(CHARGE, .1, 1.7, S, 1.42)+.7*texture(HELLFIRE, .1, 2.0, S, 1.34), .62)), .8, False)
save('missile/motor_cell', loop(limit(texture(CHARGE, .1, 1.7, S, 1.06), .62)), .82, False)
save('missile/motor_far', loop(limit(band(cut(TITAN, 9, S), 28, 520), .75), .9), .86, False)

# ---- Turbines of the cruise missiles: engine test stand, a fighter at idle, a start cart. Low rumble of the big engine removed.
save('missile/jet_storm', loop(limit(band(cut(TURBINE, 21, S, .92), 120, 7000), .6), .9), .78, False)
save('missile/jet_scalp', loop(limit(band(cut(TURBINE, 40, S, 1.04), 140, 7500), .6), .9), .78, False)
save('missile/jet_kh59', loop(limit(band(cut(F22, 3, S, .86), 90, 5200), .6), .9), .8, False)
save('missile/jet_kh69', loop(limit(band(cut(J79, 62, S, .90), 130, 6500), .6), .9), .78, False)
save('missile/jet_far', loop(limit(band(cut(TURBINE, 28, S, .8), 50, 700), .65), .9), .8, False)
fast = subprocess.run(['ffmpeg', '-v', 'error', '-ss', '7', '-t', '25', '-i', str(SRC/f'{J79}.wav'), '-af', 'atempo=2,atempo=2,atempo=2.1', '-f', 's16le', '-'], capture_output=True, check=True).stdout
up = np.frombuffer(fast, '<i2')/32768; up = up*np.linspace(.35, 1, len(up)); save('missile/spool', limit(mix(3.3, (.9, 0, norm(up)), (.6, 0, norm(cut(RPG, .108, .7, .9))*ramp(N(.7), .002, .10)))))

# ---- Going by
fly = cut(ANTITANK, 10.62, 1.7, 1.1); peak = N(.18); t = np.arange(len(fly)); shape = np.where(t < peak, np.exp(-(peak-t)/N(.07)), np.exp(-(t-peak)/N(.42)))
i = np.abs(cut(BOOM, 0, 9.5)).argmax()/RATE; crack = cut(BOOM, max(0, i-.03), .6)
save('missile/pass', limit(mix(1.9, (1.0, 0, norm(fly)*shape), (.8, .13, norm(crack)*ramp(len(crack), .002, .12, .05)))))
save('missile/air', loop(limit(band(texture(FLYBY, 7, 8, S), 300, 3200), .5)), .7, False)

# ---- Launchers and rounds of the other vehicles
for n, k in (('rocket', 1.0), ('buk', .82)):
    close = norm(cut(HIMARS, .004, 4.4, k)); save(f'fleet/{n}_close', limit(mix(4.4, (1, 0, close), (.7, 0, norm(cut(ANTITANK, 0, 2.2, .8*k)))), 1.3))
    save(f'fleet/{n}_mid', limit(mix(5, (1, 0, norm(band(cut(HIMARS, .004, 5, k), 30, 2200))), (.45, 0, norm(band(cut(BAZOOKA, 2.38, 5), 30, 2400)))), 1.2)); save(f'fleet/{n}_far', limit(mix(6, (1, .02, norm(band(cut(HIMARS, .004, 5.9, k), 26, 560)*ramp(N(5.9), .012, 9))), (.6, 0, norm(band(cut(BAZOOKA, 10.3, 6), 26, 800)*ramp(N(6), .012, 9))))))
save('fleet/launch', limit(mix(4.4, (1, 0, norm(cut(HIMARS, .004, 4.4, .95))), (.7, 0, norm(cut(ANTITANK, 0, 2.2, .8)))), 1.3))
save('fleet/rocket', loop(limit(texture(CHARGE, .1, 1.7, S, .9), .6)), .82, False); save('fleet/cruise', loop(limit(band(cut(TURBINE, 33, S, .9), 110, 6500), .6), .9), .8, False)
