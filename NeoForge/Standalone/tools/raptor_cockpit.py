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
    # Avoid the painted glints at x=653..740 and x=865..890 in the pilot view.
    return ((798 + x*80/WIDTH)/1024, (726 + (z+7)*61)/1024)


def cockpit_opening(path, outer):
    """Replace the crown between the two chines with a fitted cockpit well."""
    skin = np.asarray(parts['airframe'][3]).reshape(-1,4,9)
    # The outermost point of each nose section is its chine. Take the
    # actual boundary vertices so the new panels meet the painted skin.
    points = skin[:,:,:3].reshape(-1,3)
    stations = np.unique(points[(points[:,1] > 2.48) & (points[:,2] > -7.30) & (points[:,2] < -2.86), 2])
    assert len(stations) == 8
    rows = []
    for z in stations:
        row = np.unique(points[(points[:,2] == z) & (points[:,0] >= 0)], axis=0)
        rows.append(row[row[:,1] >= row[-1,1]])
    chine = np.array([row[-1] for row in rows])
    z = skin[:,:,2]
    crown = ((z >= stations[0]) & (z <= stations[-1]) &
             (skin[:,:,1] >= np.interp(z, stations, chine[:,1]))).all(1)
    assert crown.sum() == 70
    parts['airframe'][3] = skin[~crown].reshape(-1,9)

    # Stitch the broad nose sections to the much finer canopy rail. The
    # first and last runs follow the transverse edges of the original roof.
    edge = np.vstack((rows[0][:-1], chine, rows[-1][-2::-1]))
    match = [0,2,3,5,6,7,8,10,15,19,23,26,27,28,29,30,31,32]
    assert len(edge) == len(match)
    rail = path - [0,.044,0]
    # Leave room for the bottom of the rail to sweep aft around the hinge.
    rail[:,1] -= .004*np.clip((path[:,2]-HINGE[2]+.16)/.16, 0, 1)
    def paint(x,y,z):
        return ((16+70*abs(x))/1024, (490+48*z)/1024)
    part('canopy_fairing')
    for i, (start, end) in enumerate(zip(match, match[1:])):
        mid = (start+end)//2
        panels = [[edge[i], rail[mid], edge[i+1]]]
        for j in range(start, end):
            panels.append([edge[i+int(j >= mid)], rail[j], rail[j+1]])
        for panel in panels:
            face(panel, 0xffffff, paint)
            face(np.array(panel[::-1])*[-1,1,1], 0xffffff, paint)
    parts['canopy_fairing'][3] = smooth_shell(parts['canopy_fairing'][3])

    # The fixed gasket seats against the underside of the moving frame.
    # Keep a continuous dark lining even when distant LOD hides the seat.
    part('canopy_sill')
    lip = rail - .059*outer
    bridge(lip, rail, 0x495766)
    wall = lip.copy()
    wall[:,1] -= .063
    bridge(wall, lip, 0x212c39)
    floor = wall.copy()
    floor[:,0] *= .79
    # Fit the step between the bottom of the dashboard and the foot pads.
    # Behind the seat the liner rises to meet the rear shelf.
    floor[[13,-13,14,-14,19,-19],2] = [-5.582]*2 + [-5.57]*2 + [-4.65]*2
    floor[:,1] = np.interp(floor[:,2],
                          [-6.92,-6.29,-6,-5.82,-5.582,-5.57,-4.65,-4.4,-3.85,-3.44],
                          [2.91,3.126,3.2,3.208,3.208,3.241,3.241,3.43,3.425,3.29])
    bridge(floor, wall, 0x364250)
    for i in range(len(floor)//2):
        a,b = floor[i:i+2]
        color = 0x283541 if i < 12 or i >= 20 else 0x17212b
        if i == 0:
            face([a,floor[-1],b], color)
        elif i == len(floor)//2-1:
            face([a,floor[-i],b], color)
        else:
            face([a,floor[-i],floor[-i-1],b], color)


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

    cockpit_opening(path, outer)
