"""Verify all aircraft, including the optional Su-34 resource override."""
from io import BytesIO
import json
import sys
import zipfile
import numpy as np
from PIL import Image

prefix='assets/flightblocks/'
def bones(archive,name):
    model=json.loads(archive.read(prefix+'models/bedrock/vehicle/'+name+'.geo.json'))
    return {b['name']:b for b in model['minecraft:geometry'][0]['bones']}

def check(archive,name):
    parts=bones(archive,name.removesuffix('_ua'))
    skin=Image.open(BytesIO(archive.read(prefix+'textures/bedrock/vehicle/'+name+'.png'))).convert('RGBA')
    for side in 'lr':
        nozzle='move_fb_nozzle_'+side
        rim=parts['pilot_rim_'+side]
        assert rim['parent']==nozzle
        center=parts[nozzle]['pivot']
        mesh=rim['poly_mesh']
        pts=np.asarray(mesh['positions'])-center
        uv=np.asarray(mesh['uvs'])*[skin.width,-skin.height]+[0,skin.height]
        disc=pts[np.linalg.norm(pts[:,:2],axis=1)<.01]
        assert len(disc)>=16 and 0<disc[:,2].min()<pts[:,2].max()
        scale=skin.height//1024
        colors=skin.crop(tuple(x*scale for x in (70,534,122,586)))
        assert colors.getextrema()[3]==(255,255) and len(colors.getcolors(65536))>32
        assert np.allclose(uv[-1]/scale,[100,560],atol=5)
    return parts

with zipfile.ZipFile(sys.argv[1]) as jar, zipfile.ZipFile(sys.argv[2]) as pack:
    assert pack.testzip() is None
    assert json.loads(pack.read('pack.mcmeta'))['pack']['pack_format']==34
    for name in ('mig_29','mig_29_ua','su_24m','su_24m_ua','su_30','su_33','su_34'):
        base=check(jar,name)
    override=check(pack,'su_34')
    assert set(override)==set(base)|{'move_fb_eye'}
    assert override['move_fb_eye']['parent']=='su_34'
    for name,b in base.items():
        assert b.get('parent')==override[name].get('parent')
        if name.startswith(('move_fb_rack_', 'move_fb_jet_', 'move_gear_', 'move_fb_nozzle_')):
            assert b['pivot']==override[name]['pivot']
        if name.startswith(('move_fb_flap_', 'move_fb_fold_', 'move_fb_ail_', 'move_fb_tail_', 'move_fb_tip_', 'move_fb_rudder_')):
            assert override[name]['poly_mesh']['polys']
    print('All seven skins and both nozzle cores OK, Su-34 skeleton and attachment points preserved')
