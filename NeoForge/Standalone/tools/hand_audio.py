"""Latches worked by hand: missile lugs on the pylon and the cab door. Dry steel, no ring."""
import json, types
from pathlib import Path
import numpy as np
text = (Path(__file__).parent/'missile_audio.py').read_text(encoding='utf-8'); m = types.ModuleType('bank'); m.__file__ = str(Path(__file__).parent/'missile_audio.py')
exec(compile(text[:text.index('# ---- Solid motor')], 'bank', 'exec'), m.__dict__)
RATE, t, band, white, drive = m.RATE, m.t, m.band, m.white, m.drive
m.rng = np.random.default_rng(77)
SOUNDS = m.ROOT/'resources/assets/flightblocks/sounds'


def hit(total, at, weight, bright, tau=.035):
    """One blow of steel on steel. weight lowers it, bright opens it."""
    x = t(total); y = np.zeros(len(x)); q = x-at; on = q >= 0; q = np.where(on, q, 0)
    for f, a in ((92/weight**.4, 1.1*weight), (214, .8), (467, .55), (1130, .34*bright), (2480, .26*bright), (4310, .16*bright)):
        y += a*np.sin(2*np.pi*f*q+f)*np.exp(-q/(tau*(300/f) ** .35))
    return on*(y+1.4*bright*band(white(total), 1400, 11000)*np.exp(-q/.0035)+.8*band(white(total), 180, 1600)*np.exp(-q/.018))


def scrape(total, a, b, lo, hi, gain):
    x = t(total); return gain*band(white(total), lo, hi)*np.clip((x-a)/.02, 0, 1)*np.clip((b-x)/.03, 0, 1)*(1+.5*np.sin(2*np.pi*31*x))


def save(folder, name, x, peak):
    m.OUT = SOUNDS/folder; m.save(name, drive(x, .9), peak)


save('', 'store_lock', hit(.62, .30, 1.5, 1)+.45*hit(.62, .375, .7, 1.4, .02)+scrape(.62, .02, .30, 500, 3200, .10), .86)
save('', 'store_unlock', .7*hit(.50, .01, .8, 1.3, .02)+.8*hit(.50, .13, 1.2, .7)+scrape(.50, .16, .34, 400, 2600, .08), .80)
save('fleet', 'door_open', .8*hit(.55, .01, .7, 1.2, .02)+.5*hit(.55, .09, 1.1, .5)+scrape(.55, .12, .42, 240, 1500, .07), .72)
save('fleet', 'door_close', hit(.60, .06, 1.9, .55, .05)+.5*hit(.60, .115, .7, 1.2, .018), .88)
path = m.ROOT/'resources/assets/flightblocks/sounds.json'
lines = [l for l in path.read_text(encoding='utf-8').rstrip().splitlines() if not any(k in l for k in ('"store_lock"', '"store_unlock"', '"fleet_door_'))]
new = ['  "store_lock": {"sounds":["flightblocks:store_lock"]},', '  "store_unlock": {"sounds":["flightblocks:store_unlock"]},',
       *('  "fleet_%s": {"sounds":[{"name":"flightblocks:fleet/%s","attenuation_distance":32}]},' % (n, n) for n in ('door_open', 'door_close'))]
text = '\n'.join(lines[:1]+new+lines[1:])+'\n'; json.loads(text); path.write_text(text, encoding='utf-8')
