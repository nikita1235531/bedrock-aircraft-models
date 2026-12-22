"""Final mesh pass for the 0.9.14 airframes. Run from Standalone with Java 21 on PATH."""
import io
import subprocess
import numpy as np
from PIL import Image
from airframe import parts, root, save
from airbrakes import load, split, triangles

SOURCE = '17a3612ab5274f0fac04e57436ecd56a5d4c2d3a'
# Two points on the leading edge (span, height, longitudinal), distance to
# the full thickness section, remaining thickness at the lip, affected joints.
PROFILES = {
    'mig_29': ((2.062,2.61,-1.356), (5.717,2.466,2.101), .13,.78, ('pilot_wing','move_fb_break')),
    'su_24m': ((3,2.89,1.546), (8.877,2.83,4.422), .14,.78, ('move_fb_sweep','move_fb_break')),
    'su_30': ((2.226,2.803,-.375), (5.875,2.803,2.171), .205,.27, ('pilot_wing','move_fb_fold')),
    'su_33': ((2.284,2.803,-.375), (5.875,2.803,2.131), .205,.27, ('pilot_wing','move_fb_fold')),
    'su_34': ((2.115,2.852,-.500), (5.875,2.852,2.248), .205,.27, ('pilot_wing','move_fb_fold')),
    'rafale_c': ((1.22,2.408,-2.49), (2.5,2.408,-.8), .095,.46, ('move_fb_flex','move_fb_midwing','move_fb_break')),
    'f16c': ((1.04,2.397,-1.47), (3.8,2.397,.611), .135,.32, ('leading_edge','move_fb_break')),
    'f22': ((1.836,2.642,-2.237), (3.9,2.642,-.256), .175,.35, ('move_fb_flex','move_fb_midwing','move_fb_break')),
}


def paint_mask(model):
    path = root / 'textures/bedrock/vehicle' / (model+'.png')
    image = subprocess.check_output(['git', 'show', SOURCE+':NeoForge/Standalone/'+str(path)])
    return np.asarray(Image.open(io.BytesIO(image)).convert('RGBA'))[:,:,3] >= 26


def fit_uv(v, mask):
    """Clamp UVs leaking over a packed island edge, including sub-texel strips.
    Both liveries of the two shared models must work with identical coordinates.
    """
    size = np.array(mask.shape[::-1])
    uv = v.reshape(-1,4,9)[:,:,3:5]
    pixels = uv*size
    a = np.clip(np.floor(pixels.min(1)).astype(int),0,size-1)
    b = np.clip(np.floor(pixels.max(1)).astype(int),0,size-1)
    for coords,lo,hi in zip(uv,a,b):
        x,y = lo
        r,s = hi
        if mask[y:s+1,x:r+1].all():
            continue
        # A thin diagonal can leak on two sides at once. Search the nearby
        # painted rectangles, minimising the total displacement in atlas pixels.
        def options(axis):
            start,end = lo[axis],hi[axis]
            pos = coords[:,axis]*size[axis]
            choices = []
            for i in range(max(start-2,0),min(start+3,size[axis])):
                for j in range(max(end-2,i),min(end+3,size[axis])):
                    target = np.clip(pos,i+.055,j+.945)
                    choices.append((np.sum((pos-target)**2),i,j,target))
            return sorted(choices,key=lambda c:c[0])

        best = np.inf
        rows = options(1)
        for dx,x,r,u in options(0):
            if dx >= best:
                break
            for dy,y,s,w in rows:
                if dx+dy >= best:
                    break
                if mask[y:s+1,x:r+1].all():
                    best = dx+dy
                    coords[:,0] = u/size[0]
                    coords[:,1] = w/size[1]
                    break


