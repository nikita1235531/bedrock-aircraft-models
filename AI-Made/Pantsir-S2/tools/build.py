"""Панцирь-С2 на КамАЗ-6560. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр."""
import os, json
from geo import *
import hull, gear, turret, cabin, operators, anim
# имя: (секунды, 'loop' или 'hold', {кость: (канал, конечное значение)})
ANIM = dict(radar_spin=(3, 'loop', dict(radar=('rotation', (0, 360, 0)))), radar_stow=(2.4, 'hold', dict(radar_fold=('rotation', (80, 0, 0)))),
    weapons_up=(1.6, 'hold', {b: ('rotation', (45, 0, 0)) for b in ('barrel_l', 'barrel_r')}), jacks_down=(2, 'hold', {b: ('position', (0, -6, 0)) for b in ('jack_fl', 'jack_fr', 'jack_rl', 'jack_rr')}))
m = Model('Pantsir-S2')
with m.group('root'):
    with m.group('body', (0, 25, 0)):
        gear.chassis(m); hull.cab(m); hull.body(m)
        with m.group('interior', (0, 24, -60)): cabin.build(m)
        with m.group('operators', (0, 25.6, -20)): operators.build(m)
    gear.wheels(m); turret.turret(m)
here = os.path.dirname(os.path.abspath(__file__))
path = os.environ.get('OUT') or os.path.join(here, '..', 'Pantsir-S2.bbmodel'); size, _ = m.save(path, 'Pantsir-S2.png'); anim.write(path, ANIM)
print(m.stats(), 'текстура', size); cabin.numbers(os.path.join(here, '..', 'pjm-vehicles.json'))
