"""Original engine beds and gun reports. Run from Standalone with NumPy, SciPy and FFmpeg."""
from pathlib import Path
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = Path('resources/assets/flightblocks/sounds')
rng = np.random.default_rng(224732)


def time(seconds):
    return np.arange(round(seconds*RATE))/RATE


def tone(phase):
    return np.sin(2*np.pi*phase)


def noise(t, centre, width):
    # Circular filtered noise for looping layers.
    f = np.fft.rfftfreq(len(t), 1/RATE)
    w = np.exp(-.5*((f-centre)/width)**2)
    w[f < 32] = 0
    x = np.fft.irfft(w*(rng.normal(size=len(f))+1j*rng.normal(size=len(f))), n=len(t))
    return x/x.std()


def write(key, signal, loop=False):
    if not loop:
        signal[:32] *= np.linspace(0,1,32)
        signal[-440:] *= np.linspace(1,0,440)
    wave = .91*np.tanh(signal)
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(RATE),
        '-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(ROOT/(key+'.ogg'))],
        input=wave.astype('<f4').tobytes(),check=True)


def engines():
    t = time(4)
    fan = tone(932*t+.12*tone(3*t))+.39*tone(1878*t)+.18*tone(2801*t)
    write('intake', .076*fan+.084*noise(t,2400,1120)+.078*noise(t,850,270), True)
    rumble = noise(t,101,44)+.65*noise(t,308,148)+.39*noise(t,1860,1010)
    write('burner', .166*rumble*(1+.1*tone(13*t)+.12*tone(1.75*t)), True)
    chatter = np.exp(-39*(t%.125))
    write('engine_fault', chatter*(.31*noise(t,350,240)+.17*noise(t,2420,930))
          +.07*tone(160*t+.5*tone(8*t)), True)
    t = time(.86)
    write('burner_on', (.38*noise(t,94,42)+.18*noise(t,760,500)+.1*noise(t,3600,1100))
          *np.minimum(1,t*52)*np.exp(-5*t)+.32*tone(61*t+4*(1-np.exp(-55*t)))*np.exp(-13*t))
    write('burner_off', (.19*noise(t,198,99)+.12*noise(t,1260,920)+.056*tone(550*t-235*t*t))
          *np.minimum(1,t*31)*np.exp(-5*t))
    for key, duration, high, low in [('throttle_down',1.22,1270,680),('spool_stop',3.6,910,115)]:
        t = time(duration)
        cycles = low*t+(high-low)*duration*.53*(1-np.exp(-t/(duration*.53)))
        x = .095*tone(cycles)+.035*tone(2.01*cycles)+.05*noise(t,1420,620)+.08*noise(t,255,140)
        write(key,x*np.minimum(1,t*12)*(1-t/duration)**1.35)


def report(t, base, snap):
    kick = tone(base*t+2.7*(1-np.exp(-89*t)))
    crack = noise(t,3300,2050)+.46*noise(t,8200,1770)
    x = .89*crack*np.exp(-t*snap)+.75*kick*np.exp(-40*t)
    x += .44*noise(t,385,245)*np.exp(-40*t)+.24*noise(t,127,82)*np.exp(-13*t)
    x += .21*noise(t,2110,670)*np.exp(-np.abs(t-.034)*217)
    return x


def guns():
    t = time(.46)
    for gun,base,spacing,count in [('gsh',74,.041,2),('vulcan',121,.010,10),('giat',94,.026,4)]:
        for i in range(3):
            x = np.zeros_like(t)
            for n in range(count):
                offset = round(n*spacing*RATE)
                pulse = report(t,base*rng.uniform(.94,1.06),260 if gun=='vulcan' else 162)
                if gun=='vulcan':
                    pulse *= np.exp(-64*t)
                x[offset:] += pulse[:len(t)-offset]
            if gun=='vulcan':
                x += .22*tone(100*t)*np.clip((.12-t)*52,0,1)
            x *= {'gsh':.79,'vulcan':.55,'giat':.63}[gun]
            write(gun+'_'+str(i+1),x)
            if i==0:
                tail = sosfilt(butter(3,840,fs=RATE,output='sos'),x)
                write(gun+'_far',tail+.12*noise(t,266,155)*np.exp(-7*t))
    for key, seconds, f0, f1 in [('vulcan_up',.18,135,940),('vulcan_down',.46,880,88)]:
        t = time(seconds)
        turn = f0*t+.5*(f1-f0)*t*t/seconds
        write(key,(.12*tone(turn)+.09*tone(2*turn)+.11*noise(t,1471,952))
              *(.72+.28*tone(turn/12))*np.sin(np.pi*t/seconds)**.7)
    t = time(1.64)
    write('blast_far',(.31*noise(t,81,39)+.13*noise(t,209,94))
          *np.minimum(1,t*42)*np.exp(-2.8*t)*(1+.17*tone(8*t)))


if __name__ == '__main__':
    engines()
    guns()