def profile(v, spec, side):
    """Split the original textured triangles before rounding the edge in place."""
    (x,y,z),(end,h,d),width,lip,_ = spec
    slope = (d-z)/(end-x)
    axis = np.array([-side*slope,0,1])
    offset = z-slope*x
    result = []
    for q in v.reshape(-1,4,9):
        dist = q[:,:3] @ axis - offset
        if dist.min() >= width or dist.max() < -.025:
            result.append(q)
            continue
        for tri in triangles(q):
            poly = tri[:3]
            bands = []
            for limit in (width,width*.34,-.025):
                rear,fore = split(poly,axis,offset+limit)
                bands.extend(triangles(rear))
                poly = fore
                if len(poly)<3:
                    break
            bands.extend(triangles(poly))
            for cut in bands:
                middle = y+(side*cut[:,0]-x)*(h-y)/(end-x)
                f = cut[:,:3]@axis-offset
                fraction = np.interp(f,[-.025,-.002,width*.34,width],[1,lip,lip+(1-lip)*.71,1])
                if np.allclose(fraction,1):
                    result.append(cut)
                    continue
                cut[:,1] = middle+(cut[:,1]-middle)*fraction
                normal = np.cross(cut[1,:3]-cut[0,:3],cut[2,:3]-cut[0,:3])
                if np.linalg.norm(normal)>1e-10:
                    if normal@cut[0,5:8]<0:
                        normal = -normal
                    cut[:,5:8] = normal/np.linalg.norm(normal)
                    result.append(cut)
    return np.concatenate(result)


def radome(v, end):
    # Old islands for thin wedges sampled adjacent engine and camo pixels.
    # Map to a free patch of the original atlas, keeping the existing silhouette.
    result = []
    for q in v.reshape(-1,4,9):
        if q[:,2].min() >= end:
            result.append(q)
            continue
        for tri in triangles(q):
            rear,nose = split(tri[:3],np.array([0,0,1]),end)
            result.extend(triangles(rear))
            for piece in triangles(nose):
                x,y,z = piece[:,:3].T
                piece[:,3] = (154+240*np.clip((z+10.8)/(end+10.8),0,1))/1028
                piece[:,4] = (570+39*(y-2.61))/1028
                result.append(piece)
    return np.concatenate(result)


def clean(v):
    # Keep one copy of coincident internal walls. Meshes render without culling.
    q = v.reshape(-1,4,9)
    edges = q[:,1:,:3]-q[:,:1,:3]
    area = np.linalg.norm(np.cross(edges[:,:-1],edges[:,1:]),axis=2).sum(1)
    q = q[area>1e-10]
    unique = {}
    for face in q:
        key = tuple(sorted(set(map(tuple,face[:,:3]))))
        unique.setdefault(key,face)
    return np.concatenate(list(unique.values()))


def build(model):
    load(model, SOURCE)
    spec = PROFILES[model]
    mask = paint_mask(model)
    if model in ('mig_29','su_24m'):
        mask &= paint_mask(model+'_ua')
    if model in ('su_30','su_33'):
        mask[526:615,146:408] = True  # dedicated radome island
    if model=='su_33':
        mask[436:468,935:985] = True  # stars on a transparent ground
    for key,part in parts.items():
        v = part[3]
        if part[2] or not len(v) or 'scar' in key or 'breakcap' in key:
            continue
        if model in ('mig_29','su_24m','su_30','su_33','su_34'):
            fit_uv(v,mask)
        if not key.startswith(('pilot_shell_body','pilot_intake_','pilot_fin_', 'pilot_fairing_',
                'pilot_wing_', 'move_fb_', 'duct_', 'airframe', 'rails_', 'leading_edge_')):
            continue
        if key == 'pilot_shell_body' and model in ('su_30','su_33'):
            v = radome(v,-7.18 if model=='su_30' else -7.225)
        stem,_,side = key.rpartition('_')
        if model=='f22' and key=='airframe':
            # Widen just the cheek of the stationary skin, short of the liner.
            x,y,z = v[:,:3].T
            for station, before, after in ((-4.05,.824,.874),(-3.46,.805,.852)):
                joint = np.isclose(z,station) & np.isclose(np.abs(x),before) & (y>2.6)
                assert joint.any()
                x[joint] = np.sign(x[joint])*after
        if model=='su_33' and stem=='move_fb_flap':
            # Narrow the gap without moving the hinge or touching the fin.
            x = np.abs(v[:,0])
            v[:,0] = np.sign(v[:,0]) * np.where(x<2.22, 2.156+(x-2.167)*.27, x)
        if stem in spec[-1] and side in ('l','r'):
            v = profile(v,spec,1 if side=='r' else -1)
        part[3] = clean(v)
    save(model)


if __name__ == '__main__':
    for model in PROFILES:
        build(model)
    subprocess.run(["java", "tools/FleetAtlas.java", SOURCE, *PROFILES], check=True)
