package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;

final class CartRenderer extends EntityRenderer<StoreCart> {
    CartRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.7f;}
    @Override public ResourceLocation getTextureLocation(StoreCart c){return ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");}
    static void box(PoseStack p,MultiBufferSource b,int l,Block block,double x,double y,double z,float w,float h,float d){
        p.pushPose();
        p.translate(x-w*.5,y-h*.5,z-d*.5);
        p.scale(w,h,d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),p,b,l,OverlayTexture.NO_OVERLAY);
        p.popPose();
    }
    @Override public void render(StoreCart cart,float yaw,float t,PoseStack p,MultiBufferSource b,int l){
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-yaw));
        box(p,b,l,Blocks.GRAY_CONCRETE,0,.36,0,1.33f,.15f,2.34f);
        for(int s=-1;s<=1;s+=2){
            box(p,b,l,Blocks.YELLOW_CONCRETE,0,.47,s*.77,1.34f,.08f,.13f);
            box(p,b,l,Blocks.IRON_BLOCK,s*.63,.56,0,.08f,.28f,2.3f);
            for(int e=-1;e<=1;e+=2){
                double x=s*.63,z=e*.83;
                p.pushPose();p.translate(x,.19,z);
                p.mulPose(Axis.XP.rotation(cart.oldWheel+(cart.wheel-cart.oldWheel)*t));
                box(p,b,l,Blocks.BLACK_CONCRETE,0,0,0,.2f,.34f,.34f);
                box(p,b,l,Blocks.IRON_BLOCK,s*.105,0,0,.03f,.14f,.14f);
                p.popPose();
            }
        }
        box(p,b,l,Blocks.IRON_BLOCK,0,.62,1.26,.09f,.62f,.09f);
        box(p,b,l,Blocks.BLACK_CONCRETE,0,.96,1.26,.7f,.09f,.1f);
        for(int i=0;i<4;i++){
            Weapon w=CartLoad.at(cart.cargo(),i);
            if(w==null)break;
            p.pushPose();p.translate((i-1.5)*.29,.62,0);p.scale(.36f,.36f,.36f);
            StoreRenderer.draw(w,0,p,b,l);p.popPose();
        }
        p.popPose();
    }
}
