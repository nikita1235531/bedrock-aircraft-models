"""Bake original pixel-art trolley meshes in the Flight Blocks format. Requires Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
import math,struct,gzip
root=Path(__file__).resolve().parents[1]
assets=root/'resources/assets/flightblocks'
dest=assets/'trolley'
dest.mkdir(exist_ok=True)
# Item, frame length, support spacing, skin, game display scale, height, plate
rows="""empty 2.12 1.04 0 .55 .79 FB-13
r60 1.80 .79 0 .75 .77 R-60
r73 2.00 .90 0 .71 .80 R-73
r27 2.36 1.12 0 .68 .83 R-27
r27et 2.37 1.04 1 .68 .83 R-27ET
r27er 2.39 1.16 0 .68 .83 R-27ER
r77 2.22 1.02 0 .67 .79 R-77
r771 2.28 1.09 1 .68 .80 R-77-1
aim9 2.06 .96 2 .68 .72 AIM-9
aim9x 2.09 1.04 3 .68 .72 AIM-9X
aim120c 2.36 1.18 2 .63 .73 AIM-120C
aim120d 2.40 1.22 3 .64 .73 AIM-120D
raven 2.21 1.00 3 .62 .73 RAVEN
mica_ir 2.11 .97 4 .66 .75 MICA-IR
mica_em 2.16 1.05 4 .66 .75 MICA-EM
meteor 2.42 1.23 4 .64 .76 METEOR
kh25 2.32 1.15 0 .53 .81 KH-25
kh29 2.46 1.18 0 .56 .83 KH-29
kh31 2.52 1.30 1 .58 .84 KH-31
kh59m 2.58 1.36 0 .59 .85 KH-59M
agm65 2.38 1.14 2 .54 .82 AGM-65
kab500 2.13 .88 1 .67 .83 KAB-500
storm_shadow 2.72 1.52 3 .50 .85 STORM
scalp_eg 2.68 1.44 4 .49 .85 SCALP"""
rows=[x.split() for x in rows.splitlines()]
atlas=Image.new('RGB',(512,256))
# Match Flight Blocks store skins: flat enamel, stepped panel edges and pixel stencils.
from store_pixels import PAINT, GLYPHS, shade
from PIL import ImageColor
palette=['546275','496776','788693','515d70','626f87',PAINT['r73'][1],
         PAINT['aim120c'][2],PAINT['aim120c'][4],'141a23',PAINT['r27'][4],
         PAINT['r27'][2],'c4b580','303e4c','899397','dedfca','656953']
def tile(i):
 return Image.new('RGB',(64,32),'#'+palette[i])
def paste(i,im):
 atlas.paste(im,(i%8*64,i//8*32))
for i in range(16):
 im=tile(i)
 d=ImageDraw.Draw(im)
 c=ImageColor.getrgb('#'+palette[i])
 def band(y1,y2,level):
  d.rectangle((0,y1,63,y2),shade(c,level))
 band(0,2,32);band(3,6,13);band(24,28,-15);band(29,31,-33)
 if i<5:
  # C-channel, pressed panel seams and riveted end plates.
  band(8,9,-30);band(10,11,-12);band(21,22,20)
  for a in (0,52):
   d.rectangle((a,2,a+11,28),shade(c,-25))
   d.rectangle((a+1,3,a+10,26),shade(c,9))
   for v in (6,20):
    d.rectangle((a+4,v,a+7,v+4),'#293343')
    d.rectangle((a+4,v,a+6,v+2),'#bdc9d0')
  for x in (18,45):
   d.line((x,3,x,28),shade(c,-32));d.line((x+1,3,x+1,27),shade(c,16))
  d.rectangle((13,5,16,25),'#a14641' if i<2 else '#d7ac4c')
  d.rectangle((48,5,50,25),'#c3cfd2')
 elif i==5:
  for a in range(0,64,16):
   d.rectangle((a,0,a+2,31),'#11161b')
   for y in (5,22):d.rectangle((a+3,y,a+12,y+3),'#343944')
 elif i==7:
  for a in range(-32,80,24):
   d.polygon([(a,31),(a+12,31),(a+32,0),(a+20,0)],'#202932')
  d.line((0,0,63,0),'#edcd7b')
 elif i==9:
  band(4,8,53);band(19,22,-27)
 elif i in (6,10,12):
  band(12,14,9);band(26,27,6)
  for x in (5,57):
   d.line((x,0,x,31),shade(c,-24),2)
 paste(i,im)

glyphs={**GLYPHS,'D':'65556','1':'26227','2':'71747','3':'71717','4':'55711','6':'74757',
        '7':'71111','8':'75757','B':'65656','F':'74644','G':'74557','K':'55655',
        'H':'55755','X':'55255','V':'55552','N':'57775','S':'74717','L':'44447',
        'P':'75744','R':'75655','M':'57555'}
def plate(index,text):
 im=Image.new('RGB',(64,32),'#192330')
 d=ImageDraw.Draw(im)
 d.rectangle((0,0,63,31),outline='#8394a2',width=2)
 d.rectangle((3,3,60,5),'#bd9044')
 x=(64-(len(text)*4-1)*2)//2
 for ch in text:
  for y,bits in enumerate(glyphs[ch]):
   for j in range(3):
    if int(bits)&(4>>j):d.rectangle((x+j*2,9+3*y,x+j*2+1,11+3*y),'#e1e6e9')
  x+=8
 for x in (4,56):d.rectangle((x,26,x+3,27),'#afbfc9')
 paste(index+16,im)
def bake(index,row):
 name,length,spacing,paint,scale,height,label=row
 L,S,H=map(float,(length,spacing,height));paint=int(paint)
 heavy=name.startswith(('kh','agm','kab','storm','scalp'))
 W=.55 if heavy else .44
 plate(index,label)
 parts={}
 def box(tex,x,y,z,w,h,d,angle=0,axis=0):
  def point(a,b,c):
   u=[a,b,c];j=(axis+1)%3;k=(axis+2)%3
   u[j],u[k]=u[j]*math.cos(angle)-u[k]*math.sin(angle),u[k]*math.cos(angle)+u[j]*math.sin(angle)
   return u
  for m in range(3):
   for side in [-1,1]:
    j=(m+1)%3;k=(m+2)%3
    if m==0:j,k=2,1
    if m==2 and side<0 or m==0 and side>0:flip=-1
    else:flip=1
    for a,b in [(-1,-1),(1,-1),(1,1),(-1,1)]:
     v=[0]*3;v[m]=side;v[j]=a*flip;v[k]=b
     n=[0]*3;n[m]=side
     q=point(v[0]*w/2,v[1]*h/2,v[2]*d/2)
     u=(tex%8*64+32+31.5*a)/512;t=(tex//8*32+16-15.5*b)/256
     vertices.append((x+q[0],y+q[1],z+q[2],u,t,*point(*n),16777215))
 vertices=[];parts['frame']=((0,0,0),vertices)
 for side in [-1,1]:
  box(paint,side*W,.392,0,.105,.145,L)
  box(10,side*W,.315,0,.121,.03,L)
  box(16+index,side*(W+.057),.395,0,.014,.134,.44)
  box(7,side*W,.393,side*(L/2-.11),.116,.15,.17)
  box(paint,0,.39,side*(L/2-.06),W*2,.14,.12)
  box(9,side*(W-.09),.408,-L/2,.102,.061,.026)
  box(10,0,.24,side*(L/2-.31),2*W+.29,.073,.084)
  box(paint,0,.498,side*S/2,2*W+.07,.085,.19)
  for e in [-1,1]:
   box(10,e*W,.285,side*(L/2-.31),.145,.15,.175)
   box(6,e*(W+.078),.3,side*(L/2-.31),.035,.054,.06)
   r=.155 if heavy else .103
   box(paint,e*r,.53+(H-.65)*.5,side*S/2,.081,H-.55,.128,-e*.36,2)
   box(8,e*r,H-.084,side*S/2,.079,.12,.14,-e*.62,2)
   box(6,e*.31,.55,side*S/2,.06,.025,.067)
  box(10,side*.33,.79,-L/2-.115,.052,.91,.054,-.30)
  box(6,side*.33,.47,-L/2,.075,.17,.09)
  box(8,side*.28,1.22,-L/2-.247,.26,.069,.069)
  if heavy:box(12,side*.28,.445,0,.095,.055,L-.16)
 box(10,0,1.22,-L/2-.247,.84,.048,.048)
 box(7,0,1.22,-L/2-.247,.19,.052,.052)
 box(10,0,.79,-L/2-.115,.65,.036,.036)
 box(12,0,.334,0,.12,.095,L)
 box(9,W-.14,.51,L/2-.12,.12,.10,.12)
 for s in [-1,1]:
  for e in [-1,1]:
   x=s*(W+.136);z=e*(L/2-.31)
   vertices=[];parts[f'wheel_{s}_{e}']=((x,.23,z),vertices)
   for i in range(12):
    a=i*math.pi/6
    box(5,x,.23+.192*math.cos(a),z+.192*math.sin(a),.157,.072,.107,a)
   for i in range(4):box(8,x,.23,z,.145,.316,.135,i*math.pi/4)
   box(paint,x+s*.079,.23,z,.022,.199,.199)
   box(6,x+s*.102,.23,z,.041,.095,.095)
   for a in [-1,1]:
    for b in [-1,1]:box(10,x+s*.094,.23+a*.07,z+b*.07,.022,.025,.025)
 data=bytearray()
 def add(fmt,*args):data.extend(struct.pack('>'+fmt,*args))
 add('i',len(parts))
 for bone,(pivot,vs) in parts.items():
  add('H',len(bone));data.extend(bone.encode());add('H',0);add('fffii',*pivot,0,len(vs))
  for vertex in vs:add('9f',*vertex)
 (dest/(name+'.mesh')).write_bytes(gzip.compress(bytes(data),mtime=0))
for i,r in enumerate(rows):bake(i,r)
atlas.save(assets/'textures/trolley.png')
icon=Image.new('RGBA',(32,32));d=ImageDraw.Draw(icon)
for x in (6,23):
 d.rectangle((x-3,21,x+3,26),'#13191e');d.rectangle((x-1,22,x+1,24),'#949f9b')
d.line((1,9,4,20,29,20),'#202932',3);d.line((1,8,4,19,29,19),'#65778b',2)
for x in (9,22):d.rectangle((x,14,x+2,18),'#465159')
d.rectangle((6,12,27,14),'#a9b6b4');d.line((6,12,27,12),'#e3e5da');d.rectangle((7,18,10,19),'#d7ac4c')
icon.save(assets/'textures/item/store_cart.png')
(assets/'models/item/store_cart.json').write_text('{"parent":"minecraft:item/generated","textures":{"layer0":"flightblocks:item/store_cart"}}\n')
with (root/'src/flightblocks/CartFit.java').open('w') as f:
 f.write('package flightblocks;\n\n// Generated alongside the frame meshes by tools/trolley.py.\nrecord CartFit(float length,float scale,float height){\n    static CartFit of(Weapon w){\n        if(w==null)return new CartFit(2.12f,.55f,.79f);\n        return switch(w){\n')
 for name,L,S,p,k,H,label in rows[1:]:
  enum={'storm_shadow':'STORM','scalp_eg':'SCALP','mica_ir':'MICA'}.get(name,name.upper())
  f.write(f'            case {enum} -> new CartFit({L}f,{k}f,{H}f);\n')
 f.write('        };\n    }\n}\n')
