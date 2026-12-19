"""Tandem main gear for the Ash Su-34. Keep the existing tyre UVs and ground height."""
from copy import deepcopy


def tandem_gear(geo):
    bones = geo['bones']
    for side in (-1, 1):
        wheel = next(b for b in bones if b['name'] == f'move_fb_wheel_{side}')
        leg = next(b for b in bones if b['name'] == wheel['parent'])
        x, y, z = wheel['cubes'][0]['pivot']
        # Scale the donor axle spacing to the diameter of the animated tyre.
        half = round(19.375 / 17.8 * y, 4)
        beam = dict(name=f'move_fb_bogie_{side}', parent=leg['name'], pivot=[x,y,z], cubes=[])
        bones.insert(bones.index(wheel), beam)
        inward = 3.2 * side

        def bar(cx, cz, width, height, length):
            beam['cubes'].append(dict(origin=[cx-width/2, y-height/2, cz-length/2],
                                      size=[width,height,length], uv=deepcopy(leg['cubes'][1]['uv'])))

        bar(x+inward, z, 1.65, 2.45, 2*half+1.6)
        bar(x+inward/2, z, 4.8, 2.6, 2.6)
        rear = deepcopy(wheel)
        rear['name'] = f'move_fb_aft_wheel_{side}'
        bones.append(rear)
        for part, dz in ((wheel,-half), (rear,half)):
            bar(x+inward/2, z+dz, 3.6, 1.8, 1.8)
            part['parent'] = beam['name']
            part['pivot'] = [x,y,z+dz]
            for cube in part['cubes']:
                for key in ('origin','pivot'):
                    if key in cube:
                        cube[key][2] += dz
