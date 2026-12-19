"""Interior details for the fitted Su-34. Coordinates are Bedrock model pixels."""
import numpy as np

# Small flat swatches in the unused left margin of the Ash wing chart.
PAINT = [(29,38,57), (49,62,81), (21,27,36), (40,48,57), (62,71,79),
         (108,124,134), (180,199,205), (197,42,37), (255,88,54), (234,169,55)]
NAVY, EDGE, BLACK, RUBBER, GRAPHITE, STEEL, LIGHT, RED, ORANGE, AMBER = range(len(PAINT))


class Surface:
    def __init__(self, bone):
        self.mesh = bone.setdefault('poly_mesh', dict(normalized_uvs=True,
            positions=[], normals=[], uvs=[], polys=[]))

    def patch(self, grid, color, wrap=False):
        """One indexed grid, sharing positions and averaged normals across bends."""
        m = self.mesh
        at = len(m['positions'])
        p = np.asarray(grid)
        rows, cols = p.shape[:2]
        normals = np.zeros_like(p, dtype=float)
        for j in range(rows-1):
            for i in range(cols if wrap else cols-1):
                k = (i+1) % cols
                for tri in (((j,i),(j,k),(j+1,k)), ((j,i),(j+1,k),(j+1,i))):
                    a,b,c = (p[v] for v in tri)
                    normal = np.cross(c-a,b-a)
                    length = np.linalg.norm(normal)
                    if length < 1e-9:
                        continue
                    face = []
                    for v in tri:
                        normals[v] += normal/length
                        index = at + v[0]*cols + v[1]
                        face.append([index,index,index])
                    m['polys'].append(face)
        for point,normal in zip(p.reshape(-1,3),normals.reshape(-1,3)):
            m['positions'].append(point.round(6).tolist())
            m['normals'].append((normal/np.linalg.norm(normal)).round(6).tolist())
            if color is None:  # Glass uses its own rain/reflectance texture.
                m['uvs'].append([.5+point[0]/32, (-point[2]-55)/60])
            else:
                m['uvs'].append([1028/2048, 1-(4+color*8)/1024])


