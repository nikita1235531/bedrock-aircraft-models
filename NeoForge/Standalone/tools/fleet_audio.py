"""Original procedural audio for the fleet. Run inside NeoForge/Standalone."""
import json
from pathlib import Path
import numpy as np
import soundfile as sf

assets=Path("resources/assets/flightblocks")
out=assets/"sounds/fleet"
out.mkdir(exist_ok=True)
rng=np.random.default_rng(864)
sr=32000
events={}
def clock(duration):
 global t
 t=np.arange(int(sr*duration))/sr
def wave(phase):return np.sin(2*np.pi*phase)
def noise(lo,hi):
 f=np.fft.rfftfreq(len(t),1/sr)
 band=np.minimum(1,(f/lo)**2)/(1+(f/hi)**4)
 a=np.fft.irfft(np.fft.rfft(rng.normal(size=len(t)))*band)
 return a/max(.0001,a.std())
def write(name,s,loop=False):
 if not loop:s*=np.clip(t*300,0,1)*np.clip((t[-1]-t)*7,0,1)
 s=np.tanh(.37*s/np.sqrt(np.mean(s*s)))
 s*=.54/max(.82,np.max(np.abs(s)))
 sf.write(out/(name+'.ogg'),s,sr,subtype='VORBIS')
 assert 'fleet_'+name not in events,name
 events['fleet_'+name]={'sounds':[{'name':'flightblocks:fleet/'+name,'attenuation_distance':52 if loop else 72}]}
engines={'buk':(43,15),'panther':(51,17),'truck':(38,11),'field':(58,14),'heli':(84,13),'kvn':(202,48),'mavic':(247,67),'lancet':(154,31),'wing':(114,29),'shahed':(93,26)}
for key,(hz,beat) in engines.items():
 high=hz>90
 for mode in ('idle','drive','far','start','stop'):
  loop=mode in ('idle','drive','far')
  clock(4 if loop else 1.65 if key=='heli' else .94)
  duty=mode=='drive'
  rate=round(hz*(1.28 if duty else .81 if mode=='idle' else 1))
  bpm=beat+int(duty)*5
  env=1
  if loop:
   phase=t*rate+.034*wave(t*3)+.04*wave(1.25*t)
   pulse=t*bpm+.024*wave(.75*t)
  else:
   up=mode=='start'
   ramp=np.clip(t/t[-1]*1.3,0,1)
   if not up:ramp=1-ramp
   phase=np.cumsum(rate*(.29+.66*ramp))/sr
   pulse=phase*beat/hz
   env=(.3+.7*ramp)*(np.exp(-2*t) if not up else np.minimum(1,(t[-1]-t)*2.8))
  far=mode=='far'
  air=noise(65 if high else 30,320 if far else 1700 if high else 640)
  engine=(.78*wave(phase)+.47*wave(2*phase+.05)+.26*wave(3*phase)+.18*wave(5*phase+.09))
  if high:engine+=.48*wave(phase*2+3*t)+.21*wave(phase*4-7*t)
  else:engine+=.57*wave(phase*.5)+.19*wave(7*phase)
  gate=(.5+.5*wave(pulse))**4
  mix=(engine*(.48+.38*gate)+air*(.24+.29*gate)+.3*wave(pulse*3))
  if key=='heli':mix=.45*mix+(.37*air+1.3*wave(phase*.5))*gate+.13*wave(phase*6)
  if far:mix=.28*mix+.41*wave(phase)+.38*noise(45,235)*(.48+gate)
  if not loop:mix=mix*env+noise(540,3700)*np.exp(-18*t)*(.3 if high else .7)
  write(key+('_motor_far' if mode=='far' and key in ('truck','buk') else '_'+mode),mix,loop)
for i,name in enumerate(('track','wheel','air','rocket','cruise','shell')):
 clock(4)
 pulse=(.5+.5*wave((9+i*3)*t+.1*wave(2*t)))**5
 s=noise(34+32*i,850+200*i)*(.4+.25*pulse)+.21*noise(37,130)
 if i==0:s+=pulse*(.58*noise(700,3000)+.34*wave(794*t))
 if i>=3:s+=.21*wave((50+i*34)*t+.4*wave(t*3))
 write(name,s,True)
for i,name in enumerate(('deploy','fold','reload','brake','radar_on','radar_off','contact','alarm','metal','tear','hull','cab','dirt')):
 clock(1.94 if i<2 else .82)
 if i<2:
  phase=81*t+(-1 if i else 1)*14*t*t
  s=(.29*noise(320,1300)+.4*wave(phase*4)+.55*wave(phase))*(.7+.3*wave(19*t))
  s+=noise(80,480)*np.exp(-19*abs(t-1.72))
 elif i in (4,5,6,7):
  s=wave((640+90*i)*t+(1 if i%2==0 else -1)*190*t*t)*np.exp(-10*t)
  if i>=6:s+=wave(940*t)*np.exp(-21*abs(t-.29))
  s+=.19*noise(1200,4800)*np.exp(-120*t)
 elif i==3:s=noise(630,4300)*np.exp(-4*t)+.34*wave(400*t-64*t*t)*np.exp(-6*t)
 else:
  s=noise(50,530+132*i)*np.exp(-12*t)+wave((120-i*5)*t)*np.exp(-9*t)
  for j in range(4):s+=.39*wave(rng.integers(250,1480)*t)*np.exp(-18*abs(t-rng.random()*.24))
  if i in (2,11):s+=noise(320,2000)*np.exp(-33*abs(t-.4))
 write(name,s)
for i,key in enumerate(('buk','tank','truck','gun','rocket','burst','heavy','debris','intercept')):
 for j,zone in enumerate(('close','mid','far')):
  clock(2.4+j*.48)
  k=.5**j
  a=noise(36,150+640*k)*np.exp(-(3.3-.4*j)*t)
  a+=.86*wave((38+3*i)*t-4*t*t)*np.exp(-5*t)
  a+=1.3*noise(220,3800*k)*np.exp(-t*(16+3*i))*k
  a+=noise(44,175)*np.exp(-2*abs(t-.24-.055*i))*.34
  if i in (0,2,4):a+=noise(120,1650*k)*np.minimum(1,t*8)*np.exp(-2.2*t)
  if i==7:a=noise(360,1900)*sum(np.exp(-43*abs(t-rng.uniform(.02,1.18))) for _ in range(9))
  write(key+'_'+zone,a+.24*np.roll(a,int((.19+.03*i)*sr))*np.minimum(1,t*4))
for i,name in enumerate(('flyby','whistle','approach','forest','open','inside','urban')):
 clock(2.6)
 if i<3:
  s=(noise(180,1500)+.53*wave((470+150*i)*t-(82+i*12)*t*t))*np.exp(-3.9*abs(t-.92))
 else:
  s=noise(42,160+i*33)*np.exp(-1.88*t)
  for j in range(i):s+=noise(65,260+i*40)*np.exp(-11*abs(t-rng.uniform(.08,.72)))
 write(name,s)
catalog=assets/'sounds.json'
text=catalog.read_text()
old=json.loads(text)
header=''.join('  '+json.dumps(k)+': '+json.dumps(v,separators=(',',':'))+',\n' for k,v in events.items() if k not in old)
catalog.write_text(text[:2]+header+text[2:])
print(len(events),'fleet cues')
