"""Анимации в .bbmodel: ход от нуля до конечного значения, плавно, ключи линейные."""
import json, random, uuid
def write(path, A):
    d = json.load(open(path)); G = {g['name']: g['uuid'] for g in d['groups']}; r = random.Random(11); u = lambda: str(uuid.UUID(int=r.getrandbits(128), version=4)); d['animations'] = []
    for name, (T, mode, B) in A.items():
        N = 8 if mode == 'loop' else 10; an = {}
        for bone, (ch, end) in B.items():
            K = []
            for i in range(N + 1):
                t = i / N; k = t if mode == 'loop' else t * t * (3 - 2 * t)
                K.append(dict(channel=ch, data_points=[{c: str(round(v * k, 3)) for c, v in zip('xyz', end)}], uuid=u(), time=round(T * t, 4), color=-1, interpolation='linear'))
            an[G[bone]] = dict(name=bone, type='bone', rotation_global=False, keyframes=K)
        d['animations'].append(dict(uuid=u(), name=name, loop=mode, override=False, length=T, snapping=20, selected=False, saved=True, path='', anim_time_update='', blend_weight='', start_delay='', loop_delay='', animators=an))
    json.dump(d, open(path, 'w'), ensure_ascii=False)
