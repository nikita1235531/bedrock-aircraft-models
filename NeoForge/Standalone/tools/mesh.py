"""Convert preserved Bedrock bones to the standalone format. Run from Standalone."""
import numpy as np
import json,sys,struct,gzip,zipfile,io
from pathlib import Path
from PIL import Image
from math import sin,cos,tau

dst=Path('resources/assets/flightblocks')
def save(name,data):
    p=dst/name
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(data)
ids=['mig_29','mig_29_ua','su_24m','su_24m_ua','su_30','su_33','su_34']
names=['MiG-29','MiG-29 UA','Su-24M','Su-24M UA','Su-30SM','Su-33','Su-34']
with zipfile.ZipFile('../FlightBlocks-0.5.30-AMW.jar') as jar:
    save('textures/gui/storm_sequence.png',jar.read('assets/flightblocks/textures/gui/storm_sequence.png'))
    for name in ids:
        # Vehicle atlases are maintained separately at 1028x1028 in tools/fleet_skins.py.
        for path in ('textures/item/'+name+'.png','models/item/'+name+'.json'):
            data=jar.read('assets/flightblocks/'+path)
            if path.endswith('.png'):Image.open(io.BytesIO(data)).verify()
            save(path,data)
    save('textures/canopy.png',jar.read('assets/flightblocks/textures/bedrock/canopy.png'))
    for n in jar.namelist():
        if n.startswith('assets/flightblocks/') and not n.endswith('/'):
            rel=n[len('assets/flightblocks/'):]
            if rel.startswith(('textures/bedrock/projectile/','textures/overlay/','sounds/')):
                save(rel,jar.read(n))
            if rel=='sounds.json':
                events=json.loads(jar.read(n))
                for k,v in events.items():
                    if 'superbwarfare:' in str(v):
                        events[k]=events['su_33_'+k.split('_',2)[2]]
                save(rel,json.dumps(events,indent=2).encode())
            if any(rel in ('textures/item/'+w+'.png','models/item/'+w+'.json') for w in ['r27','r60','r73','r77','storm_shadow']):
                save(rel,jar.read(n))
        if n.startswith('META-INF/su34/') and not n.endswith('/'):jar.extract(n,'resources')
for lang in ['en_us','ru_ru']:
    labels={kind+'.flightblocks.'+n:v for n,v in zip(ids,names) for kind in ('item','entity')}
    for w in ['r27','r60','r73','r77','storm_shadow']:
        label='Storm Shadow' if w=='storm_shadow' else ('Р-' if lang=='ru_ru' else 'R-')+w[1:]
        for prefix in ('item.','entity.'):labels[prefix+'flightblocks.'+w]=label
        if w!='storm_shadow':labels['entity.flightblocks.'+w+'_amw']=label
    with zipfile.ZipFile('../FlightBlocks-0.5.30-AMW.jar') as jar:
        shared=json.loads(jar.read('assets/flightblocks/lang/'+lang+'.json'))
        labels.update({k:v for k,v in shared.items() if k.startswith(('flightblocks.map.','flightblocks.preview.','flightblocks.filter.','entity.flightblocks.amw_missile'))})
    # Standalone controls are not present in the legacy asset archive.
    catalog=dst/'lang'/(lang+'.json')
    labels.update({k:v for k,v in json.loads(catalog.read_text()).items() if k.startswith('flightblocks.ui.')})
    save('lang/'+lang+'.json',(json.dumps(labels,ensure_ascii=False,indent=2)+'\n').encode())
# A single tile per machined facet. Borders read as recessed seams under nearest sampling.
def finish(u,v):
    if u==0:return 156
    if u==1 or v==1:return 255
    if v in (0,15):return 180
    return 222+(u*5+v*7)%13
