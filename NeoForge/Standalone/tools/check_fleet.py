"""Regression checks for exterior UV holes and the shared aircraft meshes."""
import numpy as np
from PIL import Image
from airframe import root, parts
from airbrakes import load
from check_gear import IDS


def check_flanker_colours(model, name, tex, uv):
    """Catch bright atlas fragments on the fuselage, rails and tyres."""
    if not name.startswith(('pilot_shell_body','pilot_intake_','pilot_fairing_',
                            'move_fb_brake_upper','move_fb_recess','move_fb_tip_','move_fb_wheel_')):
        return
    # Sample close to the vertices as well. A neighbouring island can cover
    # only a fraction of a pixel along the entire length of a panel.
    weights = np.vstack(([1/3]*3, np.eye(3)*.9985+.0005))
    u,v = (weights @ uv).reshape(-1,2).astype(int).T
    body = (u>=513)&(u<900)
    r,g,b = tex[v,u,:3].astype(int).T
    stray = (r>b+19)|(g>b+14)|(g>r+69)
    if model=='su_30':
        stray |= r>169
        for x,y in ((681,207),(673,313)):
            body &= ~((u>=x)&(u<x+8)&(v>=y)&(v<y+14))
    bad = body & stray
    assert not bad.any(), (model,name,'stray colour',list(zip(u[bad],v[bad]))[:3])


def check(skin):
    model = skin.removesuffix('_ua')
    load(model, None)
    with Image.open(root/'textures/bedrock/vehicle'/(skin+'.png')) as im:
        tex = np.asarray(im.convert('RGBA'))
    assert tex.shape == (1028,1028,4)
    for name,(parent,pivot,material,v) in parts.items():
        assert not parent or parent in parts, (skin,name,parent)
        assert np.isfinite(v).all() and len(v)%4 == 0, (skin,name)
        if material or not len(v) or 'scar' in name or 'breakcap' in name:
            continue
        quads = v.reshape(-1,4,9)
        triangles = quads[:,(0,1,2,0,2,3)].reshape(-1,3,9)
        a,b,c = triangles[:,:,:3].transpose(1,0,2)
        triangles = triangles[np.linalg.norm(np.cross(b-a,c-a),axis=1)>1e-8]
        uv = triangles[:,:,3:5]*1028
        if model in ('su_30','su_33'):
            check_flanker_colours(model,name,tex,uv)
        if model in ('su_30','su_33') and name.startswith(('pilot_wing_', 'move_fb_fold_', 'move_fb_flap_', 'move_fb_ail_')):
            # Both panels must sample the same paint at a shared position.
            assert np.allclose(uv[:,:,1],106+(triangles[:,:,2]+.6875)*32,atol=.001)
            u = uv[:,:,0]-(np.abs(triangles[:,:,0])-1.25)*32
            assert np.all(np.isclose(u,16,atol=.001)|np.isclose(u,228,atol=.001))
            if model=='su_33':
                rib = parts['fold_rib_'+name]
                assert rib[0]==name and len(rib[3]) and np.allclose(abs(rib[3][:,0]),5.875)
        if model=='su_30' and name=='pilot_shell_body':
            assert not np.any((abs(v[:,0])>2.2)&(v[:,2]<-.48)), 'duplicate fixed canards'
        # Only the vertical tails still have transparent star overlays.
        if model=='su_33' and name.startswith(('pilot_fin_', 'move_fb_rudder_')):
            # Insignia.java moved the high-resolution decal, leaving some
            # triangles on the original sheet. Never exempt unrelated skin.
            for lo,hi in (([935,436],[984,467]), ([90,355],[194,475])):
                uv = uv[~np.all((uv>=lo) & (uv<=hi),axis=(1,2))]
        for weights in ((1/3,1/3,1/3),(.8,.1,.1),(.1,.8,.1),(.1,.1,.8)):
            u,w = np.clip(np.einsum('ijk,j->ik',uv,weights),0,1027).astype(int).T
            missing = tex[w,u,3]<26
            if missing.any():
                raise AssertionError((skin,name,missing.sum(),list(zip(u[missing],w[missing]))[:3]))
        if name=='pilot_shell_body' and model in ('su_30','su_33'):
            tip = triangles[triangles[:,:,2].max(1)<-7.3]
            assert len(tip)>100 and np.all(tex[tuple((tip[:,:,4:2:-1]*1028).astype(int).transpose(2,0,1))][:,:,:3]>165)
    parts.clear()
    print(skin, 'OK')


if __name__ == '__main__':
    for skin in IDS:
        check(skin)
