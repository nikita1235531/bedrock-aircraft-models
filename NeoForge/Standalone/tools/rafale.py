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
    if callable(uv):
        coords=[uv(*q) for q in v]
    else:
        a,b,d,e=uv
        coords=[(a,b),(d,b),(d,e),(a,e)]
    for p,t in zip([*v,v[-1]] if len(v)==3 else v,coords):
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
# Shared continuous UVs across the independently animated wing segments.
def delta_uv(x,y,z):
    return ((32+210*(abs(x)-1))/2048,(560+212*(z+2.8))/2048)
def fin_uv(x,y,z):
    return ((1030+(z-2.8)*205)/2048,(1250-(y-3)*220)/2048)
def livery(d):
    seam='#99acbc'
    rivet='#778da0'
    def joint(a,b,w=2):
        d.line([a,b],seam,w)
        dx,dy=b[0]-a[0],b[1]-a[1]
        l=math.hypot(dx,dy)
        for t in range(10,int(l)-4,19):
            x,y=round(a[0]+(dx*t-dy*5)/l),round(a[1]+(dy*t+dx*5)/l)
            d.rectangle((x,y,x+2,y+2),rivet)
    def hatch(x,y,w,h):
        d.rounded_rectangle((x,y,x+w,y+h),8,fill='#f2f6f9',outline=seam,width=2)
        for i in [x+6,x+w-8]:
            for j in [y+6,y+h-8]:d.rectangle((i,j,i+2,j+2),rivet)
    def wing(x,z):
        return tuple(round(v*2048) for v in delta_uv(x,0,z))
    def lead(x):return x*1.32-4.1
    d.polygon([wing(x,lead(x)+dz) for x,dz in [(1,0),(5.34,0),(5.34,.115),(1,.115)]],fill='#cedae4')
    for dz in [.12,.42]:
        joint(wing(1,lead(1)+dz),wing(5.34,lead(5.34)+dz),3)
    for x in [1.61,2.5,3.32,4.2,4.96]:
        joint(wing(x,lead(x)+.12),wing(x,3.69))
    for z in [1.14,2.82,3.53]:
        joint(wing(1,z),wing(min(5.34,(z+3.68)/1.32),z))
    for x,z in [(1.86,.42),(2.77,1.66),(3.56,3.01),(4.38,2.86)]:
        hatch(*wing(x,z),72,64)
    for x,z in [(2.14,2.08),(2.84,2.35),(4.56,3.4)]:
        u,v=wing(x,z)
        d.ellipse((u-19,v-19,u+19,v+19),outline=seam,width=3)
        d.line((u-7,v,u+7,v),rivet,3)
    # Fin leading edge, rudder seam, dielectric cap and inspection panels.
    d.polygon([(1032,1250),(1700,638),(1774,635),(1098,1250)],fill='#ced7e1')
    d.rectangle((1020,575,2010,698),fill='#aab8ca')
    joint((1020,700),(2010,700),4)
    joint((1070,1170),(1690,1170),3)
    joint((1715,1250),(1908,655),4)
    hatch(1515,1065,103,63)
    for i in range(6):d.line((1420+10*i,1126,1426+10*i,1087),rivet,4)
    # Petal shading and overlapping strips in atlas cell 14.
    for y in range(256):
        c=int(250-42*(y/255)**2)
        d.line((1536,256+y,1791,256+y),(c,c,min(255,c+4)))
    for x in [1544,1570,1757,1783]:d.line((x,256,x,511),'#8998a9',5)
    for y in [276,481]:joint((1543,y),(1783,y),4)
    # Stencils below the cockpit, in a separate panel before the unit code.
    d.rectangle((1792,256,2047,511),fill='white')
    d.polygon([(1830,325),(1888,304),(1888,317),(1998,317),(1998,334),(1888,334),(1888,346)],fill='#f3cb58')
    hatch(1844,387,123,71)
    for i in range(3):d.line((1870,410+i*8,1939-i*8,410+i*8),rivet,3)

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
        livery(d)
        # Paint into the wing surface so the roundel follows damage and flex.
        x,y=[round(v*size) for v in delta_uv(3.76,0,2.14)]
        for r,color in [(65,'#ffcb73'),(61,'#f63341'),(42,'#ffffff'),(23,'#193880')]:
            d.ellipse((x-r,y-r,x+r,y+r),color)
        # Canard leading edge and removable root cover.
        d.rectangle((256,256,511,273),fill='#c1ced9')
        d.line((256,285,511,285),'#8fa2b1',4)
        d.line((310,285,310,510),'#9dabb8',3)
        d.rounded_rectangle((329,315,367,433),6,outline='#97adbd',width=3)
        font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',79)
        for i,label in [(11,'4-GU'),(12,'144')]:
            x=k*(i%8)
            d.text((x+128,k+125),label,font=font,fill='#374457',anchor='mm')
        for i,color in enumerate(['#244673','#e6eaed','#b63c48']):
            d.rectangle((5*k+i*85,k,5*k+i*85+84,k*2-1),color)
    img.save(root/'textures/bedrock'/('vehicle' if size==2048 else 'projectile')/(name+'.png'))