metal=Image.new('RGB',(16,16))
metal.putdata([(finish(i%16,i//16),)*3 for i in range(256)])
metal.save(dst/'textures/metal.png')

def smooth(arr):
    # Split sharp edges, average only adjacent normals in the same smoothing group.
    _,idx=np.unique(np.round(arr[:,:3],4),axis=0,return_inverse=True)
    idx=idx.ravel()
    normals=arr[:,5:8]
    sums=np.zeros((idx.max()+1,3))
    np.add.at(sums,idx,normals)
    avg=sums[idx]
    avg/=np.maximum(1e-8,np.linalg.norm(avg,axis=1)[:,None])
    mask=(avg*normals).sum(axis=1)>.825
    normals[mask]=avg[mask]
    return mask.sum()

def details(name,p):
    low,high=p.min(0),p.max(0)
    x,y,z=(low+high)*.5
    wheel='wheel' in name
    radius=(high[1]-low[1])*.5
    out=[]
    def ring(r1,r2,z1,z2,c1,c2,n=32,dx=0,dy=0):
        for i in range(n):
            col=c1 if i%2 else c2
            def point(a,r,d):
                u=radius*(dx+r*cos(a*tau/n));v=radius*(dy+r*sin(a*tau/n))
                if wheel:return [edge+side*d*radius,y+v,z+u]
                return [x+u,y+v,high[2]+radius*d]
            vs=np.array([point(i,r1,z1),point(i+1,r1,z1),point(i+1,r2,z2),point(i,r2,z2)])
            normal=np.cross(vs[1]-vs[0],vs[3]-vs[0])
            normal/=max(1e-10,np.linalg.norm(normal))
            if normal[0 if wheel else 2]*(side if wheel else 1)<0:normal=-normal
            for v,uv in zip(vs,[(0,0),(1,0),(1,1),(0,1)]):out.append([*v,*uv,*normal,col])
    if wheel:
        for side,edge in ((1,high[0]),(-1,low[0])):
            # Rounded shoulder and moulded rings around the rim.
            ring(.95,.86,-.026,.007,0x1b1d21,0x191b1d)
            ring(.86,.79,.007,.012,0x26282a,0x232527)
            ring(.79,.76,.012,.014,0x373a3d,0x35383b)
            ring(.76,.52,.014,.006,0x24282b,0x25292c)
            ring(.53,.465,-.025,.018,0x8997a2,0xa8b5bd)
            ring(.465,.40,.018,.008,0xd4dce0,0xbcccd5)
            ring(.40,.205,.008,.01,0x345149,0x45675a)
            ring(.205,.159,.01,.055,0x778389,0x67777e)
            ring(.159,0,.055,.055,0x99a9b5,0xa7b8bf)
            for k in range(8):
                ring(.038,0,.022,.026,0xd0d5d6,0xabbbc0,6,.314*cos(k*tau/8),.314*sin(k*tau/8))
    else:
        ring(.988,.942,-.05,.011,0x475161,0x657381,48)
        ring(.942,.887,.011,.012,0x92a3ae,0x697b87,48)
        ring(.887,.798,.012,-.14,0x303947,0x495361,48)
        ring(.798,.69,-.14,-.27,0x554f4c,0x353942,48)
        ring(.69,.66,-.27,-.28,0x80766b,0x655f59,48)
    return np.array(out)
def string(s):
    b=s.encode('ascii')
    return struct.pack('>H',len(b))+b
def convert(src):
    model=src.name.split('.')[0]
    bones=json.loads(src.with_suffix('').read_text())['minecraft:geometry'][0]['bones']
    parts={}
    total=0
    for name,tri,quad in json.loads(src.read_text()):
        if name.startswith(('move_fb_rack','move_fb_store','move_fb_jet')):continue
        material=1 if name in ('move_fb_glass','move_fb_windscreen') else 2 if name=='move_fb_displays' else 0
        chunks=[]
        for j,c in enumerate([tri,quad],3):
            p=np.array(c['positions']).reshape(-1,3)
            if not len(p):continue
            uv=np.array(c['uvs']).reshape(-1,2)
            norm=np.array(c['normals']).reshape(-1,3)
            if len(norm)*j==len(p):norm=np.repeat(norm,j,axis=0)
            assert np.isfinite(p).all() and np.isfinite(norm).all() and np.isfinite(uv).all()
            a=np.column_stack([p,uv,norm,np.full(len(p),0xffffff)]).reshape(-1,j,9)
            if j==3:a=a[:,[0,1,2,2]]
            chunks.append(a.reshape(-1,9))
        if not chunks:continue
        a=np.concatenate(chunks)
        if name.startswith(('pilot_shell','pilot_fairing','pilot_intake','pilot_rim','move_fb_wheel','move_fb_aft_wheel')) or material==1:
            total+=smooth(a)
        # Clear the Flanker cockpit side rails without narrowing the outer hull.
        if model=='su_30' and name in ('pilot_panel','instrument_deck','move_fb_displays',
            'move_fb_dials','move_fb_switches','move_fb_panel_trim','move_fb_ready','move_fb_warn','move_fb_gear'):
            a[:,0]*=.89
        # Physical panel shapes must match the square instruments on the atlas.
        if model=='su_34' and name in ('pilot_panel','move_fb_displays','instrument_deck','move_fb_dials',
            'move_fb_switches','move_fb_panel_trim','move_fb_ready','move_fb_warn','move_fb_gear'):
            a[:,0]*=.76
            a[:,1]=3.15+(a[:,1]-3.10)*1.24
            a[:,2]=-5.26+(a[:,2]+5.2)*1.24
        # Bake local shadow into cabin trim and undercarriage recesses, preserving the liveries.
        if name in ('pilot_side_consoles','pilot_panel','pilot_collar','pilot_seat','pilot_seat_rear','pilot_rear_wall'):
            depth=np.clip((a[:,1]-a[:,1].min())/max(.01,np.ptp(a[:,1])),0,1)
            a[:,8]=np.rint(174+depth*68)*65793
        if model in ('su_30','su_33') and name in ('pilot_shell_body','pilot_canopy_seat'):
            # Interior faces along the edges of the instrument cowling.
            side=a.reshape(-1,4,9)
            x,y,z=side[:,:,:3].mean(axis=1).T
            interior=(np.abs(x)<.57)&(z<-5.03)&(z>-6.12)&(y>3.18)&(y<3.54)
            side[interior,:,8]=0x485567
        parts[name]=(material,a)
        if 'wheel_' in name or name.startswith('pilot_rim_'):
            parts['detail_'+name]=(3,details(name,a[:,:3]))
            bones.append(dict(name='detail_'+name,parent=name,pivot=[0]*3))
    if 'move_fb_displays' in parts:
        # Instrument bezels are built in each screen's own plane, including the rear seat.
        controls=[]
        accent,count,lip={
            'mig_29':(0x71d3a9,3,.125),'su_24m':(0xf1af57,5,.085),
            'su_30':(0x64bee0,4,.075),'su_33':(0x6ee5d5,6,.05),
            'su_34':(0x92beee,5,.045)}[model]
        for i,q in enumerate(parts['move_fb_displays'][1].reshape(-1,4,9)):
            if i==5:continue
            base=q[1,:3]
            right=q[0,:3]-base
            down=q[2,:3]-base
            normal=q[0,5:8]
            def plate(x,y,w,h,d,depth,col):
                # Top face and forward lip with side returns.
                faces=(((0,0,1),(0,1,1),(1,1,1),(1,0,1)),
                       ((0,0,0),(0,0,1),(1,0,1),(1,0,0)),
                       ((0,1,0),(1,1,0),(1,1,1),(0,1,1)),
                       ((0,0,0),(0,1,0),(0,1,1),(0,0,1)),
                       ((1,0,0),(1,0,1),(1,1,1),(1,1,0)))
                for k,face in enumerate(faces):
                    for (u,v,r),(a,b) in zip(face,((0,0),(0,1),(1,1),(1,0))):
                        point=base+right*(x+w*u)+down*(y+h*v)+normal*np.linalg.norm(down)*(d+r*depth)
                        controls.append([*point,a,b,*normal,col if k==0 else 0x0e1925])
            plate(-.016,-.075,1.032,.073,.005,lip,0x263645)
            if i==4:
                for k in range(2):
                    plate(.035+.846*k,-.057,.084,.032,lip+.007,.01,accent)
                continue
            for k in range(count):
                plate(.06+.88*k/count,-.064,.7/count,.049,lip+.008,.022,
                      accent if k==i%count else 0x546575)
            if model in ('su_30','su_34','su_33'):
                for j in range(4):
                    plate(-.057 if i%2==0 else 1.012,.12+j*.208,.044,.105,.006,.036,
                          accent if j==2 and model=='su_33' else 0x485a6f)
            if model=='su_24m' and i>=2:
                for k in range(5):plate(.04+k*.19,1.02,.134,.055,.009,.05,0xd4c6a9)
        parts['instrument_hardware']=(3,np.array(controls))
        bones.append(dict(name='instrument_hardware',pivot=[0,0,0]))
    if model in ('su_30','su_33'):
        # Metal sill between the instrument shroud and the inner canopy rail.
        trim=[]
        for sign in (-1,1):
            profile=[(.419,3.36),(.426,3.449),(.436,3.466),(.464,3.48),(.513,3.465)]
            for i,c in enumerate([0x243647,0x546577,0x2d4053,0x182535]):
                for k in range(5):
                    for u,v in [(0,0),(1,0),(1,1),(0,1)]:
                        x,y=profile[i+u]
                        trim.append([sign*x,y,-5.18-(k+v)*.166,u,v,0,1,0,c])
        parts['sill']=(3,np.array(trim))
        bones.append(dict(name='sill',pivot=[0,0,0]))
    assert len(set(b['name'] for b in bones))==len(bones)
    assert not set(parts)-set(b['name'] for b in bones)
    buf=io.BytesIO()
    buf.write(struct.pack('>i',len(bones)))
    for b in bones:
        n=b['name'];parent=b.get('parent','')
        assert not parent or parent in [k['name'] for k in bones]
        mat,a=parts.get(n,(0,[]))
        pivot=np.array(b.get('pivot',[0]*3))*[-1,1,1]/16
        buf.write(string(n)+string(parent)+struct.pack('>fffii',*pivot,mat,len(a)))
        if len(a):buf.write(a.astype('>f4').tobytes())
    save('aircraft/'+model+'.mesh',gzip.compress(buf.getvalue(),compresslevel=5,mtime=0))
    print(model,len(bones),'bones',total,'smoothed vertices',len(buf.getvalue()))
for folder in [Path(sys.argv[1]),Path(sys.argv[1])/'stores']:
    for f in folder.glob('*.geo.json.parts'):convert(f)
