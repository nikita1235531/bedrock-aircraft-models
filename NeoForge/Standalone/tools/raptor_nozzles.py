"""Mirrored F-22 exhaust shells, drawn in the airframe's local coordinates."""
from math import cos, sin, tau

from airframe import part, face, bridge, cap, ring

METAL = (.18, .18, .90, .90)
HEIGHT = 2.492
LIP = 7.77
# Each row runs from one moving flap to the next, including the side wedges.
# Depth, flat half width, half height, corner bevel, sweep, cheek projection,
# flap colour, side colour. The return folds back into the recessed lining.
ROWS = (
    (6.195, .692, .611, .195, .000, .000, 0x505c69, 0x485361),
    (6.432, .694, .590, .169, .045, .008, 0x686f7b, 0x535d69),
    (6.530, .691, .578, .157, .064, .010, 0x89929c, 0x626e7c),
    (6.558, .692, .557, .146, .069, .015, 0x272d38, 0x272d38),
    (6.613, .689, .554, .144, .078, .019, 0x3e4550, 0x343b46),
    (6.809, .684, .531, .137, .142, .047, 0x777e88, 0x545e69),
    (6.855, .681, .518, .135, .150, .053, 0x3d4550, 0x353c47),
    (7.048, .681, .497, .126, .196, .072, 0x999fa9, 0x707b89),
    (7.076, .680, .486, .125, .202, .080, 0x4a4b54, 0x363e48),
    (7.469, .676, .422, .110, .263, .192, 0x4c505a, 0x464d57),
    (7.503, .675, .411, .107, .267, .202, 0x292d38, 0x252b34),
    (7.710, .672, .383, .100, .287, .275, 0x727882, 0x56606d),
    (7.749, .670, .377, .096, .294, .289, 0xa2a8ad, 0x858d96),
    (LIP,   .666, .359, .093, .296, .296, 0x777e86, 0x596271),
    (LIP,   .633, .318, .063, .296, .296, 0x555862, 0x49505d),
    (7.735, .631, .315, .059, .294, .288, 0x242830, 0x282e37),
    (7.621, .636, .333, .060, .274, .246, 0x5b544e, 0x44434a),
    (7.576, .640, .336, .062, .266, .221, 0x292932, 0x292b33),
    (7.360, .642, .365, .065, .213, .139, 0x423e40, 0x37363c),
    (7.326, .644, .373, .067, .209, .134, 0x1b1b22, 0x1c1e27),
    (6.922, .647, .420, .075, .084, .048, 0x312f34, 0x2a292e),
    (6.883, .649, .429, .078, .076, .042, 0x16181e, 0x191b22),
    (6.548, .650, .462, .087, .000, .000, 0x23252c, 0x181b22),
)


def contour(x, z, width, height, bevel, sweep, point):
    # Split the V at its centre so the two halves have a real crease.
    half = [(width + bevel, 0, z - sweep + point),
            (width + bevel * .91, height - bevel, z - sweep)]
    half += [(width * u, height, z - sweep * abs(u)) for u in (1, .75, .5, .25, 0, -.25, -.5, -.75, -1)]
    half.append((-width - bevel * .91, height - bevel, z - sweep))
    return [(x + sign * u, HEIGHT + sign * v, d) for sign in (1, -1) for u, v, d in half]


def nozzle(side, sign):
    x = sign * .899
    name = 'move_fb_jet_' + side
    part(name, (x, HEIGHT, LIP), mat=3)
    last = None
    for z, width, height, bevel, sweep, point, paint, cheek in ROWS:
        row = contour(x, z, width, height, bevel, sweep, point)
        if last is not None:
            for i in range(len(row)):
                j = (i + 1) % len(row)
                f = i % 12
                colour = paint if 2 <= f < 10 else cheek
                if f in (3, 5, 6, 8):
                    colour -= 0x040404
                face([last[i], last[j], row[j], row[i]], colour, METAL)
        last = row
    # Seal the bore. The inner rings sit in front of this back face.
    for i, a in enumerate(last):
        face([(x, HEIGHT, 6.548), a, last[(i+1) % len(last)]], 0x10121a, METAL)
    part('rim_' + side, parent=name, mat=3)
    for r, depth, colour in ((.63, 6.57, 0x272833), (.46, 6.59, 0x2d2c32), (.24, 6.61, 0x202129)):
        outer = ring(x, HEIGHT, depth, r, r*.67, 32)
        inner = ring(x, HEIGHT, depth+.018, r-.024, (r-.024)*.67, 32)
        bridge(outer, inner, colour, METAL)
    for i in range(24):
        t = i*tau/24
        face([(x+r*cos(a), HEIGHT+.67*r*sin(a), 6.56)
              for r, a in ((.22,t), (.62,t+.12), (.62,t+.16), (.22,t+.09))], 0x24242c, METAL)


def divider():
    # The spine between the exhausts stays fixed while both flaps travel.
    part('aft_fairing_c', mat=3)
    last = None
    for z,w,h,c in ((6.28,.009,.343,0x353c46), (6.64,.055,.52,0x545e69),
                    (7.33,.081,.485,0x434a57), (7.72,.094,.405,0x555e68),
                    (7.88,.070,.335,0x343b44), (7.94,.014,.286,0x2a303b)):
        row = [(w*u, HEIGHT+h*v, z) for u,v in
               [(1,0), (.72,.88), (0,1), (-.72,.88), (-1,0), (-.72,-.88), (0,-1), (.72,-.88)]]
        if last is not None:
            bridge(last, row, c, METAL)
        last = row
    cap(last, 0x242a34, METAL)
