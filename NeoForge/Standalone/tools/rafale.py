"""Original Flight Blocks low-poly art. Run in Standalone with numpy and Pillow."""
from pathlib import Path
import math,struct,gzip,json,sys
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
    if len(v)==3 and len(coords)==3:coords.append(coords[-1])
    for p,t in zip([*v,v[-1]] if len(v)==3 else v,coords):
        current[3].append((*p,*t,*n,c))
def bridge(a,b,c,uv=None,close=True):
    for i in range(len(a) if close else len(a)-1):
        j=(i+1)%len(a)
        face([a[i],a[j],b[j],b[i]],c,uv)
def cap(r,c,uv=None):
    for i in range(1,len(r)-1):face([r[0],r[i],r[i+1]],c,uv)
def plate(r,delta,c,uv=None):
    b=A(r)+A(delta)
    # Both mirrored halves need outward normals.
    if np.dot(np.cross(A(r[1])-r[0],A(r[2])-r[0]),delta)>0:
        r=r[::-1];b=b[::-1]
    bridge(b,r,c)
    if len(r)==4:
        face(r,c,uv);face(b[::-1],c,uv)
    else:cap(r,c,uv);cap(b[::-1],c,uv)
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
    return ((32+210*(abs(x)-1))/2048,(560+200*(z+2.8))/2048)
def fin_uv(x,y,z):
    return ((1024+(z-2.8)*102.5+(512 if x>0 else 0))/2048,(1250-(y-3)*220)/2048)
def livery(d):
    seam='#b3bfca'
    rivet='#8c9daa'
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
    # Continuous low-contrast paint fields across the delta, including the elevons.
    d.rectangle((0,517,998,2047),'#f1f5fa')
    for points,color in [
        ([(1,-2.5),(2.6,-.68),(2.12,1.51),(1.26,2.1)],'#e4ebf2'),
        ([(2.6,-.68),(4.65,2.03),(3.75,1.65),(2.12,1.51)],'#e9eff4'),
        ([(1,3.55),(3.37,2.74),(4.2,3.2),(5.35,3.06),(5.35,4.4),(1,4.4)],'#e4ebf0')]:
        d.polygon([wing(x,z) for x,z in points],color)
    for x in (1.72,2.13,3.04,3.45,3.98,4.51,4.95):
        joint(wing(x,3.72),wing(x,4.36-x*.076))
    for z in [3.69,3.73,3.82]:
        joint(wing(1.48,z),wing(5.2,z))
    for x in [1.71,2.55,3.1,4.06,4.85]:
        u,v=wing(x,3.68)
        d.rounded_rectangle((u-6,v-13,u+6,v+21),3,'#c0cbd2',seam,2)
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
    # Two dedicated fuselage strips. Offset grey plates, flush inspection covers and fasteners.
    for y in (1300,1640):
        d.rectangle((1000,y,2047,y+310),'#f3f6fa' if y==1300 else '#e2e8ef')
        for u in [1045,1118,1159,1209,1256,1318,1362,1468,1580,1684,1764,1842,1938,1998]:
            joint((u,y),(u,y+310))
            d.line((u+2,y,u+2,y+310),'#fcfdff')
        for off in (38,224,284):joint((1007,y+off),(2045,y+off))
        for u,w in [(1077,24),(1270,31),(1410,37),(1501,32),(1734,22),(1820,40),(1948,28)]:
            hatch(u,y+130,w,74)
        for u in (1380,1610,1780,1901):
            for i in range(5):d.line((u+i*5,y+54,u+i*5-3,y+99),'#8f9daa',2)
        for u in (1134,1546,1713,1880):
            d.ellipse((u-7,y+180,u+7,y+195),outline=seam,width=2)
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
        # ID and tricolour are painted on both sides of the actual fin.
        code=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',57)
        d.text((1634,925),'144',font=code,fill='#536273',anchor='mm')
        for i,col in enumerate(('#254d80','#ffffff','#b4404b')):
            d.rectangle((1690+35*i,732,1724+35*i,775),col)
        for r,col in [(48,'#d7bc82'),(45,'#bc3b46'),(31,'#f3f4ed'),(16,'#264e7a')]:
            d.ellipse((1655-r,1044-r,1655+r,1044+r),fill=col)
        # Reserve one UV island per side. Only the lettering needs reversing.
        tail=img.crop((1024,560,2048,1278))
        img.paste(tail.resize((512,718),Image.Resampling.LANCZOS),(1024,560))
        glyphs=tail.crop((538,328,682,403))
        tail.paste(glyphs.transpose(Image.Transpose.FLIP_LEFT_RIGHT),(538,328))
        img.paste(tail.resize((512,718),Image.Resampling.LANCZOS),(1536,560))
        # Paint into the wing surface so the roundel follows damage and flex.
        x,y=[round(v*size) for v in delta_uv(3.76,0,2.14)]
        for r,color in [(59,'#e1c481'),(55,'#c73c44'),(38,'#fbfcfa'),(20,'#234978')]:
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
white=0xffffff;skin=0x93a4b7;edge=0x788b9f;dark=0x293340;black=0x111921;steel=0x647180
# Leave the checked-in 1024x1024 factory atlas intact when rebuilding the mesh.
if '--source-atlas' in sys.argv:
    atlas(2048,'rafale_c','#ffffff')