white=0xffffff;skin=0x91a6bb;edge=0x758ba3;dark=0x293340;black=0x111921;steel=0x647180
atlas(2048,'rafale_c','#ffffff')
part('airframe')
# Station loops stop at cockpit sills, leaving a clear opening around the seat.
# Broad side panels and clipped shoulders like the Flanker meshes.
# The same sill vertices carry the canopy rails and the forward bulkhead.
def section(x,z,y,w,h,top=.52,side=.48):
    return [A([x+w*i,y+h*j,z]) for i,j in
            [(top,1),(1,side),(1,-side),(top,-1),(-top,-1),(-1,-side),(-1,side),(-top,1)]]
body=[(-7.65,2.46,.036,.03),(-7,2.51,.285,.255),(-6.19,2.56,.48,.44),(-5.65,2.58,.59,.56),(-5,2.56,.68,.62),(-4.2,2.57,.72,.69),(-3.35,2.59,.77,.71),(-2.8,2.61,.8,.76),(-1.6,2.65,.91,.81),(.25,2.65,1.08,.76),(2.6,2.59,1.04,.68),(4.5,2.59,.93,.58),(5.9,2.6,.46,.39),(6.86,2.64,.18,.23)]
loops=[section(0,*st,.415 if k<=3 else .57,.415 if k<=3 else .52) for k,st in enumerate(body)]
for k in range(3,8):
    for i in [1,6]:loops[k][i][1]=2.93
for k,(a,b) in enumerate(zip(loops,loops[1:])):
    for i in range(8):
        if 3<=k<7 and i in (0,6,7):continue
        j=(i+1)%8
        side=i in (1,5)
        uv=(.499,.126,.376,.249) if k==4 and side else 1 if side else 2
        if k==3 and side:uv=(.999,.126,.876,.249)
        color=0x8995a2 if k<3 else edge if i in (2,3,4) else skin
        f=[a[i],b[i],b[j],a[j]]
        if side:
            f=[a[1],b[1],b[2],a[2]] if i==1 else [b[6],a[6],a[5],b[5]]
        face(f,color,uv)
cap(loops[0],dark);cap(loops[-1][::-1],steel)
for k in [3,7]:
    cap([loops[k][i] for i in [6,7,0,1]],dark)
def fairing(x,stations,uv):
    rings=[section(x,*st) for st in stations]
    for a,b in zip(rings,rings[1:]):bridge(b,a,skin,uv)
    cap(rings[0],skin);cap(rings[-1][::-1],skin)
