"""Bake external pylons and their shared Java anchors from the actual wing sections."""
import gzip
import io
import math
import struct
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ROOT = MOD/'resources/assets/flightblocks/aircraft'
# Station pairs in loadout order. A four-store slot takes the first two pairs.
# X, fixed skin, distance below skin to rail, rail length, default store centre offset.
WING = 'pilot_wing'
SWEEP = 'move_fb_sweep'
FLANKER = [(3.30,WING,.38,1.42,.119),(5.34,WING,.31,1.10,.133),(4.31,WING,.34,1.24,.115)]
LAYOUTS = {
    'mig_29':[(3.06,WING,.34,1.26,.119),(2.23,WING,.35,1.26,.119),(3.89,WING,.30,1.0,.085)],
    'su_24m':[(3.31,SWEEP,.57,1.56,.302),(5.93,SWEEP,.38,1.16,.119),(4.62,SWEEP,.36,1.05,.085)],
    'su_30':FLANKER, 'su_33':FLANKER,
    'su_34':[(3.65,WING,.43,1.5,.119),(5.34,WING,.37,1.12,.133),
             (4.49,WING,.40,1.32,.115),(2.81,WING,.48,1.62,.206)],
    'rafale_c':[(2.16,'move_fb_flex',.46,1.58,.30),(3.50,'move_fb_midwing',.36,1.25,.105),
                (4.78,'move_fb_break',.294,.98,.105)],
    'f16c':[(2.18,WING,.34,1.20,.107),(3.23,WING,.32,1.1,.107),(4.42,'move_fb_tip',.29,.94,.083)]
}
SWEEP_PARENTS = ('move_fb_inner','move_fb_outer','move_fb_mid')


def utf(name):
    return struct.pack('>H',len(name))+name.encode()


def section(vertices,x):
    # Intersect the actual quads with a vertical plane at the station.
    hits=[]
    for i in range(0,len(vertices),4):
        quad=vertices[i:i+4]
        for a,b in zip(quad,quad[1:]+quad[:1]):
            if a[0]!=b[0] and min(a[0],b[0])<=x<=max(a[0],b[0]):
                t=(x-a[0])/(b[0]-a[0])
                hits.append((a[2]+t*(b[2]-a[2]),a[1]+t*(b[1]-a[1])))
    return min(hits)[0],max(hits)[0],min(y for _,y in hits)


