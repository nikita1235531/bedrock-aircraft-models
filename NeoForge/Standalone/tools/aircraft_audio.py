"""Original procedural aircraft Foley. Run from Standalone with numpy and soundfile."""
from pathlib import Path
import numpy as np
import soundfile as sf
import json
import argparse

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--fleet',choices=['west','ru'],default='west')
ru = parser.parse_args().fleet=='ru'


root = Path("resources/assets/flightblocks")
manifest = root / "sounds.json"
entries = json.loads(manifest.read_text())
extra = {}
rate = 44100
tau = 2*np.pi

def time(seconds):
    global t, u, f
    n = round(rate*seconds)
    t = np.arange(n)/rate
    u = t/seconds
    f = np.fft.rfftfreq(n, 1/rate)

def band(center, width=.68):
    # Circular filtered noise. Width in log frequency, no repeated sample at the join.
    z = rng.normal(size=len(f)) + 1j*rng.normal(size=len(f))
    z *= np.exp(-.5*(np.log(np.maximum(f,1)/center)/width)**2)
    z[(f<29)|(f>12500)] = 0
    y = np.fft.irfft(z,len(t))
    return y/y.std()

def rotor(hz):
    phase = tau*(np.round(hz*6)*u + .21*np.sin(tau*u) + .05*np.sin(tau*9*u))
    y = np.sin(phase)+.28*np.sin(phase*2)
    if twin:
        y += .72*np.sin(phase+tau*twin*u)
    return y

def sweep(a,b):
    return np.sin(tau*np.cumsum(a+(b-a)*(.5-.5*np.cos(np.pi*u)))/rate)

def pulse(at,decay):
    x = np.maximum(0,t-at)
    return (1-np.exp(-x/.002))*np.exp(-x/decay)

def snap(at,weight=1):
    return pulse(at,.034*weight)*(band(310*key,.35)+.5*band(2500)+.7*band(115*key))

def save(name,y,level=.152,loop=False):
    if not loop:
        y *= np.minimum(1,t/.004)*np.minimum(1,(len(t)/rate-t)/.03)
    y -= y.mean() if loop else 0
    y *= min(level/np.sqrt(np.mean(y*y)),.78/max(abs(y)))
    event = plane+'_'+name
    path = root/'sounds'/(event+'.ogg')
    sf.write(path,y,rate,subtype='VORBIS',compression_level=.32)
    data,sr = sf.read(path)
    assert sr==rate and len(data)==len(t) and max(abs(data))<.96
    if loop:
        assert abs(data[-1]-data[0])<5*np.diff(data).std(), event
    if event not in entries:
        extra[event] = {'sounds':['flightblocks:'+event]}

