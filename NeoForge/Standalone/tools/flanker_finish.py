"""Finish the two Flankers in fleet_finish.py, before writing the mesh and skin."""
import numpy as np
from PIL import Image, ImageDraw
from airframe import parts, part, face
from fleet_detail import fit_uv
import flanker_livery

# Two unused rectangles in the original 1028 atlas. Stay clear of the landing
# lights at (442,163) and the existing fuselage islands starting at u=514.
TOP, BOTTOM, ROW = 16, 228, 106
W, H, SCALE = 204, 228, 32
X0, Z0 = 1.25, -.6875


def chart(model, lower):
    """One orthographic paint projection per side of the wing, mirrored L/R."""
    j, i = np.indices((H, W))
    x, z = X0+(i+.5)/SCALE, Z0+(j+.5)/SCALE
    naval = model == 'su_33'
    height = np.full_like(x, 2.72 if lower else 2.89)
    paint = flanker_livery.field(model, x, height, z)

    # Staggered panels, spars and fasteners in metres. None of the individual
    # triangles or overlapping boxes gets its own outline.
    spar = z-.65*x+1.58
    hinge = z-.407*x-2.22
    joints = np.minimum.reduce([abs(x-t) for t in (2.65,3.8,4.92,5.875,6.99)])
    gap = np.minimum.reduce([joints,abs(spar-.25),abs(spar-1.11),abs(hinge),abs(hinge-.78)])
    shade = (np.sin((i//3)*37+(j//3)*11)*4).round().astype(int)
    shade += np.where((np.floor(x)+np.floor(spar))%2,3,-2)
    shade -= 19*(gap<.019)+7*((gap>=.019)&(gap<.045))
    shade -= 17*((joints<.07)&(j%6==0))
    # Fastener rows and recessed inspection covers between the spars.
    fore = np.abs(spar-.56)
    shade -= 11*(fore<.024)+16*((fore<.073)&(i%5==1))
    for cx,cz in [(3.07,1.52),(4.20,2.24),(5.30,2.97)]:
        dx, dz = x-cx, z-cz
        ring = np.hypot(dx,dz)
        shade -= 24*((ring>.114)&(ring<.15))
        shade -= 10*(ring<.114)
        shade += 13*((ring<.108)&(dz<-.062))
    for cx,cz in [(3.25,2.5),(4.46,3.04),(5.36,3.42)]:
        dx, dz = x-cx, z-cz-.407*(x-cx)
        cover = np.maximum(abs(dx)-.31,abs(dz)-.145)
        shade -= 22*(abs(cover)<.016)
        shade += 9*((cover<-.016)&(cover>-.04))
        shade -= 24*((abs(abs(dx)-.22)<.016)&(abs(dz)<.05))
    paint = np.clip(paint+shade[:,:,None],0,255).astype('uint8')
    im = Image.fromarray(paint)
    pen = ImageDraw.Draw(im)
    # Insignia fit entirely outboard of the 5.875 m hinge, on both wings.
    u, v = 168, 137
    white = (248,246,232)
    if naval and not lower:
        for radius, colour in [(19,white),(15,(177,44,48))]:
            points = []
            for n in range(10):
                a, r = np.pi*n/5, radius*(.42 if n%2 else 1)
                points.append((round(u+r*np.sin(a)),round(v-r*np.cos(a))))
            pen.polygon(points,colour)
    elif not naval:
        pen.ellipse((u-15,v-15,u+15,v+15),outline=white,width=2)
        pen.line([(u-8,v-1),(u,v+6),(u+8,v-1)],white,width=3)
    return np.asarray(im)


def paint(model, tex):
    for u in (TOP, BOTTOM):
        tex[ROW:ROW+H,u:u+W,:3] = chart(model,u==BOTTOM)
        tex[ROW:ROW+H,u:u+W,3] = 255
    # Dedicated solid swatches for the rim, pylon rails and exposed fold ribs.
    colours = ([(151,183,203),(112,159,189),(77,121,154),(33,57,83)]
               if model=='su_33' else [(72,80,93),(94,100,109),(63,68,76),(45,49,56)])
    for i, colour in enumerate(colours):
        tex[370:378,20+8*i:28+8*i] = (*colour,255)
    r,g,b = tex[:,:,:3].astype(int).transpose(2,0,1)
    if model=='su_33':
        # Limit the grey-to-blue ramp to UV islands of the right strake.
        q = parts['pilot_shell_body'][3].reshape(-1,4,9)
        x,y,z = q[:,:,:3].mean(1).T
        area = (x>.4)&(x<1.8)&(y>2.42)&(y<3.49)&(z>-7)&(z<-2.3)
        mask = Image.new('1',(1028,1028))
        pen = ImageDraw.Draw(mask)
        for uv in q[area,:,3:5]*1028:
            pen.polygon(list(map(tuple,uv)),fill=1)
        grey = np.asarray(mask)&(r>=74)&(r<158)&(b-r>=10)&(b-r<=22)&(g-r>=4)&(g-r<=12)
        tex[grey,:3] = np.clip(tex[grey,:3].astype(int)+[-56,26,48],0,255)
        # Pull the underside triangles back from the neighbouring black vents.
        idx = (abs(x)>.4)&(abs(x)<.8)&(y>2.3)&(y<2.8)&(z>-3.6)&(z<-2.85)
        patch = q[idx]
        fit_uv(patch,b>167)
        q[idx] = patch
    else:
        # The horizontal tails also sampled narrow orange island borders.
        for side in 'lr':
            fit_uv(parts['move_fb_tail_'+side][3],(r<g+32)&(tex[:,:,3]>250))

    flanker_livery.exterior(model, tex)


def swatch(index):
    return np.array([24+8*index,374])/1028


def close_fold(key,side):
    """Seal both moving and fixed cut planes with the actual section profile."""
    v = parts[key][3]
    cut = v[np.isclose(abs(v[:,0]),5.875),:3]
    assert len(cut)
    x = cut[0,0]
    stations = np.unique(cut[:,2].round(5))
    # Keep only the outer envelope of overlapping panels at each station.
    rows = []
    for z in stations:
        ys = cut[np.isclose(cut[:,2],z),1]
        rows.append([(x,ys.min(),z),(x,ys.max(),z)])
    name = 'fold_rib_'+key
    part(name,parent=key)
    for (a,b),(c,d) in zip(rows,rows[1:]):
        points = [a,b,d,c]
        if (side=='l') != key.startswith(('move_fb_fold','move_fb_ail')):
            points.reverse()
        face(points,uv=lambda *_:swatch(3))
    parts[name][3] = np.array(parts[name][3])


def wing(model,key,side):
    q = parts[key][3].reshape(-1,4,9)
    if model=='su_33' and key.startswith(('pilot_wing','move_fb_fold')):
        # The original raised star boxes straddled the fold and fought the skin.
        uv = q[:,:,3:5]*1028
        decal = np.all((uv>=[935,436]) & (uv<=[984,467]),axis=(1,2))
        assert decal.sum()==16
        q = q[~decal]
    # Do not let a vertical edge project a sliver of the opposite face.
    x,y,z = q[:,:,:3].transpose(2,0,1)
    u = np.where(y.max(1)<2.803,BOTTOM,TOP)
    q[:,:,3] = (u[:,None]+(abs(x)-X0)*SCALE)/1028
    q[:,:,4] = (ROW+(z-Z0)*SCALE)/1028
    assert np.all((abs(x)>=X0)&(abs(x)<X0+W/SCALE)&(z>=Z0)&(z<Z0+H/SCALE))
    parts[key][3] = q.reshape(-1,9)
    if model=='su_33':
        close_fold(key,side)


def belly(model):
    # Match the local rise of the nose skin. LandingGear tilts the roller
    # tracks through this angle after turning each strip about its own axis.
    naval = model=='su_33'
    pitch = .074 if naval else .055
    front,back = (-5.60,-2.60) if naval else (-5.56,-2.52)
    base = 2.12 if naval else 2.10
    for name,(_,pivot,_,v) in parts.items():
        if not name.startswith(('gear_rim_','gear_lip_','move_fb_door_')):
            continue
        v[:,3:5] = swatch(0)
        if name.startswith(('gear_rim_0','gear_lip_0')):
            low = v[:,1]<base+.01
            v[low,1] += (v[low,2]-front)*np.tan(pitch)
            if name.startswith('gear_lip'):
                v[:,5:8] = (0,-np.cos(pitch),np.sin(pitch))
        elif name.startswith('move_fb_door_0_'):
            rise = .5*(back-front)*np.tan(pitch)
            pivot[1] += rise
            v[:,1] += rise
            v[:,2] = pivot[2]+(v[:,2]-pivot[2])/np.cos(pitch)


def finish(model):
    belly(model)
    if model=='su_30':
        # The imported fixed foreplanes are the first ten boxes on each side.
        # Retain the fuselage shoulders and the animated move_fb_canard pair.
        q = parts['pilot_shell_body'][3].reshape(-1,4,9)
        x,y,z = q[:240,:,:3].transpose(2,0,1)
        assert abs(x).min()>1.78 and y.min()>2.74 and y.max()<2.90 and z.max()<-.40
        parts['pilot_shell_body'][3] = q[240:].reshape(-1,9)
    for side in 'lr':
        for prefix in ('pilot_wing_', 'move_fb_fold_', 'move_fb_flap_', 'move_fb_ail_'):
            wing(model,prefix+side,side)
        if model=='su_30':
            for key in ('pilot_decor_'+('left' if side=='l' else 'right'),'move_fb_extra_pylon_'+side):
                rail = parts[key][3].reshape(-1,24*4,9)
                for i,tone in enumerate([1,2,3,3]):
                    rail[:,24*i:24*(i+1),3:5] = swatch(tone)
