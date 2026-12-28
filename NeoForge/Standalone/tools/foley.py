"""Synthesise every aircraft sound except engines and voice messages. Original procedural audio, no recordings.

Gear, canopy and brake cues follow the animation length. Each airframe has its own size, pump and warning tones.
Requires NumPy, SciPy and FFmpeg with libvorbis. Run from any directory: python tools/foley.py
"""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve

RATE, TAU = 44100, 2 * np.pi
OUT = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks/sounds'
rng = np.random.default_rng(1503)
jobs = []

t = lambda s: np.arange(int(s * RATE)) / RATE
white = lambda s: rng.standard_normal(int(s * RATE))
norm = lambda x: x / (x.std() + 1e-12)
drive = lambda x, k=1.: np.tanh(x * k) / np.tanh(k)
ease = lambda x: np.clip(x, 0, 1) ** 2 * (3 - 2 * np.clip(x, 0, 1))


def band(x, low=None, high=None, order=2):
    if low: x = sosfilt(butter(order, low, 'hp', fs=RATE, output='sos'), x)
    if high: x = sosfilt(butter(order, min(high, 20000), 'lp', fs=RATE, output='sos'), x)
    return x


def pink(s, tilt=1.):
    n = int(s * RATE); f = np.maximum(np.fft.rfftfreq(n, 1 / RATE), 18)
    return norm(np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) / f ** (tilt / 2), n))


def slow(s, rate, depth):
    k = rng.standard_normal(int(s * rate) + 3); return 1 + depth * np.interp(t(s) * rate, np.arange(len(k)), k)


def window(s, a, b, rise=.06, fall=.12):
    """Gate from a to b seconds with soft edges."""
    x = t(s); return ease((x - a) / rise) * ease((b - x) / fall)


def put(out, x, at, gain=1.):
    i = int(at * RATE); n = min(len(x), len(out) - i)
    if n > 0: out[i:i + n] += x[:n] * gain
    return out


def clank(f0, s=.5, ring=.10, bright=1., body=1.):
    """Struck metal: a contact click, inharmonic plate modes and the thump of the structure behind it."""
    x = t(s); y = np.zeros(len(x))
    for r, a in ((1, 1), (1.51, .75), (2.13, .62), (2.87, .5), (3.94, .38 * bright), (5.21, .27 * bright), (7.4, .16 * bright), (9.8, .1 * bright)):
        y += a * np.sin(TAU * f0 * r * (1 + rng.uniform(-.015, .015)) * x + rng.uniform(0, 6)) * np.exp(-x / (ring / r ** .55))
    click = band(white(s), 1400) * np.exp(-x / .0035) * 1.3 * bright
    thud = np.sin(TAU * (f0 * .21 * x + f0 * .004 * (1 - np.exp(-x / .02)))) * np.exp(-x / .055) * 1.9 * body
    return (y * .55 + click + thud) * np.minimum(1, x / .0006)


def pump(s, hz, a, b, load=.10):
    """Hydraulic motor: gear-mesh whine that spins up, labours and winds down, with the rush of fluid."""
    x = t(s); g = window(s, a, b, .22, .34); rpm = hz * (.62 + .38 * ease((x - a) / .30)) * (1 - .30 * ease((x - b + .30) / .30)) * slow(s, 3.5, .010) * (1 - load * np.exp(-((x - (a + b) / 2) / ((b - a) * .30)) ** 2))
    p = TAU * np.cumsum(rpm) / RATE; w = sum(k * np.sin(p * h + q) for h, k, q in ((1, .8, 0), (2, .55, 1), (3, .36, 2), (4, .30, .5), (6.02, .18, 1.7), (9.03, .11, 2.6)))
    w *= 1 + .22 * np.sin(p / 7.)
    return (.36 * norm(w) + .50 * norm(band(pink(s, .5), 420, 5200)) * (1 + .18 * np.sin(p / 7.))) * g