def panel_uv(x,y,z):
    return ((1016+66*(z+7.65))/2048,((1640 if y<2.35 else 1300)+min(306,max(3,151+(2.6-y)*155)))/2048)
def duct_uv(x,y,z):
    return ((1016+66*(z+7.65))/2048,(1640+min(306,max(3,151+(2.41-y)*172)))/2048)
part('airframe')
# Cross sections follow the canopy sill on both sides. A separate crown
# closes the radome and spine, leaving the seat opening under the glazing.
body=[(-7.82,2.24,.014,.014),(-7.52,2.30,.117,.112),(-7.14,2.37,.243,.238),
      (-6.65,2.45,.393,.384),(-6.19,2.51,.501,.481),(-5.65,2.56,.59,.56),
      (-5,2.56,.68,.62),(-4.2,2.57,.72,.69),(-3.35,2.59,.77,.71),(-2.8,2.61,.8,.76),
      (-1.6,2.62,.91,.76),(.25,2.61,1.08,.72),(2.6,2.56,1.04,.68),(4.5,2.52,.88,.57),
      (5.73,2.59,.262,.38),(6.16,2.64,.173,.282),(6.88,2.68,.145,.19),(7.13,2.7,.115,.126)]
loops=[]
for k,(z,y,w,h) in enumerate(body):
    cut=5<=k<=9
    start=math.asin((2.93-y)/h) if cut else .61
    # Roll the cheek into the rail without making the lower hull square.
    arc=[]
    for j in range(25):
        t=start-(pi+2*start)*j/24
        u=cos(t)
        if cut:u*=1+(1/cos(start)-1)*max(0,sin(t)/sin(start))**2
        arc.append(A([w*u,y+h*sin(t),z]))
    for j in range(1,12):
        t=pi*j/12
        arc.append(A([-arc[0][0]*cos(t),arc[0][1]+(y+h-arc[0][1])*sin(t),z]))
    loops.append(arc)
for k,(a,b) in enumerate(zip(loops,loops[1:])):
    for i in range(24 if 5<=k<9 else 36):
        j=(i+1)%36
        f=[a[i],b[i],b[j],a[j]]
        color=0x808995 if k<5 else 0xa5b0bc if 7<=i<=16 else 0x929eac
        uv=panel_uv if k>=5 else None
        if k in (5,6) and (i<6 or 18<=i<24):
            # One uninterrupted stencil across the rounded cheek.
            tile=11 if k==6 else 15
            def uv(x,y,z):
                t=(z-body[k][0])/(body[k+1][0]-body[k][0])
                v=(2.93-y)/(.98 if k==5 else 1.01)
                return ((tile%8+.01+.98*(1-t if x>0 else t))/8,(1+.01+.98*np.clip(v,0,1))/8)
        face(f,color,uv)
cap(loops[0],steel);cap(loops[-1][::-1],dark)
for k in (5,9):
    cap(loops[k][24:]+loops[k][:1],dark)
bridge([p*[1.008,1,1]+[0,(p[1]-2.56)*.009,0] for p in loops[5]],
       [p*.943+q*.057 for p,q in zip(loops[5],loops[4])],steel)
def fairing(x,stations,uv):
    loft(x,stations,skin,uv,24)
# coaming, seat tub and the spine
box(0,2.84,-4.21,1.04,.1,2.78,dark)
plate([(-.028,3.36,-1.9),(-.028,3.76,-1.58),(-.028,3.76,-1.45),(-.028,3.37,-1.61)],(.056,0,0),skin)
fairing(0,[(-2.80,3.06,.54,.38),(-2.68,3.08,.61,.504),(-2.12,3.17,.57,.42),(-.74,3.21,.49,.30),(1.6,3.17,.39,.245),(4.7,3.05,.26,.12)],2)
# Optical fairings and the blended base of the single fin.
for x,r in [(-.16,.104),(.143,.079)]:
    loft(x,[(-5.91,3.081,r*.64,r*.67),(-5.79,3.09,r,r),(-5.677,3.08,r*1.12,r*.74)],edge,2,10)
    tube(x,3.081,-5.924,r*.59,.018,0x263843,2,10)
