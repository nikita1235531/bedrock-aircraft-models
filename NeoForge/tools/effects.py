from pathlib import Path
import numpy as np, json,subprocess
from PIL import Image
base=Path(__file__).resolve().parents[1]
repo=base.parent
assets=base/'resources/assets/flightblocks'
sounds={}
def save(p,obj):p.write_text(json.dumps(obj,separators=(',',':'),ensure_ascii=False))
def engine(n,idx):
    # Periodic noise spectrum with harmonics at integer cycles per loop.
    rng=np.random.default_rng(470+idx)
    rate=44100
    for start in (False,True):
        duration=3 if start else 6
        t=np.arange(rate*duration)/rate
        f=np.fft.rfftfreq(len(t),1/rate)
        basefreq=[93,71,52][idx]
        gain=np.exp(-((f-basefreq*1.6)/110)**2)+.32*np.exp(-((f-590)/530)**2)+.095*np.exp(-((f-2400)/1800)**2)
        gain[f<33]=0
        roar=np.fft.irfft(gain*np.exp(2j*np.pi*rng.random(len(f))))
        roar=roar/np.std(roar)
        ramp=np.minimum(t/2.5,1) if start else np.ones_like(t)
        phase=2*np.pi*basefreq*np.cumsum(.24+.76*ramp)/rate+.14*np.sin(2*np.pi*2*t)
        signal=.24*roar+.18*np.sin(phase)+.095*np.sin(2*phase)+.075*np.sin(phase*[13,11,9][idx])+.045*np.sin(phase*6+.5*np.cos(2*np.pi*t))
        if start:signal*=np.minimum(t/.22,1)*np.minimum((duration-t)/.55,1)*(.35+.65*ramp)
        signal=np.tanh(signal*1.25)*.86
        key=n+('_start' if start else '_engine')
        out=assets/'sounds'/(key+'.ogg');out.parent.mkdir(exist_ok=True)
        subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(out)],input=signal.astype('<f4').tobytes(),check=True)
        sounds[key]={'sounds':[{'name':'flightblocks:'+key,'stream':False}]}
    p=base/'resources/data/flightblocks/sbw/vehicles'/(n+'.json')
    d=json.loads(p.read_text());d['EngineSound']='flightblocks:'+n+'_engine';d['EngineInfo']['EngineStartSound']='flightblocks:'+n+'_start';save(p,d)

def polygon(e,height):
    ps=[];uv=[];polys=[]
    for face in e['faces'].values():
        pts=[e['vertices'][k] for k in face['vertices']]
        ids=[]
        for k,(x,y,z) in zip(face['vertices'],pts):
            u,v=face['uv'][k];i=len(ps)
            ps.append([-x,round(y+height,6),z]);uv.append([u/1024,1-v/1024]);ids.append([i,0,i])
        polys.append(ids)
    return dict(normalized_uvs=True,positions=ps,uvs=uv,polys=polys)

def cap(e,points,color):
    keys=[]
    for p in points:
        k='edge'+str(len(e['vertices']));e['vertices'][k]=p;keys.append(k)
    e['faces']['seal'+str(len(e['faces']))]=dict(vertices=keys,uv={k:[965+color*4,1001] for k in keys})

def jet(side,x,y,z):
    cubes=[]
    for i,(w,depth,color) in enumerate([(9,4,0),(7.7,5,1),(6.1,6,2),(4.5,6,3),(3.1,6,2),(1.6,4,3)]):
        p=z+sum([4,5,6,6,6,4][:i])
        uv={k:dict(uv=[965+color*4,1001],uv_size=[1,1]) for k in ('north','south','east','west','up','down')}
        cubes.append(dict(origin=[side*x-w/2,y-w/2,p],size=[w,w,depth],uv=uv))
    return dict(name='move_fb_jet_'+('l' if side==1 else 'r'),pivot=[side*x,y,z],cubes=cubes)

