"""Bake Flight Blocks game materials and render the Check.java meshes with Three.js.
Run in the directory containing the exported .geo.json.baked files.
"""
import sys
import base64
import json
from pathlib import Path
from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1]
textures = root/'resources/assets/flightblocks/textures'
three = (root.parent/'Flight-Blocks/Cockpit.html').read_text().split('<script>')[1].split('</script>')[0]
render = r"""async ([parts,source,kind,ua])=>{
 const T=THREE;
 const renderer=new T.WebGLRenderer({antialias:true,alpha:true,preserveDrawingBuffer:true});
 const scene=new T.Scene(),eye=new T.OrthographicCamera(-1,1,1,-1,.1,250);
 const base=await new T.TextureLoader().loadAsync(source);
 let texture=base;
 const result={};
 if(ua){
   // Project circular insignia through each panel's local UV-to-model basis.
   // Shared UVs on the Su-24 wings and fin also cover their mirrored faces.
   const decals=kind==='su_24m'?
    [[201,148,.059,.022,.047,.45],[603,206,.062,-.044,.043,.57]]:
    [[54,188,.057,.026,.051,.48],[777,314,.057,.026,.040,.45],
     [943,191,.062,-.027,.056,.415],[1007,191,.062,-.019,.056,.415],
     [178,406,.062,-.027,.056,.415],[242,406,.062,-.019,.056,.415]];
   const atlas=document.createElement('canvas');
   atlas.width=atlas.height=2048;
   const ctx=atlas.getContext('2d');
   ctx.imageSmoothingEnabled=false;
   ctx.drawImage(base.image,0,0,atlas.width,atlas.height);
   const texel = 2;
   for (const [x,y,a,b,c,r] of decals) {
     const rx = r/a, ry = r/c, shear = -b*r/(a*c);
     const halfWidth = Math.ceil(rx + Math.abs(shear));
     const halfHeight = Math.ceil(ry);
     // Sample on the original 1024-pixel atlas grid for hard, blocky edges.
     for (let py = y-halfHeight; py <= y+halfHeight; py++) {
       const v = (py+.5-y)/ry;
       for (let px = x-halfWidth; px <= x+halfWidth; px++) {
         const u = (px+.5-x-shear*v)/rx;
         const radius = Math.hypot(u,v);
         if (radius > 1) continue;
         ctx.fillStyle = radius <= .56 ? '#ecc133' : '#235db0';
         ctx.fillRect(px*texel,py*texel,texel,texel);
       }
     }
   }
   result.skin=atlas.toDataURL().split(',')[1];
   texture=new T.CanvasTexture(atlas);
 }
 texture.flipY=false;texture.colorSpace=T.SRGBColorSpace;
 texture.magFilter=T.NearestFilter;texture.minFilter=T.NearestFilter;
 const material=new T.MeshStandardMaterial({map:texture,side:T.DoubleSide,roughness:.88,alphaTest:.1});
 const glass=new T.MeshStandardMaterial({map:texture,side:T.DoubleSide,transparent:true,opacity:.76});
 const meshes=[];
 for(const [name,v,q] of parts){
   if(/jet_|gear_|wheel_|scar|breakcap|lenses|rack_|store_|displays/.test(name))continue;
   for(const d of [v,q]){
     if(!d.positions.length)continue;
     const g=new T.BufferGeometry();
     g.setAttribute('position',new T.Float32BufferAttribute(d.positions,3));
     g.setAttribute('uv',new T.Float32BufferAttribute(d.uvs,2));
     if(d.quadCount){
       const ids=[];
       for(let j=0;j<d.quadCount*4;j+=4)ids.push(j,j+1,j+2,j,j+2,j+3);
       g.setIndex(ids);g.computeVertexNormals();
     }else g.setAttribute('normal',new T.Float32BufferAttribute(d.normals,3));
     const mesh=new T.Mesh(g,name.includes('glass')?glass:material);
     scene.add(mesh);meshes.push(mesh);
   }
 }
 const sun=new T.DirectionalLight(0xfffaf4,2.25);
 sun.position.set(6,11,-4);
 scene.add(sun,new T.HemisphereLight(0xf6faff,0x939eb3,1.92));
 function shot(w,h,angle,hud=false){
   eye.position.set(...angle);eye.lookAt(0,3,0);eye.updateMatrixWorld();
   let bounds=new T.Box3(),point=new T.Vector3();
   for(const m of meshes){
     const attr=m.geometry.attributes.position;
     for(let i=0;i<attr.count;i++)bounds.expandByPoint(point.fromBufferAttribute(attr,i).applyMatrix4(eye.matrixWorldInverse));
   }
   const mid=bounds.getCenter(new T.Vector3()),d=bounds.getSize(new T.Vector3());
   const span=Math.max(d.x,d.y*w/h)*.525;
   eye.left=mid.x-span;eye.right=mid.x+span;eye.top=mid.y+span*h/w;eye.bottom=mid.y-span*h/w;
   eye.updateProjectionMatrix();renderer.setSize(w*3,h*3);
   if(hud){material.color.setScalar(.45);material.emissive.setScalar(.49);glass.opacity=1;}
   renderer.render(scene,eye);
   const cv=document.createElement('canvas');cv.width=w;cv.height=h;
   const ctx=cv.getContext('2d');ctx.imageSmoothingQuality='high';
   ctx.drawImage(renderer.domElement,0,0,w,h);
   return cv.toDataURL().split(',')[1];
 }
 result.item=shot(64,64,[45,49,-38]);
 result.container=shot(128,128,[45,49,-38]);
 result.preview=shot(704,472,[49,54,-34]);
 result.reverse=shot(704,472,[-49,34,41]);
 result.hud=shot(256,64,[78,7,-1],true);
 renderer.dispose();
 return result;
}"""
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path='/usr/bin/chromium', args=['--enable-unsafe-swiftshader'])
    page = browser.new_page()
    page.set_content('<script>'+three+'</script>')
    for key in (sys.argv[1:] or ('mig_29','su_24m','su_33','su_30','su_34')):
        parts = json.loads(Path(key+'.geo.json.baked').read_text())
        folder = textures/'bedrock/vehicle'
        data = 'data:image/png;base64,'+base64.b64encode((folder/(key+'.png')).read_bytes()).decode()
        for ua in ([False] if key in ('su_33','su_30','su_34') else [False,True]):
            filename=key+('_ua' if ua else '')+'.png'
            result=page.evaluate(render,[parts,data,key,ua])
            for role,directory in [('item',textures/'item'),('container',textures/'vehicle_icon/container'),
                                   ('hud',textures/'vehicle_icon'),('skin',folder),('preview',Path('preview')),('reverse',Path('reverse'))]:
                if role not in result:continue
                directory.mkdir(exist_ok=True,parents=True)
                (directory/filename).write_bytes(base64.b64decode(result[role]))
    browser.close()
