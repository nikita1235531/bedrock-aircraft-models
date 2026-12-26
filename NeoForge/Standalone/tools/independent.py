"""Rebuild independent audio and pixel finishes. Run in NeoForge/Standalone."""
from pathlib import Path
import gzip, json, struct, subprocess, tempfile, hashlib
import numpy as np
import soundfile as sf
from PIL import Image, ImageFilter

root=Path("resources/assets/flightblocks")
sounds=root/"sounds"
events=json.loads((root/"sounds.json").read_text())
rate=32000
fleet="mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22".split()
voices={
    "attack":("Захват","Lock"),"threat":("Ракета","Missile"),
    "decoy":("Ловушки","Countermeasures"),"g_limit":("Перегрузка","Over G"),
    "engine":("Пожар двигателя","Engine fire"),"hot":("Перегрев","Overheat"),
    "fuel":("Мало топлива","Low fuel"),"pull_up":("Вверх","Pull up"),
    "sink_rate":("Высота","Altitude"),"too_low_gear":("Шасси","Check gear"),
    "speed":("Скорость","Airspeed")}
def write(name,data,sr=rate,peak=.76):
    p=sounds/(name+".ogg")
    p.parent.mkdir(parents=True,exist_ok=True)
    data=data-data.mean()
    sf.write(p,data*peak/max(abs(data).max(),1e-6),sr,format="OGG",subtype="VORBIS")
    check,_=sf.read(p)
    assert check.ndim==1 and np.isfinite(check).all() and abs(check).max()<1,p

def render(name):
    rng=np.random.default_rng(int.from_bytes(hashlib.sha256(name.encode()).digest()[:4],"little"))
    idx=next((i for i in reversed(range(len(fleet))) if fleet[i] in name),0)
    base=[111,109,88,91,98,102,93,136,127,83][idx]
    gun=name.startswith(("gsh","giat","vulcan","gun_cabin"))
    one=gun or name.endswith(("_light","_start","_stop","_release","_off","_on","_decel","_cut","_crash","_boom","_far","_away")) or "flare" in name
    secs=(.65 if gun else 1.65) if one else 3
    t=np.arange(int(rate*secs))/rate
    def band(lo,hi):
        f=np.fft.rfftfreq(len(t),1/rate)
        a=np.fft.rfft(rng.normal(size=len(t)))
        s=np.fft.irfft(a*np.exp(-(f/hi)**2)*(1-np.exp(-(f/lo)**2)))
        return s/max(s.std(),1e-6)
    if gun:
        body,tail,crack=(98,.065,4800) if "gsh" in name else (145,.042,6800) if "giat" in name else (192,.031,3900)
        far=name.endswith(("far","release","cabin","down"))
        if far: crack*=.32
        sig=band(38,305)*.32*np.exp(-t/.16)
        for k in range(3 if "vulcan" in name and not far else 1):
            u=t-k*.019
            x=np.maximum(0,u)
            sig+=(u>=0)*(np.sin(6.283*body*x*(1+.9*np.exp(-x/.016)))*np.exp(-x/tail)
                +.55*band(65,540)*np.exp(-x/.071)+band(520,crack)*np.exp(-x/.013))
        sig+=np.roll(sig,int(rate*.096))*.16
    else:
        cab="cab_" in name
        roar="hot" in name or "burn" in name or "flyby" in name
        high="intake" in name or "engine" in name
        tone=base*(6 if high else 2)
        freq=tone*(.45+.7*t/secs if name.endswith("_start") else 1.15-.7*t/secs if name.endswith("_stop") else 1)
        phase=2*np.pi*np.cumsum(np.broadcast_to(freq,t.shape))/rate
        sig=(band(29,145 if cab else 235)+band(185,680 if cab else 3400)*(.28 if cab else .84 if roar else .49))
        sig*=1+.09*np.sin(2*np.pi*(idx+5)*t)+.07*band(1,8)
        sig+=(.41 if high else .18)*np.sin(phase+.4*np.sin(4*np.pi*t))+.13*np.sin(phase*1.5)
        if one:
            if name.endswith("_start"):sig*=t*np.exp(-t)
            elif name.endswith("_stop"):sig*=np.exp(-t/.55)
            else:sig*=np.exp(-t/(.38 if "release" in name else .23))
    if one:sig*=np.minimum(1,t/.001)*np.clip((secs-t)/.07,0,1)
    write(name,np.tanh(sig*.52),peak=.72 if one else .58)