part('pilot_fin_r')
fairing(0,[(1.97,3.27,.125,.076),(3.36,3.224,.28,.218),(5.15,3.062,.232,.264),(6.1,2.97,.115,.15)],2)
plate([(-.085,3.05,2.75),(-.085,5.71,5.97),(-.085,5.75,7.17),(-.085,3.05,6.29)],(.17,0,0),skin,fin_uv)
box(0,5.723,6.655,.208,.218,1.58,edge,2)
loft(0,[(6.30,5.838,.059,.03),(6.67,5.862,.093,.132),(7.02,5.846,.077,.089),(7.32,5.826,.034,.02)],skin,2,12)
for side in [-1,1]:
    tube(.105*side,5.72,6.56,.059,.013*side,black,0,10)
loft(0,[(5.5,2.955,.172,.12),(6.28,2.787,.179,.172),(6.95,2.69,.164,.17),(7.17,2.674,.107,.116)],edge,2,16)
tube(0,5.76,7.41,.079,.03,dark,2,10)
part('move_fb_rudder_r',(0,3.1,6.32),'pilot_fin_r')
plate([(-.058,3.13,6.38),(-.058,5.551,7.153),(-.058,5.544,7.54),(-.058,3.21,7.12)],(.116,0,0),edge,2)
for s in [-1,1]:
    side='l' if s<0 else 'r'
    part('duct_'+side)
    x=s*.703
    # Match the arched inlet to the narrowing nacelle with a rolled lip.
    def inlet(scale,depth):
        curve=[]
        for i in range(28):
            a=tau*i/28
            u,v=cos(a),sin(a)
            r=1.006+.435*u*(1-.12*v)-.049*v
            if u<0:r=max(.717,r)
            y=2.245+.472*v+.115*u
            z=-3.29+.21*(r-.76)-.54*(y-2.27)
            curve.append(A([s*(1.027+(r-1.027)*scale),2.245+(y-2.245)*scale,z+depth]))
        return curve if s>0 else curve[::-1]
    lip=inlet(1,0)
    throat=inlet(.905,.043)
    outer=[lip,inlet(1.015,.103)]
    for z,y,dx,w,h in [(-2.53,2.27,.854,.623,.555),(-1.85,2.28,.79,.744,.64),
                       (-.15,2.32,.743,.81,.725),(1.6,2.39,.721,.829,.764),
                       (3.53,2.4,.697,.791,.777),(4.79,2.385,.689,.735,.71),
                       (5.53,2.362,.692,.669,.668),(5.99,2.35,.703,.613,.613)]:
        row=ring(s*dx,y,z,w,h,28)
        for p in row:p[0]=s*max(.026,s*p[0])
        if s<0:row=row[15:]+row[:15]
        outer.append(row)
    for a,b in zip(outer,outer[1:]):bridge(a,b,skin,duct_uv)
    back=inlet(.73,.75)
    for p in back:p[2]=-2.48
    bridge(throat,lip,0xb4bdc4)
    bridge(back,throat,0x293340)
    cap(back[::-1],0x101823)
    # Wing shoulder flowing down from the engine casing.
    chine=[]
    for z,a,b,h in [(-2.55,.65,1.19,2.785),(-1.73,.69,1.60,2.884),(-.74,.72,1.945,3.015),
                    (.35,.75,2.12,3.045),(1.54,.764,2.195,3.08),(3.54,.72,1.88,3.115),(3.66,.72,1.5,3.107),
                    (4.39,.72,1.46,3.012),(5.33,.72,1.35,2.863)]:
        chine.append([(s*(a+(b-a)*t),2.465+(h-2.465)*(1-t)**1.85,z) for t in (0,.18,.36,.56,.78,1)])
    for a,b in zip(chine,chine[1:]):
        bridge(b if s>0 else a,a if s>0 else b,skin,duct_uv,close=False)
    cap(chine[0],edge);cap(chine[-1],edge)
    part('move_fb_jet_' +side,(x,2.35,7.04))
    for z,r,l,c in [(5.99,.613,.168,steel),(6.158,.602,.055,dark),(6.213,.605,.278,0x4c5662)]:
        tube(x,2.35,z,r,l,c,n=28)
    def hoop(z,r):return ring(x,2.35,z,r,r,32)
    r1,r2=hoop(6.49,.602),hoop(7.04,.534)
    for i in range(32):
        j=(i+1)%32
        face([r1[i],r1[j],r2[j],r2[i]],0x434d58 if i%2 else 0x66707b,14)
    # Recessed centre and concentric vane rings remain visible at idle.
    tube(x,2.35,6.50,.505,.01,black,n=32)
    for i in range(24):
        a=tau*i/24
        def blade(rad,angle):
            return [x+rad*cos(angle),2.35+rad*sin(angle),6.535]
        face([blade(.134,a),blade(.453,a+.103),blade(.453,a+.31),blade(.134,a+.213)],0x37414b)
    tube(x,2.35,6.54,.14,.037,steel)
    tube(x,2.35,6.579,.116,.016,0x263344)
    part('rim_'+side,(x,2.35,7.04),mat=3)
    bridge(r2,hoop(7.04,.492),0x9ca5ab)
    for depth,radius,color in [(7.04,.492,dark),(6.98,.49,0x72787b),(6.955,.49,black),
                               (6.73,.47,0x565052),(6.70,.47,black),(6.55,.45,steel)]:
        if depth!=7.04:bridge(previous,hoop(depth,radius),color)
        previous=hoop(depth,radius)
    part('canard_pivot_'+side)
    tube(s*.704,3.081,-2.67,.096,.264*s,steel,axis=0,n=12)
    part('move_fb_canard_'+side,(s*.968,3.081,-2.67))
    plate([(s*r,3.044,z) for r,z in [(.968,-3.26),(2.59,-2.03),(2.48,-1.58),(.968,-2.38)]],(0,.075,0),skin,9)
    wing='move_fb_flex_'+side
    def front(r):return max(-2.49,1.32*r-4.1)
    def rib(r):
        # The bevel, skin and trailing edge share the same vertices at each span cut.
        lead=front(r)
        return [(s*r,y,z) for z,y in [(lead,2.38),(lead,2.436),(lead+.088,2.50),
                   (3.60,2.50),(3.666,2.454),(3.666,2.366),(3.60,2.32),(lead+.102,2.32)]]
    for i,(l,r) in enumerate([(1,2.5),(2.5,4.2),(4.2,5.34)]):
        part(wing if not i else 'move_fb_'+('break_' if i==2 else 'midwing_')+side,parent=wing if i else '')
        stations=[l,r] if i else [l,1.22,r]
        for a,b in zip(stations,stations[1:]):
            rings=rib(a),rib(b)
            for k,colour in enumerate([edge,0xa7b7c8,skin,skin,edge,edge,0xb1bdc8,0x98a9ba]):
                j=(k+1)%8
                corners=[rings[0][k],rings[0][j],rings[1][j],rings[1][k]]
                face(corners if s>0 else corners[::-1],colour,delta_uv)
        if i==0:cap(rib(l),edge)
        if i==2:cap(rib(r),edge)
        for stage in [1,2]:
            part('move_fb_scar%d_%d_%s'%(i,stage,side),parent=wing)
            for j in range(stage*4):
                tube(s*((l+r)/2+.24*cos(j*2.7)),2.502,2.99+.22*sin(j*2.7),.056 if stage==1 else .098,.008,0x423e3e,1,7)
    part('move_fb_breakcap_'+side,parent=wing)
    cap(rib(4.2),dark)
    part('move_fb_tip_'+side,parent=wing)
    # A thin launch rail and two shoes meet the MICA casing, clear of the fins.
    box(5.383*s,2.41,3.30,.086,.146,1.13,edge)
    for z in [2.91,3.48]:box(s*5.4415,2.41,z,.031,.068,.136,steel)
    for a,b,tag in [(1.52,2.72,'flap'),(2.747,4.20,'ail'),(4.20,5.21,'ailbreak')]:
        pivot=2.747 if tag=='ailbreak' else a
        parent='move_fb_ail_'+side if tag=='ailbreak' else wing
        part('move_fb_'+tag+'_'+side,(s*pivot,2.41,3.715),parent)
        def vane(r):
            rear=4.42-r*.076
            return [(s*r,y,z) for z,y in [(3.692,2.372),(3.692,2.448),(3.753,2.485),
                                          (rear,2.435),(rear,2.385),(3.753,2.335)]]
        a0,b0=vane(a),vane(b)
        bridge(a0 if s>0 else b0,b0 if s>0 else a0,skin,delta_uv)
        if tag!='ailbreak':cap(a0,edge)
        if tag!='ail':cap(b0,edge)
    part('move_fb_ailbreakcap_'+side,parent='move_fb_ail_'+side)
    cap(vane(4.2),edge)
    part('pylons_'+side,parent=wing)
    # Face-to-face joints with the actual folded SCALP roof and Meteor tube.
    for r,y,z in [(2.16,1.862,.97),(3.5,1.949,1.87)]:
        w=.064
        plate([(s*r-w,yy,zz) for yy,zz in [(2.32,z-.86),(2.32,z+.83),(y,z+.67),(y,z-.51)]],(2*w,0,0),edge,2)
        if r==2.16:
            box(s*r,1.8526,.888,.133,.0188,.442,steel)
        else:
            box(s*r,1.937,1.82,.129,.024,1.10,steel)
    part('rails_'+side)
    idx=0 if s>0 else 24
    for a,b in zip(loops[5:9],loops[6:10]):
        u,v=a[idx],b[idx]
        plate([u+[0,-.106,0],v+[0,-.106,0],v,u],(.046*s,0,0),edge,2)
    # Formation lights.
    part('winglamp_'+side,parent='move_fb_tip_'+side)
    box(5.295*s,2.512,3.24,.083,.024,.295,0xb44142 if s<0 else 0x46b591)
    part('sill_'+side)
    for k in range(5,9):
        a,b=loops[k][idx],loops[k+1][idx]
        face([a,b,(b[0]*.78,2.9,b[2]),(a[0]*.78,2.9,a[2])],dark)
    for i in range(5):
        box(s*.4,3.11,-4.87+i*.137,.024,.045,.02,0xc3cfda)