# coaming, seat tub and the spine
box(0,2.84,-4.21,1.04,.1,2.78,dark)
fairing(0,[(-3.1,3.02,.54,.38),(-1.95,3.19,.53,.45),(1.6,3.19,.45,.28),(4.7,3.05,.26,.12)],2)
part('pilot_fin_r')
plate([(-.085,3,2.86),(-.085,5.75,6.12),(-.085,5.85,7.18),(-.085,3,6.29)],(.17,0,0),skin,fin_uv)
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
    # Recessed intake. Keep the entire back wall behind the swept lip.
    duct=[(-2.66,2.3,.53,.52),(-2.22,2.29,.62,.585),(-1.1,2.31,.75,.66),(1.5,2.38,.8,.69),(4.8,2.5,.72,.64),(5.76,2.53,.633,.606)]
    fairing(x,duct,4)
    aft=ring(x,2.53,5.99,.613,.613,16)
    shoulders=section(x,*duct[-1])
    for i,a in enumerate(shoulders):
        b=shoulders[(i+1)%8]
        u,v,w=[aft[(3-i*2-j)%16] for j in range(3)]
        face([a,u,v],steel);face([a,v,b],steel);face([b,v,w],steel)
    lip=section(x,-3.18,2.30,.56,.52,.65,.59)
    for p in lip:p[2]-=(p[1]-2.3)*.51
    inner=[(p-[x,2.3,0])*[.88,.86,1]+[x,2.3,.026] for p in lip]
    back=section(x,-2.69,2.3,.45,.424,.65,.59)
    bridge(section(x,*duct[0]),lip,skin,2)
    bridge(lip,inner,edge);bridge(inner,back,dark);cap(back,black)
    part('move_fb_jet_'+side,(x,2.53,7.04))
    for z,r,l,c in [(5.99,.613,.25,steel),(6.24,.594,.13,dark),(6.37,.58,.15,steel)]:
        tube(x,2.53,z,r,l,c)
    r1=ring(x,2.53,6.52,.582,.582);r2=ring(x,2.53,7.04,.489,.489)
    for i in range(20):
        j=(i+1)%20
        face([r1[i],r1[j],r2[j],r2[i]],0x586371 if i%2 else 0x788291,14)
    tube(x,2.53,6.53,.47,.02,black)
    part('rim_'+side,(x,2.53,7.04),mat=3)
    bridge(r2,ring(x,2.53,7.04,.438,.438),0xadb7bf)
    bridge(ring(x,2.53,7.04,.438,.438),ring(x,2.53,6.55,.47,.47),dark)
    part('move_fb_canard_'+side,(s*.75,2.99,-2.67))
    plate([(s*r,2.965,z) for r,z in [(.65,-3.53),(2.55,-1.98),(2.47,-1.5),(.68,-2.13)]],(0,.075,0),skin,9)
    wing='move_fb_flex_'+side
    def front(r):return 1.32*r-4.1
    for i,(l,r) in enumerate([(1,2.5),(2.5,4.2),(4.2,5.34)]):
        part(wing if not i else 'move_fb_'+('break_' if i==2 else 'midwing_')+side,parent=wing if i else '')
        for a,b in zip(np.linspace(l,r,5)[:-1],np.linspace(l,r,5)[1:]):
            plate([(s*t,2.32,z) for t,z in [(a,front(a)),(b,front(b)),(b,3.69),(a,3.69)]],(0,.18,0),skin,delta_uv)
        for stage in [1,2]:
            part('move_fb_scar%d_%d_%s'%(i,stage,side),parent=wing)
            for j in range(stage*4):
                tube(s*((l+r)/2+.24*cos(j*2.7)),2.502,2.99+.22*sin(j*2.7),.056 if stage==1 else .098,.008,0x423e3e,1,7)
    part('move_fb_tip_'+side,parent=wing)
    box(5.345*s,2.41,3.29,.04,.16,1.18,edge)
    for a,b,tag in [(1.48,2.72,'flap'),(2.74,5.21,'ail')]:
        part('move_fb_'+tag+'_'+side,(s*a,2.41,3.7),wing)
        plate([(s*r,2.35,z) for r,z in [(a,3.7),(b,3.7),(b,4.42-b*.076),(a,4.42-a*.076)]],(0,.12,0),edge,2)
    part('pylons_'+side,parent=wing)
    for r,y,z in [(2.16,1.79,.97),(3.5,1.925,1.87)]:
        plate([(s*r-.066,yy,zz) for yy,zz in [(2.32,z-.86),(2.32,z+.83),(y,z+.67),(y,z-.51)]],(.132,0,0),edge,2)
    part('rails_'+side)
    idx=1 if s>0 else 6
    for a,b in zip(loops[3:7],loops[4:8]):
        u,v=a[idx],b[idx]
        plate([u+[0,-.106,0],v+[0,-.106,0],v,u],(.046*s,0,0),edge,2)
    # Formation lights.
    part('winglamp_'+side,parent='move_fb_tip_'+side)
    box(5.295*s,2.514,3.24,.083,.024,.295,0xb44142 if s<0 else 0x46b591)
    part('sill_'+side)
    for k in range(3,7):
        a,b=loops[k][idx],loops[k+1][idx]
        face([a,b,(b[0]*.78,2.9,b[2]),(a[0]*.78,2.9,a[2])],dark)
    for i in range(5):
        box(s*.4,3.11,-4.87+i*.137,.024,.045,.02,0xc3cfda)
part('probe')
beam((.48,2.96,-5.47),(.87,3.28,-5.73),.061,edge)
beam((.87,3.28,-5.73),(.87,3.45,-6.27),.051,steel)
tube(.87,3.45,-6.39,.072,.16,dark)
tube(.89,2.52,-3.16,.069,.29,dark)
# Cockpit glazing and separate side hinges.
hinge=(-.72,2.96,-4.2)
part('move_fb_canopy',hinge)
arches=[]
for z,h in [(-5.65,.21),(-5.25,.57),(-4.85,.88),(-4.37,.99),(-3.93,.98),(-3.36,.8),(-2.80,.66)]:
    w=np.interp(z,[st[0] for st in body],[st[2] for st in body])
    arches.append([(w*i,2.93+h*j,z) for i,j in
                   [(1,0),(.86,.56),(.52,.9),(.21,1),(-.21,1),(-.52,.9),(-.86,.56),(-1,0)]])
for i in [0,2,6]:
    for a,b in zip(arches[i],arches[i][1:]):beam(a,b,.032,dark)
for j in [0,-1]:
    for a,b in zip(arches,arches[1:]):beam(a[j],b[j],.041,dark)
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