def rush(s, a, b, low, high, tilt=1.1):
    return norm(band(pink(s, tilt), low, high)) * slow(s, 7, .16) * window(s, a, b, .30, .45)


def room(x, s=.35, tau=.07, high=3400, wet=.28):
    ir = band(white(s), 90, high) * np.exp(-t(s) / tau); ir /= np.sqrt((ir ** 2).sum())
    return np.pad(x, (0, len(ir) - 1)) + fftconvolve(x, ir) * wet


def loop(x, fade=.6):
    n = int(fade * RATE); w = np.linspace(0, np.pi / 2, n); out = x[:-n].copy(); out[:n] = x[:n] * np.sin(w) + x[-n:] * np.cos(w); return out


def save(name, x, rms=.12, peak=.80, seamless=False, length=None):
    if length: x = x[:int(length * RATE)] if len(x) > length * RATE else np.pad(x, (0, int(length * RATE) - len(x)))
    x = x - x.mean()
    if not seamless:
        x = band(x, 28); n = min(len(x) // 3, int(.09 * RATE)); x[-n:] *= np.linspace(1, 0, n) ** 1.5; x[:32] *= np.linspace(0, 1, 32)
    g = rms / np.sqrt((x ** 2).mean()); top = np.abs(x).max() * g
    if top > peak: x = np.sign(x) * peak * np.tanh(np.abs(x) * g / peak * 1.15) / np.tanh(max(1.15, top / peak * 1.15))    # round off peaks, keep the body
    else: x = x * g
    jobs.append((name, (np.clip(x, -.98, .98) * 32767).astype('<i2').tobytes()))


def write(job):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '4', str(OUT / (job[0] + '.ogg'))], input=job[1], check=True)


def tone(s, hz, harmonics=((1, 1), (2, .32), (3, .14), (5, .05)), vib=0):
    p = TAU * np.cumsum(np.full(int(s * RATE), hz) * (1 + vib * np.sin(TAU * 6 * t(s)))) / RATE; return sum(a * np.sin(p * h) for h, a in harmonics)


def beeps(s, notes):
    """notes: start, length, pitch"""
    out = np.zeros(int(s * RATE))
    for at, d, hz in notes: put(out, tone(d, hz) * np.minimum(1, t(d) / .004) * np.minimum(1, (d - t(d)) / .012), at)
    return band(out, 220, 7800)


def boom(s, size=1.):
    """Fuel-air blast: pressure front, rolling body and a long ground rumble."""
    x = t(s); f = band(white(s), 300, 9000) * np.exp(-x / .030) * 1.2; b = norm(band(pink(s, 1.6), 30, 520)) * np.exp(-x / (.42 * size)) * slow(s, 14, .28); l = norm(band(pink(s, 2.3), 24, 95)) * np.exp(-x / (.85 * size))
    sub = np.sin(TAU * (34 * x + 1.7 * (1 - np.exp(-x / .10)))) * np.exp(-x / .28); return drive(.9 * f + 1.5 * b + 1.1 * l + 1.6 * sub, .8)


def debris(s, n, f0, start=.15, spread=1.6):
    out = np.zeros(int(s * RATE))
    for _ in range(n): put(out, clank(f0 * rng.uniform(.6, 2.6), .30, rng.uniform(.03, .09), 1.2, .3), start + rng.exponential(spread / 3), rng.uniform(.10, .45))
    return out


# ---------------------------------------------------------------- airframes: size, pump pitch, brightness, caution, urgent
FLEET = {'ru_mig_29': (1.02, 372, .95, (988, 740), 1180), 'ru_su_24m': (.72, 254, .80, (587, 440), 740), 'ru_su_30': (.86, 306, .90, (784, 659), 988), 'ru_su_33': (.80, 288, .92, (880, 659), 1047), 'ru_su_34': (.74, 268, .84, (698, 523), 880),
         'f16c': (1.18, 452, 1.10, (1000, 1000), 1500), 'f22': (.98, 410, 1.00, (820, 1100), 1320), 'rafale_c': (1.10, 430, 1.05, (932, 1245), 1397)}
