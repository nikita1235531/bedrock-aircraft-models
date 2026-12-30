"""F-16C. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр."""
import os, json
from geo import *
import hull, wings, gear, cockpit, anim
m = Model('F-16C')
with m.group('root'):
    with m.group('body', V(0, 2, 7.7)):
        hull.fuselage(m); hull.engine(m); hull.canopy(m); hull.details(m)
        gear.doors(m); gear.nose_leg(m); [gear.main_leg(m, s, n) for s, n in ((-1, 'l'), (1, 'r'))]
        wings.wing(m); wings.tail(m)
        with m.group('interior', V(0, 2.2, 3.9)): cockpit.cockpit(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'F-16C.bbmodel'); size, _ = m.save(path, 'F-16C.png')
def turn(nm, deg):
    x, y, z = wings.AX[nm]; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return ('matrix', lambda t: np.eye(3) + math.sin(math.radians(deg) * t) * K + (1 - math.cos(math.radians(deg) * t)) * K @ K, 0, 1)
rot = lambda v, t0=0, t1=1: ('rotation', v, t0, t1)
up = dict(gear_nose=('matrix', gear.fold('nose'), 0, 1.6), gear_l=('matrix', gear.fold('main', -1), 0, 1.6), gear_r=('matrix', gear.fold('main', 1), 0, 1.6), gear_nose_fork=('matrix', lambda t: gear.rotm((0, 90 * t * t * (3 - 2 * t), 0)), 0, 1.6), wheel_l=('matrix', gear.level(-1), 0, 1.6), wheel_r=('matrix', gear.level(1), 0, 1.6)) | {n: ('rotation', (0, 0, -a), 1.6, 2.4) for n, a in gear.DOORS.items()}
anim.write(path, dict(gear_up=(2.4, 'hold', up), flaps_down=(1, 'hold', {k + n: turn(k + n, a) for n in 'lr' for k, a in (('flaperon_', 20), ('slat_', -20))}), canopy_open=(1.8, 'hold', dict(canopy=rot((40, 0, 0), 0, 1.8))), airbrake=(1, 'hold', {f'airbrake_{k}_{n}': rot((a, 0, 0)) for n in 'lr' for k, a in (('up', -55), ('low', 55))})))
b = lambda p: [round(-p[0] / 16, 4), round(p[1] / 16, 4), round(-p[2] / 16, 4)]; ax = lambda a: [round(-a[0], 4), round(a[1], 4), round(-a[2], 4)]
json.dump(dict(scale='16 units = 1 block', rider_scale=.75, seats=[dict(name='pilot', driver=True, position=b((0, EY_ - 12.2, EZ + 1)), eye=b(EYE), exit=b((-34, 0, EZ)))],
    doors=[dict(bone='canopy', pivot=b(HOOD), axis='x', angle=40)], wheels=[dict(bone='wheel_nose', position=b(NOSE[1]), radius=NOSE[2] / 16, steer=True)] + [dict(bone='wheel_' + n, position=b((s * MAIN[1][0], *MAIN[1][1:])), radius=MAIN[2] / 16) for s, n in ((-1, 'l'), (1, 'r'))],
    landing_gear=dict(animation='gear_up', legs=['gear_nose', 'gear_l', 'gear_r'], doors=list(gear.DOORS)), screens=[dict(bone='screen_' + k, center=b(cockpit.at_screen(k)), size=[v[2] / 8, v[3] / 8], normal=[0, 0, -1]) for k, v in cockpit.SCR.items()],
    controls=dict(stick=[8, 8], throttle=20, pedals=12), surfaces=[dict(bone=k, axis=ax(a)) for k, a in wings.AX.items()] + [dict(bone=k, axis=[-1, 0, 0]) for k in ('stabilator_l', 'stabilator_r')], nozzles=[b(V(0, hull.EY, hull.NL))]), open(os.path.join(here, '..', 'pjm-vehicles.json'), 'w'), ensure_ascii=False, indent=1)
print(m.stats(), 'текстура', size)