west = [
    ('f16c',106,948,0,1.08,880), ('f22',66,477,9,.78,554), ('rafale_c',137,711,19,1.25,740)
]
# Each row sets core resonance, compressor band, rotor beating, mechanical
# pitch and annunciator fundamental. These are sound design parameters.
eastern = [
    ('ru_mig_29', 128,1120,24,1.19, 988),
    ('ru_su_24m',  72, 388, 7, .74, 440),
    ('ru_su_30',   93, 615,14, .94, 659),
    ('ru_su_33',  109, 847,10,1.06, 784),
    ('ru_su_34',   58, 516, 5, .83, 523),
]
fleet = eastern if ru else west
for seed,(plane,bass,whine,twin,key,bell) in enumerate(fleet):
    rng = np.random.default_rng((8210 if ru else 5760)+seed)
    time(6)
    flutter = 1+.08*band(36,.16)+.05*np.sin(tau*5*u)
    core = band(bass,.42)+.47*rotor(bass)+.53*band(whine,.24)
    if ru:
        # Distinguish the bright MiG compressor, Su-24 grinding low mids,
        # Su-30 open roar, Su-33 narrow singing band and Su-34 low pulse.
        texture = [
            .38*rotor(whine*1.52)+.25*band(2780,.15),
            .59*band(188,.29)*(1+.29*rotor(13)),
            .46*band(470,.57)+.33*rotor(2.5*bass),
            .51*rotor(whine*.66)+.22*band(1350,.23),
            .66*band(86,.32)*(1+.24*rotor(6)),
        ][seed]
        core += texture
        flutter *= 1+(.09,.17,.13,.08,.19)[seed]*rotor(twin/3)
    save('engine',core+.29*rotor(whine)+.38*band(3300),loop=True)
    save('intake',band(1250*key)+.47*band(3400)+.22*rotor(whine*1.72),loop=True)
    save('exhaust',flutter*band(bass*1.32)+.64*band(395*key)+.27*band(1800),loop=True)
    save('burner',(1+.23*band(41,.23))*band(bass*.86,.49)+.71*band(290)+.4*band(1600),loop=True)
    save('flyby',flutter*(band(bass)+.73*band(338*key))+.31*rotor(whine*.66)+.39*band(1670),.125,True)
    save('wind',(band(270*key)+.64*band(1070*key))*(1+.09*np.sin(tau*3*u)),.117,True)
    save('fault',(band(bass)+.46*band(1850))*(.6+.41*rotor(9*key)),loop=True)
    for name,start,end,d in [('start',.12,.84,2.25),('stop',.79,.08,2.7),('decel',1.14,.73,.96)]:
        time(d)
        y = sweep(whine*start,whine*end)+.52*sweep(bass*start,bass*end)+band(bass)+.62*band(1980*key)
        save(name,y*np.sin(np.pi*u)**1.4+.55*snap(.03),.114)
    for name,rising in [('burn_on',True),('burn_off',False)]:
        time(.86)
        save(name,(band(bass)+.66*band(420*key)+.26*band(2300))*pulse(.075,.24 if rising else .13)
             +.32*sweep(64 if rising else 144,144 if rising else 64)*np.sin(np.pi*u),.112)
    for name,d,h in [('gear',2.24,285),('hood',1.39,510)]:
        for opening in [True,False]:
            time(d)
            hz = key*h*(1 if opening else .83)
            y = .51*sweep(hz,hz*1.16)+band(hz,.29)+.73*band(1830)
            save(name+('_open' if opening else '_close'),y*np.sin(np.pi*u)**.66+2.2*snap(.024),.126)
    time(.29)
    save('latch',snap(.01,2)+.55*snap(.084),.117)
    time(.16)
    save('switch',snap(.006,.45)+.49*snap(.042,.32),.112)
    time(.92)
    save('touch',snap(.021,4)+.74*snap(.12,3)+pulse(.045,.31)*(band(1190*key)+.62*sweep(380*key,1250*key)),.13)
    time(.76)
    save('hit',snap(.01,3)+.66*snap(.108,2)+pulse(.02,.23)*(.49*sweep(760*key,380*key)+band(bass)),.126)
    time(3.2)
    save('crash',pulse(.012,.62)*(band(bass*.78)+.77*band(310))+pulse(.02,.23)*band(2400)
        +sum(.43*snap(at,3) for at in [.09,.29,.49,.8,1.16])+pulse(.18,.92)*.55*band(139),.127)
    if ru:
        time(.48)
        save('ready',.36*snap(.01)+sum(pulse(.05+i*.13,.058)*np.sin(tau*bell*r*t)
            for i,r in enumerate((.5,.75))),.093)
    for name,intervals in [('caution',[(1,1.25),(1,.75),(1,1.5,1.25),(1.25,1),(.75,1,1.25)][seed]),
                           ('urgent',[(1.5,1,1.5),(1,1.5,2),(1.5,1.25,1.5),(1,1.5,1),(1.25,1,1.75)][seed])]:
        time(.44)
        save(name,sum(pulse(.012+i*.112,.063)*np.sin(tau*bell*r*t) for i,r in enumerate(intervals)),.135)

if extra:
    body = manifest.read_text().rstrip()[:-1].rstrip()
    manifest.write_text(body+',\n'+',\n'.join('  "'+k+'": '+json.dumps(v,separators=(',',':')) for k,v in extra.items())+'\n}\n')
print('Validated', len(fleet), 'banks of',24 if ru else 23,'mono sounds')
