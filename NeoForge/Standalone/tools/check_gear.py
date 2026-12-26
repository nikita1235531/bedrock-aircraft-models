"""Check actual landing-gear poses exported by the Gradle gearTracks task."""
from pathlib import Path
import gzip
import struct
import numpy as np
from check_rafale import pierces

IDS = 'mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22'.split()
MOVING = ('move_fb_door_', 'move_gear_', 'move_fb_bogie_', 'move_fb_strut_')


def read(model):
    parts = read_mesh('aircraft', model)
    if model == 'rafale_c':
        parts.update(read_mesh('visual', model))
    return parts


def read_mesh(folder, model):
    parts = {}
    with gzip.open(Path('resources/assets/flightblocks')/folder/(model+'.mesh')) as f:
        def string():
            return f.read(int.from_bytes(f.read(2),'big')).decode()

        for _ in range(int.from_bytes(f.read(4),'big')):
            name,parent = string(),string()
            *pivot,material,n = struct.unpack('>3fii',f.read(20))
            v = np.frombuffer(f.read(n*36),'>f4').reshape(-1,4,9)
            tri = v[:,(0,1,2,0,2,3),:3].reshape(-1,3,3).astype(float)
            norm = np.cross(tri[:,1]-tri[:,0],tri[:,2]-tri[:,0])
            parts[name] = parent,np.array(pivot),tri[np.linalg.norm(norm,axis=1)>1e-8]
    return parts


def read_tracks(path):
    frames = {}
    for line in Path(path).read_text().splitlines():
        model,tick,bone,*numbers = line.split()
        dx,dy,sx,syz,x,y,z,w = map(float,numbers)
        rotation = np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],
                             [2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],
                             [2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
        rotation *= (sx,syz,syz)
        frames.setdefault((IDS[int(model)],int(tick)),{})[bone] = (dx,dy,rotation)
    return frames


def group(parts,key):
    while key:
        if key.startswith('move_gear_'):
            return key
        if key.startswith('move_fb_door_'):
            return key.rsplit("_",2)[0]+("_l" if key.endswith("_-1") else "_r")
        key = parts[key][0]
    return ''


def posed(parts,key,frame):
    points = parts[key][2]
    while key:
        parent,pivot,_ = parts[key]
        if key.startswith(MOVING):
            if key not in frame:
                return None
            dx,dy,rotation = frame[key]
            points = (points-pivot) @ rotation.T + pivot + (dx,dy,0)
        key = parent
    return points


def bounds(tri):
    return tri,tri.min(1),tri.max(1)


def crossing(a,b):
    tri,lo,hi = a
    test,low,high = b
    near = ((high>=lo.min(0))&(low<=hi.max(0))).all(1)
    if not near.any():
        return False
    low,high,test = low[near],high[near],test[near]
    mask = (lo[:,None,0]<=high[None,:,0]) & (hi[:,None,0]>=low[None,:,0])
    for n in (1,2):
        mask &= (lo[:,None,n]<=high[None,:,n]) & (hi[:,None,n]>=low[None,:,n])
    i,j = mask.nonzero()
    return len(i)>0 and (pierces(tri[i],test[j]) or pierces(test[j],tri[i]))


def validate(model,tracks):
    parts = read(model)
    moving,body = {},{}
    for key,(_,_,tri) in parts.items():
        if not len(tri) or 'scar' in key or 'breakcap' in key or 'recess' in key:
            continue
        if group(parts,key):
            moving[key] = group(parts,key)
        elif tri[:,:,1].min()<3.1:
            body[key] = bounds(tri)
    failures = {}
    for t in range(81):
        frame = tracks[model,t]
        other = body.copy()
        sets = {}
        for key,owner in moving.items():
            tri = posed(parts,key,frame)
            if tri is not None:
                sets.setdefault(owner,[]).append(tri)
        for key,triangles in sets.items():
            obj = bounds(np.concatenate(triangles))
            for name,b in other.items():
                if crossing(obj,b):
                    failures.setdefault((key,name),[]).append(t)
            other[key] = obj
    print(model,{pair:(min(ts),max(ts)) for pair,ts in failures.items()} or 'OK',flush=True)
    return not failures


if __name__=='__main__':
    import sys
    tracks = read_tracks(sys.argv[1] if len(sys.argv)>1 else 'build/gear-tracks.txt')
    results = [validate(id,tracks) for id in IDS if not id.endswith('_ua')]
    if not all(results):
        raise SystemExit('Intersections found')