part('probe')
beam((.387,2.836,-5.80),(.87,3.45,-6.26),.061,edge)
beam((.87,3.45,-6.26),(.87,3.45,-6.45),.051,steel)
tube(.87,3.45,-6.39,.072,.16,dark)
tube(.87,3.45,-6.43,.054,.04,steel)
tube(.87,3.45,-6.36,.075,.025,0xb7bdc2)
tube(.87,3.45,-6.456,.059,.042,edge)
# Cockpit glazing and separate side hinges.
hinge=(-.799,2.93,-4.2)
part('move_fb_canopy',hinge)
arches=[]
for z,h in [(-5.65,.21),(-5.37,.455),(-5,.707),(-4.67,.864),(-4.2,.945),(-3.72,.91),(-3.35,.839),(-3.04,.74),(-2.80,.66)]:
    w=np.interp(z,[st[0] for st in body],[st[2] for st in body])
    arches.append([(w*i,2.93+h*j,z) for i,j in
                   [(cos(i*pi/12),sin(i*pi/12)) for i in range(13)]])
# Fixed windscreen and rear quarter prevent the moving hood sweeping through
# the refuelling probe and the canards. Both edges share exact arc samples.
for i,arc in enumerate(arches):
    if i in (0,2,6,8):
        part('windscreen_frame')
        for a,b in zip(arc,arc[1:]):beam(a,b,.032,dark)
