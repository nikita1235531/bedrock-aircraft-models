"""Dry, hard versions of the mechanical, weapon and warning sounds: less mud, a stronger strike, a short tail.

Engines, voices and the rocket motors of rocket_audio.py stay as they are. The input always comes from the
commit BASE, so running the tool twice changes nothing.   python3 tools/strict_audio.py
"""
import concurrent.futures, json, re, subprocess
from pathlib import Path
import numpy as np

BASE, RATE = '1e9240e', 44100
ROOT = Path(__file__).resolve().parents[1]; DIR = 'resources/assets/flightblocks/sounds/'
ENGINE = re.compile(r'engine|intake|exhaust|burner|_hot|cab_|_start$|_stop$|flyby|decel|burn_on|burn_off|_light$|jet_roar|motor|_idle|_drive|spool|throttle|missile_jet|missile_ignite|missile_pass|fleet_rocket|fleet_launch|fleet_buk|fleet_(panther|truck|field|heli|kvn|mavic|lancet|wing|shahed)_far|fleet_cruise')
VOICE = re.compile(r'^(us|ua|rafale|radio|ru)_(attack|decoy|engine|fuel|g_limit|hot|pull_up|sink_rate|threat|too_low_gear|speed)$|too_low|terrain|sink_rate|pull_up')
LOOP = re.compile(r'air$|airflow|_wind$|_fault$|strain_|fleet_(track|wheel|shell|air|radar_run)$|seeker_scan')
MOVE = re.compile(r'gear_(open|close|servo)|hood_|brake_servo|deploy|fold')
BLAST = re.compile(r'blast|crash|burst|heavy|tank|gun_(close|mid|far)|truck_(close|mid|far)|intercept|debris|sonic|flare|approach|open$|forest|inside|urban|whistle')


def tone(x):
    """Zero phase and circular, so that loops keep their seam."""
    f = np.fft.rfftfreq(len(x), 1/RATE); g = 1/np.sqrt(1+(42/np.maximum(f, 1)) ** 6)
    bell = lambda c, octaves, db: 10 ** (db/20*np.exp(-(np.log2(np.maximum(f, 1)/c)/octaves) ** 2))
    return np.fft.irfft(np.fft.rfft(x)*g*bell(310, .75, -4.5)*bell(3300, .9, 2.6)*bell(9500, .8, -1.5), len(x))


def envelope(x, up, down):
    a = np.abs(x); n = max(1, int(.001*RATE)); a = a[:len(a)//n*n].reshape(-1, n).max(1) if len(a) >= n else a; e = np.empty(len(a)); v = 0
    ku, kd = np.exp(-1/up), np.exp(-1/down)
    for i, s in enumerate(a): v = s+(v-s)*(ku if s > v else kd); e[i] = v
    return np.interp(np.arange(len(x)), np.arange(len(e))*n+n/2, e)


def strict(x, names):
    peak = np.abs(x).max(); y = tone(x)
    if any(LOOP.search(n) for n in names): return y/np.abs(y).max()*peak*.92
    move, blast = any(MOVE.search(n) for n in names), any(BLAST.search(n) for n in names)
    fast, slow = envelope(y, 1.5, 28), envelope(y, 18, 120)
    y = y*(1+(.35 if move else .75)*np.clip(fast/(slow+1e-4)-1, 0, 1.5))                  # the strike itself
    e = envelope(y, 2, 45); y = y*(e/e.max()+1e-5) ** (.18 if move else .30 if blast else .50)    # quiet parts go down
    if not move:
        at = int(np.argmax(e)); q = (np.arange(len(y))-at)/RATE; hold, tau = (.45, .55) if blast else (.10, .12+.10*len(y)/RATE)
        y = y*np.exp(-np.maximum(0, q-hold)/tau)
    y = np.tanh(y/np.abs(y).max()*1.35)/np.tanh(1.35)
    loud = np.nonzero(np.abs(y) > .0022)[0]; end = min(len(y), loud[-1]+int(.015*RATE)) if len(loud) else len(y)
    if move: end = len(y)
    y = y[:end].copy(); n = min(len(y)//4, int(.02*RATE)); y[-n:] *= np.linspace(1, 0, n)
    return y*peak


def work(job):
    name, keys = job; rel = DIR+name+'.ogg'; top = subprocess.run(['git', 'rev-parse', '--show-prefix'], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    raw = subprocess.run(['git', 'show', f'{BASE}:{top}{rel}'], cwd=ROOT, capture_output=True, check=True).stdout
    ch = int(subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'stream=channels', '-of', 'csv=p=0', '-'], input=raw, capture_output=True).stdout.split()[0])
    x = np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', '-', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-'], input=raw, capture_output=True, check=True).stdout, '<f4').astype(float)
    y = np.clip(strict(x, keys), -.98, .98)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '4', str(ROOT/rel)], input=y.astype('<f4').tobytes(), check=True)
    return name, ch, len(x)/RATE, len(y)/RATE


if __name__ == '__main__':
    files = {}
    for k, v in json.loads((ROOT/'resources/assets/flightblocks/sounds.json').read_text(encoding='utf-8')).items():
        for s in v['sounds']: files.setdefault((s if isinstance(s, str) else s['name']).split(':')[1], []).append(k)
    jobs = [(n, k) for n, k in files.items() if not any(ENGINE.search(i) or VOICE.search(i) for i in k)]
    with concurrent.futures.ProcessPoolExecutor() as pool: done = list(pool.map(work, jobs))
    print(len(done), 'sounds,', 'stereo:', [d[0] for d in done if d[1] != 1], 'seconds %.0f to %.0f' % (sum(d[2] for d in done), sum(d[3] for d in done)))
