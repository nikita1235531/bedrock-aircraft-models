"""Generate original mono aircraft loops and one-shots. Requires NumPy and FFmpeg."""
from pathlib import Path
import subprocess
import numpy as np

RATE=32000
folder=Path('resources/assets/flightblocks/sounds')
rng=np.random.default_rng(5919)

def clock(duration):
    return np.arange(round(duration*RATE))/RATE

def noise(t,freq,width):
    # Synthesize periodic noise directly in frequency space for a seamless loop.
    f=np.fft.rfftfreq(len(t),1/RATE)
    shape=np.exp(-.5*((f-freq)/width)**2)
    shape[f<35]=0
    wave=np.fft.irfft(shape*(rng.normal(size=len(f))+1j*rng.normal(size=len(f))))
    return wave/wave.std()

def write(key,x):
    data=np.clip(x,-1,1).astype('<f4')
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(RATE),
        '-ac','1','-i','-','-c:a','libvorbis','-q:a','4',str(folder/(key+'.ogg'))],
        input=data.tobytes(),check=True)

def sin(cycles):
    return np.sin(2*np.pi*cycles)

for key,bass,whine,air,beat in [
    ('su_30',106,794,1060,3),('su_34',78,595,780,2),
    ('f16c',141,1150,1720,0),('f22',96,904,1460,5)]:
    t=clock(4)
    rumble=noise(t,bass,40)+.45*noise(t,285,150)
    wash=noise(t,air,air*.52)+.25*noise(t,3100,800)
    shaft=sin(whine*t+.08*sin(2*t))+.24*sin(2*whine*t)
    if beat:
        shaft+=.57*sin((whine+beat)*t)
    pulse=1+.1*sin(t*1.25)+.045*sin(t*8)
    write(key+'_engine',pulse*(.116*rumble+.057*wash+.047*shaft))
    write(key+'_flyby',pulse*(.141*rumble+.105*wash+.026*shaft))
    ramp=t/4
    start=sin(whine*(.22*t+.09*t*t))
    write(key+'_start',(.084*rumble+.052*wash+.06*start)*np.sin(np.pi*ramp)**1.4)

t=clock(.86)
write('gear_servo',(.12*noise(t,1620,650)+.094*sin(440*t+38*t*t))*np.sin(np.pi*t/.86)**.6)
t=clock(.28)
write('gear_latch',(.32*noise(t,255,170)+.22*noise(t,2130,870))*
      (np.exp(-t*32)+.62*np.exp(-np.abs(t-.106)*68))*np.minimum(1,t*900))
t=clock(.48)
write('brake_servo',(.13*noise(t,1860,700)+.055*sin(730*t-216*t*t))*np.sin(np.pi*t/.48))
