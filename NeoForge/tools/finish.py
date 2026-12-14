"""Surface modelling shared by the game and the editable Blockbench project."""
from math import sin, cos, pi, copysign
from pathlib import Path
import json
import numpy as np


def mesh():
    return dict(normalized_uvs=True, positions=[], normals=[], uvs=[], polys=[])


def loft(out, rings, texture):
    """Join outline loops with smooth sides, sharp, flat end faces and welded vertices."""
    v = np.asarray(rings)
    count, width, _ = v.shape
    start = len(out['positions'])
    out['positions'].extend(v.reshape(-1,3).round(6).tolist())
    out['uvs'].extend([[u/256, 1-y/256] for u,y in texture])
    faces = []
    for row in range(count-1):
        for j in range(width):
            a, b = row*width+j, row*width+(j+1)%width
            faces += [(a,b,a+width),(b,b+width,a+width)]
    for j in range(1,width-1):
        last = (count-1)*width
        faces += [(0,j+1,j),(last,last+j,last+j+1)]
    f = np.array(faces)
    p = v.reshape(-1,3)
    a,b,c = p[f].transpose(1,0,2)
    if np.sum(np.cross(b-a,c-a)*a) > 0:
        f = f[:,::-1]  # Bedrock reverses X
    a,b,c = p[f].transpose(1,0,2)
    norm = -np.cross(b-a,c-a)
    norm /= np.linalg.norm(norm,axis=1)[:,None]
    smooth = np.zeros_like(p)
    sides = 2*width*(count-1)
    for indices in f[:sides].T:
        np.add.at(smooth,indices,norm[:sides])
    smooth /= np.linalg.norm(smooth,axis=1)[:,None]
    assert np.isfinite(smooth).all()
    base = len(out['normals'])
    out['normals'].extend(smooth.round(6).tolist())
    out['normals'].extend(norm[-2:].round(6).tolist())
    for i,face in enumerate(f.tolist()):
        out['polys'].append([[start+j,base+(j if i<sides else len(p)+i%2),start+j] for j in face])


def rounded(x, exponent):
    return copysign(abs(x)**exponent,x)


def prow():
    out = mesh()
    rings, tex = [], []
    for z, w, h, power in [
        (-42.22,.84,.64,.84),(-42.12,1.04,.81,.76),(-41.78,1.27,1.04,.68),
        (-41.36,1.42,1.18,.62),(-40.25,1.76,1.45,.56),(-38.4,2.29,1.93,.48),
        (-35.3,3.10,2.61,.39),(-33,3.59,3.01,.32),(-31,3.86,3.25,.25),
        (-28,4.14,3.52,.19),(-25.344,4.356,3.696,.16)]:
        row=[]
        for i in range(40):
            a=i*pi/20
            row.append([w*rounded(cos(a),power),h*rounded(sin(a),power),z])
            # Stay within the grey top and side panels of the original atlas.
            tex.append((7+5*cos(a), 10+(z+42.22)*4.8))
        rings.append(row)
    loft(out,rings,tex)
    return out


def fins(cubes):
    out=mesh()
    for c in cubes:
        x,y,z = np.radians(c['rotation'])
        rx=np.array([[1,0,0],[0,cos(x),sin(x)],[0,-sin(x),cos(x)]])
        ry=np.array([[cos(y),0,sin(y)],[0,1,0],[-sin(y),0,cos(y)]])
        rz=np.array([[cos(z),sin(z),0],[-sin(z),cos(z),0],[0,0,1]])
        axis=int(c['size'][1]>c['size'][0])
        sign=np.sign(c['pivot'][axis])
        rings, tex=[],[]
        for t,scale in [(-1,.94),(-.91,1),(-.35,.98),(.56,.87),(.85,.82),
                        (.93,.79),(.97,.73),(.993,.61),(1,.49)]:
            row=[]
            for j in range(20):
                a=j*pi/10
                v=np.array([0.,0.,rounded(cos(a),.68)*scale])
                v[axis]=sign*t
                v[1-axis]=rounded(sin(a),.56)*scale
                row.append(c['pivot']+rz@ry@rx@(v*c['size']*.5))
                tex.append((103+8*t,110+3.1*cos(a)))
            rings.append(row)
        loft(out,rings,tex)
    return out


def combine(parts,offset):
    out=mesh()
    for b in parts:
        if 'poly_mesh' not in b: continue
        m=b['poly_mesh']
        shifts=[len(out[k]) for k in ('positions','normals','uvs')]
        out['positions'].extend((np.array(m['positions'])+offset).round(6).tolist())
        out['normals'].extend(m['normals'])
        out['uvs'].extend([[u/4, .125+v/4] for u,v in m['uvs']])
        out['polys'].extend((np.array(m['polys'])+shifts).tolist())
    return out


def detailing(tile):
    # Recessed-looking seams and broken highlights in the existing palette.
    details=[]
    for z in (-16.4, 12.6, 20.25):
        for dz,colour in ((0,1),(.12,3)):
            details.append(tile(-3.82,3.696,z+dz,7.64,.018,.105,colour))
            for x in (-4.375,4.356):
                details.append(tile(x,-3.18,z+dz,.019,6.36,.105,colour))
    for sign in (-1,1):
        x=-4.374 if sign<0 else 4.356
        for y in (-1.84,1.9):
            details.append(tile(x,y,-15.9,.018,.075,27.92,2))
        for i in range(8):
            z=-14.6+i*3.59
            details.append(tile(x,1.48,z,.018,.14,.15,1))
            if i%3==0:
                details.append(tile(x,1.65,z+.26,.018,.061,.55,3))
        for z,length in [(-21.2,1.31),(-12.4,.74),(-11.39,.27),(8.2,1.24),(9.72,.49),(17.4,.88)]:
            details.append(tile(sign*3.63-.052,3.696,z,.104,.016,length,4))
    return details


def blend_roots(vehicles):
    """Blend vertex lighting across the upper root without moving a hinge or a UV."""
    for path in vehicles.glob('*.geo.json'):
        data=json.loads(path.read_text())
        meshes=[b['poly_mesh'] for b in data['minecraft:geometry'][0]['bones']
                if b['name'].startswith(('pilot_shell_body','pilot_intake_','pilot_fairing_','pilot_wing_'))]
        points, normals, refs=[],[],[]
        for m in meshes:
            m['normals']=[]
            for face in m['polys']:
                p=np.array([m['positions'][j] for j,_,_ in face])
                n=-np.cross(p[1]-p[0],p[2]-p[0])
                if np.linalg.norm(n)<1e-10: n=np.array([0.,1.,0.])
                n/=np.linalg.norm(n)
                for corner,q in zip(face,p):
                    corner[1]=len(m['normals'])
                    m['normals'].append(n.round(6).tolist())
                    if 5<abs(q[0])<43 and 33<q[1]<55 and abs(q[2])<92 and abs(n[1])>.32:
                        points.append(q)
                        normals.append(n)
                        refs.append((m,corner[1]))
        pos,normal=np.array(points),np.array(normals)
        for (m,j),q,n in zip(refs,pos,normal):
            dist=np.sum(((pos-q)/[8,4,14])**2,axis=1)
            weight=np.maximum(0,1-dist)**2 * np.maximum(0,normal@n-.48)
            result=n*.25+weight@normal/weight.sum()
            m['normals'][j]=(result/np.linalg.norm(result)).round(6).tolist()
        path.write_text(json.dumps(data,separators=(',',':')))


if __name__=='__main__':
    blend_roots(Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle')
