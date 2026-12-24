"""Bake the Flight Blocks Kh-69 mesh, stencil atlas and inventory silhouettes."""
from pathlib import Path
import math, struct, gzip
from PIL import Image, ImageDraw
from store_pixels import GLYPHS, label

root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks'
colors=['#c3d0d5','#9fb3bb','#8297a2','#445565','#243441','#e0e9e9','#305683','#a54c43']
atlas=Image.new('RGB',(128,128),colors[0])
d=ImageDraw.Draw(atlas)
for i,c in enumerate(colors):
    d.rectangle((i*16,64,i*16+15,79),c)
for y in (0,20):
    d.rectangle((0,y,111,y+15),colors[0])
    for j,c in [(0,5),(13,1),(14,1),(15,2)]:
        d.line((0,y+j,111,y+j),colors[c])
    for x in (4,7,27,66,95,108):
        d.line((x,y,x,y+15),colors[2])
        d.line((x+1,y+1,x+1,y+12),colors[5])
        for j in (2,12):d.point((x-1,y+j),colors[3])
    for x in range(78,90,2):d.line((x,y+8,x,y+10),colors[2])
    d.rectangle((99,y+5,104,y+8),colors[1])
    d.rectangle((100,y+6,103,y+7),colors[3])
GLYPHS['6']='74757'
label(d,38,5,'Х-69',colors[6])
d.polygon([(57,5),(62,5),(62,10)],colors[6])
d.line((58,7,59,9),colors[6])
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

part('shell')
solid(section(-1.62,.19,.18),section(2,.19,.18),[0,2,1,8,9,8])
for front,back in [((-2.22,.025,.02),(-1.96,.14,.12)),((-1.96,.14,.12),(-1.62,.19,.18))]:
    solid(section(*front),section(*back),[1,0,1,0,5,0])
box(0,0,2.045,.35,.33,.09,2)
box(0,0,2.1,.28,.26,.04,3)
box(0,0,2.125,.21,.19,.02,4)
box(0,-.196,.95,.25,.04,1.51,2)
box(0,-.215,.31,.2,.04,.22,4)
box(0,.201,-.21,.35,.043,.47,1)
for side in (-1,1):
    box(side*.106,.224,-.22,.053,.024,.1,3)
for side in (-1,1):
    part('move_panel_'+str(-side),(side*.106,.21,-.19))
    box(side*.106,.21,.50,.153,.045,1.39,0)
    box(side*.106,.21,1.21,.154,.046,.045,2)
    box(side*.106,.234,1.10,.09,.005,.028,6)
for s,name in [(1,'upper'),(-1,'lower')]:
    part('move_tail_'+name)
    for k in (-1,1):
        angle=-k*math.pi/4
        box(s*k*.255,s*.255,1.83,.038,.39,.255,0,angle,s*.53)
        box(s*k*.39,s*.39,1.932,.04,.023,.255,2,angle,s*.53)

with gzip.GzipFile(root/'aircraft/kh69.mesh','wb',mtime=0) as f:
    f.write(struct.pack('>i',len(parts)))
    for name,(pivot,vs) in parts.items():
        f.write(struct.pack('>H',len(name))+name.encode()+struct.pack('>Hfffii',0,*pivot,0,len(vs)))
        for v in vs:f.write(struct.pack('>9f',*v))

icon=Image.new('RGBA',(158,48))
p=ImageDraw.Draw(icon)
for sign in (-1,1):
    p.polygon([(130,24),(145,24+sign*18),(154,24+sign*18),(148,24)],colors[2])
p.polygon([(0,23),(15,16),(151,16),(157,19),(157,29),(151,32),(15,32),(0,25)],colors[1])
icon.paste(atlas.crop((0,0,112,16)).resize((135,16),Image.Resampling.NEAREST),(16,16))
p.rectangle((73,14,123,15),colors[0])
p.rectangle((153,19,157,29),colors[3])
hud=Image.new('RGBA',(300,64))
hud.paste(icon,(28,8))
hud.save(root/'textures/overlay/kh69.png')
item=Image.new('RGBA',(64,64))
item.paste(icon.resize((62,20),Image.Resampling.NEAREST),(1,22))
item.rotate(28).save(root/'textures/item/kh69.png')