for plane, (key, hz, bright, (hi, lo), alarm) in FLEET.items():
    big = 1 / key; f0 = 265 * key
    # Doors open first, then the legs drop into the wind and lock. Retraction runs the other way.
    S = 4.0; y = pump(S, hz, .06, 3.42) * .95 + rush(S, .25, 3.9, 70, 900, 1.5) * .62 * big + rush(S, .15, 3.6, 900, 5200, .7) * .20
    put(y, clank(f0 * .92, .6, .10, bright, 1.2), .02, 2.0); put(y, clank(f0 * 1.35, .4, .05, bright, .5), .66, 1.1)
    for k, at in enumerate((3.12, 3.21, 3.42)): put(y, clank(f0 * (.62, .70, .80)[k], .7, .15, bright * .9, 1.9), at, (2.2, 2.9, 1.5)[k])
    save(plane + '_gear_open', room(y), .115, .84, length=S)
    y = pump(S, hz * 1.10, .10, 3.55, .16) * 1.05 + rush(S, 0, 2.9, 70, 900, 1.5) * .55 * big + rush(S, 0, 2.7, 900, 5200, .7) * .17
    for k, at in enumerate((.03, .15)): put(y, clank(f0 * (.70, .95)[k], .6, .12, bright, 1.5), at, (2.3, 1.3)[k])
    put(y, clank(f0 * .74, .6, .10, bright * .8, 1.7), 3.02, 2.0)
    for k, at in enumerate((3.55, 3.66)): put(y, clank(f0 * (.88, 1.25)[k], .4, .07, bright, 1.3), at, (2.4, 1.4)[k])
    save(plane + '_gear_close', room(y), .115, .84, length=S)
    # Canopy: seal bleeds off, actuator lifts, stop. Closing ends with the seal taking pressure.
    S = 2.3; x = t(S); act = pump(S, hz * 1.85, .22, 1.92, .05); seal = norm(band(white(S), 2300, 11000))
    y = act * .75 + seal * np.exp(-x / .16) * .85 + rush(S, .2, 1.9, 160, 1200) * .16; put(y, clank(f0 * 1.9, .35, .05, bright, .7), .01, 1.5); put(y, clank(f0 * 1.15, .4, .07, bright, 1.2), 1.94, 1.7)
    save(plane + '_hood_open', room(y, .3, .05, 5200, .3), .105, .80, length=S)
    y = pump(S, hz * 1.75, .04, 1.74, .05) * .75 + rush(S, .1, 1.7, 160, 1200) * .16 + seal * ease((x - 1.86) / .04) * np.exp(-np.maximum(0, x - 1.90) / .14) * .7
    put(y, clank(f0 * .95, .5, .09, bright, 1.8), 1.74, 2.6); put(y, clank(f0 * 1.7, .3, .04, bright, .8), 1.87, 1.7)
    save(plane + '_hood_close', room(y, .3, .05, 5200, .3), .105, .80, length=S)
    y = np.zeros(int(.42 * RATE)); put(y, clank(f0 * 1.05, .4, .06, bright, 1.5), .004, 1.4); put(y, clank(f0 * 1.55, .32, .045, bright, .9), .072, 1.1); save(plane + '_latch', room(y, .15, .03, 4200, .25), .105, .82, length=.45)
    y = np.zeros(int(.15 * RATE)); x = t(.06)
    for at, f, g in ((.002, 2300, 1.), (.041, 3050, .72)): put(y, (np.sin(TAU * f * key ** .5 * x) * np.exp(-x / .0045) + .8 * band(white(.06), 2500) * np.exp(-x / .0022) + .7 * np.sin(TAU * 330 * x) * np.exp(-x / .010)), at, g)
    save(plane + '_switch', y, .105, .72)
    # Touchdown: rubber spins up with a chirp while the struts take the weight.
    S = 1.15; x = t(S); f = (1250 * np.exp(-x / .20) + 430) * key ** .5 * slow(S, 38, .035); p = TAU * np.cumsum(f) / RATE
    y = (np.sin(p) + .6 * np.sin(2.01 * p) + .4 * np.sin(2.97 * p)) * (.55 + .45 * norm(band(white(S), None, 90))) * np.exp(-x / .15) * .55 + norm(band(white(S), 700, 5200)) * np.exp(-x / .17) * .55
    y += norm(band(pink(S, 1.8), 35, 260)) * np.exp(-x / .30) * .8 * big; put(y, clank(f0 * .30, .6, .10, .3, 2.6), .012, 1.7); put(y, clank(f0 * .55, .5, .08, .5, 1.1), .19, .8)
    save(plane + '_touch', room(y), .125, .84, length=S)
    S = .9; y = band(white(S), 200, 7500) * np.exp(-t(S) / .018) * 1.3; put(y, clank(f0 * .52, .8, .20, bright * 1.2, 2.3), .002, 1.8); y += debris(S, 7, 700 * key, .05, .5) * .7; save(plane + '_hit', room(y, .4, .08, 5200, .35), .115, .80, length=S)
    S = 3.6; y = boom(S, 1.0 * big ** .5); put(y, clank(f0 * .30, 1.2, .35, 1, 2.6), .02, .9); y += debris(S, 30, 420 * key, .10, 2.2) * .55 + rush(S, .3, 3.3, 60, 700, 1.6) * .22; save(plane + '_crash', room(y, .9, .22, 2600, .4), .10, .82, length=S)
    save(plane + '_caution', beeps(.46, ((.0, .19, hi), (.225, .20, lo))), .115, .60)
    save(plane + '_urgent', beeps(.45, [(k * .11, .085, alarm if k % 2 == 0 else alarm * .75) for k in range(4)]), .12, .60)
    if plane.startswith('ru_'): save(plane + '_ready', beeps(.62, ((0, .13, lo), (.15, .13, hi), (.30, .30, hi * 1.5))) * np.exp(-t(.62) / .5), .085, .50)
    S = 6.6; low = norm(band(pink(S, 1.5), 60, 420 * key)); mid = norm(band(pink(S, .8), 420, 1900 * key)); whistle = norm(band(white(S), 1500 * key, 1720 * key, 3)); save(plane + '_wind', loop(low * slow(S, 4, .15) * .8 + mid * slow(S, 6, .12) * .55 + whistle * slow(S, 2, .3) * .10), .115, .60, True)

