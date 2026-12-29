"""МиГ-29 (9-12). Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр."""
import os, json
from geo import *
import hull, wings, gear, cockpit, anim
m = Model('MiG-29')
with m.group('root'):
    with m.group('body', V(0, 1.7, 8.2)):
        hull.fuselage(m); hull.engines(m); hull.canopy(m); hull.details(m)
        gear.doors(m); gear.nose_leg(m); [gear.main_leg(m, s, n) for s, n in ((-1, 'l'), (1, 'r'))]
        wings.wing(m); wings.tail(m)
        with m.group('interior', (0, 30, -66)): cockpit.cockpit(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'MiG-29.bbmodel'); size, _ = m.save(path, 'MiG-29.png')
up = dict(gear_nose=('matrix', gear.fold('nose'), 0, 1.4), gear_l=('matrix', gear.fold('main', -1), 0, 1.4), gear_r=('matrix', gear.fold('main', 1), 0, 1.4)) | {n: ('rotation', (0, 0, -a), 1.4, 2.2) for n, a in gear.DOORS.items()}
rot = lambda *v: ('rotation', v, 0, 1)
def turn(nm, deg):
    """Поворот вокруг стреловидной линии петель."""
    x, y, z = wings.AX[nm]; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return ('matrix', lambda t: np.eye(3) + math.sin(math.radians(deg) * t) * K + (1 - math.cos(math.radians(deg) * t)) * K @ K, 0, 1)
anim.write(path, dict(gear_up=(2.2, 'hold', up), canopy_open=(1.6, 'hold', dict(canopy=('rotation', (42, 0, 0), 0, 1.6))),
    flaps_down=(1, 'hold', {k + n: turn(k + n, a) for n in 'lr' for k, a in (('flap_', 25), ('aileron_', 6), ('slat_', -14))}), airbrake=(1, 'hold', dict(brake_up=rot(-50, 0, 0), brake_down=rot(50, 0, 0)))))
b = lambda p: [round(-p[0] / 16, 4), round(p[1] / 16, 4), round(-p[2] / 16, 4)]
json.dump(dict(scale='16 units = 1 block', rider_scale=.75, seats=[dict(name='pilot', driver=True, position=b((0, CU, EYE[2] + 1)), eye=b(EYE), exit=b((-34, 0, EYE[2])))], doors=[dict(bone='canopy', pivot=b(HOOD), axis='x', angle=42)],
    wheels=[dict(bone='wheel_nose', position=b(NOSE[1]), radius=NOSE[2] / 16, steer=True)] + [dict(bone='wheel_' + n, position=b((s * MAIN[1][0], *MAIN[1][1:])), radius=MAIN[2] / 16) for s, n in ((-1, 'l'), (1, 'r'))],
    landing_gear=dict(animation='gear_up', legs=['gear_nose', 'gear_l', 'gear_r'], doors=list(gear.DOORS)), screens=[dict(bone='screen_hdd', center=b((4.05, 42.75, PZ + .42)), size=[2.2 / 16, 1.9 / 16], normal=[0, 0, -1])],
    controls=dict(stick=[12, 9], throttle=25, pedals=14), surfaces=[dict(bone=k, axis=[round(-a[0], 4), round(a[1], 4), round(-a[2], 4)]) for k, a in wings.AX.items()] + [dict(bone=k, axis=[-1, 0, 0]) for k in ('stabilator_l', 'stabilator_r', 'brake_up', 'brake_down')],
    nozzles=[b(V(s * hull.EX, hull.EY, 14.42)) for s in SX], missiles=[dict(bone=f'missile_{n}{i + 1}') for n in 'lr' for i in range(3)]), open(os.path.join(here, '..', 'pjm-vehicles.json'), 'w'), ensure_ascii=False, indent=1)
print(m.stats(), 'текстура', size)
