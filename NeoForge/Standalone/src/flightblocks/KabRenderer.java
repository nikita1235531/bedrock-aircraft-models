package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

final class KabRenderer extends EntityRenderer<Kab500>{
    @Override protected int getSkyLightLevel(Kab500 entity,net.minecraft.core.BlockPos pos){return OpenSky.light(entity.level(),pos);}
    KabRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    public ResourceLocation getTextureLocation(Kab500 bomb){
        return FlightBlocks.id("textures/bedrock/projectile/kab500.png");
    }
    public void render(Kab500 bomb,float yaw,float t,PoseStack pose,MultiBufferSource buffers,int light){
        if(Tactical.replaced(bomb.getId()))return;
        pose.pushPose();
        pose.mulPose(Jet.attitude(bomb.getViewYRot(t),bomb.getViewXRot(t),0));
        StoreRenderer.draw(Weapon.KAB500,bomb.tickCount+t,pose,buffers,light);
        pose.popPose();
    }
}
