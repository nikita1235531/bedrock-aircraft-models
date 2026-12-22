"""Carve three wheel wells from each painted airframe and fit articulated legs."""
import numpy as np
from airframe import parts, part, face, beam, tube, save
from airbrakes import load, cut

# x, half width, forward/aft cuts, low edge of rim, roof, hinge height
bays = {
    'f16c': ((0,.216,-3.39,-1.62,1.255,1.95,1.35),(.51,.265,-.65,1.49,1.255,2.105,1.34)),
    'mig_29': ((0,.291,-4.47,-2.16,1.68,2.38,1.88),(1.15,.385,-.97,1.21,1.37,2.32,1.51)),
    'su_24m': ((0,.301,-5.93,-3.25,1.90,2.69,2.10),(1.205,.408,.18,2.67,1.60,2.55,1.76)),
    'su_30': ((0,.398,-5.56,-2.52,2.10,2.99,2.28),(1.23,.42,.87,3.75,1.325,2.7,1.52)),
    'su_33': ((0,.398,-5.6,-2.60,2.12,3.01,2.33),(1.23,.42,.82,3.70,1.325,2.7,1.52)),
    'su_34': ((0,.30,-7.10,-4.34,1.93,2.535,2.23),(1.26,.396,-.53,2.45,1.35,2.47,1.56)),
    'rafale_c': ((0,.26,-4.46,-2.13,1.84,2.57,1.96),(.796,.24,.41,2.83,1.67,2.61,1.8)),
    'f22': ((0,.237,-6.86,-4.42,1.82,2.58,1.98),(1.63,.236,2.14,4.76,1.755,2.68,1.87))
}


def restore_intake():
    # Bridge the original station loops with their angled shoulders instead
    # of the old vertical skirts, rectangular lockers and raised centre rail.
    q = parts['intake'][3].reshape(-1,4,9)
    assert len(q)==164
    patches = []
    for before,after in [(18,41), *zip(range(39,44),range(58,63))]:
        a,b = q[before,:2],q[after,2:][::-1]
        patch = np.array([b[0],b[1],a[1],a[0]])
        n = np.cross(patch[1,:3]-patch[0,:3],patch[2,:3]-patch[0,:3])
        patch[:,5:8] = n/np.linalg.norm(n)
        patches.append(patch)
    parts['intake'][3] = np.concatenate([q[:102],q[116:],patches]).reshape(-1,9)


def carriage(model,leg,cx,hinge):
    """Keep the original wheels and hubs. All rods terminate on the same axle."""
    name = 'move_gear_'+str(leg)
    wheel = 'move_fb_wheel_'+str(leg)
    truck = 'move_fb_bogie_'+str(leg)
    parent = parts[name][0]
    axle = np.array(parts.get(truck,parts[wheel])[1],dtype=float)
    if leg and model in ('mig_29','su_24m'):
        # The old axle pivot had X=0 even though the wheel was outboard.
        axle[0] = leg*(1.553 if model=='mig_29' else 1.773)
        parts[wheel][1] = axle
    top = np.array([cx,hinge,axle[2]])
    parts.pop(name)
    # The strut retracts towards the hinge without scaling the wheel assembly.
    part(name,top,parent,3)
    strut = 'move_fb_strut_'+str(leg)
    part(strut,top,name,3)
    r = (.056 if leg else .045) * (1.22 if model in ('su_30','su_33','su_34') else 1)
    def along(f):
        return top+(axle-top)*f
    for start,end,radius,c in [(0,.45,1.16,0x8999a5),(.45,.5,1.32,0x46525e),
                                (.5,.74,.72,0xd1dde3),(.74,.80,1.24,0x485460),
                                (.80,1,1.06,0x8c9ca7)]:
        beam(along(start),along(end),radius*r,c)
    tube(cx-.094,hinge,axle[2],r*1.35,.188,0x546370,0,10)
    if truck not in parts:
        part(truck,axle,name,3)
        tube(axle[0]-.10,*axle[1:],r*1.28,.2,0x586673,0,10)
    parts[wheel][0] = truck
    if not leg and 'move_fb_lenses' in parts:
        # Keep the landing lights on the moving strut, not behind the old brace.
        lens = parts['move_fb_lenses']
        lens[0] = strut
        v = lens[3]
        v[:,:3] += along(.65)-[0,0,r]-(v[:,:3].max(0)+v[:,:3].min(0))/2


