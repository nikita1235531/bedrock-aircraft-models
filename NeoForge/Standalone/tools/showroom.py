import bpy,json,math,sys
from mathutils import Vector,Matrix
from pathlib import Path
src=Path.cwd()
fleet='--fleet' in sys.argv
out=src.parents[2]/('FlightBlocks-Fleet' if fleet else 'FlightBlocks-Iskander')/'renders'
out.mkdir(parents=True,exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.render.engine='CYCLES'
sc.cycles.samples=4
sc.cycles.use_denoising=True
sc.cycles.max_bounces=2
sc.render.resolution_percentage=100
sc.render.threads_mode='FIXED';sc.render.threads=7
sc.render.film_transparent=False
sc.view_settings.view_transform='AgX'
sc.world=bpy.data.worlds.new('Studio');sc.world.use_nodes=True
nodes=sc.world.node_tree.nodes
bg=nodes.get('Background')
bg.inputs[0].default_value=(.24,.306,.38,1);bg.inputs[1].default_value=.53
for pos,power,size,col in [((12,-16,28),13900,16,(1,.9,.76)),((-13,4,19),10100,15,(.77,.88,1)),((2,15,5),3900,9,(1,.95,.8)),((0,3,-13),2800,11,(.74,.81,1))]:
 light=bpy.data.lights.new('Softbox','AREA');light.energy=power;light.size=size;light.color=col
 ob=bpy.data.objects.new('Softbox',light);sc.collection.objects.link(ob)
 ob.location=pos;ob.rotation_euler=(-Vector(pos)).to_track_quat('-Z','Y').to_euler()
cam=bpy.data.cameras.new('Ortho');cam.type='ORTHO'
sc.camera=bpy.data.objects.new('Ortho',cam);sc.collection.objects.link(sc.camera)
def vector(v):return Vector((v[0]-8,8-v[2],v[1]-5))
def build(name):
 srcfile=src/'models/blockbench'/(name+'.bbmodel')
 model=json.loads(srcfile.read_text())
 vertices=[];faces=[];coords=[]
 W=model['resolution']['width'];H=model['resolution']['height']
 for cube in model['elements']:
  idx=len(vertices)
  origin=vector(cube['origin'])
  matrix=Matrix.Identity(3)
  for axis,a in zip(['X','Z','Y'],cube.get('rotation',[0,0,0])):
   if a:matrix=Matrix.Rotation(math.radians(-a if axis=='Y' else a),3,axis)@matrix
  for i in range(8):
   v=vector([cube['to' if i&(1<<a) else 'from'][a] for a in range(3)])
   vertices.append(origin+matrix@(v-origin))
  for face,order in dict(south=(4,5,7,6),north=(1,0,2,3),east=(5,1,3,7),west=(0,4,6,2),up=(6,7,3,2),down=(0,1,5,4)).items():
   u,v,U,V=cube['faces'][face]['uv']
   faces.append(tuple(idx+i for i in order))
   coords.extend([(u/W,1-V/H),(U/W,1-V/H),(U/W,1-v/H),(u/W,1-v/H)])
 mesh=bpy.data.meshes.new(name)
 mesh.from_pydata(vertices,[],faces);mesh.update()
 uv=mesh.uv_layers.new()
 for loop,co in zip(uv.data,coords):loop.uv=co
 ob=bpy.data.objects.new(name,mesh);sc.collection.objects.link(ob)
 mat=bpy.data.materials.new(name);mat.use_nodes=True
 tex=mat.node_tree.nodes.new('ShaderNodeTexImage');tex.interpolation='Closest'
 tex.image=bpy.data.images.load(str(src/'resources/assets/flightblocks/textures/item'/(('fleet' if fleet else name)+'.png')))
 bs=mat.node_tree.nodes.get('Principled BSDF')
 bs.inputs['Roughness'].default_value=.72
 bs.inputs['Metallic'].default_value=.22
 mat.node_tree.links.new(tex.outputs['Color'],bs.inputs['Base Color'])
 mat.node_tree.links.new(tex.outputs['Alpha'],bs.inputs['Alpha'])
 mesh.materials.append(mat)
 return ob,vertices
views=dict(hero=(.9,-1,.52),side=(1,0,0),front=(0,-1,0),rear=(0,1,0),top=(0,0,1),bottom=(0,0,-1))
for k in sys.argv[sys.argv.index('--')+1:]:
 if k=='--fleet':continue
 name=k if fleet else 'iskander_'+k
 ob,verts=build(name)
 for key,direction in views.items():
  if (k.endswith('_net') or k.endswith('_show')) and key not in ('hero','side'):continue

  d=Vector(direction).normalized()
  q=(-d).to_track_quat('-Z','Y')
  local=[q.inverted()@v for v in verts]
  lo=Vector([min(v[i] for v in local) for i in range(3)])
  hi=Vector([max(v[i] for v in local) for i in range(3)])
  width,height,_=hi-lo
  ratio=min(2.4,max(.47,width/height))
  cam.ortho_scale=max(width,height*ratio)*1.17*max(1,1/ratio)
  sc.render.resolution_x=int(1280*min(1,ratio))
  sc.render.resolution_y=int(1280*min(1,1/ratio))
  if 'decor' in k and key in ('bottom','top'):
   sc.render.resolution_x=sc.render.resolution_y=480
  sc.camera.rotation_euler=q.to_euler()
  sc.camera.location=q@((lo+hi)*.5)+d*50
  sc.render.filepath=str(out/(name+'_'+key+'.png'))
  bpy.ops.render.render(write_still=True)
 bpy.data.objects.remove(ob,do_unlink=True)
