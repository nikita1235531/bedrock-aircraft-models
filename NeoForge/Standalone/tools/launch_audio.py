"""Launch and flight sounds of every missile, built from recordings of live launches and a model of motor crackle.

Recordings, public domain works of the US armed forces:
  atacms  an M270 launcher fires (5th Mobile Public Affairs Detachment)      archive.org/details/DOD104565407
  tlam    USS Monterey fires a missile with a solid booster (US Navy)        archive.org/details/DOD105511524

A large solid motor does not hiss evenly. Its jet throws out steep pressure fronts, heard as tearing and crackling, over a
deep rumble that gusts. The fronts are added here as single short waves. The alarm bell of the ship is filtered out.
  python3 tools/launch_audio.py folder          expects mil_atacms.wav and mil_tlam.wav
"""
import importlib.util, json, sys, types
from pathlib import Path
import numpy as np
from scipy.io import wavfile
from scipy.signal import filtfilt, iirnotch, resample_poly

HERE = Path(__file__).parent; folder = Path(sys.argv[1])
text = (HERE/'missile_audio.py').read_text(encoding='utf-8'); m = types.ModuleType('bank'); m.__file__ = str(HERE/'missile_audio.py')
exec(compile(text[:text.index('# ---- Solid motor')], 'bank', 'exec'), m.__dict__)
RATE, t, band, loop, drive, room = m.RATE, m.t, m.band, m.loop, m.drive, m.room
rng = np.random.default_rng(77)
A, B = (wavfile.read(folder/n)[1].astype(float)/32768 for n in ('mil_atacms.wav', 'mil_tlam.wav'))
unit = lambda x: x/(np.sqrt(np.mean(x*x))+1e-12)


def hush(x, probe):
    """Notch out the steady tones found in a stretch without the motor."""
    f = np.abs(np.fft.rfft(probe*np.hanning(len(probe)))); hz = np.fft.rfftfreq(len(probe), 1/RATE); left = f.copy()
    for _ in range(14):
        i = int(left.argmax())
        if hz[i] > 400 and left[i] > 14*np.median(f):
            for w in (.988, 1, 1.012): x = filtfilt(*iirnotch(min(hz[i]*w, RATE*.49), 32, RATE), x)
        left[max(0, i-60):i+60] = 0
    return x


ON = 14.9+np.argmax(np.abs(A[int(14.9*RATE):int(15.6*RATE)]) > .5*np.abs(A[int(14.9*RATE):int(15.6*RATE)]).max())/RATE-.004      # the igniter
B = hush(B, B[int(.05*RATE):int(.5*RATE)])
def cut(x, a, s): n = int(s*RATE); y = x[int(a*RATE):int(a*RATE)+n]; return np.pad(y, (0, n-len(y)))
def tune(x, k, n): return np.interp(np.arange(n)*k, np.arange(len(x)), x)


def crackle(n, rate, width, gust):
    """Steep fronts at random moments, denser and stronger while the jet gusts."""
    out = np.zeros(n+4000); p = np.clip(gust, .15, 3)*rate/RATE; at = np.flatnonzero(rng.random(n) < p)
    for i, a in zip(at, rng.exponential(1, len(at))):
        w = int(RATE*width*(.5+rng.random())); front = np.linspace(1, -.55, max(3, w)); out[i:i+len(front)] += min(a, 5)*front*np.hanning(2*len(front))[len(front):]**.35
    return out[:n]


def gusts(n, hz, depth):
    k = int(n/RATE*hz)+4; y = np.interp(np.arange(n)*hz/RATE, np.arange(k), rng.standard_normal(k)); return np.exp(y*depth)


def roar(s, k=1., tear=1., deep=1., rate=700, width=.0009, bright=6500, src='b'):
    """The burning motor. k: size of the motor as pitch of the recording, tear: crackle, deep: rumble."""
    n = int(s*RATE); g = gusts(n, 5.5, .26); body = tune(cut(B, 1.35, 6.4) if src == 'b' else cut(A, 16.4, 7.8), k, n)
    if k*s > 6.2: body = tune(np.concatenate([loop(cut(B, 1.35, 6.4), .6)]*3), k, n)
    low = tune(np.concatenate([loop(cut(A, 17.2, 6.6), .8)]*3), .78*k, n)
    x = .75*unit(band(body, 70*k, bright))*g+.95*deep*unit(band(low, 30, 190*k))*gusts(n, 2.2, .34)+.85*tear*unit(band(crackle(n, rate*k, width/k, g), 160*k, bright*1.3))*g
    return unit(x)