def well(model,leg):
    x,w,z0,z1,y,roof,hinge = bays[model][abs(leg)]
    x *= leg
    planes = [([1,0,0],x-w),([-1,0,0],-x-w),([0,0,1],z0),([0,0,-1],-z1),([0,-1,0],-roof)]
    removed = []
    for key in list(parts):
        if key.startswith(('airframe','duct_','pilot_shell_body','pilot_intake_','pilot_fairing_','intake')):
            removed.extend(cut(key,planes,lambda q:True,required=False))
    skin = np.array(removed)
    # Pick a local sample of the same paint on both national liveries.
    center = skin[:,:3,:3].mean(1)
    score = abs(center[:,1]-y)+.05*abs(center[:,2]-(z0+z1)/2)+2*(skin[:,0,6]>-.4)
    patch = skin[np.argmin(score)]
    paint = int(patch[0,8])
    uv = patch[:3,3:5].mean(0)
    if model=='su_30' and leg==1:
        # The right nacelle crosses a white stencil. Use the opposite skin.
        uv = np.array(parts['gear_lip_-1_1'][3][0][3:5])
    part('gear_well_'+str(leg),mat=3)
    corners = [(x-w,z0),(x+w,z0),(x+w,z1),(x-w,z1)]
    face([(u,roof,z) for u,z in corners],0x29343e)
    # Only the recessed upper wall is dark. The lip follows the paint
    # at the bottom of curved intakes where the skin rises above the cut.
    rim = y+.32
    for i,(u,z) in enumerate(corners):
        a,b = corners[i-1]
        face([(a,rim,b),(u,rim,z),(u,roof,z),(a,roof,b)],0x47535d)
    part('gear_rim_'+str(leg))
    for i,(u,z) in enumerate(corners):
        a,b = corners[i-1]
        face([(a,y,b),(u,y,z),(u,rim,z),(a,rim,b)],paint,lambda *_:uv)
    # The articulated covers follow a short curved guide inside the rim.
    # Shared edges are the endpoints of the chords in LandingGear.cover().
    for side in (-1,1):
        a,b = x+side*(w-.052),x+side*.003
        part(f'gear_lip_{leg}_{side}')
        face([(u,y,z) for u,z in [(a,z0),(a,z1),(x+side*w,z1),(x+side*w,z0)]],
             paint,lambda *_:uv)
        for i in range(8):
            left,right = [a+(b-a)*t/8 for t in (i,i+1)]
            part(f'move_fb_door_{leg}_{i}_{side}',((left+right)/2,y+.006,(z0+z1)/2))
            edge = [(left,z0+.005),(right,z0+.005),(right,z1-.005),(left,z1-.005)][::-side]
            face([(u,y+.006,v) for u,v in edge],paint,lambda *_:uv)
    carriage(model,leg,x,hinge)


def covers(model,revision=None):
    load(model,revision)
    if 'gear_well_0' in parts:
        raise ValueError('Start from the airframe before well cutting')
    for key in list(parts):
        if key.startswith(('move_fb_door_', 'move_fb_hatch_', 'bay_')) or key=='gear_mounts':
            del parts[key]
    if model=='f16c':
        restore_intake()
    for leg in (0,-1,1):
        well(model,leg)
    save(model)


if __name__=='__main__':
    from pathlib import Path
    from runpy import run_path
    for model in bays:
        if model=='f22':
            # The sculpted underside needs the current openings and rims.
            run_path(str(Path(__file__).with_name('raptor.py')))
            continue
        covers(model,'f205865155febf43065ec680cb4171960f7beea1')