def canopy(bones):
    glass = Surface(bones['move_fb_glass'])
    frame = Surface(bones['pilot_glass_frame'])
    liner = Surface(bones['pilot_collar'])

    # Retain the low Ash profile. Round the two corners of each half-arch
    # and carry a single sheet through the bow instead of overlapping panes.
    def arch(z, height, width):
        drop = height-48.65
        half = np.array([[0,0,0], [min(width*.48,4.1),-.08,0],
                         [width*.77,-min(4.95,drop*.5),1.25], [width,-drop,3.8]])
        points = [half[0]]
        for a,b,c in zip(half,half[1:],half[2:]):
            for t in np.linspace(0,1,7):
                points.append(b+.34*((1-t)**2*(a-b)+t*t*(c-b)))
        points.append(half[-1])
        return np.vstack((np.array(points[:0:-1])*[-1,1,1],points))+[0,height,z]

    rows = np.array([arch(*s) for s in [
        (-112,49.05,4.2), (-106,51.58,7.35), (-96,55.8,9.85),
        (-88,59.02,11.45), (-84,60.57,12.15), (-81,61.55,12.65),
        (-77,62.43,13.0), (-69,63.66,13.2), (-61,64.42,12.5)]])
    glass.patch(rows, None)
    # The lower edges follow the cockpit sill even when the canopy opens.
    for index in (0,-1):
        rail = rows[:,index]
        section = np.array([[-.31,-.18,0],[-.31,.24,0],[-.2,.45,0],
                            [.2,.45,0],[.31,.24,0],[.31,-.18,0]])
        frame.patch(rail[:,None,:]+section, NAVY, True)
    # Carry the seal around the front and back edges of the moving hood.
    seal = np.array([[0,-.35,-.34],[0,.17,-.34],[0,.35,-.16],
                     [0,.35,.16],[0,.17,.34],[0,-.35,.34]])
    for index in (0,-1):
        frame.patch(rows[index,:,None,:]+seal, NAVY, True)
    # A closed, chamfered central mullion follows the curved roof.
    middle = rows[:,len(rows[0])//2]
    bar = np.array([[-.65,-.42,0],[-.65,.12,0],[-.48,.29,0],[.48,.29,0],
                    [.65,.12,0],[.65,-.42,0],[.50,-.56,0],[-.5,-.56,0]])
    frame.patch(middle[:,None,:]+bar, NAVY, True)
    for end, contour in ((middle[0],bar[::-1]), (middle[-1],bar)):
        frame.patch([end+contour,np.tile(end,(len(bar),1))], NAVY, True)
    # Bow section, bevelled on both sides. Shift its shoulders outwards
    # along the surface so the belt has thickness at the lower corners too.
    bow = rows[5]
    tangent = np.gradient(bow,axis=0)
    radial = np.column_stack((-tangent[:,1],tangent[:,0],np.zeros(len(bow))))
    radial /= np.linalg.norm(radial,axis=1)[:,None]
    longitudinal = (rows[6]-rows[4])/7
    profile = [(-1.35,-.65),(-1.35,.20),(-1.06,.48),(1.06,.48),
               (1.35,.20),(1.35,-.65),(1.08,-.83),(-1.08,-.83),(-1.35,-.65)]
    frame.patch([bow+u*longitudinal+v*radial for u,v in profile], NAVY)
    # Fixed coaming seals the front of the instrument deck. Its ends are
    # buried in the donor sidewalls, clear of the six luminous display faces.
    liner.patch([[[-9.4,y,z],[9.4,y,z]] for y,z in
                 [(42,-94),(48.8,-94),(49.25,-95),(49.25,-102),(48.6,-106),(42,-106)]], RUBBER)


def turned(mesh, origin, rings, color, axis=1, count=12):
    """Capped elliptical sections. Axis 1 runs up the stick, 2 faces the pilot."""
    angle = np.arange(count)*2*np.pi/count
    rows = []
    for h,rx,rz,shift in rings:
        row = np.column_stack((rx*np.cos(angle),np.full(count,h),rz*np.sin(angle)+shift))
        if axis==2:
            row = row[:,[0,2,1]]*[1,-1,1]
        rows.append(row+origin)
    mesh.patch(rows,color,True)
    # Separate cap normals keep the shoulders sharp.
    for rim in (rows[0][::-1],rows[-1]):
        mesh.patch([rim,np.tile(rim.mean(0),(count,1))],color,True)


def controls(bones, side, sign):
    stick = bones['move_fb_stick_'+side]
    pivot = np.array(stick['pivot'])
    stick.pop('cubes')
    handle = Surface(stick)
    base = Surface(bones['pilot_collar'])
    # Fixed socket overlaps the console and surrounds the moving hinge.
    turned(base,pivot,[(-.62,.49,.5,0),(-.32,.49,.5,0),(-.22,.43,.45,0)],GRAPHITE)
    turned(base,pivot,[(-.36,.50,.51,0),(-.31,.50,.51,0)],STEEL)
    turned(base,pivot,[(-.23,.42,.43,0),(-.11,.41,.42,0),(.03,.34,.35,0),
                       (.12,.28,.29,0)],BLACK)
    turned(handle,pivot,[(-.21,.17,.17,0),(.72,.15,.15,0)],STEEL)
    for h,r in ((.09,.31),(.24,.275),(.39,.24)):
        turned(handle,pivot,[(h-.1,r-.06,r-.06,0),(h,r,r,0),(h+.07,r-.05,r-.05,0)],RUBBER)
    # Palm rest and grip centre track GripPose.anchor at y=1.46, z=.051.
    turned(handle,pivot,[(.62,.23,.22,0),(.79,.46,.39,.01),(.94,.46,.4,.02),
                         (1.02,.31,.3,.03)],GRAPHITE)
    turned(handle,pivot,[(.85,.465,.396,.02),(.89,.465,.396,.02)],EDGE)
    turned(handle,pivot,[(.96,.28,.28,.04),(1.28,.25,.24,.065),
                         (1.72,.24,.25,.03),(2.03,.31,.29,-.04)],BLACK)
    for h in (1.16,1.38,1.60):
        turned(handle,pivot,[(h-.04,.25,.245,.05),(h,.266,.26,.05),
                             (h+.04,.25,.245,.05)],RUBBER)
    turned(handle,pivot,[(1.87,.30,.29,0),(2.01,.5,.36,.02),
                         (2.38,.49,.36,.02),(2.53,.39,.30,0)],GRAPHITE)
    # Front finger trigger tucked into the head, clear of the palm side.
    turned(handle,pivot,[(1.61,.12,.08,-.32),(1.72,.15,.08,-.39),
                         (1.95,.15,.1,-.38),(2.12,.13,.14,-.27)],STEEL, count=8)
    # Raised thumb hat and a recessed red pushbutton, mirrored for each seat.
    hat = pivot+[.19*sign,2.21,.30]
    turned(handle,hat,[(0,.16,.16,0),(.12,.17,.17,0)],BLACK,2)
    turned(handle,hat,[(.1,.135,.135,0),(.19,.13,.13,0),(.22,.09,.09,0)],STEEL,2,8)
    turned(handle,hat,[(.215,.065,.065,0),(.23,.06,.06,0)],GRAPHITE,2,8)
    for dx,dy in ((0,.103),(0,-.103),(.103,0),(-.103,0)):
        turned(handle,hat+[dx,dy,0],[(.185,.018,.018,0),(.216,.018,.018,0)],LIGHT,2,6)
    button = pivot+[-.18*sign,2.25,.285]
    turned(handle,button,[(0,.15,.15,0),(.12,.15,.15,0)],BLACK,2)
    turned(handle,button,[(.1,.112,.112,0),(.17,.11,.11,0),(.2,.08,.08,0)],RED,2)
    turned(handle,pivot+[-.16*sign,2.5,-.04],[(0,.16,.16,0),(.05,.155,.155,0)],BLACK)
    turned(handle,pivot+[.17*sign,2.51,-.04],[(0,.08,.08,0),(.055,.075,.075,0)],AMBER)
    turned(handle,pivot+[-.16*sign,2.5,-.04],[(0,.12,.12,0),(.09,.1,.1,0)],ORANGE)
    # Keep the original throttle levers, filling the gap down to the quadrant.
    throttle = np.array(bones['move_fb_power_'+side]['pivot'])
    turned(base,throttle,[(-.64,.42,.33,0),(-.18,.42,.33,0),(.16,.3,.25,0)],RUBBER)


def fit_cockpit(bones, atlas):
    for i,rgb in enumerate(PAINT):
        atlas.paste(rgb+(255,), (1024,8*i,1032,8*i+8))
    canopy(bones)
    controls(bones,'left',1)
    controls(bones,'right',-1)
