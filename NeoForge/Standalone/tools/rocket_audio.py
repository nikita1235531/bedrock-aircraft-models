"""Rocket motors from recordings of live launches, public domain works of the US armed forces:

  atacms  An M270 launcher fires an ATACMS missile (5th Mobile Public Affairs Detachment)   archive.org/details/DOD104565407
  tlam    USS Monterey fires a Tomahawk, solid booster (US Navy)                            archive.org/details/DOD105511524

Extract mono 44.1 kHz WAV files and pass their folder:
  python3 tools/rocket_audio.py folder        expects mil_atacms.wav and mil_tlam.wav
"""
import sys
from pathlib import Path
import numpy as np
from scipy.io import wavfile
import importlib.util, types

folder = Path(sys.argv[1])
# The helpers of the synthetic bank, without running it.
text = (Path(__file__).parent/'missile_audio.py').read_text(encoding='utf-8'); m = types.ModuleType('bank'); m.__file__ = str(Path(__file__).parent/'missile_audio.py')
exec(compile(text[:text.index('# ---- Solid motor')], 'bank', 'exec'), m.__dict__)
RATE, t, band, decay, loop, drive, room, white = m.RATE, m.t, m.band, m.decay, m.loop, m.drive, m.room, m.white
A, B = (wavfile.read(folder/n)[1].astype(float)/32768 for n in ('mil_atacms.wav', 'mil_tlam.wav'))      # A: the shot and the climb, B: the booster close by
cut = lambda x, a, s: x[int(a*RATE):int(a*RATE)+int(s*RATE)].copy()
unit = lambda x: x/(x.std()+1e-9)


def save(name, x, peak=.89, tail=True, high=None, fleet=False):
    keep = m.OUT; m.OUT = keep.parent/'fleet' if fleet else keep; m.save(name, x, peak, tail, high); m.OUT = keep


def seams(x, s):
    """Even out slow level changes, a loop must not pump."""
    n = int(.5*RATE); env = np.sqrt(np.convolve(x*x, np.ones(n)/n, 'same')); return x/(env+1e-9)


S = 5.45
even = lambda n, *q: [v[:n] for v in q]
N = int(S*RATE)
booster, climb, under = even(N, seams(band(cut(B, 1.55, S+.1), 40), S), seams(band(cut(A, 16.6, S+.1), 1500), S), seams(band(cut(A, 18.4, S+.1), 40, 320), S))
save('motor', loop(drive(.80*booster+.28*climb+.45*under, .60)), tail=False)
low, rip = even(N, seams(band(cut(A, 18.6, S+.1), 34, 800), S), seams(band(cut(B, 1.7, S+.1), 60, 560), S))
save('motor_far', loop(low+.45*rip), tail=False)

# The shot itself: the crack of the igniter at 15.02 s, half a second of pressure, then the full motor.
on = 15.005; s = 1.9; x = t(s); lit = cut(A, on, s)[:len(x)]; roar = unit(cut(B, .62, s)[:len(x)])
crack = lit/np.abs(lit[:int(.05*RATE)]).max()
save('ignite', drive((1.25*crack*np.exp(-np.maximum(0, x-.30)/.5)+.30*roar*np.minimum(1, x/.05))*np.exp(-np.maximum(0, x-.55)/.36), 1.1), .92)
s = 3.0; x = t(s); far = band(cut(A, on, s)[:len(x)], 30, 620); far = far/np.abs(far).max(); push = unit(band(cut(A, 16.2, s)[:len(x)], 30, 520))
save('ignite_far', room(far+.22*push*np.minimum(1, x/.12)*np.exp(-np.maximum(0, x-.7)/.7), .9, .30, 600, .40))

# The round goes by: the motor bends from high to low while it swells and dies away.
s = 1.05; x = t(s); src = cut(B, 2.2, 3); speed = 1.45-.85/(1+np.exp(-(x-.20)/.035)); at = np.cumsum(speed); whoosh = np.interp(at, np.arange(len(src)), src)
crack = np.where(x < .008, 1-2*x/.008, 0)*2.2
save('pass', drive(unit(whoosh)*.5*np.exp(-(np.where(x < .20, (.20-x)/.10, (x-.20)/.26)) ** 2)+band(np.roll(crack, int(.19*RATE)), 120, 10000), .9), .9)

# Launches from the ground: the same motor, larger and heard from three distances.
def launch(s, lo, hi, gain, thump, wet):
    x = t(s); shot = cut(A, on, s)[:len(x)]; y = band(.55*unit(cut(B, .62, s)[:len(x)])+1.1*shot/shot.std()*np.exp(-np.maximum(0, x-.4)/.6), lo, hi)
    return room(drive(gain*unit(y)*np.minimum(1, x/.03)*np.exp(-np.maximum(0, x-.9)/(s*.24))+thump*np.sin(2*np.pi*(44*x+16*(1-np.exp(-x/.06))))*decay(s, .20)+thump*.7*band(white(s), 800, hi)*decay(s, .014), .8), .5, .16, hi, wet)
