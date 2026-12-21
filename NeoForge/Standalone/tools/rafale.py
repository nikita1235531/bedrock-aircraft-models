"""Original Flight Blocks low-poly art. Run in Standalone with numpy and Pillow."""
from pathlib import Path
import math,struct,gzip,json
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from math import sin,cos,pi,tau
root=Path('resources/assets/flightblocks')
A=np.array
parts={}
def part(key,center=(0,0,0),parent='',mat=0):
    global current
    current=parts.setdefault(key,[parent,center,mat,[]])
def face(points,c=0xffffff,uv=None):
    v=A(points,float)
    n=np.cross(v[1]-v[0],v[2]-v[0])
    if np.linalg.norm(n)<1e-10:return
    n/=np.linalg.norm(n)
    if uv is None:
        uv=(.001,.001,.003,.003) if current[2]==0 else (.02,.02,.98,.98)
    if isinstance(uv,int):
        u=(uv%8)/8;w=(uv//8)/8
        uv=(u+.001,w+.001,u+.124,w+.124)
    a,b,d,e=uv
    for p,t in zip([*v,v[-1]] if len(v)==3 else v,[(a,b),(d,b),(d,e),(a,e)]):
        current[3].append((*p,*t,*n,c))
def bridge(a,b,c,uv=None,close=True):
    for i in range(len(a) if close else len(a)-1):
        j=(i+1)%len(a)
        face([a[i],a[j],b[j],b[i]],c,uv)
def cap(r,c):
    for i in range(1,len(r)-1):face([r[0],r[i],r[i+1]],c)
def plate(r,delta,c,uv=None):
    b=A(r)+A(delta)
    # Both mirrored halves need outward normals.
    if np.dot(np.cross(A(r[1])-r[0],A(r[2])-r[0]),delta)>0:
        r=r[::-1];b=b[::-1]
    bridge(r,b,c)
    if len(r)==4:
        face(r,c,uv);face(b[::-1],c,uv)
    else:cap(r,c);cap(b[::-1],c)
def box(x,y,z,w,h,d,c,uv=None):
    plate([(x+i*w/2,y-h/2,z+j*d/2) for i,j in [(-1,-1),(-1,1),(1,1),(1,-1)]],(0,h,0),c,uv)
def ring(x,y,z,w,h,n=20,axis=2):
    return [A([x,y,z])+np.roll([w*cos(tau*i/n),h*sin(tau*i/n),0],axis-2) for i in range(n)]
def tube(x,y,z,r,l,c,axis=2,n=16):
    v=ring(x,y,z,r,r,n,axis)
    plate(v,np.eye(3)[axis]*l,c)
def beam(a,b,w,c):
    v=A(b)-a;u=np.cross(v,[0,1,0] if abs(v[1])<.9*np.linalg.norm(v) else [1,0,0])
    u=w*u/np.linalg.norm(u);t=np.cross(v,u)/np.linalg.norm(v)
    plate([A(a)+u*cos(i*tau/8)+t*sin(i*tau/8) for i in range(8)],v,c)
def loft(x,stations,col,uv=None,n=20):
    rings=[ring(x,y,z,w,h,n) for z,y,w,h in stations]
    for a,b in zip(rings,rings[1:]):bridge(a,b,col,uv)
    cap(rings[0][::-1],col);cap(rings[-1],col)
def save(id):
    with gzip.GzipFile(filename='',fileobj=(root/'aircraft'/(id+'.mesh')).open('wb'),mode='wb',mtime=0) as f:
        f.write(struct.pack('>i',len(parts)))
        for name,(parent,center,mat,verts) in parts.items():
            for s in [name,parent]:f.write(struct.pack('>H',len(s))+s.encode())
            f.write(struct.pack('>3fii',*center,mat,len(verts)))
            f.write(A(verts,dtype='>f4').tobytes())
    parts.clear()
def atlas(size,name,base):
    img=Image.new('RGBA',(size,size),base)
    d=ImageDraw.Draw(img);k=size//8
    for i in range(1,9):
        x=i%8*k;y=i//8*k
        for off,color in [(3,'#b1bcc8'),(5,'#dae5ed')]:
            d.line((x+off,y+3,x+off,y+k-4),color)
            if i%2:d.line((x+4,y+off,x+k-4,y+off),color)
        for t in range(11,k-6,19):
            d.rectangle((x+8,y+t,x+11,y+t+3),'#929eaa')
            if i%2:d.point((x+t,y+8),'#85919f')
    if size==2048:
        for i in [9,10]:
            x=k*(i%8);y=k
            d.rectangle((x,y,x+k-1,y+k-1),(0,0,0,0))
            for r,color in [(108,'#e0b664'),(102,'#b53842'),(70,'#e6e9eb'),(36,'#204681')]:
                d.ellipse((x+k//2-r,y+k//2-r,x+k//2+r,y+k//2+r),color)
        font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',79)
        for i,label in [(11,'4-GU'),(12,'144')]:
            x=k*(i%8)
            d.text((x+128,k+125),label,font=font,fill='#374457',anchor='mm')
        for i,color in enumerate(['#244673','#e6eaed','#b63c48']):
            d.rectangle((5*k+i*85,k,5*k+i*85+84,k*2-1),color)
    img.save(root/'textures/bedrock'/('vehicle' if size==2048 else 'projectile')/(name+'.png'))
white=0xffffff;skin=0xa3b6c8;edge=0x8fa3b6;dark=0x293340;black=0x111921;steel=0x647180
atlas(2048,'rafale_c','#ffffff')
part('airframe')
# Station loops stop at cockpit sills, leaving a clear opening around the seat.
def bodyloop(z,y,w,h):
    return [(w*sin(i*tau/24),y+h*cos(i*tau/24),z) for i in range(24)]
body=[(-7.65,2.46,.036,.03),(-7,2.51,.29,.26),(-6.19,2.56,.49,.45),(-5.65,2.58,.59,.56),(-5,2.56,.68,.62),(-4.2,2.57,.72,.69),(-3.35,2.59,.77,.71),(-2.8,2.61,.8,.76),(-1.6,2.65,.91,.81),(.25,2.65,1.08,.76),(2.6,2.59,1.04,.68),(4.5,2.59,.93,.58),(5.9,2.6,.46,.39),(6.86,2.64,.18,.23)]
loops=[bodyloop(*s) for s in body]
for k,(a,b) in enumerate(zip(loops,loops[1:])):
    for i in range(24):
        if 3<=k<7 and (i<4 or i>=20):continue
        j=(i+1)%24
        if k==4 and i in (5,18):
            ringface=[a[i],b[i],b[j],a[j]]
            face(ringface if i==5 else ringface[::-1],skin,11)
            continue
        face([a[i],b[i],b[j],a[j]],0x8192a3 if k<3 else skin,2 if k>1 else None)
cap(loops[0],dark);cap(loops[-1],steel)
# coaming, seat tub and the spine
box(0,2.84,-4.21,1.04,.1,2.78,dark)
loft(0,[(-3.1,3.06,.54,.51),(-1.95,3.19,.53,.45),(1.6,3.19,.45,.28),(4.7,3.05,.26,.12)],skin,2)
part('pilot_fin_r')
plate([(-.085,3,2.86),(-.085,5.75,6.12),(-.085,5.85,7.18),(-.085,3,6.29)],(.17,0,0),skin,1)
beam((0,5.76,6.02),(0,5.86,7.27),.106,steel)
part('move_fb_rudder_r',(0,3.1,6.32),'pilot_fin_r')
plate([(-.058,3.13,6.38),(-.058,5.69,7.19),(-.058,5.65,7.54),(-.058,3.21,7.12)],(.116,0,0),edge,2)
for s in [-1,1]:
    side='l' if s<0 else 'r'
    part('pilot_fin_r')
    for y,z,w,h,uv in [(4.35,5.71,.86,.6,12),(5.3,6.32,.42,.25,13)]:
        face([(s*.087,y+j*h/2,z-s*i*w/2) for i,j in [(-1,1),(1,1),(1,-1),(-1,-1)]],skin,uv)
    part('duct_'+side)
    x=s*.703
    loft(x,[(-2.94,2.3,.52,.56),(-2.37,2.29,.62,.65),(-1.1,2.31,.75,.73),(1.5,2.38,.8,.77),(4.8,2.5,.72,.69),(6.03,2.53,.61,.6)],skin,4)
    lip=ring(x,2.30,-3.18,.56,.58)
    for p in lip:p[2]-=(p[1]-2.3)*.51
    inner=[p+[0,0,.045] for p in lip]
    inner=[(p-[x,2.3,0])*[.88,.89,1]+[x,2.3,0] for p in inner]
    bridge(lip,ring(x,2.3,-2.94,.52,.56),skin)
    bridge(lip,inner,edge);bridge(inner,ring(x,2.3,-2.965,.44,.49),dark)
    cap(ring(x,2.3,-2.969,.44,.49),black)
    part('move_fb_jet_'+side,(x,2.53,7.04))
    for z,r,l,c in [(5.99,.613,.25,steel),(6.24,.594,.13,dark),(6.37,.58,.15,steel)]:
        tube(x,2.53,z,r,l,c)
    r1=ring(x,2.53,6.52,.582,.582);r2=ring(x,2.53,7.04,.489,.489)
    for i in range(20):
        j=(i+1)%20
        face([r1[i],r1[j],r2[j],r2[i]],0x586371 if i%2 else 0x788291,2)
    tube(x,2.53,6.53,.47,.02,black)
    part('rim_'+side,(x,2.53,7.04),mat=3)
    bridge(r2,ring(x,2.53,7.04,.438,.438),0xadb7bf)
    bridge(ring(x,2.53,7.04,.438,.438),ring(x,2.53,6.55,.47,.47),dark)
    part('move_fb_canard_'+side,(s*.75,2.99,-2.67))
    plate([(s*r,2.965,z) for r,z in [(.65,-3.53),(2.55,-1.98),(2.47,-1.5),(.68,-2.13)]],(0,.075,0),skin,1)
    wing='move_fb_flex_'+side
    def front(r):return 1.32*r-4.1
    for i,(l,r) in enumerate([(1,2.5),(2.5,4.2),(4.2,5.34)]):
        part(wing if not i else 'move_fb_'+('break_' if i==2 else 'midwing_')+side,parent=wing if i else '')
        for a,b in zip(np.linspace(l,r,5)[:-1],np.linspace(l,r,5)[1:]):
            plate([(s*t,2.32,z) for t,z in [(a,front(a)),(b,front(b)),(b,3.69),(a,3.69)]],(0,.18,0),skin,1)
        for stage in [1,2]:
            part('move_fb_scar%d_%d_%s'%(i,stage,side),parent=wing)
            for j in range(stage*4):
                tube(s*((l+r)/2+.24*cos(j*2.7)),2.502,2.99+.22*sin(j*2.7),.056 if stage==1 else .098,.008,0x423e3e,1,7)
    part('move_fb_tip_'+side,parent=wing)
    box(5.345*s,2.41,3.29,.04,.16,1.18,edge)
    for a,b,tag in [(1.48,2.72,'flap'),(2.74,5.21,'ail')]:
        part('move_fb_'+tag+'_'+side,(s*a,2.41,3.7),wing)
        plate([(s*r,2.35,z) for r,z in [(a,3.7),(b,3.7),(b,4.42-b*.076),(a,4.42-a*.076)]],(0,.12,0),edge,2)
    part('markings_'+side,parent='move_fb_break_'+side)
    for y in [2.503,2.317]:
        badge=[(s*(3.76+i*.35),y,2.14+j*.35) for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]]
        face(badge if (s<0)==(y>2.4) else badge[::-1],white,9)
    part('pylons_'+side,parent=wing)
    for r,y,z in [(2.16,1.79,.97),(3.5,1.925,1.87)]:
        plate([(s*r-.066,yy,zz) for yy,zz in [(2.32,z-.86),(2.32,z+.83),(y,z+.67),(y,z-.51)]],(.132,0,0),edge,2)
    part('rails_'+side)
    beam((s*.48,2.87,-5.61),(s*.57,2.97,-3.03),.048,dark)
    # Formation lights.
    part('winglamp_'+side,parent='move_fb_tip_'+side)
    box(5.295*s,2.514,3.24,.083,.024,.295,0xb44142 if s<0 else 0x46b591)
    part('sill_'+side)
    for k in range(3,7):
        a,b=loops[k][s*4],loops[k+1][s*4]
        face([a,b,(b[0],2.96,b[2]),(a[0],2.96,a[2])],dark)
    for i in range(5):
        box(s*.4,3.11,-4.87+i*.137,.024,.045,.02,0xc3cfda)
part('probe')
beam((.48,2.96,-5.47),(.87,3.28,-5.73),.061,edge)
beam((.87,3.28,-5.73),(.87,3.45,-6.27),.051,steel)
tube(.87,3.45,-6.39,.072,.16,dark)
tube(.89,2.52,-3.16,.069,.29,dark)
# Cockpit glazing and separate side hinges.
hinge=(-.58,2.96,-4.2)
part('move_fb_canopy',hinge)
arches=[]
for z,w,h in [(-5.65,.52,.18),(-5.25,.56,.63),(-4.85,.595,.93),(-4.37,.626,1.06),(-3.93,.642,1.02),(-3.36,.666,.81),(-2.80,.69,.66)]:
    arches.append([(w*cos(i*pi/16),2.93+h*sin(i*pi/16),z) for i in range(17)])
for i in [0,2,6]:
    for a,b in zip(arches[i],arches[i][1:]):beam(a,b,.026,dark)
for j in [0,-1]:
    for a,b in zip(arches,arches[1:]):beam(a[j],b[j],.047,edge)
part('glass',hinge,'move_fb_canopy',1)
for a,b in zip(arches,arches[1:]):bridge(a,b,white,close=False)
cap(arches[0],white);cap(arches[-1],white)
part('pilot_seat')
box(0,3.18,-4.05,.58,.7,.18,black)
box(0,3.57,-4.02,.37,.31,.23,dark)
box(0,2.97,-4.33,.58,.13,.56,0x444c41)
for s in [-1,1]:
    box(s*.174,3.14,-4.152,.061,.48,.034,0x827252)
    box(s*.39,3,-4.56,.16,.17,.76,dark)
    for i in range(9):box(s*.4,3.099,-4.9+i*.073,.061,.024,.021,steel if i%3 else 0xebba62)
part('move_fb_stick_r',(.37,3.07,-4.62))
beam((.37,3.07,-4.62),(.37,3.25,-4.58),.032,black)
box(.37,3.256,-4.58,.046,.026,.032,0xcd563d)
part('move_fb_power_l',(-.4,3.05,-4.68))
box(-.4,3.145,-4.68,.112,.156,.085,black)
part('console')
box(0,3.09,-5.102,1.03,.43,.21,black)
for i,x in enumerate([-.31,0,.31]):
    y=3.12 if i!=1 else 3.2
    box(x,y,-4.982,.302,.288,.053,dark)
    for j in range(6):box(x-.106+j*.043,y-.124,-4.949,.024,.013,.012,0x8faeaa)
    part('move_fb_dials',mat=2)
    face([(x+u*.129,y+v*.108,-4.951) for u,v in [(-1,1),(1,1),(1,-1),(-1,-1)]],white,(i*.25,0,(i+1)*.25,.25))
    part('console')
part('move_fb_dials',mat=2)
for i in [0,1]:
    face([(u*.106,3.019-i*.056+v*.024,-4.95) for u,v in [(-1,1),(1,1),(1,-1),(-1,-1)]],white,(.75,i*.12,1,(i+1)*.12))
part('combiner',mat=1)
face([(-.17,3.62,-5.14),(.17,3.62,-5.14),(.17,3.36,-5.02),(-.17,3.36,-5.02)])
part('hud_frame')
for s in [-1,1]:
    beam((s*.17,3.34,-5.015),(s*.17,3.615,-5.14),.008,dark)
    for j in range(5):box(s*(.19+j*.032),3.314,-5.045,.019,.016,.026,steel)
part('move_fb_ready')
for s in [-1,1]:box(s*.078,3.49,-5.074,.081,.005,.006,0x74ffcb)
box(0,3.49,-5.074,.006,.034,.006,0x74ffcb)
for s in [0,-1,1]:
    x=s*1.32;z=.84 if s else -4.12;r=.357 if s else .257
    key='move_gear_'+str(s)
    part(key,(s*.87,1.94,z))
    beam((s*.87,1.94,z),(x,r,z),.075,edge)
    beam((s*.87,1.94,z+.41),(x,.74,z),.041,steel)
    beam((x,r,z),(x-(s*.15),r+.51,z),.082,steel)
    for i in range(4):tube(x-s*.45*(.46+i*.07)/(1.94-r),r+.46+i*.07,z,.092,.03,dark,1)
    for t in [-1,1]:
        part('move_fb_door_%s_%s'%(s,t),(x+t*.26,1.91,z))
        box(x+t*.129,1.91,z,.256,.04,1.03,skin)
    part('move_fb_wheel_'+str(s),(x,r,z),key,3)
    tube(x-.108,r,z,r,.216,0x202327,0,24)
    tube(x-.113,r,z,r*.59,.226,0xc0c7ca,0)
    tube(x-.119,r,z,r*.27,.238,steel,0)
save('rafale_c')

# SCALP shares Storm's animation pivots and folded silhouette.
import subprocess
# Preserve the original StoreRenderer bones. The livery has its own fin flash.
with gzip.open(root/'aircraft/storm_shadow.mesh') as f:
    def unpack(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
    for _ in range(unpack('>i')[0]):
        name,parent=[f.read(unpack('>H')[0]).decode() for i in range(2)]
        x,y,z,mat,n=unpack('>3fii')
        parts[name]=[parent,(x,y,z),mat,list(np.frombuffer(f.read(n*36),'>f4').reshape(-1,9))]
part('french_flash')
for side in [-1,1]:
    for k,color in enumerate([0x315eae,0xffffff,0xe04447]):
        z=-1.24+.099*k
        face([(side*.273,y,z+d) for y,d in [(.085,0),(.085,.099),(-.035,.099),(-.035,0)]],color,(.003,.787,.003,.787))
save('scalp_eg')
proj=root/'textures/bedrock/projectile'
subprocess.run(['convert',proj/'storm_shadow.png','-modulate','94,38,100','-fill','#4c7197','-colorize','13%',proj/'scalp_eg.png'],check=True)
for id,mica in [('meteor',False),('mica_ir',True)]:
    atlas(256,id,'#ffffff')
    part('body')
    length=1.54 if mica else 1.83
    paint=0xe0e4e6 if mica else 0xc3cdd5
    loft(0,[(-length,0,.033,.033),(-length+.13,0,.085,.085),(-length+.29,0,.105,.105)],0x292f39 if mica else 0x8795a1)
    z=-length+.29
    for end,color in [(z+.08,0x354555),(z+.124,0xe6bc57),(0,paint),(.05,0x395875),(length-.41,paint),(length-.38,0x9a6547),(length-.05,paint),(length,steel)]:
        tube(0,0,z,.105,end-z,color);z=end
    tube(0,0,z,.076,.008,black)
    for i in range(4):
        a=i*pi/2+pi/4
        def fin(z,r,sweep,chord):
            x=A([cos(a),sin(a),0]);y=A([-sin(a),cos(a),0])
            plate([x*t-y*.011+[0,0,f] for t,f in [(.102,z),(r,z+sweep),(r,z+chord),(.102,z+chord+.037)]],y*.022,paint,1)
        fin(length-.53,.31 if mica else .345,.29,.45)
        if mica:fin(-.96,.167,.43,1.79)
    if not mica:
        for x in [-.101,.101]:
            loft(x,[(-.61,-.08,.063,.071),(-.39,-.08,.087,.089),(.85,-.075,.068,.071),(1.29,-.044,.03,.033)],paint,2,8)
            tube(x,-.08,-.616,.052,.009,dark,2,8)
    save(id)

# Project the actual mesh for inventory and tablet sprites.
def sprite(id,vehicle):
    quads=[]
    with gzip.open(root/'aircraft'/(id+'.mesh')) as f:
        def read(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        for _ in range(read('>i')[0]):
            name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
            x,y,z,mat,n=read('>3fii')
            points=np.frombuffer(f.read(n*36),'>f4').reshape((-1,4,9))
            if name.startswith(('move_fb_scar','move_gear','move_fb_wheel','move_fb_door')):continue
            for q in points:
                pts=q[:,:3]
                if vehicle:pts=pts@A([[.32,-.82,-.5], [0,-.55,.83],[.95,.275,.17]])
                else:pts=pts@A([[0,.37,-.93],[0,-.93,-.37],[1,0,0]])
                c=int(q[0,8]);c=0x508dac if mat==1 else 0x8597a8 if id=='scalp_eg' and name!='french_flash' else c
                shade=.76+.24*abs(q[0,6])
                quads.append((pts[:,2].mean(),pts[:,:2],tuple(int((c>>i&255)*shade) for i in [16,8,0])))
    pts=np.vstack([q[1] for q in quads])
    for overlay in ([False] if vehicle else [False,True]):
        img=Image.new('RGBA',(300,64) if overlay else (64,64))
        ctx=ImageDraw.Draw(img)
        scale=min(A([156,54] if overlay else [61,61])/np.ptp(pts,axis=0))
        for _,q,c in sorted(quads,key=lambda t:t[0]):
            q=(q-(pts.min(0)+pts.max(0))/2)*scale
            if not vehicle and not overlay:q=q@A([[.93,-.37],[.37,.93]])
            ctx.polygon(list(map(tuple,q+([107,32] if overlay else [32,32]))),fill=c)
        img.save(root/'textures'/('overlay' if overlay else 'item')/(id+'.png'))
    (root/'models/item'/(id+'.json')).write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'flightblocks:item/'+id}},indent=2)+'\n')
for id in ['rafale_c','scalp_eg','meteor','mica_ir']:sprite(id,id=='rafale_c')

# Procedural engine mix. Integral frequencies keep the looping turbine phase continuous.
for event,duration in [('engine',4),('start',3),('flyby',3)]:
    rate=44100
    t=np.arange(rate*duration)/rate
    u=t/duration
    phase=t if event=='engine' else t*(.14+.5*u) if event=='start' else t*(1.21-.25*u)
    noise=np.random.default_rng(88).normal(0,1,len(t))
    air=np.convolve(noise,np.ones(19)/19,'same')
    mix=.62*air+.06*noise+.104*np.sin(tau*86*phase)+.055*np.sin(tau*172*phase)+.036*np.sin(tau*486*phase)+.028*np.sin(tau*976*phase)
    if event=='start':mix*=np.minimum(1,u*2)*np.minimum(1,(1-u)*7)
    if event=='flyby':mix*=np.sin(pi*u)**4
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','-','-c:a','libvorbis','-q:a','5',root/'sounds'/('rafale_c_'+event+'.ogg')],input=mix.astype('<f4').tobytes(),check=True)
