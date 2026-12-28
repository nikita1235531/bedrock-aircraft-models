package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Players in their seats, drawn before the glass in front of them. */
final class Crew {
    private static PlayerModel<AbstractClientPlayer> wide,slim;
    static void load(EntityRendererProvider.Context context){wide=seatedModel(context,false);slim=seatedModel(context,true);}
    private static PlayerModel<AbstractClientPlayer> seatedModel(EntityRendererProvider.Context context,boolean slim){
        var model=new PlayerModel<AbstractClientPlayer>(context.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim);
        model.riding=true;
        // A fresh model counts as a baby, which shrinks the pilot and drops him below the sill.
        model.young=false;
        model.head.z=CockpitSeat.HEAD_Z_PIXELS;
        model.leftArm.xRot=model.rightArm.xRot=-1.1f;
        model.leftLeg.xRot=model.rightLeg.xRot=-Mth.HALF_PI;
        model.leftLeg.yRot=-.10f;
        model.rightLeg.yRot=.10f;
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        return model;
    }

    /** turn: how far the hands move the stick or the wheel. */
    static void draw(Entity rider,float x,float neckY,float torsoZ,float scale,float yaw,float pitch,float turn,PoseStack stack,MultiBufferSource buffers,int light){
        var mc=Minecraft.getInstance();
        if(wide==null||!(rider instanceof AbstractClientPlayer person)||person.isInvisible())return;
        if(person==mc.player&&mc.options.getCameraType().isFirstPerson()&&!Tactical.follow&&mc.getCameraEntity()==person)return;
        var skin=person.getSkin();
        var model=skin.model()==PlayerSkin.Model.SLIM?slim:wide;
        model.head.yRot=Mth.clamp(Mth.wrapDegrees(person.getYHeadRot()-yaw),-58,58)*Mth.DEG_TO_RAD;
        model.head.xRot=Mth.clamp(person.getXRot()-pitch,-30,35)*Mth.DEG_TO_RAD;
        model.hat.copyFrom(model.head);
        model.rightArm.xRot=-1.1f;model.rightArm.zRot=turn;
        model.leftArm.xRot=-1.1f;
        model.leftSleeve.copyFrom(model.leftArm);model.rightSleeve.copyFrom(model.rightArm);
        model.hat.visible=person.isModelPartShown(PlayerModelPart.HAT);
        model.jacket.visible=person.isModelPartShown(PlayerModelPart.JACKET);
        model.leftSleeve.visible=person.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible=person.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible=person.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible=person.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        stack.pushPose();
        stack.translate(x,neckY,torsoZ);
        stack.scale(scale,-scale,scale);
        model.renderToBuffer(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture())),light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
