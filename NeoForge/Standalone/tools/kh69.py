"""Bake the Flight Blocks Kh-69 mesh, stencil atlas and inventory silhouettes."""
from pathlib import Path
import math, struct, gzip
from PIL import Image, ImageDraw
from store_pixels import GLYPHS, label

root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks'
colors=['#c2d2d1','#b2c4c6','#9aafb1','#53646b','#26343a','#cbdbda','#305683','#bbcaca']
atlas=Image.new('RGB',(128,128),colors[0])
d=ImageDraw.Draw(atlas)
for i,c in enumerate(colors):
    d.rectangle((i*16,64,i*16+15,79),c)
# Unbroken satin paint. Only the side faces carry the exhibition stencil.
GLYPHS['6']='74757'
label(d,44,5,'Х-69',colors[6])
d.polygon([(62,5),(67,5),(67,10)],colors[6])
d.line((63,7,64,9),colors[6])
atlas.save(root/'textures/bedrock/projectile/kh69.png')

parts={}
def part(name,pivot=(0,0,0)):
    global vertices
    vertices=[]
    parts[name]=(pivot,vertices)

def face(points,c):
    a,b,e=points[:3]
    x,y,z=[j-i for i,j in zip(a,b)]
    u,v,w=[j-i for i,j in zip(a,e)]
    normal=(y*w-z*v,z*u-x*w,x*v-y*u)
    length=math.hypot(*normal)
    for i,p in enumerate(points):
        if c<8: tx,ty=c*16+8,72
        else:
            tx=.25+111.5*(p[2]+1.62)/3.62
            if c==8 and p[0]>0:tx=112-tx
            ty=.25+15.5*(.5-p[1]/.36) if c==8 else 20.25+15.5*(.5-p[0]/.38)
        vertices.append((*p,tx/128,ty/128,*(t/length for t in normal),0xffffff))

def section(z,r,h):
    return [(-r,-h,z),(r,-h,z),(r,h,z),(-r,h,z)]

def solid(a,b,paint):
    face(a[::-1],paint[0])
    face(b,paint[1])
    for i,c in enumerate(paint[2:]):
        j=(i+1)%4
        face([a[i],a[j],b[j],b[i]],c)

def box(x,y,z,w,h,l,c,roll=0,sweep=0):
    def end(t):
        return [(x+u*math.cos(roll)-v*math.sin(roll),y+u*math.sin(roll)+v*math.cos(roll),z+t+v*sweep) for u,v,_ in section(0,w/2,h/2)]
    solid(end(-l/2),end(l/2),[c]*6)

def ring(z,r,h,b):
    return [(x,y,z) for x,y in [(-r+b,-h),(r-b,-h),(r,-h+b),(r,h-b),
                               (r-b,h),(-r+b,h),(-r,h-b),(-r,-h+b)]]

def join(a,b,paint):
    for i,c in enumerate(paint):
        j=(i+1)%8
        face([a[i],a[j],b[j],b[i]],c)

def cap(points,c):
    for i in range(1,7,2):
        face([points[0],*points[i:i+3]],c)

part('shell')
# Narrow corner facets carry the highlights into the broad, wedge-shaped nose.
sections=[ring(*args) for args in [
    (-2.22,.018,.012,.005),(-2.10,.109,.066,.028),
    (-1.91,.176,.143,.044),(-1.74,.19,.174,.035),
    (-1.62,.19,.18,.029),(2,.19,.18,.029)]]
cap(sections[0][::-1],0)
for i,(a,b) in enumerate(zip(sections,sections[1:])):
    side=8 if i==4 else 0
    join(a,b,[1,7,side,5,0,5,side,7])
aft=ring(2.07,.162,.151,.034)
join(sections[-1],aft,[7]*8)
lip=ring(2.10,.13,.124,.05)
inner=ring(2.10,.104,.099,.042)
well=ring(2.025,.092,.088,.038)
join(aft,lip,[2]*8)
join(lip,inner,[3]*8)
join(inner,well,[4]*8)
cap(well,4)
box(0,-.196,.95,.25,.04,1.51,7)
box(0,-.215,.31,.2,.04,.22,3)
box(0,.19,-.21,.31,.025,.42,7)
for side in (-1,1):
    part('move_panel_'+str(-side),(side*.094,.213,-.19))
    root_x=side*.094
    solid([(x+root_x,y+.213,-.29) for x,y,_ in section(0,.086,.016)],
          [(x+root_x,y+.213,1.18+side*x*.65) for x,y,_ in section(0,.066,.012)],
          [0,7,1,7,0,7])
    box(root_x,.231,-.19,.062,.009,.071,7)

for s,name in [(1,'upper'),(-1,'lower')]:
    part('move_tail_'+name)
    for k in (-1,1):
        # Taper each swept fin towards a clipped tip.
        def edge(end):
            points=[]
            for dx,r in [(-.014,.197),(.014,.197),(.009,.553),(-.009,.553)]:
                x=(dx+s*k*r)/math.sqrt(2)
                y=(-k*dx+s*r)/math.sqrt(2)
                z=(1.58 if r<.2 else 1.905) if not end else (2.01 if r<.2 else 2.062)
                points.append((x,y,z))
            return points if s>0 else points[::-1]
        solid(edge(False),edge(True),[5,7,1,0,7,0])

with gzip.GzipFile(root/'aircraft/kh69.mesh','wb',mtime=0) as f:
    f.write(struct.pack('>i',len(parts)))
    for name,(pivot,vs) in parts.items():
        f.write(struct.pack('>H',len(name))+name.encode()+struct.pack('>Hfffii',0,*pivot,0,len(vs)))
        for v in vs:f.write(struct.pack('>9f',*v))

icon=Image.new('RGBA',(158,48))
p=ImageDraw.Draw(icon)
for sign in (-1,1):
    p.polygon([(130,24),(149,24+sign*18),(154,24+sign*18),(148,24)],colors[2])
p.polygon([(0,23),(8,18),(15,16),(151,16),(157,19),(157,29),(151,32),(15,32),(8,30),(0,25)],colors[1])
icon.paste(atlas.crop((0,0,112,16)).resize((135,16),Image.Resampling.NEAREST),(16,16))
p.rectangle((73,14,123,15),colors[7])
p.rectangle((153,19,157,29),colors[3])
hud=Image.new('RGBA',(300,64))
hud.paste(icon,(28,8))
hud.save(root/'textures/overlay/kh69.png')
item=Image.new('RGBA',(64,64))
item.paste(icon.resize((62,20),Image.Resampling.NEAREST),(1,22))
item.rotate(28).save(root/'textures/item/kh69.png')
