package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;

final class CartRenderer extends EntityRenderer<StoreCart> {
    CartRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(StoreCart c){return FlightBlocks.id("textures/trolley.png");}
    static void box(PoseStack p,MultiBufferSource b,int l,Block block,double x,double y,double z,float w,float h,float d){
        p.pushPose();
        p.translate(x-w*.5,y-h*.5,z-d*.5);
        p.scale(w,h,d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),p,b,l,OverlayTexture.NO_OVERLAY);
        p.popPose();
    }
    @Override public void render(StoreCart cart,float yaw,float t,PoseStack p,MultiBufferSource b,int l){
        // Legacy entities are converted on their first server tick.
    }
}