for n in ('rocket', 'buk'):
    big = n == 'buk'
    save(n+'_close', launch(2.4, 45, 9000, .42, 1.2 if big else .8, .22), .92, fleet=True); save(n+'_mid', launch(2.9, 38, 1800, .5, .7, .4), .9, fleet=True); save(n+'_far', launch(3.4, 30, 480, .6, .3, .6), .88, fleet=True)
save('launch', launch(2.4, 45, 7000, .45, 1.0, .25), .9, fleet=True)
n = int(4.45*RATE); save('rocket', loop(drive(.8*seams(cut(B, 1.6, 4.6), 4)[:n]+.35*seams(band(cut(A, 17, 4.6), 1500), 4)[:n], .55)), tail=False, fleet=True)

# ---- Surface-to-air rounds. Buk: a heavy, low motor. Pantsir: a dart that is gone in a blink.
def resample(x, k): return np.interp(np.arange(0, len(x)-1, k), np.arange(len(x)), x)
S = 5.45; N = int(S*RATE)
heavy = resample(cut(B, 1.55, 7.9), .72)[:N]; deep = resample(cut(A, 17.0, 7.5), .66)[:N]
save('motor_heavy', loop(drive(.85*seams(band(heavy, 32), S)+.60*seams(band(deep, 30, 240), S), .70)), tail=False)
dart = resample(cut(B, 1.6, 7.6), 1.36)[:N]; hiss = resample(cut(A, 16.3, 7.9), 1.42)[:N]
save('motor_dart', loop(drive(.85*seams(band(dart, 70), S)+.42*seams(band(hiss, 2200), S), .62)), tail=False)
def shot(s, k, boom, tau, body):
    x = t(s); lit = resample(cut(A, on, s*k+.1), k)[:len(x)]; lit = lit/np.abs(lit[:int(.06*RATE)]).max()
    push = unit(resample(cut(B, .60, s*k+.1), k)[:len(x)])
    return drive(1.3*lit*np.exp(-np.maximum(0, x-.35)/.5)+body*push*np.minimum(1, x/.04)*np.exp(-np.maximum(0, x-tau)/(tau*.55))
                 +.9*np.sin(2*np.pi*(boom*x+boom*.4*(1-np.exp(-x/.05))))*decay(s, .20), 1.15)
save('ignite_heavy', shot(2.6, .70, 38, .95, .42), .95)
save('ignite_dart', shot(1.3, 1.40, 74, .30, .34), .93)

# ---- Cruise missiles. A small turbojet is mostly torn air. The blades add a narrow, never quite steady band of the
# same noise instead of a clean tone, which is what made the old one sound like a toy.
def blades(x, *tones):
    return sum(a*unit(band(band(x, f*.985, f*1.015, 2), f*.985, f*1.015, 2)) for f, a in tones)
long = np.concatenate([cut(B, 1.5, 6.6)])[:int(6.6*RATE)]; src = seams(long, 6.6)
N = int(S*RATE)
whine = blades(src, (1370, .30), (2055, .10), (2740, .22), (4110, .09))[:N]
save('jet', loop(drive(.72*unit(band(src, 110, 3000)[:N])+.22*unit(band(src, 3000, 9000)[:N])+whine, .45)), tail=False)
save('jet_far', loop(unit(band(src, 40, 620)[:N])+.10*unit(band(src, 1330, 1410, 2)[:N])), tail=False)
# Start: cartridge pop, blades running up, then the jet takes hold.
s = 2.6; x = t(s); up = 1-np.exp(-x/.62); n = len(x); f = 260+1110*up; ph = 2*np.pi*np.cumsum(f)/RATE
flutter = 1+.35*unit(band(white(s), 4, 40)); base = unit(cut(B, 2.0, s)[:n])
pop = band(white(s), 300, 6000)*decay(s, .030, .001)*.8+np.sin(2*np.pi*70*x)*decay(s, .09)*.8
rising = (.16*np.sin(ph+.6*np.cumsum(unit(band(white(s), 3, 60)))/RATE*40)+.07*np.sin(2*ph))*flutter*up*np.exp(-np.maximum(0, x-1.6)/.45)
save('spool', drive(pop+rising+.40*band(base, 90, 5200)*up**2*np.exp(-np.maximum(0, x-1.7)/.40), .8), .84)
n = int(4.0*RATE); track = seams(cut(B, 1.6, 4.6), 4); save('cruise', loop(drive(.75*unit(band(track, 90, 4200)[:n])+blades(track, (1180, .24), (2360, .18))[:n], .45)), tail=False, fleet=True)

import json
path = m.ROOT/'resources/assets/flightblocks/sounds.json'; names = ('motor_heavy', 'motor_dart', 'ignite_heavy', 'ignite_dart', 'spool')
lines = [l for l in path.read_text(encoding='utf-8').rstrip().splitlines() if not any('"missile_%s"' % k in l for k in names)]
text = '\n'.join(lines[:1]+['  "missile_%s": {"sounds":["flightblocks:missile/%s"]},' % (k, k) for k in names]+lines[1:])+'\n'
json.loads(text); path.write_text(text, encoding='utf-8')