# ---------------------------------------------------------------- shared mechanics and air
save('gear_servo', pump(1.1, 330, .03, .98) + rush(1.1, 0, 1.0, 90, 900) * .4, .105, .7)
y = np.zeros(int(.45 * RATE)); put(y, clank(230, .44, .12, .9, 1.8), .003, 1.6); put(y, clank(330, .35, .07, .9, 1), .085, 1.); save('gear_latch', room(y), .11, .84, length=.5)
y = pump(.75, 520, .02, .62) * .8 + rush(.75, .03, .70, 300, 3200) * .5; put(y, clank(420, .2, .04, 1, .6), .62, .9); save('brake_servo', y, .10, .7)
S = 7.6; save('airflow', loop(norm(band(pink(S, 1.6), 40, 380)) * slow(S, 3, .18) + .55 * norm(band(pink(S, .9), 380, 2400)) * slow(S, 5, .14) + .16 * norm(band(white(S), 2400, 8000))), .20, .88, True)
S = 6.6; x = t(S); c = (x % 3.0) / 3.0                              # breathing against the mask under load
inh, exh = ease(c / .06) * ease((.40 - c) / .10), ease((c - .47) / .03) * ease((.93 - c) / .30)
save('strain_air', loop(norm(band(white(S), 900, 4600)) * inh * .75 + norm(band(pink(S, .8), 260, 1900)) * exh * 1.0 + norm(band(white(S), 5000, 11000)) * exh * .10, .6), .115, .80, True)
y = norm(band(pink(S, 2), 30, 120)) * .35 * slow(S, 2, .3)          # airframe creaks: stick-slip pulses through plate modes
for _ in range(11):
    d = rng.uniform(.25, .7); n = int(d * RATE); r = np.interp(np.arange(n), (0, n), (rng.uniform(26, 60), rng.uniform(14, 90))); e = (np.diff(np.floor(np.cumsum(r) / RATE), prepend=0) > 0) * rng.uniform(.5, 1, n)
    put(y, fftconvolve(e, clank(rng.uniform(140, 420), .16, .03, .6, .6))[:n] * np.hanning(n), rng.uniform(.65, S - 1.4), rng.uniform(.6, 1.4))
