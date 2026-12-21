"""Rebake speed brakes from the original painted skins. Run from Standalone."""
import gzip
import io
import struct
import subprocess
import numpy as np
from airframe import parts, save, root


def load(model, revision='f216aa762396b47b518e6a72fd7d868bd8343161'):
    path = root / 'aircraft' / (model + '.mesh')
    data = (subprocess.check_output(['git', 'show', revision+':NeoForge/Standalone/' + str(path)])
            if revision else path.read_bytes())
    stream = io.BytesIO(gzip.decompress(data))

    def unpack(fmt):
        return struct.unpack(fmt, stream.read(struct.calcsize(fmt)))

    def string():
        return stream.read(unpack('>H')[0]).decode()

    for _ in range(unpack('>i')[0]):
        name, parent = string(), string()
        *pivot, material, count = unpack('>3fii')
        vertices = np.frombuffer(stream.read(count * 36), '>f4').reshape(-1, 9).astype(float)
        if name != 'move_fb_brake':
            parts[name] = [parent, pivot, material, vertices]


def split(poly, axis, offset):
    """Split at a plane, interpolating the stock UVs along every cut edge."""
    inside, outside = [], []
    a = poly[-1]
    da = a[:3] @ axis - offset
    for b in poly:
        db = b[:3] @ axis - offset
        if da * db < 0:
            point = a + (b-a) * (da/(da-db))
            inside.append(point)
            outside.append(point)
        if db >= 0:
            inside.append(b)
        if db <= 0:
            outside.append(b)
        a, da = b, db
    return inside, outside


def triangles(poly):
    for i in range(1, len(poly)-1):
        a,b,c = poly[0],poly[i],poly[i+1]
        if np.linalg.norm(np.cross(b[:3]-a[:3], c[:3]-a[:3])) > 1e-9:
            yield np.array([a,b,c,c])


def cut(key, planes, select, required=True):
    source = parts[key]
    fixed, door = [], []
    quads = source[3].reshape(-1,4,9)
    active = np.ones(len(quads),dtype=bool)
    for axis,d in planes:
        active &= (quads[:,:,:3] @ axis).max(1)>d
    if not required and not active.any():
        return []
    for enabled,quad in zip(active,quads):
        if not enabled or not select(quad):
            fixed.append(quad)
            continue
        for tri in triangles(quad):
            inner = tri[:3]
            for axis, d in planes:
                inner, outer = split(inner, axis, d)
                fixed.extend(triangles(outer))
                if len(inner) < 3:
                    break
            door.extend(triangles(inner))
    source[3] = np.concatenate(fixed) if fixed else np.empty((0,9))
    assert door or not required, key
    return door


def shade(vertices, depth, factor):
    result = vertices.copy()
    result[:,1] += depth
    rgb = result[:,8].astype(int)[:,None] >> [16,8,0] & 255
    result[:,8] = (rgb*factor).astype(int) @ [65536,256,1]
    return result


def skin(key, name, z, end, width, direction, floor=0):
    # Clip both sides at matching stations, keeping a continuous hinge.
    planes = [([0,0,1],z),([0,0,-1],-end),([0,1,0],floor)]
    for (a,l,r),(b,u,v) in zip(width,width[1:]):
        left,right = (u-l)/(b-a),(v-r)/(b-a)
        planes += [([1,0,-left],l-a*left),([-1,0,right],-r+a*right)]
    door = cut(key, planes, lambda q: q[:,6].mean()*direction > .27 and
               (not key.startswith("pilot_intake") or np.ptp(q[:,2])>4))
    hinge = [p for q in door for p in q if abs(p[2]-z)<1e-5]
    y = max(p[1]*direction for p in hinge)*direction
    shell, well, edges = [], [], {}
    for q in door:
        shell.extend((q,shade(q[[2,1,0,0]],-.032*direction,.56)))
        shell[-1][:,5:8] *= -1
        well.append(shade(q,-.074*direction,.31))
        for a,b in zip(q[:3],q[[1,2,0]]):
            edge = tuple(sorted((tuple(a[:3].round(5)),tuple(b[:3].round(5)))))
            if edge in edges:
                del edges[edge]
            else:
                edges[edge] = (a,b)
    for a,b in edges.values():
        for target,depth,factor in [(shell,.032,.72),(well,.074,.45)]:
            edge = shade(np.array([a,b,b,a]),0,factor)
            edge[2:,1] -= depth*direction
            normal = np.cross(edge[1,:3]-edge[0,:3],edge[2,:3]-edge[0,:3])
            if np.linalg.norm(normal)>1e-9:
                edge[:,5:8] = normal/np.linalg.norm(normal)
                target.append(edge)
    parts[key][3] = np.vstack([parts[key][3],*well])
    parts['move_fb_brake_'+name] = [key,(0,y,z),parts[key][2],np.concatenate(shell)]