for path in sounds.rglob("*.ogg"):
    if path.parent.name=="motor":path.unlink()
for name in list(events)+["motor_release"]:
    if name.startswith("motor_"):
        events[name]={"sounds":["flightblocks:"+name]}
        render(name)
    elif name.startswith(("ru_","us_")) and name[3:] in voices:
        en=name.startswith("us_")
        with tempfile.TemporaryDirectory() as d:
            wav=Path(d)/"voice.wav"
            subprocess.run(["espeak-ng","-v","en-us+f3" if en else "ru+f2","-s","168","-w",str(wav),voices[name[3:]][en]],check=True)
            data,sr=sf.read(wav)
            write(name,data,sr)
    elif name.startswith(("giat","gsh","vulcan","gun_cabin","flare_burst")) or name in ("blast_far","aircraft_crash","sonic_boom","store_away","jet_roar","airflow","intake","burner","engine_fault","burner_on","burner_off","throttle_down","spool_stop") or name.endswith(("_engine","_start","_stop","_exhaust","_intake","_flyby","_burner","_crash","_hot","_wind","_burn_on","_burn_off","_decel","_fault")) and any(i in name for i in fleet):
        for entry in events[name]["sounds"]:
            render((entry if isinstance(entry,str) else entry["name"]).split(":")[-1])
(root/"sounds.json").write_text(json.dumps(events,ensure_ascii=False,indent=1)+"\n")
for key,entry in events.items():
    for s in entry["sounds"]:
        path=(s if isinstance(s,str) else s["name"]).split(":")[-1]
        assert (sounds/(path+".ogg")).exists(),(key,path)

# Add a recessed, faceted exhaust rim to each existing projectile without moving the aft plane.
weapons="r27 r60 r73 r77 storm_shadow scalp_eg meteor mica_ir aim120c aim9 raven kh59m r27et r771 r27er kh29 kh31 aim9x agm65 aim120d mica_em kh25 kh69".split()
for key in weapons:
    mesh=root/"aircraft"/(key+".mesh")
    data=gzip.decompress(mesh.read_bytes())
    count=struct.unpack_from(">I",data)[0]
    offset=4
    aft=-100
    for _ in range(count):
        for i in range(2):offset+=2+struct.unpack_from(">H",data,offset)[0]
        n=struct.unpack_from(">I",data,offset+16)[0]
        offset+=20
        if n:aft=max(aft,np.frombuffer(data,">f4",n*9,offset).reshape(-1,9)[:,2].max())
        offset+=36*n
    assert offset==len(data)
    if b"nozzle_liner" not in data:
        radius=.127 if key in ("kh69","scalp_eg","storm_shadow","kh59m") else .073
        y=.051 if key in ("scalp_eg","storm_shadow") else 0
        rim=bytearray(struct.pack(">H12sHfffii",12,b"nozzle_liner",0,0,y,aft,0,64))
        for i in range(8):
            for r1,r2,z1,z2,c in [(radius,radius*.72,aft,aft,0x939ca4),(radius*.72,0,aft,aft-.012,0x302a2b)]:
                for k,r,z in [(i,r1,z1),(i+1,r1,z1),(i+1,r2,z2),(i,r2,z2)]:
                    a=k*np.pi/4
                    rim.extend(struct.pack(">9f",r*np.cos(a),y+r*np.sin(a),z,.5,.5,0,0,1,c))
        mesh.write_bytes(gzip.compress(struct.pack(">I",count+1)+data[4:]+rim,mtime=0))
    for folder in ("bedrock/projectile","item","overlay"):
        p=root/"textures"/folder/(key+".png")
        im=Image.open(p).convert("RGBA")
        rgb=np.array(im).astype(float)
        yy,xx=np.indices(rgb.shape[:2])
        if folder.startswith("bedrock"):
            grain=np.random.default_rng(weapons.index(key)).integers(-4,5,xx.shape)
            rgb[:,:,:3]=rgb[:,:,:3]*[.95,.97,.99]+grain[:,:,None]
        else:
            alpha=rgb[:,:,3]
            edge=(alpha>0)&(np.array(im.getchannel("A").filter(ImageFilter.MinFilter(3)))==0)
            rgb[edge,:3]=rgb[edge,:3]*.49+[12,17,20]
        Image.fromarray(rgb.clip(0,255).astype("uint8")).save(p)
print("VERIFY",len(events),"events,",len(weapons),"stores")
