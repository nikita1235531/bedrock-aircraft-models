"""Rebuild close cockpit inserts from each aircraft's actual screen planes."""
from cabin_trim import trim, furniture, paint as paints
from airframe import A,part,face,bridge,cap,emit,save,root

from PIL import Image
import struct,gzip,numpy as np
from math import sin,cos,pi

# bezel paint, key count, round instruments, caution lights
profiles={
 'mig_29':(0x356566,3,3,2),'mig_29_ua':(0x344c55,4,2,3),
 'su_24m':(0x46777b,4,5,4),'su_24m_ua':(0x445661,5,4,3),
 'su_30':(0x27464b,5,2,4),'su_33':(0x30616b,4,4,3),
 'su_34':(0x344c50,5,2,6),'rafale_c':(0x242931,5,0,4),
 'f16c':(0x39404a,5,0,3),'f22':(0x1e2935,4,0,5)}
black=0x10161b
def screens(model):
 with gzip.open(root/'aircraft'/(model+'.mesh')) as f:
  def read(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
  for k in range(read('>i')[0]):
   name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
   x,y,z,mat,n=read('>fffii')
   q=np.frombuffer(f.read(n*36),'>f4').reshape(-1,4,9).astype(float)
   if mat==2:return name,q
 return 'move_fb_displays',[]

def rect(x,y,z,w,h):
 return A([(x+i*w/2,y+j*h/2,z) for i,j in [(1,1),(-1,1),(-1,-1),(1,-1)]])
def tile(i):
 return ((128*(i%4)+127)/512,1/512,(128*(i%4)+1)/512,127/512)

def build(id):
 model=id.replace('_ua','')
 paint,count,rounds,lamps=profiles[id]
 paint=paints[id]
 key,panels=screens(model)
 def mount(q,index,uv=None):
  centre=q.mean(0)
  if model.startswith(("mig","su")) and index<5:q=centre+(q-centre)*.90
  if model=="rafale_c" and index in (0,2):q=centre+(q-centre)*[.94,.76,1];centre[1]=3.171
  u=q[0]-q[1];v=q[1]-q[2]
  w=np.linalg.norm(u);h=np.linalg.norm(v)
  u/=w;v/=h;n=np.cross(u,v)
  assert n[2]>.45 or n[1]>.99
  def xyz(x,y,z):return centre+x*u+y*v+z*n
  def frame(x,y,z,a,b):return A([xyz(*p) for p in rect(x,y,z,a,b)])
  def button(x,y,z,a,b,d,c):
   back=frame(x,y,z,a,b);top=frame(x,y,z+d,a*.86,b*.86)
   bridge(back,top,black);face(top,c)
  m=min(w,h);r=.107*m;z=.032*m
  part('fine_avionics',mat=3)
  # Four concentric rails. Keep the entire footprint inside the original quad.
  outer=frame(0,0,0,w,h)
  for off,depth,c in [(.016,z,0x59666e),(.093,z,paint),(.107,.011*m,black)]:
   inner=frame(0,0,depth,w-2*off*m,h-2*off*m)
   bridge(outer,inner,c);outer=inner
  for sign in (-1,1):
   for j in range(count):
    x=(j-(count-1)/2)*(w-2.8*r)/count
    button(x,sign*(h/2-r*.51),z,.068*m,.049*m,.023*m,0x9ca8a7 if j%2==0 else 0x69787d)
   for j in range(lamps):
    y=(j-(lamps-1)/2)*(h-2.8*r)/lamps
    button(sign*(w/2-r*.51),y,z,.047*m,.051*m,.016*m,0x91cba5 if sign==1 and j==index%lamps else 0x637681)
   for side in (-1,1):
    x=sign*(w/2-r*.53);y=side*(h/2-r*.53)
    def ring(d,radius):
     return A([xyz(x+radius*m*cos(t*pi/4),y+radius*m*sin(t*pi/4),z+d*m) for t in range(8)])
    low=ring(0,.039);top=ring(.048,.033)
    bridge(low,top,black);cap(top,0x48515b)
    button(x,y,z+.048*m,.011*m,.044*m,.002*m,0xdac389)
  part(key,mat=2)
  face(outer,0xffffff,uv)
 for i,a in enumerate(panels):
  if model=="rafale_c":a=a[[1,0,3,2]]
  if model=='f22':
   if i%6==1:mount(a[:,:3],i//6,tile(i//6) if i!=13 else (.498,.252,.002,.451))
   else:
    part('fine_avionics',mat=3)
    face(a[:,:3]+[0,0,.002],black)
  elif i==5 or (model=='rafale_c' and i>=3):
   part(key,mat=2)
   for vertex in a:emit(tuple(vertex))
  else:
   mount(a[:,:3],i,tuple(a[0,3:5])+tuple(a[2,3:5]))
 if model=='f16c':
  for i,s in enumerate((-1,1)):
   mount(rect(.198*s,2.974,-4.158,.235,.207),i,tile(i*3))
  for i in range(2):mount(rect(0,2.875+i*.096,-4.159,.087,.087),i+1,tile(i+1))
 if model=="f22":
  for i,s in enumerate((-1,1)):
   mount(rect(.118*s,0,0,.205,.117) @ A([[1,0,0],[0,0,-1],[0,1,0]])+A([0,3.343,-5.47]),i,tile(i+1))
 if rounds:
  # Lower centre standby cluster, with individual speed, RPM, altitude and fuel readouts.
  a=panels[0,:,:3];mid=a.mean(0)
  size=abs(panels[1,:,0].max())*1.76/rounds
  size=min(size,np.ptp(a[:,1])*.93)
  for j in range(rounds):
   x=(j-(rounds-1)/2)*size
   y=mid[1];z=mid[2]+.025
   part('fine_avionics',mat=3)
   def ring(d,r):
    return A([[x+size*r*cos(t*pi/8),y+size*r*sin(t*pi/8),z+d] for t in range(16)])
   b=ring(-.006,.48);o=ring(.008,.48);f=ring(.011,.44);l=ring(.009,.405)
   bridge(b,o,black);bridge(o,f,0x80939a);bridge(f,l,black)
   part(key,mat=2)
   cap(l,0xffffff,lambda X,Y,Z:((64*j+32-64*(X-x)/(.81*size))/512,(288-64*(Y-y)/(.81*size))/512))
 furniture(id)
 trim(id)
 save('cab_'+id)
for id in profiles:build(id)
Image.new('RGB',(2,2),'white').save(root/'textures/avionics.png')
