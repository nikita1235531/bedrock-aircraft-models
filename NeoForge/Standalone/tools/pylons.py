"""Rebake only Flight Blocks external rack parts, keeping the imported airframes intact."""
import gzip
import io
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/aircraft'
# Absolute X, wing underside, station Y and Z, saddle height and rail length.
FLANKER = [(3.30,2.49,2.09,1.63,.105,1.48),(5.34,2.49,2.18,3.06,.07,1.16),
           (4.31,2.49,2.12,2.28,.092,1.34)]
STATIONS = {
    'mig_29':[(2.86,1.933,1.53,1.18,.105,1.38),(2.23,1.977,1.57,.739,.105,1.38),
              (3.49,1.889,1.59,1.621,.06,1.06)],
    'su_30':FLANKER, 'su_33':FLANKER,
    'su_34':[(x,2.74,y,z+.55,h,l) for x,_,y,z,h,l in FLANKER]+[(2.35,2.74,2.05,.88,.18,1.68)],
    'rafale_c':[(5.562,2.41,2.41,2.95,0,1.32)],
    'f16c':[(5.02,1.825,1.825,1.69,0,1.34)]
}

def utf(name):
    return struct.pack('>H',len(name))+name.encode()

def part(model,index,station,side):
    x,top,y,z,height,length=station
    suffix='l' if side<0 else 'r'
    x*=side
    vertices=[]
    def beam(cx,width,lo,hi,front,rear,sweep=0):
        # Front and rear edges can sweep aft towards the wing skin.
        points=[(cx+sx*width/2,yy,zz+shift) for yy,shift in [(lo,0),(hi,sweep)]
                for zz in [front,rear] for sx in [-1,1]]
        for order,normal,tint in [
            ((0,1,3,2),(0,-1,0),dark),((4,6,7,5),(0,1,0),light),
            ((0,4,5,1),(0,0,-1),light),((2,3,7,6),(0,0,1),dark),
            ((0,2,6,4),(-1,0,0),paint),((1,5,7,3),(1,0,0),paint)]:
            for i,u,v in zip(order,[2,14,14,2],[3,3,12,12]):
                vertices.append(struct.pack('>9f',*points[i],u/16,v/16,*normal,tint))

    paint=0xb6cbd3 if model.startswith('su') else 0xb0bcc4
    light,dark=0xd4dfe2,0x697b87
    if height:
        base=y+height
        beam(x,.144,base+.068,top+.035,z-length*.34,z+length*.41,.18)
        beam(x,.19,top-.038,top+.018,z-.07,z+length*.53)
        paint,light,dark=0x8497a2,0xaabdc7,0x485965
        beam(x,.114,base+.025,base+.08,z-length*.49,z+length*.49)
        beam(x,.162,base,base+.032,z-length*.5,z+length*.5)
        for offset in (-.26,.26):
            beam(x,.176,base-.035,base+.059,z+offset-.064,z+offset+.064)
        name='move_fb_pylon_'
    else:
        # A horizontal shoe joins the existing wingtip to the outboard store.
        beam(x-side*.15,.18,y-.057,y+.057,z-.35,z+length*.55)
        paint,light,dark=0x718493,0x97a8b2,0x485965
        beam(x-side*.075,.06,y-.075,y+.075,z-length*.5,z+length*.5)
        name='move_fb_tip_rail_'
    return (utf(name+str(index)+'_'+suffix)+utf('move_fb_flex_'+suffix)+
            struct.pack('>fffii',x,y,z,3,len(vertices))+b''.join(vertices))

def bake(model,stations):
    path=ROOT/(model+'.mesh')
    data=gzip.decompress(path.read_bytes())
    stream=io.BytesIO(data)
    parts=[]
    for _ in range(int.from_bytes(stream.read(4),'big')):
        start=stream.tell()
        name=stream.read(int.from_bytes(stream.read(2),'big')).decode()
        stream.read(int.from_bytes(stream.read(2),'big'))
        count=struct.unpack('>fffii',stream.read(20))[-1]
        stream.read(count*36)
        if not name.startswith(('move_fb_pylon_','move_fb_tip_rail_')):
            parts.append(data[start:stream.tell()])
    assert stream.tell()==len(data)
    parts.extend(part(model,i,station,side) for i,station in enumerate(stations) for side in (-1,1))
    path.write_bytes(gzip.compress(struct.pack('>i',len(parts))+b''.join(parts),mtime=0))

if __name__=='__main__':
    for model,stations in STATIONS.items():
        bake(model,stations)
