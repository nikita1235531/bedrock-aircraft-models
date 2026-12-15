"""Generate seamless mono flyby layers using the mod's existing engine loops."""
from pathlib import Path
import subprocess
import numpy as np

folder = Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/sounds'
rate = 44100
for seed,(name,hz) in enumerate([('mig_29',148),('su_33',124),('su_24m',102)]):
    raw=subprocess.check_output(['ffmpeg','-loglevel','error','-i',str(folder/f'{name}_engine.ogg'),
                                 '-ar',str(rate),'-ac','1','-f','f32le','-'])
    engine=np.frombuffer(raw,'<f4').astype(float)
    n=len(engine)
    t=np.arange(n)/rate
    rng=np.random.default_rng(seed+57)
    freq=np.fft.rfftfreq(n,1/rate)
    def norm(w):
        return w/np.std(w)
    def noise(center,width):
        # Periodic noise avoids a click when the sample wraps.
        shape=np.exp(-.5*((freq-center)/width)**2)*np.minimum(1,freq/35)
        return norm(np.fft.irfft(np.fft.rfft(rng.normal(size=n))*shape,n))
    def tone(f):
        return np.sin(2*np.pi*round(f*n/rate)*t+.8*np.sin(2*np.pi*t*3))
    rumble=.85*noise(87,48)+.62*noise(235,108)
    rush=.55*noise(590,300)+.29*noise(1380,760)+.14*noise(3600,1550)
    turbine=.28*tone(hz)+.19*tone(2*hz+2)+.18*tone(6*hz)+.09*tone(6*hz+7)
    mix=(rumble+rush)*(1+.13*noise(9,6)) + turbine + .56*norm(engine)
    out=.83*np.tanh(.3*norm(mix))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1',
                    '-i','-','-c:a','libvorbis','-q:a','6',str(folder/f'{name}_flyby.ogg')],
                   input=out.astype('<f4').tobytes(),check=True)
