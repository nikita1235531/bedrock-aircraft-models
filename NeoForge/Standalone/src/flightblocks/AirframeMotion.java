package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.Mth;
import static flightblocks.CartRenderer.box;

final class AirframeMotion {
    static float vector(Jet j,float t){
        return j.variant==4?j.playback.elevator(t)*Mth.clamp(Mth.lerp(t,j.oldPower,j.power),0f,1f)*.21f:0;
    }
    static void draw(Jet j,float t,PoseStack p,MultiBufferSource b,int l){
        float gear=Mth.lerp(t,j.oldGear,j.gear),power=Mth.lerp(t,j.oldPower,j.power);
        float brake=j.playback.brake(t);
        float chute=Mth.lerp(t,j.oldDragChute,j.dragChute);
        if(chute>.01f&&j.variant!=2&&j.variant!=3){
            p.pushPose();
            p.translate(0,j.variant==4||j.variant==5?2.5:2.15,j.variant==6?9.6:j.variant==4?9.5:9.1);
            p.scale(chute,chute,chute);
            for(int i=0;i<8;i++){
                p.pushPose();
                p.mulPose(Axis.ZP.rotationDegrees(i*45));
                p.pushPose();
                p.mulPose(Axis.XP.rotation(-.33f));
                box(p,b,l,Blocks.LIGHT_GRAY_CONCRETE,0,0,2.55,.034f,.034f,5.1f);
                p.popPose();
                var cloth=(i&1)==0?Blocks.ORANGE_WOOL:Blocks.WHITE_WOOL;
                box(p,b,l,cloth,0,1.46,4.89,1.22f,.56f,.33f);
                box(p,b,l,cloth,0,.87,5.27,.83f,.72f,.47f);
                p.popPose();
            }
            box(p,b,l,Blocks.WHITE_WOOL,0,0,5.55,1.12f,1.12f,.39f);
            p.popPose();
        }
    }
}
