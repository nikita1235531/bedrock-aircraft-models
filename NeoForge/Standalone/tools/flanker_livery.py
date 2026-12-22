"""Model-space liveries for the shared Flanker UV layout, in metres."""
import numpy as np
from airframe import parts


def field(model, x, y, z, *, wing_chart=True):
    """Continue the same graphic across panel, wing and tail UV cuts."""
    x = abs(x)
    naval = model == 'su_33'
    if naval:
        # Intersect bands in three directions to form large angular ice floes.
        # Quantise the outlines on a common 1/8 m grid on all UV islands.
        a, b = np.floor(x*8)/8, np.floor((z+.58*(y-2.8))*8)/8
        u, v = a-.52*b, b+.87*a
        floe = np.mod(u+np.floor(v/3.3)*1.6,4.7)
        cross = np.mod(v+np.floor(u/2.3)*1.1,5.5)
        zone = np.select([(floe<1.24)&(cross>1.3), cross<1.08,
                          (floe>3.64)|(cross>4.18), floe>2.42],
                         [0,3,2,1], default=1)
        rgb = np.array([[30,56,89],[55,101,142],[115,164,188],[204,222,228]])[zone]
        # The lower fuselage and wing carry a lighter, low-contrast pattern.
        low = y < 2.67+.12*np.minimum(x,1)
        rgb[low] = np.array([[135,167,188],[151,183,203],[167,198,213],[193,215,225]])[zone[low]]
        # Deep blue insignia field edged with a pair of white recognition bars.
        band = x+.22*(z-3.6)
        tip = (x>4.15)&(z<6.45)
        rgb[tip & (band>5.42)] = [28,59,96]
        rgb[tip & (band>5.42)&(band<5.53)] = [223,238,238]
        rgb[tip & (band>5.61)&(band<5.68)] = [106,211,219]
        rgb[tip & (x>7.06)] = [87,159,182]
        rgb[tip & (x>7.18)] = [220,233,238]
        # White tailplane tips.
        h = x+.29*(z-8.6)
        tail = (x>3.32)&(z>6.48)
        rgb[tail & (h>4.23)] = [32,65,99]
        rgb[tail & (h>4.69)] = [219,232,237]
    else:
        # Graphite facets with swept vermilion flashes on the wing and stabilisers.
        a = x-.56*z
        b = x+.67*z-.86*y
        zone = np.select([np.mod(a,3.8)<.94,np.mod(b,3.7)<1.17,
                          np.mod(a+.72*b,4.7)<1.4],[0,2,3],default=1)
        rgb = np.array([[35,42,55],[54,62,75],[74,85,99],[89,97,108]])[zone]
        rgb[y<2.67] += 18
        # The red blade narrows to a point at the inboard end of the wing.
        wing = (x>(2.12 if wing_chart else 7.03))&(z<6.39)&(z>-.5)
        blade = x-.76*(z-2.2)
        rgb[wing & (blade>2.98)] = [30,37,47]
        rgb[wing & (blade>3.12)&(blade<3.21)] = [243,231,207]
        rgb[wing & (blade>3.32)] = [190,39,34]
        rgb[wing & (blade>4.09)] = [234,61,36]
        rgb[wing & (blade>4.51)] = [251,138,39]
        rgb[wing & (blade>4.67)] = [40,47,58]
        rgb[wing & (x>7.03)] = [230,57,38]
        rgb[wing & (x>7.19)] = [46,51,61]
        spine = (z>-.8)&(z<8.2)&(y>2.79)
        rgb[spine & (x<.26+.047*z)] = [39,46,57]
        rgb[spine & (x<.09)] = [68,74,85]
        tail = (x>3.1)&(z>6.44)
        tip = x+.46*(z-8)
        rgb[tail & (tip>4.24)] = [235,60,37]
        rgb[tail & (tip>4.85)] = [249,144,42]
        rgb[tail & (tip>4.98)] = [36,41,53]
    # The upper fin caps follow the same colours as their own wingtips.
    fin = (x>1.9)&(x<2.25)&(z>3)&(y>3.10)
    if naval:
        rgb[fin & (y>4.29)] = [32,63,100]
        rgb[fin & (y>5.65)] = [101,200,215]
        rgb[fin & (y>5.77)] = [217,232,239]
    else:
        # Stop the flash before the overlapping rudder faces. Their two
        # independent UV maps cannot register a thin stripe consistently.
        diag = y+.46*(z-6.65)
        rgb[fin] = [41,48,60]
        fin &= (z<6.49+.32*(y-4.6)) & (z>y+.68)
        rgb[fin & (diag>3.64)] = [243,231,207]
        rgb[fin & (diag>3.78)] = [37,45,57]
        rgb[fin & (diag>3.94)] = [209,44,32]
        rgb[fin & (diag>4.69)] = [245,87,36]
        rgb[fin & (diag>5.04)] = [255,163,49]
        rgb[fin & (diag>5.25)] = [40,46,57]
    return rgb