def strike(s, k, thump, boom):
    """The igniter: the recorded crack, a pressure wave that is felt, and the push behind it."""
    n = int(s*RATE); x = t(s)[:n]; shot = tune(cut(A, ON, min(9, s*k+.4)), k, n); shot = np.tanh(1.6*shot/np.abs(shot[:int(.08*RATE)]).max())
    wave = np.sin(2*np.pi*np.cumsum(boom*(1+1.6*np.exp(-x/.028)))/RATE)*np.minimum(1, x/.003)*np.exp(-x/.17)
    return shot*np.exp(-x/.34)+thump*wave


def fade(s, hold, tail, rise=.05): x = t(s); return np.minimum(1, x/rise)*np.exp(-np.maximum(0, x-hold)/tail)
def finish(x, k=.9): x = band(x, 26); return drive(x/np.quantile(np.abs(x), .998)*k, 1.15)
def save(name, x, peak=.9, tail=True, fleet=False):
    keep = m.OUT; m.OUT = keep.parent/'fleet' if fleet else keep; m.save(name, x, peak, tail, None); m.OUT = keep


#          k     tear  deep  thump boom  rate  hold  tail
CLASS = dict(
    small=(1.42, 1.25, .55, .55, 78, 900, .30, .42),      # R-60, AIM-9, R-73, MICA: a rip of cloth
    medium=(1.08, 1.05, .85, .85, 58, 760, .45, .60),     # R-77, AIM-120, R-27
    large=(.84, .95, 1.10, 1.10, 46, 620, .60, .80),      # Kh-29, Kh-31, the big R-27ER
    heavy=(.68, .90, 1.35, 1.45, 36, 520, .95, 1.10),     # Buk
    dart=(1.55, 1.45, .75, 1.00, 66, 1000, .22, .34),     # Pantsir: a whip crack, gone at once
    cell=(1.02, 1.05, .95, .90, 54, 740, .40, .62))       # Tor, once it is above the vehicle
S = 5.4
for name, (k, tear, deep, thump, boom, rate, hold, tail) in CLASS.items():
    s = 2.0+hold+tail*1.3; go = roar(s, k, tear, deep, rate)*fade(s, hold, tail, .035)
    y = .95*strike(s, k, thump, boom)+.62*go
    save('ignite_'+name, room(finish(y, 1.5), .7, .10, 5200, .16), .95)
    save('motor_'+name, loop(finish(roar(S+.45, k, tear, deep, rate), .62)), .8, tail=False)

# The Tor throws its round out by gas first: a dull clap and a rush of air. The motor lights a moment later, above the hull.
s = .9; x = t(s); clap = 1.2*np.sin(2*np.pi*(56*x+3.4*(1-np.exp(-x/.02))))*np.exp(-x/.10)+.60*unit(band(m.white(s), 80, 1500))*np.exp(-x/.11)*np.minimum(1, x/.004)
save('eject', room(finish(clap+.26*unit(band(m.white(s), 300, 3600))*np.minimum(1, x/.05)*np.exp(-np.maximum(0, x-.14)/.12)), .7, .10, 3600, .2), .92, fleet=True)

# From afar the crackle melts into a rolling thunder that comes and goes with the wind.
n = int((S+.45)*RATE); far = roar(S+.45, .74, .5, 1.5, 420, .002, 900); save('motor_far', loop(finish(band(far, 28, 620)*gusts(n, 1.7, .42), .7)), .85, tail=False)
s = 4.6; far = band(1.0*strike(s, .74, 1.2, 40)+.75*roar(s, .74, .6, 1.5, 420, .002, 1200)*fade(s, 1.1, 1.0, .12), 28, 780); save('ignite_far', room(finish(far, 1.4), 1.8, .28, 620, .55), .95)

