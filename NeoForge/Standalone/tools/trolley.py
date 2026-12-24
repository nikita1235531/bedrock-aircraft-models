"""Bake original pixel-art trolley meshes in the Flight Blocks format. Requires Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import math,struct,gzip,random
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
atlas=Image.new('RGB',(512,256));draw=ImageDraw.Draw(atlas)
random.seed(13)
for i,col in enumerate(['566449','42665f','69736b','526272','616c79','232830','c3c9c4','c78a24','11161c','983f32','3a424a','c4b580','364247','899397','dedfca','656953']):
 x=i%8*64;y=i//8*32
 rgb=bytes.fromhex(col)
 for yy in range(32):
  for xx in range(64):
   shade=random.choice([-5,-2,0,0,3,5])+(20 if yy<2 else -22 if yy>28 else 0)
   if i==5 and (xx+yy//3)%7<2:shade-=12
   if i==7 and ((xx+yy)//10)%2:shade-=135
   atlas.putpixel((x+xx,y+yy),tuple(max(0,min(255,a+shade)) for a in rgb))
 if i<5:
  for u in [3,59]:
   for v in [4,26]:
    draw.rectangle((x+u-1,y+v-1,x+u+2,y+v+2),'#283238')
    draw.rectangle((x+u,y+v,x+u+1,y+v+1),'#a8afa7')
  for _ in range(14):
   u=random.randrange(4,58);v=random.choice([2,3,28])
   draw.line((x+u,y+v,x+u+2,y+v),'#92978b')
def bake(index,row):
 name,length,spacing,paint,scale,height,label=row
 L,S,H=map(float,(length,spacing,height));paint=int(paint)
 heavy=name.startswith(('kh','agm','kab','storm','scalp'))
 W=.55 if heavy else .44
 x=index%8*64;y=64+index//8*32
 draw.rectangle((x,y,x+63,y+31),'#202930',outline='#939c99',width=2)
 draw.text((x+32,y+15),label,fill='#efeccd',anchor='mm',font=ImageFont.load_default())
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
d.line((1,9,4,20,29,20),'#28353a',3);d.line((1,8,4,19,29,19),'#778868',2)
for x in (9,22):d.rectangle((x,14,x+2,18),'#3b4841')
d.rectangle((6,12,27,14),'#a9b6b4');d.line((6,12,27,12),'#e3e5da');d.rectangle((7,18,10,19),'#efae27')
icon.save(assets/'textures/item/store_cart.png')
(assets/'models/item/store_cart.json').write_text('{"parent":"minecraft:item/generated","textures":{"layer0":"flightblocks:item/store_cart"}}\n')
with (root/'src/flightblocks/CartFit.java').open('w') as f:
 f.write('package flightblocks;\n\n// Generated alongside the frame meshes by tools/trolley.py.\nrecord CartFit(float length,float scale,float height){\n    static CartFit of(Weapon w){\n        if(w==null)return new CartFit(2.12f,.55f,.79f);\n        return switch(w){\n')
 for name,L,S,p,k,H,label in rows[1:]:
  enum={'storm_shadow':'STORM','scalp_eg':'SCALP','mica_ir':'MICA'}.get(name,name.upper())
  f.write(f'            case {enum} -> new CartFit({L}f,{k}f,{H}f);\n')
 f.write('        };\n    }\n}\n')
