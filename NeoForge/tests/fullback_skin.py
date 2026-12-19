"""Sample the painted surfaces on both sides of the packaged Su-34 models."""
import io
import json
from pathlib import Path
import sys
import zipfile

import numpy as np
from PIL import Image


def surface(mesh, sign, y, z):
    # Intersect a side-view ray with the outermost painted triangle.
    points = np.asarray(mesh['positions'])
    uv = np.asarray(mesh['uvs'])
    hits = []
    for face in mesh['polys']:
        pos = points[[i for i,_,_ in face]]
        if pos[:,1].min()>y or pos[:,1].max()<y or pos[:,2].min()>z or pos[:,2].max()<z:
            continue
        coords = uv[[k for _,_,k in face]]
        for j in range(1,len(face)-1):
            tri = pos[[0,j,j+1]]
            basis = np.vstack((tri[:,1:].T, np.ones(3)))
            if abs(np.linalg.det(basis)) < 1e-8:
                continue
            weights = np.linalg.solve(basis, [y,z,1])
            if min(weights) >= -1e-6:
                hits.append((sign*(weights @ tri[:,0]), weights @ coords[[0,j,j+1]]))
    depth, (u,v) = max(hits,key=lambda hit:hit[0])
    assert depth>0 and 0<=u<1 and 0<v<=1
    return depth, u, v


def side_pixel(mesh, sign, y, z):
    _, u, v = surface(mesh, sign, y, z)
    return image.getpixel((int(u*image.width), int((1-v)*image.height)))


def red(pixel):
    r,g,b,a = pixel
    assert a==255
    return r>g+60 and r>b+50


def check_cockpit(bones):
    source=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle/su_34.geo.json'
    native=json.loads(source.read_text())['minecraft:geometry'][0]
    original={b['name']:b for b in native['bones']}
    eye=np.array(bones['move_fb_eye']['pivot'])
    fit=eye[0]/-5.408
    assert 0<fit<1
    offset=eye-fit*np.array([-5.408,62.56,-78.96])
    # The smoothed windscreen retains the low Ash profile and centre bar.
    glass=np.array(bones['move_fb_glass']['poly_mesh']['positions'])
    assert glass[:,1].max()<65 and glass[:,2].min()<-111
    assert bones['pilot_glass_frame']['poly_mesh']['polys']
    for name in ('pilot_panel','pilot_side_consoles','seat_left','seat_right','move_fb_displays'):
        expected=original[name]['cubes']
        actual=bones[name]['cubes']
        assert len(actual)==len(expected)
        for a,b in zip(actual,expected):
            assert np.allclose(a['origin'],fit*np.array(b['origin'])+offset)
            assert np.allclose(a['size'],fit*np.array(b['size']))
            if name=='move_fb_displays':
                for face in b['uv'].values():
                    face['uv'][0]*=2
                    face['uv_size'][0]*=2
            assert a['uv']==b['uv']


for path in sys.argv[1:]:
    with zipfile.ZipFile(path) as archive:
        root='assets/flightblocks/'
        image=Image.open(io.BytesIO(archive.read(root+'textures/bedrock/vehicle/su_34.png'))).convert('RGBA')
        geo=json.loads(archive.read(root+'models/bedrock/vehicle/su_34.geo.json'))['minecraft:geometry'][0]
        assert image.size==(geo['description']['texture_width'],geo['description']['texture_height'])
        bones={b['name']:b for b in geo['bones']}
        if image.width==2048:
            check_cockpit(bones)
        body=bones['pilot_shell_body']['poly_mesh']
        for sign,side in ((1,'l'),(-1,'r')):
            # The Ash sill sits lower, with a smaller stencil beneath it.
            ash=image.width==2048
            y,r=(45,3.2) if ash else (45.8,3.94)
            assert not red(side_pixel(body,sign,y,-91+sign*r))
            assert red(side_pixel(body,sign,y,-91-sign*r))
            fin=bones['pilot_fin_'+side]['poly_mesh']
            assert red(side_pixel(fin,sign,78,100))
            assert not red(side_pixel(fin,sign,66,100))
        print(path, 'Su-34 side numbers and both fin insignia OK')
