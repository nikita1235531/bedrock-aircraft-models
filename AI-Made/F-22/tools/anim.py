"""Анимации в .bbmodel. Кость: ('rotation'|'position', конечное значение, t0, t1) или ('matrix', R(t), t0, t1): поворот считается заново на каждом ключе."""
import json, math, random, uuid
def euler(R): y = math.asin(max(-1, min(1, -R[2][0]))); return [math.degrees(v) for v in (math.atan2(R[2][1], R[2][2]), y, math.atan2(R[1][0], R[0][0]))]
def write(path, A, N=12):
    d = json.load(open(path)); G = {g['name']: g['uuid'] for g in d['groups']}; r = random.Random(11); u = lambda: str(uuid.UUID(int=r.getrandbits(128), version=4)); d['animations'] = []
    for name, (T, mode, B) in A.items():
        an = {}
        for bone, (ch, end, t0, t1) in B.items():
            K = []
            for i in range(N + 1):
                q = i / N; k = q if mode == 'loop' else q * q * (3 - 2 * q); v = euler(end(q if ch == 'matrix' and t1 - t0 != 1 else k)) if ch == 'matrix' else [e * k for e in end]
                K.append(dict(channel='rotation' if ch == 'matrix' else ch, data_points=[{c: str(round(float(x), 3)) for c, x in zip('xyz', v)}], uuid=u(), time=round(t0 + (t1 - t0) * q, 4), color=-1, interpolation='linear'))
            if t0 > 0: K.insert(0, dict(channel=K[0]['channel'], data_points=[dict(K[0]['data_points'][0])], uuid=u(), time=0, color=-1, interpolation='linear'))
            an[G[bone]] = dict(name=bone, type='bone', rotation_global=False, keyframes=K)
        d['animations'].append(dict(uuid=u(), name=name, loop=mode, override=False, length=T, snapping=20, selected=False, saved=True, path='', anim_time_update='', blend_weight='', start_delay='', loop_delay='', animators=an))
    json.dump(d, open(path, 'w'), ensure_ascii=False)
