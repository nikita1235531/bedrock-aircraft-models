"""Repaint the 0.9.47 vehicle atlases from their existing mesh UVs.
Run in Standalone with Python 3.10+, Pillow and NumPy. Keep the two
Su-24 skins available: a small shared dial strip must survive the bake.
"""
from pathlib import Path
import math
import sys
import json

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
TEXTURES = ROOT / 'resources/assets/flightblocks/textures'
VEHICLES = TEXTURES / 'bedrock/vehicle'
# Plan scale, base, shadow patches, light patches, nose cone, wing insignia
# station (distance from centre line in UV pixels), radius.
SCHEMES = {
    'mig_29': (49, '939b9e', '7e8b8b', 'a3adaf', '70787f', 195, 17),
    'mig_29_ua': (49, '8a9eaf', '53677e', 'c5d2d7', '626f7b', 195, 16),
    'su_24m': (40, 'a3adb9', '969fab', 'adb7c1', 'e4e6dc', 251, 17),
    'su_24m_ua': (40, '91979c', '636c77', 'cbd0d1', 'd4d7cf', 251, 16),
    'su_30': (44, '535e69', '424952', '656e77', 'dadeda', 216, 18),
    'su_33': (44, '8fc0d9', '589ec4', 'b8d7e4', 'e0e5e3', 216, 18),
    'su_34': (40, '45495a', '363b49', '525968', 'e3e5e3', 189, 18),
    'rafale_c': (40, '929aa2', '868f99', '9da5ab', '838990', 133, 12),
    'f16c': (56, '636d79', '525d6b', '75808c', '474f59', 151, 12),
    'f22': (48, '929dab', '737f90', 'b2bcc5', 'aaafb6', 193, 16),
}


def parts(model):
    src = ROOT / 'airframes/aircraft' / (model + '.geo.json')
    for b in json.loads(src.read_text())['minecraft:geometry'][0]['bones']:
        mesh = b.get('poly_mesh')
        if not mesh or not mesh['polys']:
            continue
        uv = np.array(mesh['uvs']) * [1024, -1024] + [0, 1024]
        yield b['name'], [uv[[v[2] for v in face]] for face in mesh['polys']]


def rgb(s):
    return tuple(bytes.fromhex(s))