# As on the Su-33, map the canopy atlas once from sill to sill and nose to tail.
# Sample the continuous arch before the moving panel is trimmed at the seals.
def glazing(i,a,b):
    for j in range(len(a)-1):
        for row,col,point in [(i,j,a[j]),(i,j+1,a[j+1]),(i+1,j+1,b[j+1]),(i+1,j,b[j])]:
            ring=arches[row]
            u=.99-.98*col/(len(ring)-1)
            v=.01+.98*(ring[col][2]-arches[0][0][2])/(arches[-1][0][2]-arches[0][0][2])
            across=A(ring[min(col+1,len(ring)-1)])-ring[max(col-1,0)]
            along=A(arches[min(row+1,len(arches)-1)][col])-arches[max(row-1,0)][col]
            normal=np.cross(across,along)
            normal/=np.linalg.norm(normal)
            current[3].append((*point,u,v,*normal,white))

for i,(a,b) in enumerate(zip(arches,arches[1:])):
    moving=2<=i<6
    # Keep the moving panel just inside the two fixed arch seals.
    if i==2:a=[(x,y,z+.032) for x,y,z in a]
    if i==5:b=[(x,y,z-.032) for x,y,z in b]
    part('move_fb_canopy' if moving else 'windscreen_frame',hinge)
    for j in [0,-1]:
        if moving:
            # Keep the moving seal above the fixed rail throughout the arc.
            beam(A(a[j])+[0,.031,.004 if i==2 else 0],A(b[j])+[0,.031,-.004 if i==5 else 0],.024,dark)
        else:beam(a[j],b[j],.03,dark)
    if moving:part('glass',hinge,'move_fb_canopy',1)
    else:part('fixed_glass',mat=1)
    glazing(i,a,b)
