package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;

final class CrewView {
    private final ModelPart normal,slim;
    CrewView(EntityRendererProvider.Context context){
        normal=context.bakeLayer(ModelLayers.PLAYER);
        slim=context.bakeLayer(ModelLayers.PLAYER_SLIM);
    }
    void draw(FlightPlane plane,PoseStack pose,MultiBufferSource buffers,int light){
        var mc=Minecraft.getInstance();
        boolean dual=plane.getType()==FlightBlocks.FENCER.get();
        boolean flank=plane.getType()==FlightBlocks.FLANKER.get();
        for(var rider:plane.getPassengers()){
            if(!(rider instanceof AbstractClientPlayer player) || player.isInvisible() || player.isSpectator())continue;
            if(mc.getCameraEntity()==player && mc.options.getCameraType().isFirstPerson())continue;
            int seat=plane.getSeatIndex(player);
            if(seat<0 || seat>=(dual?2:1))continue;
            var skin=player.getSkin();
            var root=skin.model()==PlayerSkin.Model.SLIM?slim:normal;
            var out=buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
            pose.pushPose();
            try {
                pose.translate(dual?(seat==0?-.338:.338):0,dual?3.37:flank?3.70:3.36,dual?-5.43:flank?-4.935:-4.418);
                pose.scale(.57f,-.57f,.57f);
                int lit=light & ~240 | Math.max(light & 240, 112);
                for(String part:PARTS){
                    if(part.equals("hat") && !player.isModelPartShown(PlayerModelPart.HAT))continue;
                    if(part.equals("jacket") && !player.isModelPartShown(PlayerModelPart.JACKET))continue;
                    if(part.equals("left_sleeve") && !player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE))continue;
                    if(part.equals("right_sleeve") && !player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE))continue;
                    var piece=root.getChild(part);
                    piece.resetPose();
                    if(part.endsWith("arm") || part.endsWith("sleeve"))piece.xRot=-.94f;
                    piece.render(pose,out,lit,OverlayTexture.NO_OVERLAY);
                }
            } finally {pose.popPose();}
        }
    }
    private static final String[] PARTS={"body","jacket","head","hat","left_arm","right_arm","left_sleeve","right_sleeve"};
}