save('strain_hull', loop(y, .6), .13, .85, True)
S = 3.4; x = t(S); crack = lambda: band(np.exp(-t(.09) / .006) * np.sin(TAU * 105 * t(.09)) + band(white(.09), 900) * np.exp(-t(.09) / .004) * .5, 40)
y = norm(band(pink(S, 2.1), 26, 210)) * np.exp(-x / .75) * .55 * slow(S, 9, .3) * np.minimum(1, x / .01)
for at, g in ((.004, 5.5), (.128, 4.6)): put(y, crack(), at, g); put(y, np.sin(TAU * 41 * t(.5)) * np.exp(-t(.5) / .10), at, 2.4)
save('sonic_boom', room(y, 1.4, .40, 900, .7), .13, .82, length=S)
S = .95; y = norm(band(pink(S, 1), 180, 2600)) * np.exp(-t(S) / .20) * ease(t(S) / .03) * .6; put(y, clank(240, .5, .09, .9, 2.4), .004, 2.4); put(y, clank(390, .4, .06, 1.1, .8), .058, 1.4); put(y, band(white(.2), 900, 9000) * np.exp(-t(.2) / .03), .02, .9); save('store_away', room(y), .15, .88, length=S)
for k in range(1, 5):                                              # chaff cartridges
    S = .6; y = np.zeros(int(S * RATE))
    for j in range(3): put(y, np.sin(TAU * (150 * t(.2) + 3 * (1 - np.exp(-t(.2) / .012)))) * np.exp(-t(.2) / .030) * 1.3 + band(white(.2), 1300, 11000) * np.exp(-t(.2) / .012) * .8, .003 + j * (.055 + rng.uniform(-.006, .006)), 1 - .18 * j)
    save(f'flare_burst_{k}', room(y, .3, .07, 5200, .35), .115, .80, length=S)
save('aircraft_crash', room(boom(3.4, 1.2) + debris(3.4, 34, 380, .1, 2.2) * .5, 1.0, .28, 2400, .5), .20, .92, length=3.4)
S = 2.6; save('blast_far', room(norm(band(pink(S, 2.2), 26, 190)) * np.exp(-t(S) / .55) * ease(t(S) / .02) * slow(S, 7, .3) + np.sin(TAU * 38 * t(S)) * np.exp(-t(S) / .30), 1.2, .4, 420, .7), .10, .75, length=S)

# ---------------------------------------------------------------- cannon. Interval between rounds, weight, tail
def shot(s, weight, crackle):
    x = t(s); return drive(band(white(s), 500, 11000) * np.exp(-x / (.0042 * crackle)) * 1.5 + norm(band(pink(s, 1.2), 70, 1500)) * np.exp(-x / (.016 * weight)) * 1.2 + np.sin(TAU * (88 / weight * x + 1.6 * (1 - np.exp(-x / .007)))) * np.exp(-x / (.022 * weight)) * 1.9, 1.1)
def burst(s, step, weight, crackle, first=1.):
    y = np.zeros(int(s * RATE)); k = 0
    while k * step < s - .02: put(y, shot(.12, weight, crackle), k * step + rng.uniform(0, step * .05), (first if k == 0 else 1) * rng.uniform(.88, 1.05)); k += 1
    return y
