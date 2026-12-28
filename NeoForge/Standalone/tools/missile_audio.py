"""Synthesise the missile sound bank. Original procedural audio, no recordings.
Requires NumPy, SciPy and FFmpeg with libvorbis."""
from pathlib import Path
import json, subprocess
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve

RATE = 44100
ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'resources/assets/flightblocks/sounds/missile'
rng = np.random.default_rng(2401)


def t(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def white(seconds):
    return rng.standard_normal(int(seconds * RATE))


def pink(seconds, tilt=1.0):
    n = int(seconds * RATE)
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.maximum(np.fft.rfftfreq(n, 1 / RATE), 18)
    out = np.fft.irfft(spec / f ** (tilt / 2), n)
    return out / out.std()


def band(x, low=None, high=None, order=2):
    if low:
        x = sosfilt(butter(order, low, 'hp', fs=RATE, output='sos'), x)
    if high:
        x = sosfilt(butter(order, high, 'lp', fs=RATE, output='sos'), x)
    return x


def decay(seconds, tau, attack=.002):
    x = t(seconds)
    return np.minimum(1, x / attack) * np.exp(-x / tau)


def wobble(seconds, rate, depth):
    """Slow random gain, the uneven roar of a large burning surface."""
    n = int(seconds * rate) + 3
    knots = rng.standard_normal(n)
    return 1 + depth * np.interp(t(seconds) * rate, np.arange(n), knots)


def drive(x, k):
    return np.tanh(x * k) / np.tanh(k)


def loop(x, fade=.45):
    """Equal power seam. The end flows into the start without a click."""
    n = int(fade * RATE)
    head, tail = x[:n].copy(), x[-n:]
    w = np.linspace(0, np.pi / 2, n)
    out = x[:-n].copy()
    out[:n] = head * np.sin(w) + tail * np.cos(w)
    return out


def room(x, seconds, tau, high, wet):
    ir = band(white(seconds), 40, high) * np.exp(-t(seconds) / tau)
    ir /= np.sqrt((ir ** 2).sum())
    return np.pad(x, (0, len(ir) - 1)) * (1 - wet * .4) + fftconvolve(x, ir) * wet


def save(name, x, peak=.89, tail=True, high=None):
    if high:
        x = band(x, None, high)
    x = band(x - x.mean(), 22) if tail else x - x.mean()
    if tail:
        n = min(len(x) // 3, int(.25 * RATE))
        x[-n:] *= np.linspace(1, 0, n) ** 1.5
    x = x / np.abs(x).max() * peak
    OUT.mkdir(parents=True, exist_ok=True)
    pcm = (x * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '4', str(OUT / (name + '.ogg'))], input=pcm, check=True)


def crackle(seconds, density, tau=.0022):
    """Dense one-sided pressure spikes, the tearing part of rocket noise."""
    n = int(seconds * RATE)
    x = np.zeros(n)
    at = rng.integers(0, n, int(seconds * density))
    x[at] = rng.exponential(1, len(at))
    k = np.exp(-t(tau * 6) / tau)
    return fftconvolve(x, k)[:n]


# ---- Solid motor
S = 5.45
roar = band(pink(S, 1.1), 55, 5200) * wobble(S, 11, .16)
rip = band(crackle(S, 1500), 350, 9000)
rumble = band(pink(S, 2), 28, 150)
save('motor', loop(drive(.75 * roar + .40 * rip / rip.std() + .55 * rumble / rumble.std(), .62)), tail=False)
low = band(pink(S, 1.7), 34, 420) * wobble(S, 5, .24)
far_rip = band(crackle(S, 420, .004), 90, 900)
save('motor_far', loop(low / low.std() + .32 * far_rip / far_rip.std()), tail=False)

# ---- Small turbojet: blade whine, its sidebands, soft exhaust
x = t(S)
drift = np.cumsum(1 + .0016 * np.interp(x * 3, np.arange(int(S * 3) + 3), rng.standard_normal(int(S * 3) + 3))) / RATE
whine = sum(a * np.sin(2 * np.pi * f * drift + p) for f, a, p in
            ((1480, .50, 0), (2215, .22, 1), (2960, .30, 2), (4440, .13, .5), (739, .20, 2.4), (5920, .06, 1)))
exhaust = band(pink(S, 1.2), 90, 2600) * wobble(S, 8, .10)
save('jet', loop(.30 * whine * wobble(S, 13, .08) + .50 * exhaust / exhaust.std()), tail=False)
hum = band(pink(S, 1.6), 45, 700)
save('jet_far', loop(hum / hum.std() + .34 * np.sin(2 * np.pi * 369.5 * drift) * wobble(S, 2, .3)), tail=False)

# ---- Airflow over a coasting round
hiss = band(pink(S, .5), 480, 7800) * wobble(S, 9, .13)
tone = band(white(S), 900, 1250, 3)
save('air', loop(hiss / hiss.std() + .55 * tone / tone.std()), tail=False)

# ---- Ignition: squib, chuffing build-up, roar that hands over to the loop
S = 1.7
x = t(S)
snap = band(white(S), 900, 11000) * decay(S, .016, .0006) * 1.5
punch = np.sin(2 * np.pi * (52 * x + 26 * (1 - np.exp(-x / .05)))) * decay(S, .17)
build = band(pink(S, 1), 70, 6500) * np.minimum(1, x / .10) * np.exp(-np.maximum(0, x - .35) / .36)
chuff = 1 + .55 * np.sin(2 * np.pi * 21 * x) * np.exp(-x / .22)
tear = band(crackle(S, 2100), 420, 10000)
tear = tear / tear.std() * np.exp(-x / .42) * np.minimum(1, x / .03)
save('ignite', drive(1.2 * punch + snap + .72 * build * chuff + .36 * tear, 1.1), .80)
S = 2.4
x = t(S)
body = band(pink(S, 1.8), 32, 380) * np.minimum(1, x / .16) * np.exp(-x / .72)
save('ignite_far', room(body + .9 * np.sin(2 * np.pi * 44 * x) * decay(S, .3, .03), 1.4, .5, 600, .7))

# ---- Close pass: pressure snap and a torn whoosh
S = .95
x = t(S)
nwave = np.where(x < .011, 1 - 2 * x / .011, 0) * 2.0
snapback = band(nwave + .5 * np.roll(nwave, int(.006 * RATE)), 90, 9500)
sweep = band(pink(S, .8), 260, 6200) * np.exp(-((x - .06) / .055) ** 2) + band(pink(S, 1.3), 80, 1300) * decay(S, .26, .05)
save('pass', room(1.5 * snapback + .85 * sweep, .5, .13, 3500, .35))


# ---- Warheads
def blast(seconds, boom, body_tau, crack, dirt, seed_high, weight=1.0):
    x = t(seconds)
    front = band(white(seconds), 500, 13000) * decay(seconds, .010, .0004) * crack
    thump = np.sin(2 * np.pi * (boom * x + boom * .115 * (1 - np.exp(-x / .07)) * 7)) * decay(seconds, .30, .003) * 1.6
    sub = np.sin(2 * np.pi * boom * .62 * x + .7) * decay(seconds, .62, .02) * .9
    fire = band(pink(seconds, 1.35), 34, seed_high) * (decay(seconds, body_tau, .004) + .20 * np.exp(-x / (body_tau * 3.2)))
    fire *= wobble(seconds, 14, .22)
    grit = band(crackle(seconds, 900), 700, 9000)
    grit = grit / grit.std() * np.exp(-x / .34) * np.minimum(1, x / .02) * dirt
    return drive(front + weight * (thump + sub) + 1.5 * fire + grit, 1.25)


for i, boom in enumerate((49, 43), 1):
    save(f'blast_{i}', room(blast(2.6, boom, .33, 2.0, .26, 4200), 1.7, .50, 2600, .52), .95)
for i, boom in enumerate((41, 36), 1):
    save(f'blast_mid_{i}', room(blast(2.6, boom, .46, .55, .05, 1050), 2.3, .72, 900, .8), .93, high=2600)
for i, boom in enumerate((33, 29), 1):
    far = room(blast(3.2, boom, .74, .0, .0, 260), 3.2, 1.1, 300, 1.1)
    save(f'blast_far_{i}', far, .93, high=420)
for i, boom in enumerate((74, 66), 1):
    save(f'burst_{i}', room(blast(1.6, boom, .20, 3.4, .30, 9000, .42), .9, .22, 5200, .35), .9)
save('burst_far', room(blast(2.0, 54, .28, .25, 0, 700), 1.8, .5, 700, .8), .9, high=1300)

# ---- Falling earth and splinters
S = 2.6
x = t(S)
out = np.zeros(len(x))
for _ in range(150):
    at = .08 + rng.gamma(2.1, .34)
    if at > S - .12:
        continue
    n = int((.014 + rng.random() * .055) * RATE)
    hit = rng.standard_normal(n) * np.exp(-np.arange(n) / n * 5)
    centre = 240 + rng.random() ** 2 * 3600
    hit = band(hit, centre * .6, centre * 1.7, 1) * (.15 + rng.random() ** 2) * np.exp(-at / 1.2)
    i = int(at * RATE)
    out[i:i + n] += hit[:len(out) - i]
dust = band(pink(S, 1), 380, 3000) * np.minimum(1, x / .25) * np.exp(-x / .62) * .045
save('debris', room(out + dust, .4, .09, 4200, .22), .8)

# ---- Flare salvo: five dull ejector thumps, then a bright sizzle that falls behind
for n in (1, 2):
    S = 1.9
    x = t(S)
    out = np.zeros(len(x))
    for k in range(5):
        i = int((.004 + k * .050 + rng.random() * .006) * RATE)
        m = len(x) - i
        y = t(S)[:m]
        thump = np.sin(2 * np.pi * (96 * y + 60 * .02 * (1 - np.exp(-y / .02)))) * np.exp(-y / .045)
        snap = band(white(S)[:m], 1500, 12000) * np.exp(-y / .006)
        out[i:] += (.95 * thump + .55 * snap) * (1 - k * .09)
    fizz = band(pink(S, .3), 2300, 11500) * wobble(S, 34, .30) * np.minimum(1, x / .09) * np.exp(-np.maximum(0, x - .28) / .52)
    save(f'flare_{n}', room(drive(out, .9) + .30 * fizz, .45, .10, 5200, .25), .86)

# ---- sounds.json
files = {'motor': ['motor'], 'motor_far': ['motor_far'], 'jet': ['jet'], 'jet_far': ['jet_far'], 'air': ['air'],
         'ignite': ['ignite'], 'ignite_far': ['ignite_far'], 'pass': ['pass'], 'blast': ['blast_1', 'blast_2'],
         'blast_mid': ['blast_mid_1', 'blast_mid_2'], 'blast_far': ['blast_far_1', 'blast_far_2'],
         'burst': ['burst_1', 'burst_2'], 'burst_far': ['burst_far'], 'debris': ['debris'], 'flare': ['flare_1', 'flare_2']}
path = ROOT / 'resources/assets/flightblocks/sounds.json'
# Keep the hand-written lines of the other banks untouched.
lines = [l for l in path.read_text(encoding='utf-8').rstrip().splitlines() if '"missile_' not in l]
assert lines[0] == '{' and lines[-1] == '}'
bank = ['  "missile_%s": {"sounds":%s},' % (k, json.dumps(['flightblocks:missile/' + i for i in v], separators=(',', ':')))
        for k, v in files.items()]
text = '\n'.join(lines[:1] + bank + lines[1:]) + '\n'
json.loads(text)
path.write_text(text, encoding='utf-8')
print(sum(f.stat().st_size for f in OUT.glob('*.ogg')) // 1024, 'KiB in', len(list(OUT.glob('*.ogg'))), 'files')
