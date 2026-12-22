"""Model-space liveries for the shared Flanker UV layout, in metres."""
import numpy as np
from airframe import parts


def field(model, x, y, z):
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
        wing = (x>2.12)&(z<6.39)&(z>-.5)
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
        diag = y+.46*(z-6.65)
        rgb[fin] = [41,48,60]
        rgb[fin & (diag>4.13)] = [243,231,207]
        rgb[fin & (diag>4.25)] = [37,45,57]
        rgb[fin & (diag>4.39)] = [209,44,32]
        rgb[fin & (diag>5.47)] = [245,87,36]
        rgb[fin & (diag>5.90)] = [255,163,49]
        rgb[fin & (diag>6.10)] = [40,46,57]
    return rgb


def project():
    """Recover the position at each exterior texel centre by UV interpolation."""
    point = np.zeros((1028,1028,3))
    best = np.full((1028,1028), -np.inf)
    for name, (_,_,mat,verts) in parts.items():
        if mat or not name.startswith(('pilot_shell_body','pilot_intake_','pilot_fairing_',
                                       'pilot_fin_','move_fb_tail_','move_fb_rudder_','move_fb_tip_')):
            continue
        quads = verts.reshape(-1,4,9)
        tri = quads[:,(0,1,2,0,2,3)].reshape(-1,3,9)
        uv = tri[:,:,3:5]*1028
        # Skip instruments, the radome, the fin star overlay and degenerate UVs.
        a,b,c = uv.transpose(1,0,2)
        d,e = b-a,c-a
        det = d[:,0]*e[:,1]-d[:,1]*e[:,0]
        ok = (abs(det)>.01)&(uv[:,:,0].min(1)>=513)&(uv[:,:,0].max(1)<900)
        for t in np.flatnonzero(ok):
            lo = np.floor(uv[t].min(0)).astype(int)
            hi = np.floor(uv[t].max(0)).astype(int)+1
            r = np.s_[lo[1]:hi[1],lo[0]:hi[0]]
            x = np.arange(lo[0],hi[0])+.5-a[t,0]
            y = np.arange(lo[1],hi[1])[:,None]+.5-a[t,1]
            u = (x*e[t,1]-y*e[t,0])/det[t]
            v = (y*d[t,0]-x*d[t,1])/det[t]
            score = np.minimum(np.minimum(u,v),1-u-v)
            update = score>best[r]
            if not update.any():
                continue
            best[r][update] = score[update]
            # Extend edges through fractional texels without extrapolating
            # arbitrary positions from narrow triangles.
            weights = np.maximum(0,np.stack((1-u-v,u,v),axis=-1)[update])
            weights /= weights.sum(1,keepdims=True)
            point[r][update] = weights @ tri[t,:,:3]
    return point, np.isfinite(best)


def exterior(model, tex):
    point, mask = project()
    rgb = tex[:,:,:3].astype(int)
    r,g,b = rgb.transpose(2,0,1)
    # Protect lights, warning panels, numbers, bare exhaust metal and dark vents.
    warm = (r>g+32)&(g>b+15)
    neutral = (b>=r-5)&(b>=g-6)&(g>=r-6)
    base = neutral & (b>31) & (r<219)
    jacket = (abs(point[:,:,0])<2)&(point[:,:,2]>4.12)
    if model=='su_30':
        base |= warm & (g<162)
        # Keep the metallic exhaust jackets and remove the broken white
        # collar between the dark forward shell and the separate radome.
        base &= ~((r>b)&(abs(r-g)<6)&jacket)
        base |= neutral & (r>=219) & (point[:,:,2]<-6)
    else:
        base &= ~((r>=b)&(abs(r-g)<6)&jacket)
    mask &= (tex[:,:,3]==255)&base
    x,y,z = point[mask].T
    # Retain low amplitude rivets and seam detail without printing the old
    # camouflage through the new one. Compare with the local median tone.
    light = (r+2*g+b)//4
    local = np.median([np.roll(light,(j,i),(0,1)) for i,j in
                       [(0,0),(-2,0),(2,0),(0,2),(0,-2)]],axis=0)
    relief = np.clip(light[mask]-local[mask],-20,13)
    tex[mask,:3] = np.clip(field(model,x,y,z)+relief[:,None],0,255)
    if model=='su_30':
        # The right rudder hinge at u=701.23 shares its last partial texel
        # with the port cockpit wall. Give both the neutral hinge colour.
        tex[375:401,701,:3] = (51,60,74)