for gun, step, weight, crackle in (('gsh', .040, 1.25, 1.15), ('giat', .024, 1.10, 1.0), ('vulcan', .0100, .62, .75)):
    for k in (1, 2, 3): save(f'{gun}_{k}', burst(.16, step, weight, crackle), .125, .78)
    save(gun + '_attack', burst(.16, step, weight, crackle, 1.8), .16, .86)
    y = np.zeros(int(.95 * RATE)); put(y, shot(.12, weight, crackle), .002, 1.3); y = room(y, .9, .20, 1900, 1.1)[:len(y)]; save(gun + '_release', y + norm(band(pink(.95, 1.8), 40, 300)) * np.exp(-t(.95) / .22) * .10, .075, .55)
    y = room(burst(.30, step * 1.25, weight * 1.3, .6), .5, .13, 700, .9); save(gun + '_far', band(y, 45, 950), .115, .62, length=.42)
save('gun_cabin', band(burst(.16, .040, 1.5, .5), 35, 620), .12, .62); save('vulcan_cabin', band(burst(.16, .010, .9, .5), 45, 700), .115, .60)
S = .30; x = t(S); p = TAU * np.cumsum(120 + 640 * ease(x / .22)) / RATE; spin = lambda p: np.sin(p) + .5 * np.sin(2 * p) + .3 * np.sin(3 * p) + .2 * np.sin(6 * p)
save('vulcan_up', norm(spin(p)) * ease(x / .10) + .4 * norm(band(white(S), 900, 6000)) * ease(x / .2), .11, .6)
S = .95; x = t(S); p = TAU * np.cumsum(90 + 670 * np.exp(-x / .30)) / RATE; save('vulcan_down', (norm(spin(p)) + .35 * norm(band(white(S), 700, 5000))) * np.exp(-x / .30), .11, .6)

# ---------------------------------------------------------------- cockpit tones. Voices stay untouched
for name, notes in (('mig_29', (988, 1319)), ('su_33', (880, 1175)), ('su_24m', (587, 784))): save(name + '_chime', beeps(.42, ((0, .14, notes[0]), (.13, .28, notes[1]))) * np.exp(-t(.42) / .20), .085, .42)
S = .6; save('seeker_lock', beeps(S, ((0, .09, 880), (.105, .09, 1175), (.21, .38, 1568))), .20, .72)
S = 3.9; x = t(S); p = TAU * np.cumsum(620 * (1 + .010 * np.sin(TAU * 1.0 * x)) * slow(S, 5, .006)) / RATE      # seeker growl
save('seeker_scan', loop(drive((np.sin(p) + .5 * np.sin(2 * p) + .25 * np.sin(3 * p)) * (.62 + .38 * np.sin(TAU * 27 * x) ** 3), 1.4) + .16 * norm(band(white(S), 700, 3000)), .55), .105, .50, True)
save('threat_beep', beeps(.62, [(k * .15, .09, 1480) for k in range(4)]), .15, .62)
save('su_33_incoming', beeps(.80, [(k * .1, .1, 1175 if k % 2 == 0 else 880) for k in range(8)]), .095, .62); save('su_33_lock', beeps(1.4, ((0, .60, 988), (.70, .60, 988))), .095, .55)
y = np.zeros(int(.20 * RATE)); put(y, clank(1500, .15, .012, .8, .5), .002); put(y, clank(1150, .12, .010, .7, .4), .055, .6); save('chuika_key', y, .055, .30)
S = .55; x = t(S); y = norm(tone(S, 100, ((1, 1), (2, .8), (3, .5), (6, .3)))) * ease(x / .25) * .5; put(y, clank(900, .2, .03, 1, .9), .003, 1.8); y += norm(tone(S, 1046)) * ease((x - .24) / .02) * np.exp(-np.maximum(0, x - .26) / .10) * .4; save('ew_power', y, .08, .40)

if __name__ == '__main__':
    with ThreadPoolExecutor(8) as pool: list(pool.map(write, jobs))
    print(len(jobs), 'files', sum((OUT / (n + '.ogg')).stat().st_size for n, _ in jobs) // 1024, 'KiB')