part('windscreen_frame')
cap(arches[0],edge)
cap(arches[-1],edge)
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
box(0,3.068,-5.102,.968,.386,.21,black)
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
face([(-.17,3.505,-5.10),(.17,3.505,-5.10),(.17,3.36,-5.02),(-.17,3.36,-5.02)])
part('hud_frame')
for s in [-1,1]:
    beam((s*.17,3.34,-5.015),(s*.17,3.505,-5.10),.008,dark)
    for j in range(5):box(s*(.19+j*.032),3.314,-5.045,.019,.016,.026,steel)
part('move_fb_ready')
for s in [-1,1]:box(s*.078,3.438,-5.062,.081,.005,.006,0x74ffcb)
box(0,3.438,-5.062,.006,.034,.006,0x74ffcb)
for s in [0,-1,1]:
    x=s*1.32;z=.84 if s else -4.12;r=.357 if s else .257
    key='move_gear_'+str(s)
    part(key,(s*.87,1.94,z))
    beam((s*.87,1.94,z),(x,r,z),.075,edge)
    beam((s*.87,1.94,z+.41),(x,.74,z),.041,steel)
    beam((x,r,z),(x-(s*.15),r+.51,z),.082,steel)
    for i in range(4):tube(x-s*.45*(.46+i*.07)/(1.94-r),r+.46+i*.07,z,.092,.03,dark,1)
    beam((x,r+.18,z+.08),(x-s*.18,r+.41,z+.26),.029,dark)
    beam((x-s*.18,r+.41,z+.26),(x-s*.19,r+.68,z),.029,steel)
    for t in [-1,1]:
        # Doors use their own hinges. A deployed leg has room between them.
        bottom=1.927 if s==0 else 1.77
        center=s*1.135
        part('move_fb_door_%s_%s'%(s,t),(center+t*.335,bottom,z+.29))
        box(center+t*.17,bottom,z+.29,.33,.033,1.17,skin)
    part('move_fb_wheel_'+str(s),(x,r,z),key,3)
    for cx in ([x] if s else [-.124,.124]):
        width=.216 if s else .138
        # Rounded tyre shoulders, separate bright rim and inset holes.
        profile=[(-.50,.62),(-.49,.87),(-.36,.975),(-.22,1),(.22,1),(.36,.975),(.49,.87),(.50,.62)]
        rows=[ring(cx+width*u,r,z,r*v,r*v,24,0) for u,v in profile]
        for j,(a,b) in enumerate(zip(rows,rows[1:])):
            bridge(a,b,0x1d2126 if j in (2,4) else 0x26292f)
        for t in [-1,1]:
            for rad,dist,col in [(.65,.502,0x596068),(.582,.525,0xc0c6c7),(.476,.533,0x848d94),(.25,.554,0xc3c9c7),(.123,.591,steel)]:
                tube(cx+t*width*(dist-.026),r,z,r*rad,t*.026*width,col,0,20)
            for i in range(8):
                a=tau*i/8
                tube(cx+t*width*.528,r+r*.364*cos(a),z+r*.364*sin(a),r*.069,t*.009*width,0x292f33,0,7)
    if not s:tube(-.124,r,z,.064,.248,steel,0)
def smooth_shell(verts):
    # Average normals only where adjacent skin panels meet at a shallow angle.
    v=A(verts)
    _,idx=np.unique(np.round(v[:,:3],5),axis=0,return_inverse=True)
    idx=idx.ravel()
    total=np.zeros((idx.max()+1,3))
    np.add.at(total,idx,v[:,5:8])
    mean=total[idx]
    mean/=np.maximum(np.linalg.norm(mean,axis=1,keepdims=True),1e-8)
    keep=np.sum(mean*v[:,5:8],axis=1)>.91
    v[keep,5:8]=mean[keep]
    return v
for name in ['airframe','duct_l','duct_r']:
    parts[name][3]=smooth_shell(parts[name][3])
save('rafale_c')