# ---- Cruise missiles: a small turbojet is a narrow whine inside a hollow rush. Each engine has its own pitch and beat.
def turbine(s, f, rush, whine, growl):
    n = int(s*RATE); x = np.arange(n)/RATE; drift = np.cumsum(f*(1+.004*np.interp(x*3, np.arange(int(s*3)+4), rng.standard_normal(int(s*3)+4))))*2*np.pi/RATE
    air = unit(band(tune(cut(A, 17.2, 7.4), .95, n), 180, 3400)); hollow = unit(band(air, rush*.6, rush*1.7)); y = .80*hollow+.42*air+growl*unit(band(tune(cut(A, 17.0, 7.4), .7, n), 45, 210))*gusts(n, 2, .25)
    for h, a in ((1, 1), (2.02, .30), (3.01, .09)):  y += whine*a*np.sin(h*drift+.5*np.sin(drift*.031*h))*(.72+.28*unit(band(rng.standard_normal(n), 3, 28)).clip(-1.5, 1.5))
    return unit(y)
JETS = dict(storm=(980, 620, .17, .60), scalp=(1060, 660, .16, .52), kh59=(760, 470, .15, .85), kh69=(1390, 820, .20, .42))
for name, (f, rush, whine, growl) in JETS.items():
    save('jet_'+name, loop(finish(turbine(S+.45, f, rush, whine, growl), .55)), .8, tail=False)
save('jet_far', loop(finish(band(turbine(S+.45, 840, 420, .06, 1.1), 40, 760)*gusts(n, 1.4, .30), .6)), .8, tail=False)
s = 2.7; x = t(s); up = 1-np.exp(-x/.55); ph = 2*np.pi*np.cumsum(180+820*up)/RATE; whirl = (.20*np.sin(ph)+.08*np.sin(2.02*ph))*up*(.75+.25*unit(band(rng.standard_normal(len(x)), 3, 30)).clip(-1.5, 1.5))
rush = unit(band(tune(cut(A, 17.2, 7.4), .95, len(x)), 170, 3000)); pop = 1.3*np.sin(2*np.pi*(58*x+2.6*(1-np.exp(-x/.02))))*np.exp(-x/.10)+.5*unit(band(m.white(s), 200, 4200))*np.exp(-x/.05)
save('spool', room(finish((pop+whirl+.42*rush*up**2)*np.exp(-np.maximum(0, x-1.9)/.30)), .5, .10, 4200, .12), .88)

# ---- Passing by: no sliding whistle. A shock, then the tearing motor drops away.
s = 1.5; x = t(s); tear = roar(s, 1.2, 1.5, .8, 1000); snap = crackle(len(x), 0, .001, np.ones(len(x))); i = int(.16*RATE); w = int(.0032*RATE); snap[i:i+w] = np.linspace(1, -1, w)*5.5
save('pass', room(finish(1.5*tear*np.where(x < .16, np.exp(-(.16-x)/.045), np.exp(-(x-.16)/.24))*.8+band(snap, 60, 9000), 1.6), .6, .12, 4000, .2), .95)
wind = unit(band(rng.standard_normal(int((S+.45)*RATE)), 260, 2600)); save('air', loop(finish(wind*gusts(len(wind), 6, .22), .5)), .7, tail=False)

# ---- The launcher as the crowd around it hears the shot.
def launcher(s, k, lo, hi, wet, hold, tail): return room(finish(band(.95*strike(s, k, 1.3, 40)+.7*roar(s, k, 1, 1.3, 600)*fade(s, hold, tail), lo, hi), 1.5), 1.1, .18, hi, wet)
save('launch', launcher(3.4, .92, 28, 8200, .22, .6, .7), .95, fleet=True)
for n_, k in (('rocket', .92), ('buk', .70)):
    save(n_+'_close', launcher(3.2, k, 28, 8800, .2, .6, .7), .95, fleet=True); save(n_+'_mid', launcher(3.8, k, 28, 2300, .4, .7, .9), .93, fleet=True); save(n_+'_far', launcher(4.6, k, 26, 620, .6, .9, 1.1), .92, fleet=True)

path = m.ROOT/'resources/assets/flightblocks/sounds.json'; bank = json.loads(path.read_text(encoding='utf-8'))
for k in [f'{a}_{b}' for a in ('ignite', 'motor') for b in CLASS]+['jet_'+j for j in JETS]: bank['missile_'+k] = {'sounds': ['flightblocks:missile/'+k]}
for old in ('ignite', 'motor', 'jet'): bank.pop('missile_'+old, None); (m.OUT/f'{old}.ogg').unlink(missing_ok=True)
bank['fleet_eject'] = {'sounds': [{'name': 'flightblocks:fleet/eject', 'attenuation_distance': 300}]}
path.write_text(json.dumps(bank, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