def surface(name, base, dark, light):
    # Big broken islands and pixel-sized changes of paint, no repeating tile.
    rng = np.random.default_rng(sum((i+1)*ord(c) for i, c in enumerate(name)))
    ua = name.endswith('_ua')
    def field(w, h, step):
        small = Image.fromarray(rng.normal(size=(h,w)).astype('f'))
        grid = small.resize((1024//step,1024//step),Image.Resampling.BICUBIC)
        return np.asarray(grid.resize((1024,1024), Image.Resampling.NEAREST))
    step = 8 if ua else 3
    a = field(13, 10, step) + field(27, 24, step)*.33
    if ua:
        a += field(68, 61, step)*.46
    # Carry the centre paint round the top/side projection boundary.
    # Vary the edge of the central area to avoid a band across the wings.
    y,x = np.ogrid[:1024,:1024]
    blend = np.clip((np.abs(y-360)-27-field(12,10,step)*8)/50,0,1)
    blend[760:] = 0
    a = a*blend + a[360]*(1-blend)
    index = np.where(a < -.55, 1, np.where(a > .65, 2, 0))
    paint = np.array([base,dark,light], dtype=int)[index]
    if name == 'su_34':
        # The belly shares its UVs with the back. Fade the turquoise
        # lower side into graphite instead of a bright line at the join.
        stripe = np.clip(1-abs(y-927)/17,0,1)[...,None]*.52
        paint = (paint*(1-stripe)+np.array(rgb('75adbe'))*stripe).astype(int)
    if name == 'f16c':
        paint[840:, :405] = rgb('88929a')
    noise = np.clip(np.round(field(105, 88, 3)*2.1), -5, 5).astype(int)
    return Image.fromarray((paint + noise[...,None]).astype('uint8'))


def stamp(draw, name, x, y, r, fin=False):
    if name in ('f22','f16c') and fin:
        # Mirrored fin UVs: bars and badge instead of backwards lettering.
        draw.polygon([(x-17,y-13),(x+17,y-13),(x+12,y+7),(x,y+18),(x-12,y+7)],'#414d5c')
        draw.polygon([(x-11,y+7),(x,y-11),(x+11,y+7),(x,y+2)],'#c4cbd0')
        return
    if name.endswith('_ua') or name == 'rafale_c':
        if fin and name.endswith('_ua'):
            draw.rectangle((x-25,y-16,x+25,y),'#225c9f')
            draw.rectangle((x-25,y,x+25,y+15),'#ebbd38')
            return
        colors = ['#e7b939','#215b9a'] if name.endswith('_ua') else ['#c24143','#ecede7','#224c7b']
        for j,color in enumerate(colors):
            t = r-round(j*r/len(colors))
            draw.ellipse((x-t,y-t,x+t,y+t),color)
        return
    usa = name in ('f16c','f22')
    if usa:
        draw.rectangle((x-5,y-r-6,x+5,y+r+6),'#475463')
        draw.rectangle((x-3,y-r-5,x+3,y+r+5),'#b2bcc5')
        draw.ellipse((x-r,y-r,x+r,y+r),'#475463')
        r -= 2
    for radius,color in ([(r,'#bfc9ce')] if usa else
                         [(r+2,'#682e32'),(r+1,'#eee8df'),(r,'#bf3635')]):
        pts = []
        for j in range(10):
            angle = j*math.pi/5 - (math.pi/2 if fin else math.pi)
            size = radius*(.44 if j%2 else 1)
            pts.append((round(x+math.cos(angle)*size),round(y+math.sin(angle)*size)))
        draw.polygon(pts,color)


def bake(name):
    model = name.removesuffix('_ua')
    scale,main,low,high,nose,station,radius = SCHEMES[name]
    base, dark, light = map(rgb,(main,low,high))
    im = surface(name,base,dark,light)
    d = ImageDraw.Draw(im, 'RGBA')
    meshes = dict(parts(model))
    ink = (12,21,32)
    white = (241,244,238)

    def seam(points, alpha=76, bolts=False):
        pts = [(round(x),round(y)) for x,y in points]
        d.line([(x+1,y+1) for x,y in pts],white+(43,))
        d.line(pts,ink+(alpha,))
        if bolts:
            for (x,y),(xx,yy) in zip(pts,pts[1:]):
                length = math.hypot(xx-x,yy-y)
                for j in range(4,int(length),7):
                    d.point((round(x+2+j*(xx-x)/length),round(y+2+j*(yy-y)/length)),ink+(127,))

    def hatch(x,y,w,h,slats=False):
        d.rounded_rectangle((x,y,x+w,y+h),radius=2,fill=ink+(19,),outline=ink+(95,))
        d.line((x+2,y+h+1,x+w-2,y+h+1),white+(68,))
        if slats:
            for a in range(x+3,x+w-2,3):
                d.line((a,y+2,a-1,y+h-2),ink+(169,))
        else:
            d.line((x+3,y+3,x+6,y+3),white+(112,))
            for i in (x+2,x+w-2):
                d.point((i,y+h-2),ink+(167,))

    # Side and plan share u = 500 + scale*z. Keep the nose ring continuous.
    nose_end = round(max(x for face in meshes['shell_radome'] for x,y in face if x<1010))
    d.rectangle((0,0,nose_end,1023),rgb(nose))
    shell_end = round(max(x for face in meshes['nacelle_l'] for x,y in face if x<1010))
    for y,h in ((360,68),(907,72)):
        seam([(nose_end,y-h),(nose_end,y+h)],148,True)
        d.line((nose_end+3,y-h,nose_end+3,y+h),ink+(60,))
        for i,x in enumerate([nose_end+23,nose_end+64,372,414,479,537,604,670,shell_end-52,shell_end-16]):
            if x<nose_end+5:
                continue
            extent = (27 if x<355 else 47) if y==360 else h
            seam([(x,y-extent),(x,y+extent)],64,i%3==0)
        for offset in (-19,20):
            seam([(nose_end+27,y+offset),(380,y+offset),(420,y+offset*1.6),
                  (shell_end-13,y+offset*1.6)],59,True)
        for x in range(shell_end-39,shell_end,8):
            d.rectangle((x,y-65,x+7,y+65),ink+(27+(x%5)*7,))
        seam([(shell_end-39,y-62),(shell_end-39,y+62)],83,True)
    # Access panels, inspection caps and flush cooling vents.
    # Shoulder seams at each intake and engine cowl.
    plan = np.vstack(meshes['nacelle_l'])
    plan = plan[plan[:,1]<720]
    edge = int(max(abs(plan[:,1]-360)))
    start = round(plan[:,0].min())
    end = shell_end-41
    for sign in (-1,1):
        y = 360+sign*(edge-6)
        if edge>40:
            seam([(start,y-sign*10),(start+scale,y),(end-16,y),(end,y-sign*7)],87,True)
            for x in range(end-24,start+scale,-scale):
                seam([(x,y),(x-4,y-sign*12)],56)
        for x,w,dist in [(389,21,17),(426,32,14),(500,17,30),(548,22,22),(621,34,11),(679,17,34)]:
            hatch(x,360+sign*dist-5,w,10,x in (426,679))
        for x in [490,585,732]:
            y=360+sign*14
            d.ellipse((x-4,y-4,x+4,y+4),ink+(28,),ink+(98,))
        seam([(384,360+sign*7),(562,360+sign*7),(598,360+sign*4)],76)
    # Distinct dorsal covers. Rafale and F-22 have shorter centre sections.
    if model=='f22':
        for y in (335,385):
            seam([(469,y),(484,y-7),(501,y-7),(516,y),(501,y+7),
                  (484,y+7),(469,y)],94,True)
        for x in (696,731,766):
            seam([(x,319),(x+18,337),(x,360),(x+18,383),(x,401)],90)
    elif model=='f16c':
        seam([(512,350),(526,342),(582,342),(598,360),(582,378),
              (526,378),(512,370),(512,350)],108,True)
        hatch(543,354,25,12)
    elif model=='rafale_c':
        for y in (336,384):
            hatch(578,y-5,25,10,True)
            seam([(482,y-6),(545,y-6),(558,y+5),(482,y+5)],72)
    elif model=='su_24m':
        for y in (258,462):
            for r in (31,35):
                d.ellipse((559-r,y-r,559+r,y+r),outline=ink+(69,))
            d.ellipse((552,y-7,566,y+7),fill=dark,outline=ink+(85,))
    else:
        for sign in (-1,1):
            y = 360 + sign*(37 if model=='mig_29' else 48)
            hatch(shell_end-88,y-6,29,12,True)
            if model=='mig_29':
                for x in range(444,475,6):
                    d.line((x,y-8,x-3,y+8),ink+(138,),2)
            elif model=='su_33':
                y = 360 + sign*259
                seam([(669,y),(763,y)],138,True)
            elif model=='su_30':
                hatch(577,y-6,32,12)
            else:
                seam([(352,360+sign*25),(397,360+sign*29),
                      (461,360+sign*29)],92,True)
    for x,y,w in [(nose_end+9,897,14),(320,900,23),(399,886,24),(448,919,22),(564,896,31),(664,922,18)]:
        hatch(x,y,w,11,w in (24,31))
    for x,y in [(nose_end+38,890),(348,913),(604,902)]:
        d.polygon([(x,y),(x+7,y),(x+4,y+6)],'#b85a39')
        d.line((x+9,y+1,x+18,y+1),white+(143,))
        d.line((x+9,y+4,x+14,y+4),ink+(123,))

    # Draw spars, hinge slots and edge strips on the actual span at each
    # atlas scanline. This also handles the segmented Fencer and Rafale wings.
    def spans(prefixes):
        mask = Image.new('1',im.size)
        brush = ImageDraw.Draw(mask)
        for key,faces in meshes.items():
            if key.startswith(prefixes) and not key.startswith('move_fb_tip_rail_'):
                for f in faces:
                    brush.polygon([tuple(p) for p in f],1)
        a = np.asarray(mask)
        return {y:(a[y].argmax().item(),1023-a[y,::-1].argmax().item())
                for y in np.where(a.any(axis=1))[0].tolist()}

    wing = spans(('pilot_wing_', 'move_fb_sweep_', 'move_fb_break_', 'move_fb_tip_l',
                  'move_fb_tip_r', 'move_fb_midwing_', 'move_fb_flex_'))
    controls = spans(('move_fb_ail','move_fb_flap_'))
    for y,(a,b) in wing.items():
        w = b-a
        if w<7:
            continue
        edge = min(16,round(w*.12))
        d.line((a,y,a+edge,y),light+(210,) if name=='f22' else white+(43,))
        d.point((a+edge,y),ink+(95,))
        d.point((a+edge+1,y),white+(56,))
        for t in (.43,.77):
            x = round(a+w*t)
            d.point((x,y),ink+(58,))
            if y%6==0:
                d.point((x+2,y),ink+(103,))
    # Functional junctions between panels, measured at existing x stations.
    joints = {'mig_29':(3.06,), 'su_24m':(4.62,), 'su_33':(5.34,5.88),
              'rafale_c':(2.81,), 'f16c':(3.82,), 'f22':(4.02,)}
    for y,(a,b) in controls.items():
        if model=='f16c' and abs(y-360)>round(3.82*scale):
            continue  # rigid wingtip beyond the flaperon
        d.line((a,y,b,y),dark+(83,))
        d.line((a-1,y,a,y),ink+(111,))
        d.point((a+2,y),white+(80,))
        if name=='f22':
            d.line((b-4,y,b,y),light+(190,))
        if abs(360-y)%24 in (0,1,2):
            d.line((a-3,y,a+4,y),ink+(112,))
    for sign in (-1,1):
        for joint in joints.get(model,()):
            y = 360 + sign*round(scale*joint)
            a,b = controls[y]
            seam([(a,y),(b,y)],153)
        if model=='su_24m':
            # Outlines match the upper strips exposed by FencerSpoilers.
            side = 'l' if sign<0 else 'r'
            bays = 0
            for face in meshes['move_fb_sweep_'+side]:
                if len(face)!=4:
                    continue
                a,b,c,e = face
                if b[0]-a[0]<.8*scale or abs(a[1]-360)<3*scale or sign*(c[1]-a[1])<scale:
                    continue
                front = a+.69*(b-a)
                seam([front,a+.98*(b-a),e+.98*(c-e),e+.69*(c-e),front],110)
                bays += 1
            assert bays==2
        for span in range(76,356,38):
            y=360+sign*span
            if y not in wing:
                continue
            a,b = wing[y]
            seam([(a+4,y),(b,y)],79,True)
            if b-a>86:
                hatch(b-24,y-12,13,8)
        y = 360 + sign*station
        # The tips have narrower chords. Use the actual common interior
        # across the full height of the symbol, including the US side bars.
        pad = 6 if name in ('f16c','f22') else 2
        extent = radius + pad
        rows = [wing[i] for i in range(y-extent,y+extent+1)]
        x = round((max(a for a,b in rows) + min(b for a,b in rows))/2)
        assert all(lo<x-radius-2 and x+radius+2<hi for lo,hi in rows),name
        if not (name in ('f16c','f22') and sign==1):
            stamp(d,name,x,y,radius)
    for prefixes in [('move_fb_tail_',),('move_fb_canard_',),('move_fb_slat_',)]:
        for y,(a,b) in spans(prefixes).items():
            if b-a>6:
                d.line((a,y,a+3,y),white+(66,))
                d.point((a+4,y),ink+(77,))
                d.point((b-4,y),ink+(95,))
                if y%33==0:
                    seam([(a+4,y),(b-4,y)],75,True)
    # Upright fin island. One texture is shared by the port and starboard fins.
    d.rectangle((4,7,160,181),base)
    d.polygon([(4,7),(160,7),(160,114),(4,57)],dark)
    d.polygon([(4,83),(160,135),(160,143),(4,95)],light)
    for x in (21,78):
        seam([(x,12),(x+6,178)],70,True)
    for y in (35,114,151):
        seam([(9,y),(155,y)],75,True)
    start = min(p[0] for k,faces in meshes.items() if k.startswith('move_fb_rudder_')
                for f in faces for p in f)
    end = max(p[0] for k,faces in meshes.items() if k.startswith('pilot_fin_')
              for f in faces for p in f)
    seam([(start,14),(end,174)],134,True)
    # Invert the sweep of the fin in side view. Fin atlas edges are
    # vertical but the fin leans backwards, which shears uncorrected badges.
    badge = Image.new('RGBA', (160,180))
    stamp(ImageDraw.Draw(badge),name,66,74,23,True)
    data = json.loads((ROOT/'airframes/aircraft'/(model+'.geo.json')).read_text())
    fin = next(b['poly_mesh'] for b in data['minecraft:geometry'][0]['bones']
               if b['name'].startswith('pilot_fin_') and b.get('poly_mesh'))
    # Keep the badge within the broad root triangles on both sides.
    # A fit across the entire tapered fin would distort roundels.
    samples = [(fin['uvs'][ui],fin['positions'][pi]) for face in fin['polys']
               for pi,ni,ui in face]
    uv = np.array([pair[0] for pair in samples])*[1024,-1024]+[0,1024]
    pos = np.array([pair[1] for pair in samples])[:,[2,1]]
    root = uv[:,1] > 170
    chord = np.polyfit(uv[root,0],pos[root,0],1)
    pitch = np.ptp(pos[:,1])/np.ptp(uv[:,1])
    rear = (uv[:,1]<20) & (uv[:,0]>100)
    shift = np.mean(pos[rear,0]-np.polyval(chord,uv[rear,0]))/-160
    ratio = np.array([chord[0],shift])/pitch
    matrix = (*ratio,66-ratio@[83,135],0,1,74-135)
    stamp_image = badge.transform(badge.size, Image.Transform.AFFINE, matrix)
    im.paste(stamp_image,(0,0),stamp_image)
    if name in ('f16c','f22'):
        d.rectangle((8,13,156,25),'#404b58')
        d.rectangle((9,24,155,25),'#c9ced0')
    if model=='su_24m':
        old = Image.open(VEHICLES/(name+'.png')).convert('RGB')
        im.paste(old.crop((101,121,404,166)),(101,121))
    # Solid material swatch used by the wheels, instruments, tub and trim.
    d.rectangle((1000,991,1023,1023),'white')
    return im


def pylon():
    im = Image.new('RGB',(64,32),'#b7bfc6')
    d = ImageDraw.Draw(im)
    for y in (0,16):
        d.rectangle((1,y+1,62,y+14),'#e1e6e8')
        d.line((2,y+2,61,y+2),'#fafafa')
        d.line((2,y+13,61,y+13),'#cbd1d7')
        for x in (7,19,45,56):
            d.line((x,y+2,x,y+13),'#a6afb6')
            for v in (4,11):
                d.point((x+2,y+v),'#757e86')
        d.rectangle((24,y+4,39,y+11),'#c9d1d6','#929da5')
        if y==0:
            for x in range(26,39,3):
                d.line((x,y+6,x,y+9),'#59636a')
        else:
            d.line((27,y+6,36,y+6),'#8e999f')
            d.line((27,y+8,31,y+8),'#969fa5')
    return im


if __name__ == '__main__':
    check = '--check' in sys.argv
    for name in [*SCHEMES,'pylon']:
        path = TEXTURES/'pylon.png' if name=='pylon' else VEHICLES/(name+'.png')
        image = pylon() if name=='pylon' else bake(name)
        if check:
            assert np.array_equal(image,Image.open(path)),name
        else:
            image.save(path)
        print(name,image.size)