def part(model,index,station,side,skins):
    x,skin,depth,length,offset=station
    suffix='l' if side<0 else 'r'
    x*=side
    wing=skins[skin+'_'+suffix]
    front,rear,top=section(wing,x)
    z=round((front+rear)/2,3)
    top=round(top,3)
    base=round(top-depth,3)
    y=round(base-offset,3)
    # Both sides of the mounting plate must sit inside the wing planform.
    for dx in (-.105,.105):
        a,b,h=section(wing,x+dx)
        assert a<z-length*.33 and z+length*.33<b and abs(h-top)<.03,(model,x,a,b,h)
    vertices=[]
    def beam(width,lo,hi,start,end,leading=0,trailing=0,paint=0xb6cbd3):
        points=[(x+sx*width/2,yy,z+zz) for yy,f,r in [(lo,start,end),(hi,start+leading,end+trailing)]
                for zz in [f,r] for sx in (-1,1)]
        for order,shade in [((0,1,3,2),.72),((4,6,7,5),1),((0,4,5,1),.92),
                            ((2,3,7,6),.82),((0,2,6,4),1),((1,5,7,3),1)]:
            tint=sum(round((paint>>n&255)*shade)<<n for n in (16,8,0))
            a,b,c=[points[i] for i in order[:3]]
            u,v,w=[j-i for i,j in zip(a,b)]
            r,s,t=[j-i for i,j in zip(a,c)]
            normal=(v*t-w*s,w*r-u*t,u*s-v*r)
            normal=tuple(i/math.hypot(*normal) for i in normal)
            # Shared 64x32 atlas. Only the broad side cheeks get a service cover.
            cheek=abs(normal[0])>.95 and hi-lo>.15
            for i in order:
                u=(i%4)//2
                v=1-i//4
                tu,tv=(1+62*u,1+14*v) if cheek else (2+28*u,19+10*v)
                vertices.append(struct.pack('>9f',*points[i],tu/64,tv/32,*normal,tint))

    paint={'su_30':0x65727e, 'su_33':0x98c5d9, 'su_34':0x809db1,
           'mig_29':0x879ba2, 'su_24m':0x91aabc, 'f16c':0x89949e,
           'rafale_c':0x90999e}[model]
    # Flush shoulder, swept fairing, stepped shoe, recessed runner and two clamps.
    beam(.208,top-.037,top+.035,-length*.33,length*.33,paint=paint)
    beam(.146,base+.075,top-.027,-length*.44,length*.25,length*.14,length*.06,paint)
    beam(.164,base+.044,base+.084,-length*.47,length*.34,.025,-.03,paint)
    beam(.114,base+.016,base+.048,-length*.50,length*.50,paint=0x536675)
    beam(.15,base,base+.019,-length*.49,length*.49,paint=0x8c9faa)
    for dz in (-length*.27,length*.22):
        beam(.18,base-.018,base+.063,dz-.036,dz+.036,paint=0x738794)
    # Recessed inspection panel, raised lid, fasteners and amber index stripe.
    mid=(base+.075+top-.027)/2
    beam(.151,mid-.061,mid+.061,-length*.19,length*.115,paint=0x323e4a)
    beam(.155,mid-.050,mid+.050,-length*.18,length*.105,paint=paint)
    for dz in (-length*.155,length*.08):
        for dy in (-.03,.03):
            beam(.161,mid+dy-.009,mid+dy+.009,dz-.009,dz+.009,paint=0xc6ced1)
    beam(.152,base+.09,top-.045,-length*.285,-length*.255,length*.045,length*.045,0xe9a944)
    beam(.172,base+.051,base+.074,-length*.45,-length*.38,paint=0xd6e0e3)
    tip=skin in ('move_fb_break','move_fb_tip')
    name=('move_fb_tip_rail_' if tip else 'move_fb_pylon_')+str(index)+'_'+suffix
    parent=(SWEEP_PARENTS[index] if skin==SWEEP else 'move_fb_flex')+'_'+suffix
    return (utf(name)+utf(parent)+struct.pack('>fffii',x,y,z,3,len(vertices))+b''.join(vertices)),(x,y,z)


def bake(model,stations):
    path=ROOT/(model+'.mesh')
    data=gzip.decompress(path.read_bytes())
    stream=io.BytesIO(data)
    parts=[]
    skins={}
    for _ in range(int.from_bytes(stream.read(4),'big')):
        start=stream.tell()
        name=stream.read(int.from_bytes(stream.read(2),'big')).decode()
        stream.read(int.from_bytes(stream.read(2),'big'))
        header=stream.tell()
        count=struct.unpack('>fffii',stream.read(20))[-1]
        raw=stream.read(count*36)
        if name.startswith(('move_fb_pylon_','move_fb_tip_rail_','pylons_','viper_racks_','move_fb_extra_pylon_')):
            continue
        if model=='su_24m' and name[:-2] in SWEEP_PARENTS:
            # Keep the animated pivot and its children, replacing only the old geometry.
            parts.append(data[start:header+16]+struct.pack('>i',0))
        else:
            parts.append(data[start:stream.tell()])
        if name[:-2] in {row[1] for row in stations}:
            skins[name]=list(struct.iter_unpack('>fff24x',raw))
    assert stream.tell()==len(data)
    anchors=[]
    for index,station in enumerate(stations):
        left,a=part(model,index,station,-1,skins)
        right,b=part(model,index,station,1,skins)
        assert a==(-b[0],b[1],b[2]),(model,a,b)
        parts.extend([left,right])
        anchors.append('new Vec3(%s,%s,%s)'%b)
    path.write_bytes(gzip.compress(struct.pack('>i',len(parts))+b''.join(parts),mtime=0))
    return '    static final Vec3[] '+model.upper()+'={'+', '.join(anchors)+'};'


if __name__=='__main__':
    rows=[bake(model,stations) for model,stations in LAYOUTS.items()]
    (MOD/'src/flightblocks/WingStations.java').write_text(
        'package flightblocks;\n\nimport net.minecraft.world.phys.Vec3;\n\n'
        '// Generated by tools/pylons.py from fixed wing sections. Positive X, in loadout order.\n'
        'final class WingStations {\n'+'\n'.join(rows)+'\n}\n')
