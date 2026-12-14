"""Recess the animated panels and mirror their decorative surround on both display models."""
from pathlib import Path
import copy
import json
import math
import numpy as np
import finish

root = Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock'
projectile = root/'projectile/storm_shadow.geo.json'
plane = root/'vehicle/su_24m.geo.json'


def model(path):
    data = json.loads(path.read_text())
    return data, {b['name']: b for b in data['minecraft:geometry'][0]['bones']}


def tile(x, y, z, w, h, depth, colour):
    swatches = [(255, 0), (215, 94), (94, 0), (170, 0), (223, 114)]
    uv = {face: dict(uv=list(swatches[colour]), uv_size=[1, 1])
          for face in ('north', 'south', 'west', 'east', 'up', 'down')}
    return dict(origin=[x, y, z], size=[w, h, depth], uv=uv)


def mounted(cube, offset):
    result = copy.deepcopy(cube)
    for field in ('origin', 'pivot'):
        if field in cube:
            result[field] = [round(x+d, 6) for x, d in zip(cube[field], offset)]
    for face in result['uv'].values():
        face['uv'][1] += 640
    return result


g, parts = model(projectile)
aircraft, bones = model(plane)
def panel_mesh(sides, offset=(0, 0, 0), atlas=False):
    # A continuous rounded perimeter, joined rings and shared vertex normals.
    vertices, uv, faces = [], [], []
    def add(side, x, y, z):
        v = (side * (2.3496+x), 4.097+y, z)
        vertices.append([round(a+b, 6) for a,b in zip(v, offset)])
        u, t = 176 + (z+.59)*2.1, 110.5 + x*1.95
        uv.append([u/1024, 1-(640+t)/1024] if atlas else [u/256, 1-t/256])

    def face(i,j,k):
        faces.append((i,j,k) if side < 0 else (i,k,j))

    count = 32
    for side in sides:
        first = len(vertices)
        for z, scale in [(-.58,.72),(-.49,.86),(-.26,.97),(.05,1),(2,1),
                         (9,.95),(16,.88),(19.9,.82),(20.28,.79),(20.59,.71),
                         (20.84,.56),(21,.34),(21.06,.12)]:
            for n in range(count):
                a = math.tau*n/count
                # A softly flattened oval avoids sharp rectangular edges.
                x = 1.90*scale*math.cos(a)
                y = .283*scale*math.copysign(abs(math.sin(a))**.72, math.sin(a))
                add(side,x,y,z)
        last = len(vertices)-count
        for base in range(first,last,count):
            for n in range(count):
                i, j = base+n, base+(n+1)%count
                face(i,j,i+count)
                face(j,j+count,i+count)
        for n in range(1,count-1):
            face(first,first+n+1,first+n)
            face(last,last+n,last+n+1)
    v = np.array(vertices)
    normals = np.zeros_like(v)
    for f in faces:
        a,b,c = v[list(f)]
        normal = -np.cross(b-a,c-a)  # Bedrock reverses X during baking.
        normals[list(f)] += normal/np.linalg.norm(normal)
    normals /= np.linalg.norm(normals,axis=1)[:,None]
    return dict(normalized_uvs=True, positions=vertices, normals=normals.round(6).tolist(),
                uvs=uv, polys=[[[i,i,i] for i in f] for f in faces])


for side in (-1, 1):
    part = parts['move_panel_'+str(side)]
    part['pivot'][1] = 4.097
    part.pop('cubes', None)
    part['poly_mesh'] = panel_mesh([side])

# Keep the original nose stripe and omit the small side markings.
shell = parts['shell']['cubes'][0]
for face, uv in [('east', [135, 51]), ('west', [108, 66])]:
    shell['uv'][face] = dict(uv=uv, uv_size=[66, 15])
original = json.loads((root.parents[5]/'storm_shadow.geo.json').read_text())
band = next(b for b in original['minecraft:geometry'][0]['bones'] if b['name']=='band')
for cube, source in zip(parts['band']['cubes'], band['cubes']):
    cube['uv'] = source['uv']

# A continuous ramp and mitred shoulders replace the stepped outline.
floor = tile(-3.11, 3.696, -1.99, 6.22, .06, 5.84, 1)
spine = tile(-.10, 3.756, -1.99, .20, .694, 5.84, 1)
bridge = tile(-1.96, 4.45, -2.04, 3.92, .21, 5.80, 2)
parts['caps']['cubes'][13:15] = [floor, spine]
trim = [
    tile(-1.96, 3.696, -5.84, 3.92, .964, 3.80, 2),
    tile(-1.71, 4.66, -5.84, 3.42, .24, 9.40, 3),
    tile(-.86, 4.90, -.24, 1.72, .018, 1.74, 1),
    tile(-.63, 4.918, 0, 1.26, .012, 1.26, 2),
]
def bevel(origin, size, pivot, rotation, colour):
    c = tile(*origin, *size, colour)
    c.update(pivot=pivot, rotation=rotation)
    trim.append(c)

bevel([-1.71, 3.58, -9.43], [3.42, 1.32, 3.59], [0, 4.90, -5.84], [20, 0, 0], 3)
bevel([-1.71, 4.67, 3.56], [3.42, .23, .322], [0, 4.90, 3.56], [-48, 0, 0], 3)
for sign in (-1, 1):
    x = sign*1.71
    bevel([x if sign>0 else x-.342, 4.737, -5.84], [.342, .163, 9.40],
          [x, 4.9, 0], [0, 0, sign*44], 4)
    bevel([x if sign>0 else x-.25, 3.62, -8.67], [.25, 1.04, 2.83],
          [x, 4.66, -5.84], [20, 0, 0], 2)
parts['wings']['cubes'] = [bridge] + trim

parts['prow'].pop('cubes', None)
parts['prow']['poly_mesh'] = finish.prow()
parts['tail'].pop('cubes', None)
tail = copy.deepcopy(next(b for b in original['minecraft:geometry'][0]['bones'] if b['name']=='tail'))
for c in tail['cubes']:
    for field in ('size','origin','pivot'):
        c[field]=[round(v*1.32,6) for v in c[field]]
parts['tail']['poly_mesh'] = finish.fins(tail['cubes'])
parts['caps']['cubes'] = parts['caps']['cubes'][:15]+finish.detailing(tile)

for name, store in bones.items():
    if name.startswith('move_fb_store_'):
        store['poly_mesh'] = finish.combine(parts.values(), store['pivot'])
        store['cubes'] = [mounted(c, store['pivot']) for b in parts.values() for c in b.get('cubes',[])]

for path, data in ((projectile, g), (plane, aircraft)):
    path.write_text(json.dumps(data, separators=(',', ':')))