# SCALP shares Storm's animation pivots and folded silhouette.
import subprocess
# Preserve the original StoreRenderer bones. The livery has its own fin flash.
with gzip.open(root/'aircraft/storm_shadow.mesh') as f:
    def unpack(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
    for _ in range(unpack('>i')[0]):
        name,parent=[f.read(unpack('>H')[0]).decode() for i in range(2)]
        x,y,z,mat,n=unpack('>3fii')
        parts[name]=[parent,(x,y,z),mat,list(np.frombuffer(f.read(n*36),'>f4').reshape(-1,9).copy())]
proj=root/'textures/bedrock/projectile'
font_path='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def stencil(draw,x,y,label,size):
    draw.text((x,y),label,font=ImageFont.truetype(font_path,size),anchor='lm',fill='#354759')
def flag(draw,x,y,w,h):
    for i,c in enumerate(['#204d90','#f7f8fa','#d34247']):
        draw.rectangle((x+w*i,y,x+w*(i+1)-1,y+h),c)
# Preserve the existing Storm UV detail. Set aside two mirrored strips in this atlas
# so the French artwork is on the skin itself and cannot flicker at distance.
im=Image.new('RGB',(512,512),'white')
base=Image.open(proj/'storm_shadow.png').convert('RGB').resize((256,256),Image.Resampling.NEAREST)
# Reduce the contrast of bright grey trim on fins, fairings and wing roots.
# Keep the intake, dark seals, nose ring and warning stencils unchanged.
pixels=np.array(base,dtype=np.int16)
gray=(np.ptp(pixels,axis=2)<24)&(pixels[:,:,0]>=85)
tone=pixels[:,:,0]
paint=np.minimum(tone,104)+np.maximum(tone-104,0)//3
pixels[gray]=paint[gray,None]+[0,8,13]
base=Image.fromarray(pixels.astype(np.uint8))
im.paste(base)
for bone in parts.values():
    for v in bone[3]:v[3:5]*=.5
vertices=parts['shell'][3]
for side in [-1,1]:
    # Sample a clean vertical slice of the existing body at the same model
    # height. Storm uses v=6-22.75*y, the lettering strip uses v=45-156*y.
    strip=Image.new('RGB',(504,88))
    d=ImageDraw.Draw(strip)
    for row in range(strip.height):
        y=(45-row-.5)/156
        rgb=base.getpixel((94,int(2*(6-22.75*y))))
        d.line((0,row,503,row),rgb)
        for u in [42,177,362,466]:
            d.point((u,row),tuple(c-13 for c in rgb))
            d.point((u+1,row),tuple(c+6 for c in rgb))
            if row%17==9:d.point((u+4,row),tuple(c-22 for c in rgb))
    flag(d,213,34,8,19)
    d.text((245,44),'SCALP EG',font=ImageFont.truetype(font_path,16),anchor='lm',fill='#e5edf1')
    d.rectangle((71,33,78,40),'#dfb758')
    d.rectangle((82,52,89,59),'#d0a64f')
    y0=278 if side<0 else 394
    im.paste(strip,(4,y0))
    for k in range(0,len(vertices),4):
        quad=vertices[k:k+4]
        if all(side*v[0]>.271 for v in quad):
            for v in quad:
                v[3]=(256-side*float(v[2])*166)/512
                v[4]=(y0+45-float(v[1])*156)/512
im.save(proj/'scalp_eg.png')
save('scalp_eg')

def store_skin(id,mica):
    im=Image.new('RGB',(512,512),'white')
    d=ImageDraw.Draw(im)
    d.rectangle((0,32,511,191),'#e1e6e9' if mica else '#c1cbd3')
    for u in [9,157,338,487]:
        d.line((u,32,u,191),'#798796',2)
        d.line((u+2,32,u+2,191),'#eff2f5')
        for y in range(39,191,16):d.rectangle((u+6,y,u+7,y+1),'#778490')
    # Circumferential bands printed on the cylinder, no second concentric skin.
    for u,width,col in [(220,3,'#58758b'),(433,6,'#a58264'),(443,2,'#536479')]:
        d.rectangle((u,32,u+width,191),fill=col)
    for i in range(7):
        d.rectangle((172+i*8,104,175+i*8,118),fill='#8995a0')
    for u in [111,274,476]:
        d.ellipse((u,70,u+9,79),outline='#8693a1',width=2)
    flag(d,29,79,10,18)
    stencil(d,67,87,'MICA IR' if mica else 'METEOR',18)
    d.rounded_rectangle((350,81,431,143),7,outline='#8494a2',width=2)
    for i in range(4):d.line((362,98+i*8,413-i*5,98+i*8),'#647786',3)
    d.rectangle((0,225,255,480),'#eef1f3')
    d.line([(6,472),(6,232),(244,232),(244,472)],'#8d9ba4',5)
    d.line((33,232,33,475),'#b2bcc3',3)
    for x in range(46,235,21):d.rectangle((x,246,x+4,250),'#7a8796')
    im.save(proj/(id+'.png'))

for id,mica in [('meteor',False),('mica_ir',True)]:
    store_skin(id,mica)
    part('body')
    length=1.54 if mica else 1.83
    paint=0xe0e4e6 if mica else 0xc3cdd5
    tip=[(0,.026),(.019,.053),(.053,.074),(.105,.081),(.15,.081)] if mica else [(0,.011),(.087,.045),(.219,.081),(.34,.101),(.46,.105)]
    loft(0,[(-length+t,0,r,r) for t,r in tip],0x202e3b if mica else 0xb9c0c6)
    z=-length+tip[-1][0]
    if mica:
        tube(0,0,-length-.002,.022,.004,0x537283)
        loft(0,[(z,0,.082,.082),(z+.044,0,.09,.09),(z+.131,0,.105,.105)],steel)
        z+=.131
    for end,color in [(z+.028,steel),(z+.067,paint),(z+.091,0xd3ad4e),(z+.101,dark)]:
        bridge(ring(0,0,z,.105,.105),ring(0,0,end,.105,.105),color);z=end
    # Map the markings directly to both sides, with no floating decal planes.
    end=length-.14
    for i in range(20):
        def row(j,t):
            angle=tau*(j+(10 if forward else 0))/20
            return [.105*cos(angle),.105*sin(angle),t]
        u=i if i<5 else i-10 if i<15 else i-20
        forward=5<=i<15
        a,b=(z,end) if forward else (end,z)
        top,bottom=(u,u+1) if forward else (u+1,u)
        v=lambda j:(112+(1 if forward else -1)*j*15.8)/512
        face([row(top,b),row(top,a),row(bottom,a),row(bottom,b)],white,(.999,v(top),.001,v(bottom)))

    # Tapered rear housing, bright metal rim and inset dark exhaust.
    bridge(ring(0,0,end,.105,.105),ring(0,0,length-.03,.091,.091),paint)
    bridge(ring(0,0,length-.03,.091,.091),ring(0,0,length,.09,.09),steel)
    bridge(ring(0,0,length,.09,.09),ring(0,0,length,.074,.074),0xaeb8be)
    bridge(ring(0,0,length,.074,.074),ring(0,0,length-.07,.059,.059),dark)
    cap(ring(0,0,length-.07,.059,.059),black)
    for i in range(4):
        a=i*pi/2+pi/4
        x=A([cos(a),sin(a),0]);y=A([-sin(a),cos(a),0])
        def fin(outline,thick,c,uv=None):
            plate([x*t-y*thick/2+[0,0,f] for t,f in outline],y*thick,c,uv)
        fin([(.097,length-.51),(.297 if mica else .335,length-.26),(.282 if mica else .318,length-.089),(.096,length-.107)],.019,paint,(.002,.443,.493,.935))
        fin([(.105,length-.45),(.122,length-.392),(.122,length-.15),(.105,length-.114)],.032,steel)
        if mica:
            fin([(.104,-.95),(.178,-.411),(.178,.65),(.104,.893)],.014,paint,(.002,.443,.493,.935))
        else:
            fin([(.104,.367),(.172,.556),(.158,.836),(.104,.916)],.018,paint)
    if not mica:
        for x in [-.101,.101]:
            duct=[ring(x,y,z,w,h,8) for z,y,w,h in [(-.61,-.08,.063,.071),(-.39,-.08,.087,.089),(.85,-.075,.068,.071),(1.29,-.044,.03,.033)]]
            for a,b in zip(duct,duct[1:]):bridge(a,b,paint)
            cap(duct[-1],paint)
            front=ring(x,-.08,-.668,.072,.077,8)
            for p in front:p[2]+=(p[1]+.08)*.47
            bridge(front,ring(x,-.08,-.61,.063,.071,8),paint)
            mouth=[(p-[x,-.08,0])*[.8,.8,1]+[x,-.08,0] for p in front]
            throat=ring(x,-.08,-.596,.052,.054,8)
            bridge(front,mouth,steel);bridge(mouth,throat,dark)
            cap(throat,black)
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
                c=int(q[0,8]);c=0x508dac if mat==1 else 0x6c7479 if id=='scalp_eg' else c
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
if '--models-only' in sys.argv:sys.exit(0)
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
