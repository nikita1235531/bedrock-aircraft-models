"""Generate original fleet models, editable Blockbench sources and a pixel atlas."""
import base64, json, math, random, uuid
from pathlib import Path
from PIL import Image, ImageDraw

A=Path('resources/assets/flightblocks')
D=A/'models/item'
OUT=Path('models/blockbench')
palette='172023 303637 424c4c 697270 142632 304e5b 6c929d d4e6cc 253226 374536 4b593d 69734e 76765a 878979 473f32 232721 9f4428 e2a642 b9b691 494132 51563e 373d2e 575b4b 30392a 374640 556458 76816e 9a9c88 27343a 465556 627475 939e9b'.split()
rng=random.Random(44)
atlas=Image.new('RGB',(512,256))
def shade(i,k):
 return tuple(max(0,min(255,int(c*k))) for c in bytes.fromhex(palette[i]))
for row in range(8):
 for col in range(16):
  i=(row%2)*16+col
  x,y=col*32,row*32
  d=ImageDraw.Draw(atlas)
  typ=row//2
  for v in range(32):
   for u in range(32):
    k=1.07-.14*v/32+.04*math.sin(u//4+v//3)+rng.uniform(-.022,.022)
    if i in (4,5,6): k+=.28*(1-v/32)+.37*(u+v in range(23,27))
    if typ==2 and math.sin(u//3*.85+v//4*.5)+math.cos(v//3*1.52-u//4*.35)>.72:k*=.75
    atlas.putpixel((x+u,y+v),shade(i,k))
  if typ:
   d.rectangle((x,y,x+31,y+31),outline=shade(i,.55))
   d.line([(x+1,y+30),(x+1,y+1),(x+30,y+1)],fill=shade(i,1.26))
   for a in (3,28):
    for b in (3,28):
     d.rectangle((x+a,y+b,x+a+1,y+b+1),fill=shade(i,.54))
     d.point((x+a,y+b),fill=shade(i,1.55))
  if typ in (1,2):
   # Recessed lower edge, two small hinge plates and a catch.
   d.line((x+2,y+29,x+29,y+29),fill=shade(i,.78))
   for j in (7,21):
    d.rectangle((x+2,y+j,x+5,y+j+2),fill=shade(i,.59))
    d.line((x+2,y+j,x+5,y+j),fill=shade(i,1.42))
   d.rectangle((x+24,y+14,x+28,y+17),fill=shade(i,.63))
   d.line((x+25,y+15,x+27,y+15),fill=shade(i,1.49))
  if typ==3:
   for v in range(6,28,4):
    d.rectangle((x+4,y+v,x+27,y+v+2),fill=shade(i,.35))
    d.line((x+4,y+v,x+27,y+v),fill=shade(i,1.22))
    d.line((x+5,y+v+2,x+26,y+v+2),fill=shade(i,.62))
texture=A/'textures/item/fleet.png'
atlas=atlas.convert('RGBA')
d=ImageDraw.Draw(atlas)
# Reserved tile for the transparent panes, with a two-pixel gutter.
for j in range(32):
 d.line((128,192+j,159,192+j),fill=(65,112,123,72-j))
for x,y,n in ((132,205,2),(140,201,2),(151,217,2)):
 for j in range(n):
  d.rectangle((x+3*j,y-3*j,x+3*j+2,y-3*j+2),fill=(229,250,242,175-23*j))
d.rectangle((160,192,191,223),fill=(59,98,109,18))
atlas.save(texture)
glass=[]
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'flightblocks/fleet/'+str(s)))
E=[]
def box(x,y,z,w,h,d,c,rot=0,axis='x',t=0):
 u,v=(c%16)*32,(c//16+2*t)*32
 faces={}
 for side in ['up','down','north','south','east','west']:
  uv=[round(a/b,5) for a,b in zip((u+.3,v+.3,u+31.7,v+31.7),(32,16,32,16))]
  faces[side]=dict(uv=uv,texture='#paint')
 q=lambda *p:[round(i,4) for i in p]
 a={'from':q(x-w/2,y-h/2,z-d/2),'to':q(x+w/2,y+h/2,z+d/2),'faces':faces}
 if rot:a['rotation']=dict(origin=q(x,y,z),axis=axis,angle=rot)
 E.append(a)
def export(name,e,inventory=False):
 obj=dict(parent='minecraft:block/block',textures=dict(paint='flightblocks:item/fleet',particle='#paint'),elements=e,
 display=dict(gui=dict(rotation=[23,-38,0],translation=[0,1,0],scale=[.52 if name=='helicopter' else .64]*3),ground=dict(scale=[.32]*3),firstperson_righthand=dict(rotation=[10,145,0],scale=[.32]*3),thirdperson_righthand=dict(scale=[.28]*3)))
 if name.endswith('_glass') or (inventory and glass):obj['render_type']='minecraft:translucent'
 (D/(name+'.json')).write_text(json.dumps(obj,separators=(',',':')).replace('},{"from"', '},\n{"from"')+'\n')
def vehicle(name,parts=[]):
 elements=[];groups=[];nodes=[];full=[]
 if parts:export(name+'_hull',E)
 if glass:export(name+'_glass',glass)
 for group,boxes,pivot in [('body',E,[8,4,8]),*([('glazing',glass,[8,8,8])] if glass else []),*parts]:
  indices=[]
  for a in boxes:
   b=json.loads(json.dumps(a))
   for key in ['from','to']:
    b[key]=[round(v+r-8,4) for v,r in zip(a[key],pivot)] if group!='body' else a[key]
    assert all(-16<=v<=32 for v in b[key]),b[key]
   if 'rotation' in a and group!='body':b['rotation']['origin']=[round(v+r-8,4) for v,r in zip(a['rotation']['origin'],pivot)]
   full.append(b)
   r=b.get('rotation',{});ang=[0]*3
   if r:ang['xyz'.index(r['axis'])]=r['angle']
   cube=dict(name=group+'_'+str(len(elements)),type='cube',uuid=uid(name+str(len(elements))),origin=r.get('origin',pivot),rotation=ang,box_uv=False,faces={k:dict(texture=0,uv=[round(x*s,3) for x,s in zip(f['uv'],[32,16,32,16])]) for k,f in b['faces'].items()})
   cube.update({k:b[k] for k in ['from','to']})
   elements.append(cube);indices.append(cube['uuid'])
  groups.append(dict(name=group,uuid=uid(name+group),origin=pivot,rotation=[0,0,0]))
  nodes.append(dict(uuid=uid(name+group),children=indices))
 tex=dict(name='fleet.png',uuid=uid('atlas'),source='data:image/png;base64,'+base64.b64encode(texture.read_bytes()).decode(),width=512,height=256,uv_width=512,uv_height=256,id='0')
 bb=dict(meta=dict(format_version='5.0',model_format='free',box_uv=False),name=name,resolution=dict(width=512,height=256),elements=elements,groups=groups,outliner=nodes,textures=[tex],animations=[])
 (OUT/(name+'.bbmodel')).write_text(json.dumps(bb,separators=(',',':')).replace('},{"name"', '},\n{"name"')+'\n')
 export(name,full,True)
 print(name,len(full),len(glass))
 glass.clear()
 E.clear()
def part(name):
 export(name,E);result=E.copy();E.clear();return result
def wheel(x,y,z,r,w,s,c,detail=True):
 # Octagonal tyre and recessed hub
 for i,a in enumerate((0,45,-45,90)):box(x,y,z,w+i*.009,(.83 if a==90 else 2)*r,(2 if a==90 else .83)*r,0,0 if a==90 else a)
 box(x+s*w*.505,y,z,.1,1.29*r,1.29*r,1,45)
 box(x+s*(w*.5+.055),y,z,.1,1.14*r,1.14*r,c,t=1)
 box(x+s*(w*.5+.12),y,z,.14,.64*r,.64*r,2,45)
 if detail:
  for a in (0,45):box(x+s*(w*.5+.21),y,z,.1,.4*r,.25*r,3,a)
def pane(x,y,z,w,h,d,angle=0):
 box(x,y,z,w,h,d,4,angle,t=3)
 outer='south' if angle else 'east' if x>8 else 'west'
 for side,face in E[-1]['faces'].items():
  if side!=outer:face['uv']=[5.015625,12.03125,5.984375,13.96875]
 glass.append(E.pop())

def cabin(c,heli=False):
 # Windshield raked back by one Minecraft rotation step.
 w,back,front,base,height=(3.05,5.93,16.58,5.62,2.38) if heli else (3.19,13.23,16.01,5.48,1.58)
 top=base+height
 mid=base+height/2
 rake=height*math.tan(math.pi/8)
 nose=front+rake/2
 end=front-rake/2
 n=2 if heli else 3
 frame=30 if heli else 3
 box(8,mid,back,w*2,.04+height,.23,c,t=2)
 box(8,top+.085,(back+end)/2,w*2+.26,.235,end-back+.5,c+1,t=2)
 box(8,base-.12,(back+nose)/2,w*2+.08,.28,nose-back+.2,c,t=1)
 for z,y in ((nose,base),(end,top)):
  box(8,y,z,2*w+.2,.135,.21,frame)
 for i in range(n+1):
  x=8-w+i*2*w/n
  box(x,mid,front,.17,height*1.1,.19,frame,-22.5)
  if i<n:pane(x+w/n,mid,front,2*w/n-.15,height*1.082,.054,-22.5)
 # Trim and window dividers. Lower front corners follow the sloping pillars.
 for s in (-1,1):
  x=8+s*w
  marks=[back,8.05,10.18,12.34,end] if heli else [back,end]
  for y in (base,top):
   box(x,y,(back+end)/2,.155,.14,end-back+.12,frame)
  for z in marks[:-1]:box(x,mid,z,.19,height,.145,frame)
  for a,b in zip(marks,marks[1:]):
   pane(x,mid,(a+b)/2,.052,height-.104,b-a-.124)
  for i in range(6):
   t=(i+.5)/6
   box(x,top-height*t,end+rake*t/2,.143,height/6,rake*t+.075,c)
  # Upholstered seats, headrests, console and instrument lamps.
  ix=8+s*w*.49
  z=front-(3.14 if heli else 2.03)
  box(ix,base+.29,z,1.39,1.54 if heli else 1.08,.32,1,-22.5,t=1)
  box(ix,base+(.99 if heli else .79),z-.27,1.09,.49,.43,2,t=1)
  box(ix,base+.065,z+.53,1.37,.17,1.19,0)
  box(ix,base+.28,nose-.68,1.75,.48,.68,0,t=1)
  for i in (-1,0,1):
   box(ix+i*.41,base+.53,nose-.81,.29,.07,.18,17 if i==1 else 6)
  box(ix,base+.4,nose-1.11,.12,.87,.13,2,-22.5)
  box(ix,base+.76,nose-1.27,.64,.12,.14,0)
  if heli:
   for zz in (7.07,9.21,11.31):
    box(8+s*1.95,base+.13,zz,.52,.65,1.71,1,t=1)
   box(x,top+.24,13.65,.21,.21,2.71,28)
   box(x,base-.43,14.61,.26,.23,.76,3)
   box(x,base-.41,13.59,.23,.24,.31,17)
   for zz in (6.62,10.77):
    box(x,base-.71,zz,.29,.82,1.61,25,t=3)
  else:
   box(8+s*3.94,5.46,13.93,1.41,.84,3.8,c,t=2)
   box(8+s*4.11,5.96,14.04,1.18,.19,2.99,c+1,t=3)
   box(8+s*4.1,5.42,15.92,.88,.61,.21,0,t=1)
   box(8+s*4.1,5.41,16.05,.44,.44,.12,7,45,'z')
   box(8+s*4.61,5.44,15.91,.24,.27,.15,17,45,'z')
   box(x+s*.63,top-.14,14.65,1.45,.104,.11,2)
   box(x+s*1.34,top-.41,14.65,.45,.87,.15,0,t=1)
   box(x+s*1.34,top-.41,14.56,.36,.71,.075,3)
 box(8,base+.09,nose-.66,2*w-.33,.24,.91,1,t=3)
 if heli:
  box(8,base+.2,9.4,.61,.47,6.45,2,t=1)
  box(8,top+.27,13.78,2.74,.22,2.31,24,t=1)
  for s in (-1,1):
   box(8+s*1.79,4.84,16.95,1.76,1.05,.43,25,-22.5,t=3)
   box(8+s*2.14,4.53,17.26,.51,.51,.17,7,45,'z')
 else:
  box(8,5.24,14.77,6.42,.51,3.45,c,t=2)
  box(8,top+.25,14.31,2.02,.16,1.57,c,t=1)
  for s in (-1,1):
   box(8+s*2.15,top+.26,14.7,1.37,.17,1.4,c,t=3)
   box(8+s*1.83,4.32,16.86,.66,.23,.34,2,45,'z')
   for j in range(5):
    zz=1.28+3.34*j
    box(8+s*5.31,4.16,zz,.14,.53,2.72,c+1,t=1)
    for k in (-1,1):box(8+s*5.41,4.26,zz+k*1.06,.08,.23,.14,2)
   for j in range(16):
    zz=1.28+j*.89
    box(8+s*4.2,1.06,zz,2.01,.36,.18,2)
   for zz in (1.11,3.51,5.91,8.31,10.71):
    box(8+s*4.26,5.21,zz,.11,.44,.14,2)
   box(8+s*4.26,5.46,5.91,.115,.115,9.8,c+1)
   box(8+s*4.2,4.23,-.42,.83,.51,.42,1)
   box(8+s*3.11,4.31,-.42,.68,.31,.23,16)
   box(8+s*2.61,4.9,-.41,.68,.23,.33,2)

def chassis(c,glazed=False):
 box(8,3.55,8,7.8,2.1,16.3,c,t=2)
 box(8,4.78,8,9.3,.51,16.9,c+1,t=1)
 box(8,3.73,16.05,7.7,1.42,1.5,c+1,22.5,t=2)
 for s in (-1,1):
  x=8+s*4.2
  for y in (1.01,3.42):box(x,y,8,1.9,.35,14.4,1,t=3)
  for z,a in [(.5,-22.5),(15.5,22.5)]:
   box(x,2.2,z,1.91,2.64,.52,1,a,t=3)
  for i in range(7):
   z=1.44+2.18*i
   wheel(x,2.16,z,1.06,1.77,s,c,False)
  for i in range(5):
   box(x,4.05,1.28+3.34*i,2.16,.85,3.27,c+(i%2),t=2)
   box(x+s*1.09,3.7,1.28+3.34*i,.13,.38,3.15,8)
  for z in (.23,15.77):
   box(x,4.47,z,2.2,.26,1.88,c+1,22.5 if z<8 else -22.5)
   box(x,4.1,z+(.83 if z>8 else -.83),.73,.4,.19,7 if z>8 else 16)
  box(8+2.48*s,5.08,2.35,1.45,.16,3.7,2,t=3)
  if not glazed:
   box(8+3*s,5.45,13,1.24,.82,2.55,c,t=1)
   box(8+3*s,5.97,13.89,1,.25,.42,4)
  box(8+3.6*s,5.55,3,.54,1.18,1.8,15,t=3)
 if glazed:cabin(c)
 else:
  box(8,5.17,14.7,4.36,.3,2.32,c,t=1)
  box(8,5.51,15.54,3.64,.55,.72,8)
  for x in (6.72,8,9.28):box(x,5.62,15.92,1.08,.32,.11,5)
def railpack(n):
 box(8,8,8,7.6,.47,9.5,9,t=1)
 for z in (4,12):box(8,8.35,z,8.6,.42,.51,2)
 for i in range(4):
  x=4.82+i*2.12
  for dx in (-.39,.39):box(x+dx,8.63,8,.18,.38,13.8,3)
  if i>=n:continue
  for a in (0,45,-45):box(x,9.48,7.52,1.37,.64,12.3,11,a,'z',1)
  box(x,9.48,7.52,.64,1.37,12.3,11,t=1)
  for z in (1.9,5.1,11.8):box(x,9.48,z,1.11,1.11,.27,20,45,'z')
  box(x,9.48,1.31,1.04,1.04,.28,1,45,'z')
  for j,w in enumerate((1.0,.73,.46,.19)):box(x,9.48,13.89+j*.46,w,w,.47,18,45,'z')
  for z in (2.65,7):
   box(x,9.48,z,1.98,.11,1.86,10)
   box(x,9.88,z,.11,1.47,1.85,10)
 return part('rack'+str(n))
rack=[railpack(n) for n in range(5)]
# Use the exact same painted body as the first rail, without its brackets.
flight=json.loads((D/'rack1.json').read_text())
empty=json.loads((D/'rack0.json').read_text())
flight['elements']=[e for e in flight['elements'] if e not in empty['elements']]
assert len(flight['elements'])==16
(D/'buk_flight.json').write_text(json.dumps(flight,indent=2)+'\n')
box(8,8.25,8,1.6,2.93,1.44,2,t=1)
for s in (-1,1):
 box(8+s*2.1,9.16,7.31,.38,3,.44,3,-s*45,'z')
 box(8+s*4.95,11,7.16,.18,4.8,.26,3)
box(8,11,8,10.22,5.15,.66,9,22.5,t=2)
for i in range(10):
 x=3.5+i
 box(x,11.27,8.41,.94,4.78,.18,21,22.5,t=3)
 box(x,10.82,7.6,.16,4.88,.18,2,22.5)
dish=part('dish')
for name,c in [('buk_fire_station',9),('buk_m2e',10),('buk_radar',24)]:
 chassis(c,True)
 box(8,5.46,7,6,.86,6,2,45,'y')
 box(8,6.41,7,6.82,1.47,7.72,c,t=2)
 for s in (-1,1):
  box(8+s*3.47,6.36,6,.31,1.4,4,c+1,t=3)
  box(8+s*3.05,7.52,7,1.1,1.1,1.72,3,45)
  box(8+s*3.57,6.7,3.2,.11,3.28,.11,1)
 if name=='buk_m2e':
  box(8,6.41,11.04,4.7,1.11,1.62,2)
  box(8,6.66,11.86,5.47,2,.81,2,-22.5)
  for i in range(6):box(5.8+i*.88,6.8,12.28,.82,1.66,.25,20,-22.5,t=3)
 if name=='buk_fire_station':
  box(8,6.49,11.92,4.02,1.96,2,9,t=1)
  box(8,6.4,13,3,1.72,.38,10,t=3)
 vehicle(name,[('radar' if name=='buk_radar' else 'rails',dish if name=='buk_radar' else rack[4],[8,8.32,7])])

# Trucks have their own editable models in iskander_models.py.
chassis(20)
box(8,5.45,7.48,6.28,1.06,5.53,1,45,'y')
box(8,6.61,7.17,7.76,2.09,8.59,20,t=2)
box(8,7.84,7,6.61,.42,7.12,21,t=1)
for s in (-1,1):
 box(8+s*3.67,6.6,10.22,2.52,2.02,5.18,20,-s*22.5,'y',2)
 box(8+s*4.03,6.67,6.4,1.32,1.95,4,22,s*22.5,'z',2)
 box(8+s*2.45,6.61,3,3.51,1.85,2.61,19,t=3)
 for i in range(4):box(8+s*4.59,7.57,5.25+i*.61,.41,.42,.55,2,45*s,'z')
 box(8+s*2.04,8.27,6.91,2.22,.48,2.27,20,45,'y',1)
 box(8+s*2.22,8.57,8.26,1.65,.59,.78,1)
 box(8+s*2.22,8.58,8.69,1.26,.34,.12,5)
 box(8+s*3.55,9.58,3.9,.09,4.4,.09,1)
box(8,6.64,11.41,2.61,1.88,2.65,21,22.5,t=1)
for z,w,l,c in [(14,1.22,3.69,1),(17.65,.97,4,20),(21,.64,3.32,2),(22.58,.85,.82,1)]:
 for a in (0,45):box(8,6.8,z,w,w,l,c,a,'z')
box(8,6.8,23,.46,.46,.06,0)
vehicle('kf51_panther')
for s in (-1,1):
 wheel(8+s*3.1,2.75,9.3,1.96,1.14,s,10)
 box(8+s*2.34,4.1,9.3,.57,3.85,.94,9,-22.5,t=1)
 box(8+s*2.41,5.65,9.4,.69,1.95,1.95,10,45)
 box(8+s*2.11,2.29,3.31,.94,.71,10.29,10,s*-22.5,'y',1)
 box(8+s*4.07,1.68,-1.23,1.36,1.52,1,9,22.5)
 box(8+s*1.85,6.21,11.37,3.25,3.01,.31,10,22.5,t=1)
box(8,2.13,11.72,.92,.76,8.86,9,t=1)
box(8,1.48,15.9,1.52,1.31,1,10)
box(8,2.8,9,6.42,.89,.93,2)
box(8,4,8,3.22,2,3.27,9,45,'y',1)
box(8,5.92,7.4,2.91,2.26,6.5,10,t=1)
for y,z,w,l,c in [(7.21,10,1.13,7.3,9),(6.03,13,1.34,6,2),(6.03,18,.84,6,10),(6.03,21.5,1.43,2.66,2)]:
 for a in (0,45):box(8,y,z,w,w,l,c,a,'z')
for z in [20.7,21.25,21.8,22.35]:box(8,6.03,z,1.72,.78,.28,0)
vehicle('d30')
for s in (-1,1):
 for long in (True,False):
  box(8+(7.6*s if long else 0),8,8+(0 if long else 7.6*s),13.3 if long else .65,.15,.65 if long else 13.3,0)
  box(8+(14.2*s if long else 0),8,8+(0 if long else 14.2*s),.61,.17,.62,17)
  box(8+(1.6*s if long else 0),8,8+(0 if long else 1.6*s),3.1 if long else .35,.34,.35 if long else 3.1,2)
box(8,8.16,8,1.48,.57,1.47,3,45,'y')
main=part('main_rotor')
for a in (-45,45):box(8,8,8,.13,5.01,.35,1,a)
box(8,8,8,.67,.67,.67,3,45)
tail=part('tail_rotor')
cabin(24,True)
box(8,4.36,9.44,6.12,2.38,10.64,24,t=2)
box(8,3.07,9.32,4.69,.96,8.74,28,t=1)
box(8,4.46,15.46,5.65,1.98,3.31,25,t=2)
box(8,4.18,17.24,3.39,1.32,1.69,24,-45,t=2)
box(8,5.17,17.24,3.2,.26,1.06,25,-22.5,t=1)
box(8,4.88,17.68,1.98,.49,.22,2,-45,t=3)
for s in (-1,1):
 box(8+s*1.41,4.64,17.82,.22,.21,.19,17)
 box(8+s*2.83,5.71,14.01,.26,.18,2.51,28)
 box(8+s*1.44,5.91,17.09,1.59,.074,.11,1)
 box(8+s*2.17,5.85,17.09,.15,.18,.3,1)
 box(8+s*2.59,8.24,12.11,.25,.15,.49,16 if s==1 else 7)
box(8,3.69,17.86,1.04,1.21,.82,1,45)
box(8,3.69,18.29,.62,.62,.22,5)
box(8,6.08,3.87,4.86,3.36,3.83,25,-22.5,t=2)
box(8,6.11,4.84,5.67,3.58,2.07,24,t=2)
box(8,6.97,-3.93,1.76,1.56,14.5,24,t=1)
box(8,7.81,-3.94,.39,.31,13.43,2)
box(8,9.2,-11.3,.63,6.7,2.32,25,-22.5,t=2)
box(8,12.32,-12.49,.64,.41,2.32,16)
box(8,7.21,-8.51,7.87,.31,1.75,25,t=1)
box(8,10.74,8,1.14,2.71,1.07,2)
for y,w in [(9.92,2.34),(10.7,1.29),(11.74,1.68)]:box(8,y,8,w,.28,w,3,45,'y')
for s in (-1,1):
 box(8+s*3.09,4.61,9.09,.21,1.99,6.46,25,t=1)
 box(8+s*3.25,5.43,11,.17,.14,.66,3)
 for z in (8.14,12.12):
  box(8+s*3.17,5.86,z,.13,4.21,.1,28)
  box(8+s*3.54,3.35,z,1.12,.13,.17,2)
 box(8+s*4.05,3.35,10.13,.14,.15,4.15,3)
 for y in (5.16,6.11):
  box(8+s*3.33,y,12.34,.39,.1,.11,2)
 box(8+s*3.49,5.635,12.34,.11,1.03,.12,3)
 box(8+s*3.21,7.98,9.12,.22,.11,6.12,28)
 box(8+s*1.73,10.07,7.42,.65,.26,4.1,24,t=3)
 box(8+s*2.69,3.47,9.43,1.4,1.35,8.62,24,s*45,'z')
 box(8+s*1.73,8.99,7.56,1.93,1.88,7.43,25,45,'z',1)
 box(8+s*1.73,8.98,11.37,1.85,1.57,.32,1,t=3)
 for a in (0,45):box(8+s*1.73,8.74,3.63,1.56,1.56,2.63,2,a,'z')
 box(8+s*1.73,8.74,2.27,1.39,1.39,.15,0,45,'z')
 box(8+s*3.38,4.04,7.46,1.39,1.04,4.34,26,22.5,t=2)
 box(8+s*3.46,2.87,6.16,.33,2.78,.33,3,22.5*s,'z')
 wheel(8+s*4,1.69,6.16,.93,.6,s,3)
 box(8+s*.37,2.72,14.85,.2,2,.29,3,-22.5)
 wheel(8+s*.4,1.48,15.18,.69,.41,s,3,False)
 box(8+s*3.06,7.46,5.87,.27,.25,.57,16 if s==1 else 7)
 box(8+s*3.84,7.42,-8.69,.19,.91,1.52,16)
box(8,8.4,8,2.31,2.54,4.73,24,t=3)
vehicle('helicopter',[('main_rotor',main,[8,12.16,8]),('tail_rotor',tail,[8.6,10.92,-11.97])])
