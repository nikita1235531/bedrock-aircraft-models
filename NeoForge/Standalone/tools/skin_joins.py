"""Align neighbouring exterior paint islands on the 0.15.9 meshes and skins."""
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
from scipy.spatial import cKDTree
from airframe import parts, root, save
from airbrakes import load
from fleet_panels import FINISH, SHELL


def cheeks(image):
    # The four flat-tinted Su-30 faces have no usable UV area. Extend a
    # neighbouring panel into two spare islands, matching both sides.
    q = parts['airframe'][3].reshape(-1,4,9)
    for i in [69,199,3646,3842]:
        f = q[i]
        assert (f[:,8]==0x42444b).all()
        x,y,z = f[:,:3].T
        u = 200 + (z+6.7)*20
        v = 900 + (y-2.9-.18*(z+4))*23 if i in (3646,3842) else 960+(1.12-abs(x))*22
        f[:,3:5] = np.column_stack((u,v))/1024
        f[:,8] = 0xffffff
    for start,end in [(882,924),(955,982)]:
        tile = image[start:end,190:300]
        assert not tile[:,:,3].any()
        v,u = np.indices(tile.shape[:2])
        # Mirror the donor across the fuselage seam, avoiding its UV border.
        tile[:] = image[368+abs((u-9)%100-50),225+abs((v+2)%12-6)]
        assert (tile[:,:,3]==255).all()


def borders():
    samples = []
    for key,(_,_,mat,verts) in parts.items():
        if mat or not (key=='airframe' or key.startswith(SHELL)):
            continue
        for f in verts.reshape(-1,4,9):
            uv = f[:,3:5]*1024
            if np.ptp(uv,axis=0).min()<3 or (f[:,8]!=0xffffff).any():
                continue
            normal = np.cross(f[1,:3]-f[0,:3],f[2,:3]-f[0,:3])
            if np.linalg.norm(normal)<.025:
                continue
            normal /= np.linalg.norm(normal)
            for a,b in zip(f,np.roll(f,-1,axis=0)):
                d = b[:3]-a[:3]
                size = np.linalg.norm(d)
                edge = (b[3:5]-a[3:5])*1024
                length = np.linalg.norm(edge)
                if size<.2 or length<5:
                    continue
                inward = np.array([-edge[1],edge[0]])/length
                depth = (uv.mean(0)-a[3:5]*1024)@inward
                if abs(depth)<1.2:
                    continue
                count = int(np.ceil(size*40))
                t = (np.arange(count)[:,None]+.5)/count
                pos = a[:3]+t*d
                tex = a[3:5]*1024+t*edge+inward*np.sign(depth)*.68
                samples.append(np.column_stack((pos,tex,np.tile(np.r_[normal,d/size],(count,1)))))
    points = np.vstack(samples)
    # Pair edges in model space, including edges split into multiple segments.
    pairs = cKDTree(points[:,:3]).query_pairs(.018,output_type='ndarray')
    a,b = points[pairs[:,0]],points[pairs[:,1]]
    valid = (np.abs((a[:,5:8]*b[:,5:8]).sum(1))>.68)
    valid &= np.abs((a[:,8:]*b[:,8:]).sum(1))>.98
    valid &= np.linalg.norm(a[:,3:5]-b[:,3:5],axis=1)>4
    uv = np.floor(points[pairs[valid],3:5]).astype(int)
    uv = uv[((uv>=0)&(uv<1024)).all((1,2))]
    return np.unique(uv[:,:,1]*1024+uv[:,:,0],axis=0)


def align(image,pairs):
    rgb = image[:,:,:3].astype(float)
    r,g,b = rgb.transpose(2,0,1)
    valid = ((image[:,:,3]==255)&(r-g<19)&(g-r<86)&(b-g<58)&
             (rgb.min(2)>24)&(rgb.min(2)<209)&(rgb.max(2)>47))
    # Blend point samples with local paint averages. Exclude transparent
    # atlas cells and keep the correction near the shared edges.
    def blur(a,sigma):
        return gaussian_filter(a,(sigma,sigma,0),mode='constant')
    weight = valid[:,:,None].astype(float)
    base = blur(rgb*weight,1.3)/np.maximum(blur(weight,1.3),1e-6)
    pairs = pairs[valid.ravel()[pairs].all(1)]
    a,b = pairs.T
    gap = base.reshape(-1,3)[b]-base.reshape(-1,3)[a]
    raw = rgb.reshape(-1,3)
    gap = .4*gap+.6*(raw[b]-raw[a])
    keep = (np.abs(gap).max(1)<93)&(np.abs(gap).max(1)>3)
    a,b,gap = a[keep],b[keep],gap[keep]
    offsets = np.zeros((1024*1024,4))
    np.add.at(offsets,a,np.column_stack((gap,np.ones(len(a)))))
    np.add.at(offsets,b,np.column_stack((-gap,np.ones(len(b)))))
    field = blur(offsets.reshape(1024,1024,4),1.12)
    shift = field[:,:,:3]/np.maximum(.25,field[:,:,3:])
    out = rgb + np.clip(shift*.48,-32,32)*weight
    image[:,:,:3] = np.clip(np.rint(out),0,255)
    before = np.abs(rgb.reshape(-1,3)[a]-rgb.reshape(-1,3)[b]).mean()
    flat = image[:,:,:3].astype(float).reshape(-1,3)
    after = np.abs(flat[a]-flat[b]).mean()
    print(len(a),round(before,2),round(after,2))
    assert after<before


def bake(model):
    parts.clear()
    load(model,None)
    names = [model,model+'_ua'] if model in ('mig_29','su_24m') else [model]
    for name in names:
        path = root/'textures/bedrock/vehicle'/(name+'.png')
        pixels = np.array(Image.open(path).convert('RGBA'))
        if model=='su_30':
            cheeks(pixels)
        if name==model:
            pairs = borders()
        print(name,end=' ')
        align(pixels,pairs)
        Image.fromarray(pixels).save(path)
    if model=='su_30':
        save(model)


if __name__ == '__main__':
    for model in FINISH:
        bake(model)
