"""Original display models for the Flight Blocks fleet. No external textures."""
import base64, json, math, random, uuid
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

A=Path('resources/assets/flightblocks')
BB=Path('models/blockbench')
N=1024
P=10
colors=dict(olive='535d3d',olive2='646c48',olive3='434d33',green='344637',green2='415441',green3='28382d',dark='222c25',black='111716',rubber='191b1c',tread='242627',steel='505858',frame='2e3534',silver='b0b8b8',white='d9ddda',gray='788182',red='a4382b',glass='243943',light='ffeab3',amber='ec922f',gold='b9a33b',sage='757c48',vinyl='74744a',rim='363e38',stripe='cd994e')
def id(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'flightblocks/showroom/'+s))
def col(name,scale=1):return tuple(min(255,round(c*scale)) for c in bytes.fromhex(colors[name]))
def patch(key,w,h):
 c,style=key.split(':')
 img=Image.new('RGB',(w,h),col(c))
 d=ImageDraw.Draw(img)
 for y in range(h):
  d.line((0,y,w-1,y),fill=col(c,1.04-.08*y/h))
 if c in ('olive','olive2','olive3','green','green2','green3','frame','dark','steel','rubber','tread','silver','sage','gray') and min(w,h)>=3:
  rng=random.Random(137*w+29*h)
  for j in range(0,h,2):
   for i in range(0,w,2):
    v=1.07-.14*j/h+.036*math.sin(i//5+j//4)+rng.uniform(-.027,.027)
    if c.startswith(('green','olive')) and style in ('panel','hatch','door') and min(w,h)>10:
     v*=.73 if math.sin(i//4*.82+j//4*.51)+math.cos(j//4*1.6-i//4*.28)>.78 else 1
    d.rectangle((i,j,i+1,j+1),fill=col(c,v))
  for j in range(0,h,5):
   d.point((0,j),fill=col(c,1.3))
 if c in ('light','amber','red') and min(w,h)>=3:
  d.rectangle((0,0,w-1,h-1),outline=col(c,.64))
  d.line((1,1,w-2,1),fill=col(c,1.55))
 if c=='glass':
  img=Image.new('RGBA',(w,h),(64,119,135,49))
  d=ImageDraw.Draw(img)
  if min(w,h)>5:
   for j in range(h):
    d.line((0,j,w-1,j),fill=(61,108,124,73-j*38//h))
   for x,y,n in [(3,6,3),(8,4,2),(w-5,h-3,2)]:
    for j in range(n):
     d.rectangle((x+2*j,y-2*j,x+2*j+1,y-2*j+1),fill=(225,249,245,194-j*23))
   d.line((0,0,w-1,0),fill=(35,55,61,137))
  return img
 if style in ('panel','number','vents','door','deck','hatch') and min(w,h)>4:
  d.rectangle((0,0,w-1,h-1),outline=col(c,.56))
  d.line([(1,h-2),(1,1),(w-2,1)],fill=col(c,1.25))
  if min(w,h)>9:
   for i in [3,w-4]:
    for j in [3,h-4]:
     d.point((i,j),fill=col(c,1.55));d.point((i,j+1),fill=col(c,.54))
  if min(w,h)>12:
   for i in range(5,w-3,11):
    d.line((i,1,i+2,1),fill=col(c,1.57))
    d.line((i-2,h-2,i,h-2),fill=col(c,.71))
   if style in ('door','hatch','panel'):
    for y in range(5,h-4,14):
     d.rectangle((2,y,4,y+2),fill=col(c,.55))
     d.line((2,y,4,y),fill=col(c,1.46))
   if style in ('door','hatch'):
    d.line((5,h-5,10,h-5),fill=col('sage',1.45))
    d.line((5,h-4,8,h-4),fill=col('steel',1.6))
  if style=='vents':
   for j in range(3,h-3,3):
    d.line((3,j,w-4,j),fill=col('black'))
    d.line((3,j+1,w-4,j+1),fill=col(c,1.35))
  if style=='deck':
   for i in range(7,w-4,9):d.line((i,3,i,h-4),fill=col(c,.68))
  if style=='number' and w>=23 and h>=12:
   font=['111001001111001001111','111100100111001001111','010110010010010010111']
   a=max(1,min((w-6)//12,(h-5)//7))
   for n,f in enumerate(font):
    for k,b in enumerate(f):
     if b=='1':
      x=(w-11*a)//2+(n*4+k%3)*a;y=(h-7*a)//2+(k//3)*a
      d.rectangle((x,y,x+a-1,y+a-1),fill=col('white'))
 if style=='tyre':
  for j in range(0,h,4):
   for i in range(0,w,5):
    d.line((i,j,i+3,j+1),fill=col(c,.61))
    d.line((i,j+1,i+3,j+2),fill=col(c,1.29))
 if style=='net':
  r=random.Random(921+w+h)
  for j in range(0,h,2):
   for i in range(0,w,2):
    a=1+.2*math.cos(i*.32)*math.sin(j*.14)
    d.rectangle((i,j,i+1,j+1),fill=col(r.choice(['green','green2','olive','olive3','sage','green3']),a))
  for x in range(-h,w,10):
   d.line((x,0,x+h,h),fill=col('dark'));d.line((x+h,0,x,h),fill=col('olive3'))
 if style=='seam' and h>4:
  d.line((0,0,w,0),fill=col(c,.7))
  for i in range(3,w,6):d.point((i,2),fill=col(c,.48))
 if style=='rear':
  for i in range(0,w,6):d.rectangle((i,0,i+2,h-1),fill=col('amber'))
 return img
def group(name,*pivot):
 global active
 active=name
 groups.setdefault(name,tuple(pivot) or (8,4,8))
def box(x,y,z,w,h,d,c,style='',a=0,axis='x',**sides):
 assert min(w,h,d)>0
 elements.append((active,(x,y,z),(w,h,d),c,style,a,axis,sides))
def q(v):return [round(x,5) for x in v]
def export(name):
 data=[];specs=set();atlas=Image.new('RGBA',(N,N),(28,31,28))
 for idx,(g,p,size,c,style,a,axis,sides) in enumerate(elements):
  x,y,z=size
  tiles={}
  for face in 'up down east west north south'.split():
   w,h=(x,z) if face in ('up','down') else (z,y) if face in ('east','west') else (x,y)
   tag=sides.get(face,style)
   tile=(c+':'+tag,max(1,round(w*P)),max(1,round(h*P)))
   tiles[face]=tile;specs.add(tile)
  data.append((g,p,size,a,axis,tiles))
 x=y=2;row=0;uv={}
 for key,w,h in sorted(specs,key=lambda s:(-s[2],-s[1],s[0])):
  if x+w+2>N:x=2;y+=row+4;row=0
  assert y+h+2<=N,(name,y+h)
  img=patch(key,w,h)
  atlas.paste(img,(x,y))
  for dx in (-1,1):
   edge=0 if dx<0 else w-1
   atlas.paste(img.crop((edge,0,edge+1,h)).resize((2,h)),(x-2 if dx<0 else x+w,y))
   edge=0 if dx<0 else h-1
   atlas.paste(img.crop((0,edge,w,edge+1)).resize((w,2)),(x,y-2 if dx<0 else y+h))
  uv[key,w,h]=[x,y,x+w,y+h];row=max(row,h);x+=w+4
 path=A/'textures/item'/(name+'.png')
 atlas.save(path)
 cubes=[];game=[];tree={g:[] for g in groups}
 for i,(g,p,s,a,axis,tiles) in enumerate(data):
  lo=q([x-y/2 for x,y in zip(p,s)]);hi=q([x+y/2 for x,y in zip(p,s)])
  assert min(lo)>=-16 and max(hi)<=32
  faces={f:dict(uv=uv[t],texture=0) for f,t in tiles.items()}
  rot=[0]*3;rot['xyz'.index(axis)]=a
  uid=id(name+'-'+str(i))
  shape={'from':lo,'to':hi}
  cubes.append(dict(**shape,uuid=uid,name=g+' '+str(i+1),type='cube',origin=q(p),rotation=rot,faces=faces,box_uv=False))
  tree[g].append(uid)
  obj=dict(**shape,faces={f:dict(uv=[b*16/N for b in uv[t]],texture='#paint') for f,t in tiles.items()})
  if a:obj['rotation']=dict(origin=q(p),angle=a,axis=axis)
  game.append(obj)
 tex=dict(name=name+'.png',uuid=id('paint'+name),source='data:image/png;base64,'+base64.b64encode(path.read_bytes()).decode(),width=N,height=N,uv_width=N,uv_height=N,id='0')
 bb=dict(meta=dict(format_version='5.0',model_format='free',box_uv=False),name=name,resolution=dict(width=N,height=N),elements=cubes,groups=[dict(name=g,uuid=id(name+g),origin=q(v),rotation=[0]*3) for g,v in groups.items()],outliner=[dict(uuid=id(name+g),children=tree[g]) for g in groups],textures=[tex],animations=[])
 (BB/(name+'.bbmodel')).write_text(json.dumps(bb,separators=(',',':')).replace('},{"uuid"', '},\n{"uuid"')+'\n')
 model=dict(parent='minecraft:block/block',textures=dict(paint='flightblocks:item/'+name,particle='#paint'),elements=game,display=dict(gui=dict(rotation=[21,-50,0],translation=[0,0 if 'show' in name else 1,0],scale=[.48 if 'show' in name else .59]*3),ground=dict(scale=[.32]*3),firstperson_righthand=dict(rotation=[10,145,0],scale=[.3]*3),thirdperson_righthand=dict(scale=[.26]*3)))
 if not name.endswith('_decor'):model['render_type']='minecraft:translucent'
 (A/'models/item'/(name+'.json')).write_text(json.dumps(model,separators=(',',':')).replace('},{"from"', '},\n{"from"')+'\n')
 print(name,len(cubes),'cubes',len(tree),'groups',len(specs),'tiles',y+row)
def wheel(x,z,s,i,c):
 y=2.62
 group(('Wheel L' if s>0 else 'Wheel R')+str(i),x,y,z)
 for k,a in enumerate((0,-45,45,90)):
  box(x,y,z,1.42+.009*k,1.55 if a==90 else 3.61,3.61 if a==90 else 1.55,'rubber','tyre',a if a!=90 else 0)
 for j,a in enumerate(range(0,360,45)):
  u=math.radians(a)
  box(x,y+math.cos(u)*1.78,z+math.sin(u)*1.78,1.52,1.35 if a%180==90 else .15,.15 if a%180==90 else 1.35,'tread','tyre',((a+45)%180-45) if a%180!=90 else 0)
  for sign in (-1,1):
   t=sign*.39
   box(x,y+math.cos(u)*1.878-math.sin(u)*t,z+math.sin(u)*1.878+math.cos(u)*t,1.545,.31 if a%180==90 else .092,.092 if a%180==90 else .31,'tread','',((a+45)%180-45) if a%180!=90 else 0)
 for k,a in enumerate((0,45,-45,90)):
  box(x+s*(.751+.007*k),y,z,.13,1.04 if a==90 else 2.45,2.45 if a==90 else 1.04,'black',a=0 if a==90 else a)
  box(x+s*(.829+.006*k),y,z,.14,.86 if a==90 else 2.08,2.08 if a==90 else .86,c,a=0 if a==90 else a)
 box(x+s*.927,y,z,.22,.93,.93,'dark',a=45)
 box(x+s*1.014,y,z,.17,.67,.67,c,'panel')
 for a in range(0,360,45):
  u=math.radians(a)
  box(x+s*.944,y+math.cos(u)*.763,z+math.sin(u)*.763,.1,.135,.135,'steel',a=45)
def truck(k,net=False):
 c='green' if k else 'olive';top=c+'2';dark=c+'3'
 group('Chassis',8,3,8)
 box(8,3.68,8,5.75,1.32,25.17,'dark','deck')
 box(8,4.62,8,7.89,.45,25.3,dark,'panel')
 for s in (-1,1):
  box(8+1.91*s,2.92,8,.51,1.07,24.6,'frame','panel')
 for j,z in enumerate((-2.08,2.24,12.76,17.08)):
  group('Axles',8,2.62,8)
  box(8,2.62,z,6.51,.64,.65,'frame')
  box(8,2.62,z,1.7,1.33,1.37,'steel','panel',45)
  for s in (-1,1):
   wheel(8+s*3.23,z,s,j+1,c)
   group('Wheel arches')
   box(8+s*3.36,4.628,z,1.78,.26,3.37,c,'panel')
   for end in (-1,1):
    box(8+s*3.36,4.544,z+end*1.781,1.779,.245,.454,c,a=end*22.5)
   for r in (-1,1):
    box(8+s*3.37,4.16,z+r*1.816,1.74,.19,1.23,dark,a=r*45)
   box(8+s*3.36,3.14,z-2.025,1.57,1.72,.13,'rubber')
 group('Underside')
 box(8,2.58,7.43,.57,.53,17.33,'steel')
 for z in (-4.2,5.48,9.3,14.77,19.5):
  box(8,3.32,z,6.48,.57,.59,'frame','panel')
 for s in (-1,1):
  box(8+s*3.15,3.41,7.51,1.72,2.02,5.71,dark,'panel')
  for j in (-1,1):
   box(8+s*4.04,3.44,7.51+j*1.39,.16,1.69,2.62,c,'hatch')
   box(8+s*4.16,4.02,7.51+j*1.39,.11,.14,.67,'steel')
 group('Cabin',8,5,17)
 box(8,5.67,17.41,7.78,1.7,6.56,c,'panel')
 box(8,7.45,14.24,7.78,1.86,.22,dark,'panel')
 box(8,8.29,17.46,7.78,.18,6.42,c)
 box(8,7.36,20.62,.24,1.72,.26,dark)
 group('Cab interior')
 box(8,6.585,19.94,7.45,.21,1.24,'frame','deck')
 box(8,6.714,20.11,2.1,.14,.53,'dark','vents')
 for s in (-1,1):
  x=8+s*1.94
  box(x,6.82,16.49,1.79,1.41,.4,'dark','panel',-22.5)
  box(x,7.57,16.19,1.26,.55,.49,'frame','panel')
  box(x,6.61,17.49,1.76,.21,1.68,'rubber')
  box(x,6.82,19.87,1.48,.31,.52,'black')
  for i in (-1,0,1):box(x+i*.37,6.83,19.59,.18,.12,.07,'amber' if i==0 else 'gray')
 box(9.94,6.88,19.18,.15,.15,1.04,'steel')
 for i in range(8):
  a=i*math.pi/4
  box(9.94+.49*math.sin(a),6.88+.49*math.cos(a),18.74,.47 if i%4!=2 else .1,.1 if i%4!=2 else .47,.12,'black',a=45 if i%4==3 else -45 if i%4==1 else 0,axis='z')
 box(9.94,6.88,18.75,.97,.11,.14,'frame')
 group('Cabin')
 # Soften the cab roof with a narrow crown and two sloped shoulders.
 box(8,8.51,17.45,7.21,.32,6.92,top,'panel')
 for s in (-1,1):
  box(8+s*3.747,8.441,17.45,.535,.26,6.919,top,'panel',-22.5*s,'z')
 box(8,8.72,16.9,3.74,.15,2.43,dark,'deck')
 box(8,6.1,20.78,4.12,2.03,.31,'frame','vents')
 box(8,4.37,20.68,8.46,.86,1.12,'frame','panel')
 box(8,3.76,20.17,6.39,.43,.84,'steel',a=-22.5)
 box(8,4.49,21.28,1.69,.43,.09,'black')
 for s in (-1,1):
  group('Cabin trim')
  box(8+s*3.08,5.65,20.85,1.72,1.2,.39,dark,'panel')
  for i in range(2):
   box(8+s*(2.76+i*.69),5.78,21.09,.57,.51,.16,'light' if i==0 else 'amber')
  box(8+s*3.47,8.53,20.95,.36,.19,.15,'amber')
  box(8+s*2.8,4.36,21.3,.73,.29,.23,'steel',a=45,axis='z')
  box(8+s*4.32,8.12,19.78,1.26,.11,.14,'frame')
  box(8+s*4.92,7.54,19.78,.51,1.28,.24,'black','panel')
  box(8+s*4.92,7.54,19.63,.43,1.09,.1,'gray')
  for j in range(2):box(8+s*4.19,3.42+j*.65,19.69,.85,.16,1.78,'steel','deck')
  box(8+s*4.11,4.16,20.52,.23,1.52,.21,'frame')
  box(8+s*3.59,4.5,14.61,1.09,.4,9.1,'dark')
  group('Door L' if s>0 else 'Door R',8+s*3.96,6.52,19.77)
  box(8+s*3.945,5.67,18.05,.14,1.69,3.43,top,'door')
  box(8+s*4.08,6.03,16.8,.14,.13,.61,'black')
  for y in (5.16,6.13):box(8+s*4.06,y,19.65,.14,.41,.13,'steel')
  group('Window pillars')
  for z,d in [(14.3,.33),(16.12,.62),(19.99,.64),(20.52,.46)]:
   box(8+s*3.79,7.36,z,.33,1.75,d,c)
  box(8+s*3.64,7.36,20.632,.36,1.75,.24,c)
  box(8+s*3.8,6.51,15.22,.31,.53,1.58,c)
  box(8+s*3.8,8.12,15.22,.32,.24,1.58,c)
  group('Window trim')
  for j in (-1,1):
   box(8+s*1.81,7.36+j*.803,20.775,3.47,.112,.17,'gray')
   box(8+s*1.81+j*1.675,7.36,20.775,.12,1.55,.17,'gray')
  for z,w,h,y in ((18.05,3.42,1.72,7.36),(15.15,1.54,1.41,7.38)):
   for j in (-1,1):
    box(8+s*4.001,y+j*(h-.12)/2,z,.17,.12,w,'gray')
    box(8+s*4.001,y,z+j*(w-.12)/2,.17,h-.23,.12,'gray')
  group('Glazing')
  box(8+s*1.81,7.36,20.785,3.26,1.52,.056,'glass')
  box(8+s*3.993,7.36,18.05,.056,1.51,3.2,'glass')
  box(8+s*3.993,7.38,15.15,.056,1.2,1.33,'glass')
  group('Cabin trim')
  box(8+s*2.68,6.58,20.92,.17,.17,.23,'frame')
  box(8+s*1.81,6.99,20.972,2.01,.07,.07,'frame',a=-22.5*s,axis='z')
  box(8+s*3.94,5.66,15.23,.17,1.42,1.6,dark,'vents')
 group('Cab roof fittings')
 for s in (-1,1):
  x=8+s*3.48
  for z in (14.76,16.75,18.79):box(x,8.85,z,.13,.39,.17,'frame')
  box(x,9.045,16.775,.125,.14,4.16,dark)
  box(8+s*1.81,8.54,21.106,3.36,.1,.47,dark,a=22.5)
  box(8+s*2.39,8.73,15,.71,.18,.7,'frame','panel')
  box(8+s*2.39,9.04,15,.29,.49,.31,'rubber')
  box(8+s*2.39,9.27,15,.35,.1,.36,'steel')
  box(8+s*2.39,10.47,15,.065,2.38,.065,'frame')
  group('Light guards')
  for j in (-1,1):
   box(8+s*3.08,5.78+j*.365,21.138,1.58,.075,.34,'frame')
   box(8+s*3.08+j*.75,5.78,21.27,.079,.76,.072,'frame')
  box(8+s*3.08,5.76,21.27,1.46,.06,.062,'frame')
  group('Grab handles')
  for yy in (5.22,6.21):box(8+s*4.11,yy,16.12,.49,.111,.14,'frame')
  box(8+s*4.31,5.715,16.12,.115,1.04,.115,'steel')
  group('Cab roof fittings')
 for j in (-1,0,1):
  box(8+j*.66,8.75,20.56,.46,.19,.53,'dark')
  box(8+j*.66,8.79,20.866,.33,.13,.103,'amber')
 box(8,8.723,19.36,3.13,.14,1.76,c,'hatch')
 for s in (-1,1):box(8+s*.97,8.84,18.63,.43,.16,.19,'frame')
 group('Service module',8,5,12)
 box(8,6.37,12.33,7.68,3.13,3.67,dark,'panel')
 box(8,8.07,12.33,7.49,.28,3.33,top,'deck')
 for s in (-1,1):
  box(8+s*3.918,6.54,12.4,.22,2.53,2.83,c,'vents')
  box(8+s*3.94,6.62,10.9,.26,3.62,.21,'steel')
  box(8+s*4.1,7.78,10.9,.13,.19,.24,'amber')
 group('Body',8,4.86,3)
 h=3.54 if k else 2.64
 y=4.83+h/2
 roof=4.83+h
 box(8,y,2.8,7.51,h,15.47,dark,'panel')
 for s in (-1,1):
  group('Side panels')
  for j in range(5):
   z=-3.37+3.08*j
   box(8+s*3.828,y,z,.21,h-.12,3.015,c, 'number' if j==4 and not k else 'panel')
   if j in (0,2,3):
    box(8+s*3.98,y,z,.14,h-.83,2.31,dark if j==2 else top,'vents' if j==2 else 'hatch')
    box(8+s*4.079,y+.31,z,.085,.12,.65,'steel')
   for j2 in (-1,1):box(8+s*3.992,y-h*.33,z+j2*1.24,.19,.33,.15,'frame')
  group('Roof panels')
  box(8+3.36*s,roof+.207,2.79,.95,.56,15.38,c,a=-22.5*s,axis='z')
  box(8+3.757*s,roof-.031,2.79,.48,.49,15.375,c,a=45*s,axis='z')
  for j in range(4):
   box(8+s*1.52,roof+.22,-3.02+j*3.88,2.99,.61,3.79,top,'panel')
   box(8+s*2.44,roof+.584,-3.02+j*3.88,.18,.13,3.6,'steel')
  group('Tailgate')
  box(8+1.91*s,y,-5.012,3.69,h-.21,.19,c,'panel')
  box(8+3.01*s,4.28,-5.05,1.21,.39,.39,'red','rear')
  for j in (-1,1):box(8+3.52*s,y+j*.74,-5.17,.49,.21,.17,'steel')
  group('Outriggers')
  box(8+s*3.23,3.38,-4.59,1.02,2.3,.61,dark,'panel')
  box(8+s*3.23,2.13,-4.59,1.26,.24,1.06,'steel')
 box(8,3.61,-4.8,5.22,.5,.5,'frame')
 group('Rear ladder')
 for x in (9.13,10.52):
  for yy in (5.12,roof-.41):box(x,yy,-5.27,.133,.16,.8,'frame')
  box(x,(roof+3)/2,-5.62,.147,roof-2.67,.147,dark)
 for j in range(7 if k else 6):box(9.825,3.19+j*.76,-5.62,1.32,.113,.123,'steel')
 group('Body rails')
 for s in (-1,1):
  for j in range(5):
   z=-3.37+3.08*j
   box(8+s*3.964,roof-.145,z,.107,.116,3.03,top)
   box(8+s*3.976,4.99,z,.11,.21,.34,'amber' if j in (0,4) else 'steel')
  if not net:
   for z in (-4.2,-1.1,2.03,5.11,8.18,10.02):box(8+s*3.42,roof+.66,z,.113,.48,.14,dark)
   box(8+s*3.42,roof+.909,2.91,.121,.121,14.38,'frame')
 if net:
  group('Camo net',8,9,3)
  box(8,roof+.783,3,8.49,.28,12.43,'green','net')
  for s in (-1,1):
   box(8+s*4.26,roof-.3,3,.18,2.4,12.41,'green','net')
 return roof

def sculpture(k,show=False,roof=0):
 tilt=45 if show and not k else 0
 r=math.radians(tilt)
 base=(8,roof+1.43,-3 if show else 8) if show else (8,.8,8)
 def section(x,y,z,w,h,d,c,style=''):
  box(base[0]+x,base[1]+y*math.cos(r)-z*math.sin(r),base[2]+y*math.sin(r)+z*math.cos(r),w,h,d,c,style,a=tilt)
 def drum(y0,y1,r,c,style=''):
  for dz,ww,dd in ((0,2,1.12),(-.694,1.66,.268),(.694,1.66,.268),(-.914,1.11,.172),(.914,1.11,.172)):
   section(0,(y0+y1)/2,dz*r,ww*r,y1-y0,dd*r,c,style)
 c='silver' if k else 'sage'
 group('K • Silver shell' if k else 'M • Olive shell',*base)
 if k:
  for a,b,w in [(0,.42,.49),(.42,1.14,.6),(1.14,3.8,.63),(3.8,7.92,.63),(7.92,12.76,.63),(12.76,15.2,.63)]:
   drum(a,b,w,'gray' if a==0 else c,'seam')
  group('Nose accent',*base)
  for a,b,w in [(15.2,15.48,.61),(15.48,15.68,.54),(15.68,15.84,.42),(15.84,15.94,.26),(15.94,15.99,.11)]:
   drum(a,b,w,'gold')
  group('Lower trim',*base)
  for s in (-1,1):
   section(s*.784,1.95,0,.34,.47,.21,'steel')
   section(s*.67,5.63,0,.095,4.14,.12,'gray')
   section(0,1.95,.783*s,.21,.47,.34,'frame')
  drum(1.09,1.18,.67,'steel')
 else:
  for a,b,w in [(0,.38,1.02),(.38,2.1,1.04),(2.1,5.93,1.04),(5.93,7.2,1.03),(7.2,8.52,.98),(8.52,9.8,.93),(9.8,11,.88),(11,12,.83),(12,13,.77)]:
   drum(a,b,w,c,'seam')
  group('Nose accent',*base)
  for j in range(24):
   w=.765*(1-((j+.25)/24)**1.85)
   drum(13+j*.125,13.125+j*.125,w,c)
  group('Lower trim',*base)
  for y,w in ((.73,1.085),(2.13,1.07),(5.96,1.09),(12.95,.81)):
   drum(y,y+.074,w,'olive3')
  for s in (-1,1):
   section(s*1.14,.63,0,.24,1.07,.2,'olive')
   section(s*1.32,.42,0,.14,.67,.2,'olive')
   section(0,.63,s*1.14,.2,1.07,.24,'olive')
   section(s*1.05,3.34,0,.05,.22,.46,'stripe')
 if show:
  group('Exhibit plinth',*base)
  box(8,roof+.97,-3,3.62,.92,3.15,'frame','panel')
  if not k:box(8,roof+1.44,-2.36,2.17,.77,1.31,'dark','panel')
for k in (False,True):
 name='iskander_'+('k' if k else 'm')
 for variant in (['','_decor','_show','_net'] if k else ['','_decor','_show']):
  elements=[];groups={}
  roof=truck(k,variant=='_net') if variant!='_decor' else 0
  if variant in ('_decor','_show'):sculpture(k,variant=='_show',roof)
  export(name+variant)