def dorsal():
    # The spine is made of overlapping boxes. Sample only the exposed layer:
    # internal shelves and their end caps must never rise along with the panel.
    key = 'pilot_shell_body'
    quads = parts[key][3].reshape(-1,4,9)
    tri = quads[:,[0,1,2,0,2,3]].reshape(-1,3,9)
    tri = tri[(tri[:,:,1].max(1)>2.9)&(tri[:,:,2].max(1)>.16)&(tri[:,:,2].min(1)<2.46)]
    a,b,c = tri.transpose(1,0,2)
    d,e = b-a,c-a
    det = d[:,0]*e[:,2]-e[:,0]*d[:,2]

    def sample(x,z):
        denom = np.where(abs(det)<1e-8,1,det)
        u = ((x-a[:,0])*e[:,2]-(z-a[:,2])*e[:,0])/denom
        v = ((z-a[:,2])*d[:,0]-(x-a[:,0])*d[:,2])/denom
        valid = (u>=-1e-6)&(v>=-1e-6)&(u+v<=1.000001)&(abs(det)>1e-8)
        assert valid.any()
        p = a+d*u[:,None]+e*v[:,None]
        return p[np.argmax(np.where(valid,p[:,1],-100))]

    rows = []
    for z in np.linspace(.18,2.42,19):
        w = np.interp(z,[.18,.55,1.98,2.42],[.20,.50,.50,.28])
        rows.append([sample(x,z) for x in np.linspace(-w,w,13)])
    grid = np.array(rows)
    panel,seat = [],[]
    for i in range(len(grid)-1):
        for j in range(len(grid[0])-1):
            q = grid[[i,i+1,i+1,i],[j,j,j+1,j+1]].copy()
            x,y,z = q[:,:3].mean(0)
            q[:,3:5] = sample(x,z)[3:5]
            normal = np.cross(q[1,:3]-q[0,:3],q[3,:3]-q[0,:3])
            q[:,5:8] = normal/np.linalg.norm(normal)
            panel.append(q)
            back = shade(q[::-1],-.045,.57)
            back[:,5:8] *= -1
            panel.append(back)
            seat.append(shade(q,.009,.42))
            for k,edge in enumerate([j==0,i==len(grid)-2,j==len(grid[0])-2,i==0]):
                if edge:
                    a1,b1 = k,(k+1)%4
                    wall = shade(q[[a1,b1,b1,a1]],0,.73)
                    wall[2:,1] -= .045
                    panel.append(wall)
    parts['move_fb_brake_upper'] = [key,(0,grid[0,6,1],.18),0,np.concatenate(panel)]
    parts['move_fb_recess'] = [key,(0,0,0),0,np.concatenate(seat)]


def falcon(side):
    # The original F-16 extends single triangles across all damage zones.
    # Split the outer skin and aileron where WingDamage.FALCON sheds the tip.
    sign = -1 if side=='l' else 1
    outer = []
    for stem in ('move_fb_flex_', 'leading_edge_', 'move_fb_ail_'):
        parent = stem+side
        tip = cut(parent,[([sign,0,0],3.80)],lambda q: True)
        if stem=='move_fb_ail_':
            parts['move_fb_ailbreak_'+side] = [parent,(0,0,0),0,np.concatenate(tip)]
        else:
            outer.extend(tip)
    parts['move_fb_break_'+side] = ['move_fb_flex_'+side,(0,0,0),0,np.concatenate(outer)]
    # Bisect the entire tapered tail fairing, including its outboard wall.
    key = 'aft_fairing_'+side
    for direction,name in [(1,'upper'),(-1,'lower')]:
        door = cut(key, [([0,0,1],6.10),([0,direction,0],direction*2.31)], lambda q: True)
        flat = [q for q in door if np.ptp(q[:,1]) < 1e-6 and abs(q[0,1]-2.31)>.05]
        for q in flat:
            inside = shade(q[[2,1,0,0]],2.31-q[0,1],.46)
            inside[:,5:8] *= -1
            door.append(inside)
        parts['move_fb_brake_'+name+'_'+side] = [key,(0,2.31+direction*.08,6.1),0,np.concatenate(door)]


if __name__ == '__main__':
    for model in ['mig_29','su_24m','su_30','su_33','su_34','f16c']:
        load(model)
        if model == 'mig_29':
            for name,d,w in [('upper',1,.356),('lower',-1,.28)]:
                skin('pilot_shell_body',name,5.91,6.84,[(5.91,-w,w),(6.84,-.094,.094)],d)
        if model == 'su_24m':
            for side,l,r in [('l',-1.42,-.83),('r',.83,1.42)]:
                skin('pilot_intake_'+side,'lower_'+side,-1.46,.14,[(-1.46,l,r),(.14,l,r)],-1)
        if model in ('su_30','su_33'):
            dorsal()
        if model == 'f16c':
            for side in 'lr':
                falcon(side)
        save(model)
