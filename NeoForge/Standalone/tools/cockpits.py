"""Generate the close-up cockpit meshes for every livery."""
from airframe import root,save
from cabin_trim import paint
import cabin_lining
import flight_decks
import raptor_panel
from PIL import Image,ImageEnhance

def build(model):
    if model=='f22':
        raptor_panel.build()
    else:
        flight_decks.build(model)
    cabin_lining.build(model)
    save('cab_'+model)

def pixels():
    # Keep the original UV islands and livery, but reduce detail to a
    # Minecraft-scale colour ramp. Nearest sampling preserves hard seams.
    path=root/'textures/cockpit'
    path.mkdir(exist_ok=True)
    for model in paint:
        with Image.open(root/'textures/bedrock/vehicle'/(model+'.png')) as source:
            skin=source.convert('RGB').resize((256,256),Image.Resampling.NEAREST)
            skin=ImageEnhance.Color(skin).enhance(.58)
            skin=skin.point([min(240,round(i*.90/8)*8) for i in range(256)]*3)
            skin.save(path/(model+'.png'))
    # A subtle 16-pixel cast-metal tile modulates per-face paint on bezels,
    # buttons and fairings. The live instrument atlas stays at full resolution.
    tile=Image.new('L',(16,16),247)
    for y in range(16):
        for x in range(16):
            shade=(236,225,249,238,255)[(x//2+3*(y//2)+x*y//9)%5]
            tile.putpixel((x,y),shade)
    tile.convert('RGB').save(root/'textures/avionics.png')


if __name__=='__main__':
    for model in paint:
        build(model)
    pixels()
    cabin_lining.atlas()
