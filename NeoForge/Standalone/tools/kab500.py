"""Block-scale KAB-500S display mesh. Run from Standalone, then java tools/FlightArt.java."""
from airframe import A, part, box, bridge, cap, plate, root, save

# Flat sides and small chamfers, consistent with Flight Blocks' faceted models.
def shape(z, r):
    return [A([x*r,y*r,z]) for x,y in (
        (1,-.65),(1,.65),(.65,1),(-.65,1),(-1,.65),(-1,-.65),(-.65,-1),(.65,-1))]

def uv(x,y,z):
    return ((64+z*40)/128,(28-y*100)/128)

part('case')
previous=None
for z,r in [(-1.50,.022),(-1.10,.143),(-1.01,.145),(-.85,.19),(-.37,.19),
            (-.35,.20),(.44,.20),(.47,.194),(.72,.17),(1.44,.17),(1.5,.15)]:
    loop=shape(z,r)
    if previous is None:
        cap(loop[::-1],0x616971,uv)
    else:
        bridge(previous,loop,0xffffff,uv)
    previous=loop
cap(previous,0x48515a,uv)

part('planes')
for direction,tangent in [((1,0,0),(0,1,0)),((0,1,0),(-1,0,0))]:
    for sign in (-1,1):
        for corners,color in [
            ([(-1.13,.14),(-1.025,.235),(-.96,.235),(-.96,.14)],0xb6c1c6),
            ([(.60,.16),(.92,.375),(1.46,.375),(1.43,.16)],0xc9d2d7)]:
            edge=[sign*r*A(direction)+A([0,0,z])-.012*A(tangent) for z,r in corners]
            plate(edge,.024*A(tangent),color,(.11,.55,.88,.93))
# This part is visible on the Su-34 station only, never on a released store.
part('carrier_rack')
plate([(-.075,.26,-.46),(-.075,.26,.24),(-.075,.74,.34),(-.075,.74,-.69)],
      (.15,0,0),0x6a8c9a)
box(0,.23,-.11,.22,.07,.87,0x405668)
save('kab500')
(root/'models/item/kab500.json').write_text('''{
  "parent": "minecraft:item/generated",
  "textures": {"layer0": "flightblocks:item/kab500"}
}
''')
