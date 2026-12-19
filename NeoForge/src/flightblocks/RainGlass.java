package flightblocks;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;

/** One small animated layer, sampled by the moving window mesh, not a screen overlay. */
final class RainGlass {
    private static DynamicTexture drops;
    private static ResourceLocation id;
    private static long frame=-1;
    static void draw(VehicleEntity plane, VehicleModelInstance model,PoseStack pose,
                     MultiBufferSource buffers,float partial,int light){
        var level=plane.level();
        float rain=level.getRainLevel(partial);
        if(rain<.03f || !level.isRainingAt(BlockPos.containing(plane.getX(),plane.getY()+3,plane.getZ())))return;
        var textures=Minecraft.getInstance().getTextureManager();
        if(drops==null || textures.getTexture(id)!=drops){
            drops=new DynamicTexture(256,256,true);
            id=textures.register("flightblocks_raindrops",drops);
            frame=-1;
        }
        long step=level.getGameTime()/2;
        if(step!=frame){
            var image=drops.getPixels();
            image.fillRect(0,0,256,256,0);
            for(int i=1;i<=360;i++){
                int x=2+Math.floorMod(i*97117 ^ i*i*397,252);
                int y=3+(int)Math.floorMod(i*1013L+step*(1+i%4)/4,249);
                image.setPixelRGBA(x,y,0xa0ffefdd);
                image.setPixelRGBA(x,y+1,0x90573821);
                if(i%3==0){
                    image.setPixelRGBA(x+1,y,0x86ffdcae);
                    image.setPixelRGBA(x,y-1,0x68fff9dd);
                    image.setPixelRGBA(x,y-2,0x39fff9dd);
                }
            }
            drops.upload();
            frame=step;
        }
        var windscreen=model.getBone("move_fb_windscreen");
        if(windscreen!=null)model.renderSingleBonePass(pose,windscreen.index(),
            buffers.getBuffer(CanopyLayer.GLASS.apply(id)),light,OverlayTexture.NO_OVERLAY,
            1f,1f,1f,.88f*rain,false,false);
        model.renderSingleBonePass(pose,model.getIndex("move_fb_glass"),
            buffers.getBuffer(CanopyLayer.GLASS.apply(id)),light,OverlayTexture.NO_OVERLAY,
            1f,1f,1f,.88f*rain,false,false);
    }
}