def build(n,idx,h,hinge,exhaust):
    folder=repo/'Flight-Blocks'/n
    studio=json.loads((folder/(n+'_studio.bbmodel')).read_text())
    meshes={e['name']:e for e in studio['elements']}
    g=json.loads((folder/(n+'.geo.json')).read_text())
    bones=g['minecraft:geometry'][0]['bones'];root=bones[0]['name']
    im=Image.open(folder/(n+'.png')).convert('RGBA')
    for i,col in enumerate([(218,247,255),(111,199,255),(155,130,253),(255,169,80),(32,41,52),(80,96,108)]):
        im.paste(col+(255,),(964+i*4,1000,968+i*4,1004))
    im.save(assets/'textures/bedrock/vehicle'/(n+'.png'))
    extra=[dict(name='move_fb_canopy',parent=root,pivot=[0,hinge[0]+h,hinge[1]],cubes=[])]
    for b in bones:
        name=b['name']
        b['pivot'][1]+=h
        for c in b['cubes']:
            for key in ('origin','pivot'):
                if key in c:c[key][1]+=h
        if name.startswith('pilot_gear_'):
            centers=np.array([c['pivot'] for c in b['cubes']])
            b['pivot']=[round(float(t),4) for t in centers[centers[:,1].argmax()]]
            b['name']=name.replace('pilot_','move_')
        if name in ('pilot_glass','pilot_glass_frame'):b['parent']='move_fb_canopy'
        if not name.startswith(('pilot_wing','pilot_fin','pilot_shell_body','pilot_spine','pilot_fairing','pilot_intake','pilot_rim')):continue
        e=meshes[name]
        if n=='su_24m' and name.startswith('pilot_wing'):
            s=1 if name.endswith('_l') else -1
            mobile={};fixed={}
            for key,f in e['faces'].items():
                p=np.array([e['vertices'][k] for k in f['vertices']])
                (mobile if abs(p[:,0].mean())>41.2 and p[:,2].mean()<100 else fixed)[key]=f
            movable=dict(vertices=e['vertices'].copy(),faces=mobile);e['faces']=fixed
            # Cap both sides of the hinge, including the leading and trailing bevels.
            pts={tuple(e['vertices'][k]) for f in fixed.values() for k in f['vertices'] if abs(abs(e['vertices'][k][0])-40.96)<.6 and e['vertices'][k][2]<90}
            assert len(pts)>=6
            rim=sorted(pts,key=lambda p:np.arctan2(p[1]-3.3,p[2]-49))
            for part in (e,movable):
                for a,c in zip(rim,rim[1:]+rim[:1]):cap(part,[a,c,[-s*40.96,3.3,49]],5)
            group='move_fb_sweep_'+name[-1]
            extra.append(dict(name=group,parent=root,pivot=[s*40.96,h+3.4,23],poly_mesh=polygon(movable,h)))
            for other in bones:
                if other['name'].startswith('pilot_decor_') and other['name'].endswith('left' if s==1 else 'right'):other['parent']=group
        b.pop('cubes');b['poly_mesh']=polygon(e,h)
    x,y,z=exhaust
    for side in (-1,1):
        j=jet(side,x,y+h,z);j['parent']=root;extra.append(j)
    bones.extend(extra)
    save(assets/'models/bedrock/vehicle'/(n+'.geo.json'),g)
    # A10Entity starts these clips. Geometry motion follows synchronized gear state in FlightRenderer.
    clips={f'animation.a_10.gear_{k}':dict(animation_length=1,bones={'move_gear_0':{'scale':{'0.0':[1,1,1],'1.0':[1,1,1]}}}) for k in ('up','down')}
    save(assets/'animations/bedrock/vehicle'/(n+'.animation.json'),dict(format_version='1.8.0',animations=clips))
    engine(n,idx)
for idx,(n,h,hinge,exhaust) in enumerate([('mig_29',39.04,(9.8,-56.5),(16,-4,120)),('su_33',42.72,(11.5,-60),(21.6,-4,144)),('su_24m',42.72,(7.7,-83.1),(9.6,-.64,161))]):
    build(n,idx,h,hinge,exhaust)
save(assets/'sounds.json',sounds)