def project():
    """Find the exterior surface sampling each texel, including partial pixels."""
    point = np.zeros((1028,1028,3))
    tyres = np.zeros((1028,1028),dtype=bool)
    best = np.full((1028,1028), -np.inf)
    for name, (_,_,mat,verts) in parts.items():
        body = name.startswith(('pilot_shell_body','pilot_intake_','pilot_fairing_',
                                'move_fb_brake_upper','move_fb_recess','move_fb_tip_'))
        wheel = name.startswith('move_fb_wheel_')
        tail = name.startswith(('pilot_fin_','move_fb_tail_','move_fb_rudder_'))
        if mat or not (wheel or body or tail):
            continue
        quads = verts.reshape(-1,4,9)
        tri = quads[:,(0,1,2,0,2,3)].reshape(-1,3,9)
        uv = tri[:,:,3:5]*1028
        # The radome and transparent fin decals have their own charts.
        a,b,c = tri[:,:,:3].transpose(1,0,2)
        ok = (uv[:,:,0].min(1)>=513)&(uv[:,:,0].max(1)<900)
        ok &= np.linalg.norm(np.cross(b-a,c-a),axis=1)>1e-8
        edges = np.roll(uv,-1,axis=1)-uv
        det = edges[:,0,0]*edges[:,1,1]-edges[:,0,1]*edges[:,1,0]
        lengths = np.abs(edges).sum(2)
        for t in np.flatnonzero(ok):
            lo = np.floor(uv[t].min(0)).astype(int)
            hi = np.floor(uv[t].max(0)).astype(int)+1
            r = np.s_[lo[1]:hi[1],lo[0]:hi[0]]
            x = np.arange(lo[0],hi[0])[:,None]+.5-uv[t,:,0]
            y = np.arange(lo[1],hi[1])[:,None,None]+.5-uv[t,:,1]
            # Project the half-pixel square onto each edge normal. This also
            # covers slivers and faces whose UVs collapse to a line or point.
            cross = y*edges[t,:,0]-x*edges[t,:,1]
            if det[t]<0:
                cross *= -1
            margin = (cross/np.maximum(lengths[t],1e-10)).min(2)
            # At a shared border favour the fuselage over a brightly painted
            # tail. Otherwise a fraction of a texel can draw a long stripe.
            if wheel:
                tyres[r] |= margin>=-.5
                continue
            score = np.minimum(margin,1)+2*body
            update = (margin>=-.5)&(score>best[r])
            if not update.any():
                continue
            best[r][update] = score[update]
            if abs(det[t])<1e-8:
                point[r][update] = tri[t,:,:3].mean(0)
            else:
                weights = np.maximum(0,cross[update][:,[1,2,0]])
                weights /= weights.sum(1,keepdims=True)
                point[r][update] = weights @ tri[t,:,:3]
    return point, np.isfinite(best), tyres


def exterior(model, tex):
    point, mask, tyres = project()
    rgb = tex[:,:,:3].astype(int)
    r,g,b = rgb.transpose(2,0,1)
    # Protect the exhaust jackets by location, not colour alone. The stock
    # atlas also has scattered lamp and stencil pixels on unrelated panels.
    jacket = (abs(point[:,:,0])<2)&(point[:,:,2]>4.12)
    metal = (r>=b)&(abs(r-g)<6)&(r-b<18)&(r<165)
    if model=='su_30':
        metal &= r>b
        # White and red intake numbers on the port and starboard sides.
        for u,v in ((681,207),(673,313)):
            mask[v:v+14,u:u+8] = False
    mask &= (tex[:,:,3]==255)&~(metal&jacket)
    x,y,z = point[mask].T
    # Retain low amplitude rivets and seam detail without printing the old
    # camouflage through the new one. Compare with the local median tone.
    light = (r+2*g+b)//4
    local = np.median([np.roll(light,(j,i),(0,1)) for i,j in
                       [(0,0),(-2,0),(2,0),(0,2),(0,-2)]],axis=0)
    relief = np.clip(light[mask]-local[mask],-20,13)
    relief[((r>g+12)|(g>b+6)|(r>219))[mask]] = 0
    tex[mask,:3] = np.clip(field(model,x,y,z,wing_chart=False)+relief[:,None],0,255)
    # The tyre sidewalls share a few boundary pixels with painted panels.
    # Keep the rubber dark and use a neutral edge where both need a colour.
    tyres &= tex[:,:,3]==255
    tex[tyres & ~mask,:3] = [36,39,43]
    tex[tyres & mask,:3] = [49,56,66] if model=='su_30' else [73,98,118]
