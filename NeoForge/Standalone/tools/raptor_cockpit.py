"""F-22 glazing and frame shared by the raw and fleet airframe generators."""
import numpy as np
from airframe import parts, part, face, bridge, cap, smooth_shell

WIDTH = 1.22
HINGE = (0, 3.42, -3.39)


def profile():
    # Two cubic curves in (z, sill height, half-width, arch height).
    # The tangents at the tips run across the fuselage. At the widest
    # station both curves share a tangent along the spine.
    front = [(-6.97, 3.077, 0, 0), (-6.97, 3.077, .353, .047),
             (-6.04, 3.11, .587, .75), (-5.19, 3.145, .587, .839)]
    rear = [front[-1], (-4.34, 3.18, .587, .928),
            (-3.39, 3.42, .359, .105), (-3.39, 3.42, 0, 0)]
    t = np.linspace(0, 1, 17)
    u = 1 - t
    basis = np.stack((u**3, 3*u*u*t, 3*u*t*t, t**3), axis=1)
    return np.vstack(((basis @ front)[:-1], basis @ rear))


def amber(x, y, z):
    # Stay inside the original gold atlas island as the glass gets wider.
    return ((780 + x*310/WIDTH)/1024, (726 + (z+7)*61)/1024)


def canopy():
    for key in ('glass', 'move_fb_canopy', 'canopy_sill'):
        parts.pop(key, None)
    theta = np.linspace(0, np.pi, 25)
    arcs = np.array([np.stack((WIDTH*w*np.cos(theta), y+h*np.sin(theta),
                               np.full_like(theta, z)), axis=1) for z,y,w,h in profile()])
    part('glass', HINGE, 'move_fb_canopy', 1)
    for a,b in zip(arcs[1:-2], arcs[2:-1]):
        bridge(a, b, 0xffffff, amber, False)
    # Triangle fans close both ends without a flat vertical cap.
    for tip, arc in ((arcs[0,0], arcs[1,::-1]), (arcs[-1,0], arcs[-2])):
        for a,b in zip(arc, arc[1:]):
            face([a, b, tip], 0xffffff, amber)
    parts['glass'][3] = smooth_shell(parts['glass'][3])

    # Sweep a single continuous rail along the outline. Neighbouring
    # sections share vertices, including at both ends of the hood.
    path = np.concatenate((arcs[:-1,0], arcs[:0:-1,-1]))
    tangent = np.roll(path, -1, axis=0) - np.roll(path, 1, axis=0)
    outer = np.column_stack((tangent[:,2], np.zeros(len(path)), -tangent[:,0]))
    outer /= np.linalg.norm(outer, axis=1, keepdims=True)
    part('move_fb_canopy', HINGE)
    for height, radius, color, count in [(0,.044,0x9ca5af,8), (.044,.016,0x11151e,6)]:
        angles = np.arange(count)*2*np.pi/count
        rings = (path[:,None,:] + radius*outer[:,None,:]*np.cos(angles)[:,None]
                 + (height + radius*np.sin(angles))[:,None]*np.array([0,1,0]))
        for a,b in zip(rings, np.roll(rings, -1, axis=0)):
            bridge(a, b, color)

    parts['move_fb_canopy'][3] = smooth_shell(parts['move_fb_canopy'][3])

    # Fixed returns meet the fuselage below the rail and stay clear of the
    # consoles when the moving hood opens.
    part('canopy_sill')
    inner = path * [.64,1,1] - [0,.16,0]
    bridge(inner, path, 0x75818b)
    parts['canopy_sill'][3] = smooth_shell(parts['canopy_sill'][3])


def console_body(box):
    """Round the console body under the original switch plate."""
    x0, y0, z0 = box[:,:,:3].min((0,1))
    x1, y1, z1 = box[:,:,:3].max((0,1))
    radius = .023
    outline = []
    for i, (x,y) in enumerate(((x1,y1), (x0,y1), (x0,y0), (x1,y0))):
        centre = np.array([x,y]) + radius*np.sign([(x0+x1)/2-x, (y0+y1)/2-y])
        for a in np.linspace(i*np.pi/2, (i+1)*np.pi/2, 5):
            outline.append(centre + radius*np.array([np.cos(a), np.sin(a)]))
    front, back = [np.array([(x,y,z) for x,y in outline]) for z in (z0,z1)]
    # Sample the original end and side paint swatches from the donor atlas.
    def swatch(index):
        u,v = box[index,:,3:5].mean(0)
        return (u,v,u,v)
    cap(front[::-1], 0xffffff, swatch(2))
    cap(back, 0xffffff, swatch(3))
    bridge(front, back, 0xffffff, swatch(4))


def instrument_hood():
    """A continuous curved brow around the upper and outboard displays."""
    part('fine_avionics', mat=3)
    # Follow the two instrument rows. Tuck the lower edge behind the
    # trim lip while keeping the face in front of the donor panel.
    def close_end(section, left):
        # Split the concave lip into convex faces before triangulation.
        for ids in ([1,2,3,4], [0,1,4,5,6,7,8]):
            patch = section[ids]
            cap(patch if left else patch[::-1], 0x202c36)

    last = None
    for angle in np.linspace(-np.pi/2, np.pi/2, 49):
        x = .458*np.sin(angle)
        y = 3.329 + .126*np.cos(angle)**.60
        shoulder = np.clip((abs(x)-.153)/.065, 0, 1)
        f = shoulder*shoulder*(3-2*shoulder)
        z = -5.674 + .028*f
        bottom = min(y-.006, 3.434-.059*f)
        section = np.array([(x,y,-5.782), (x,y,z-.006), (x,bottom,z-.006),
                            (x,bottom,z), (x,y,z), (x,y+.004,z+.005),
                            (x,y+.011,z+.005), (x,y+.015,z), (x,y+.009,-5.782)])
        if last is None:
            close_end(section, True)
        else:
            for i,c in enumerate((0x151e28,0x1b2631,0x24323f,0x202c36,0x222d39,
                                  0x394859,0x526374,0x293440,0x212934)):
                j = (i+1)%len(section)
                face([last[i],section[i],section[j],last[j]],c)
        last = section
    close_end(last, False)
