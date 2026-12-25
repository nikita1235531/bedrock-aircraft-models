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
            p.translate(0,2.15,j.variant==6?9.6:9.1);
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
        if(j.variant==5&&gear>.05f){
            p.pushPose();p.translate(0,1.68,7.7);
            p.mulPose(Axis.XP.rotation(.64f*gear));
            box(p,b,l,Blocks.GRAY_CONCRETE,0,0,1.26,.115f,.12f,2.52f);
            box(p,b,l,Blocks.WHITE_CONCRETE,0,0,2.17,.126f,.13f,.29f);
            box(p,b,l,Blocks.BLACK_CONCRETE,0,-.09,2.47,.2f,.26f,.16f);
            p.popPose();
        }
        for(int side=-1;side<=1;side+=2){
            if(j.variant<2){
                float open=Mth.clamp(power*1.6f,0,1)*gear;
                for(int i=0;i<5;i++){
                    p.pushPose();p.translate(side*.94,2.255,-1.62+i*.225);
                    p.mulPose(Axis.XP.rotation(-.82f*open));
                    box(p,b,l,Blocks.GRAY_CONCRETE,0,0,.097,.61f,.045f,.19f);
                    p.popPose();
                }
            }else if(j.variant==FlightBlocks.F16C&&brake>.01f){
                for(int sign=-1;sign<=1;sign+=2){
                    p.pushPose();p.translate(side*.83,1.97,5.23);
                    p.mulPose(Axis.XP.rotationDegrees(sign*55*brake));
                    box(p,b,l,Blocks.GRAY_CONCRETE,0,0,.52,.46f,.085f,1.04f);
                    p.popPose();
                }
            }else if(j.variant==FlightBlocks.F22){
                var bay=j.systems.bay;
                float open=Mth.lerp(t,bay.previous,bay.opening);
                if(open<=.001f)continue;
                p.pushPose();p.translate(RaptorBay.center(bay.display)+side*.42,1.34,-.15);
                p.mulPose(Axis.ZP.rotationDegrees(side*86*open));
                box(p,b,l,Blocks.GRAY_CONCRETE,-side*.21,0,0,.42f,.06f,3.45f);
                p.popPose();
            }
        }
    }
}
