"""Detail the exterior UV islands once, starting with the 0.15.8 PNGs."""
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from airbrakes import load, parts, root

# Fastener pitch, relief strength and service hatch corner cut.
FINISH = {
    'f16c': (7, .93, 2), 'f22': (10, .72, 5),
    'mig_29': (6, 1., 2), 'rafale_c': (8, .83, 3),
    'su_24m': (7, .85, 2), 'su_30': (7, .92, 3),
    'su_33': (7, .85, 2), 'su_34': (7, .91, 2)
}
SHELL = ('pilot_wing', 'pilot_shell', 'pilot_spine', 'pilot_intake', 'pilot_fin',
         'move_fb_tail_', 'move_fb_tip_', 'move_fb_canard_', 'move_fb_midwing_',
         'move_fb_break_', 'move_fb_sweep_', 'move_fb_flex_', 'duct_')


def bake(path):
    model = path.stem.removesuffix('_ua')
    pitch, gain, cut = FINISH[model]
    parts.clear()
    load(model, None)
    src = Image.open(path).convert('RGBA')
    assert src.size == (1024, 1024)
    pixels = np.array(src)
    rgb = pixels[:,:,:3].astype(float)
    r,g,b = rgb.transpose(2,0,1)
    # Protect glass, markings, unit numbers, hot parts and near-white radomes.
    paint = ((pixels[:,:,3] == 255) & (r-g < 22) & (g-r < 88) & (b-g < 62)
             & (rgb.max(2) > 48) & (rgb.min(2) < 209) & (rgb.min(2)>23))
    if model=='su_33':
        paint[866:988,160:536] = False  # Already detailed in sukhoi_panels.
    if model=='su_34':
        paint[852:948,100:276] = False
    relief = Image.new('L',src.size,128)
    mask = Image.new('L',src.size)
    skin, draw = ImageDraw.Draw(mask), ImageDraw.Draw(relief)
    faces = []
    for key,(_,_,mat,verts) in parts.items():
        if mat or not (key=='airframe' or key.startswith(SHELL)):
            continue
        for f in verts.reshape(-1,4,9):
            uv = f[:,3:5]*1024
            if np.array_equal(uv[2],uv[3]):
                uv = uv[:3]
            span = np.ptp(uv,axis=0)
            if min(span)<6 or max(span)<16 or np.ptp(f[:,:3],axis=0).max()<.34:
                continue
            edges = np.roll(uv,-1,axis=0)-uv
            area = abs(np.sum(uv[:,0]*edges[:,1]-uv[:,1]*edges[:,0]))/2
            if area<100 or area < .33*np.prod(span):
                continue
            faces.append((area,uv))
            skin.polygon([tuple(p) for p in uv],255)
    used = np.zeros(src.size,bool)
    hatches = 0
    for area,uv in sorted(faces,key=lambda v:-v[0]):
        mid = uv.mean(0)
        x,y = np.floor(mid).astype(int)
        if not (0<=x<1024 and 0<=y<1024) or used[y,x]:
            continue
        edges = np.roll(uv,-1,axis=0)-uv
        lengths = np.linalg.norm(edges,axis=1)
        # Avoid drawing along internal diagonals or closely packed tiny panels.
        i = lengths.argmax()
        length = lengths[i]
        along = edges[i]/length
        inset = np.array([-along[1],along[0]])
        depth = (mid-uv[i])@inset
        if abs(depth)<4 or length<21:
            continue
        inset *= np.sign(depth)
        if len(uv)==3 and min(abs(along))>.1:
            continue
        start = uv[i]+inset*2.7
        def inside(point):
            delta = point-uv
            cross = edges[:,0]*delta[:,1]-edges[:,1]*delta[:,0]
            return np.all(cross>=0) or np.all(cross<=0)
        if inside(start+along*4) and inside(start+along*(length-4)):
            ends = [start+along*d for d in (4,length-4)]
            draw.line([tuple(p-inset*1.6) for p in ends],108)
            draw.line([tuple(p-inset*.7) for p in ends],137)
            for d in np.arange(5,length-4,pitch):
                u,v = np.floor(start+along*d).astype(int)
                if 3<=u<1021 and 3<=v<1021 and not used[v,u]:
                    draw.point((u,v),88)
                    draw.point((u,v+1),148)
                    used[v-2:v+3,u-2:u+3] = True
        if area<1650 or abs(depth)<13 or not paint[y,x] or used[y-13:y+14,x-16:x+17].any():
            continue
        # Recessed inspection covers, aligned with the longest panel edge.
        outline = [(-10+cut,-7),(10-cut,-7),(10,-7+cut),(10,7-cut),
                   (10-cut,7),(-10+cut,7),(-10,7-cut),(-10,-7+cut)]
        pts = [mid+i*along+j*inset for i,j in outline]
        if not all(inside(p) for p in pts):
            continue
        draw.polygon([tuple(p+[0,1]) for p in pts],148)
        draw.polygon([tuple(p) for p in pts],123,outline=99)
        for i,j in [(-6,-4),(6,-4),(-6,4),(6,4)]:
            draw.point(tuple(mid+i*along+j*inset),89)
        draw.line([tuple(mid+along*i) for i in (-2,2)],95,width=2)
        used[y-17:y+18,x-22:x+23] = True
        hatches += 1
    valid = paint & (np.array(mask.filter(ImageFilter.MinFilter(3)))>0)
    # Sharpen existing panel lines without changing the paint hue.
    luma = np.asarray(src.convert('L'),dtype=float)
    contrast = luma-np.asarray(src.convert('L').filter(ImageFilter.GaussianBlur(1.6)))
    detail = np.asarray(relief,dtype=float)-128 + np.clip(contrast*.38,-9,8)
    shade = gain*detail*np.clip(luma/136,.48,1.1)
    pixels[valid,:3] = np.clip(np.rint(rgb[valid]+shade[valid,None]),0,255)
    assert np.array_equal(pixels[:,:,3],np.asarray(src)[:,:,3])
    print(path.stem, np.count_nonzero(np.any(pixels[:,:,:3]!=rgb,axis=2)),hatches)
    Image.fromarray(pixels).save(path)


if __name__ == '__main__':
    for name in [*FINISH,'mig_29_ua','su_24m_ua']:
        bake(root/'textures/bedrock/vehicle'/(name+'.png'))
