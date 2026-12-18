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
    void draw(FlightPlane plane,PoseStack pose,MultiBufferSource buffers,int light,com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance model){
        var mc=Minecraft.getInstance();
        boolean dual=plane.isSu24() || plane.isSu34();
        boolean flank=plane.flanker();
        for(var rider:plane.getPassengers()){
            if(!(rider instanceof AbstractClientPlayer player) || player.isInvisible() || player.isSpectator())continue;
            boolean first=mc.getCameraEntity()==player && mc.options.getCameraType().isFirstPerson();
            if(first && (!Cockpit.hands || FlightMap.active()))continue;
            int seat=plane.getSeatIndex(player);
            if(seat<0 || seat>=(dual || plane.isSu30()?2:1))continue;
            float seatX=dual?GripPose.seatX(seat):0;
            var skin=player.getSkin();
            var root=skin.model()==PlayerSkin.Model.SLIM?slim:normal;
            var out=buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
            pose.pushPose();
            try {
                if(plane.isSu30() && seat==1)pose.translate(0,.125,1.875);
                pose.translate(seatX,flank?3.70:dual?3.37:3.36,flank?-4.935:dual?-5.54:-4.418);
                pose.scale(.57f,-.57f,.57f);
                int lit=light & ~240 | Math.max(light & 240, 112);
                for(String part:PARTS){
                    boolean arm=part.endsWith("arm") || part.endsWith("sleeve");
                    if(first && !arm)continue;
                    if(part.equals("hat") && !player.isModelPartShown(PlayerModelPart.HAT))continue;
                    if(part.equals("jacket") && !player.isModelPartShown(PlayerModelPart.JACKET))continue;
                    if(part.equals("left_sleeve") && !player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE))continue;
                    if(part.equals("right_sleeve") && !player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE))continue;
                    var piece=root.getChild(part);
                    piece.resetPose();
                    if(!arm){
                        piece.render(pose,out,lit,OverlayTexture.NO_OVERLAY);
                        continue;
                    }
                    boolean left=part.startsWith("left");
                    boolean stick=dual ? left==(seat==0) : !left;
                    String suffix=dual?GripPose.controlSeat(seat):"center";
                    var control=model.getBone((stick?"move_fb_stick_":"move_fb_power_")+suffix);
                    if(control==null)continue;
                    var grip=GripPose.anchor(control,stick,model.getGlobalTransform(control.index()));
                    // Convert the wrist to player coordinates, including the inverted Y axis.
                    float shoulder=left?-5:5;
                    float dx=(grip.x-seatX*16)/.57f-shoulder;
                    float dy=((dual?3.37f:flank?3.70f:3.36f)*16-grip.y)/.57f-2;
                    float dz=(grip.z-(dual?-5.54f:flank?-4.935f:-4.418f)*16)/.57f;
                    var reach=new org.joml.Vector3f(dx,dy,dz);
                    pose.pushPose();
                    try {
                        pose.translate(shoulder/16f,2/16f,0);
                        pose.mulPose(new org.joml.Quaternionf().rotationTo(0,1,0,dx,dy,dz));
                        // Roll around the shoulder-to-grip axis without moving the wrist off its handle.
                        float twist=stick ? control.rotation.z*1.5f : control.rotation.x*.8f;
                        pose.mulPose(new org.joml.Quaternionf().rotateY(left?-twist:twist));
                        pose.scale(.86f,reach.length()/9f,.86f);
                        piece.setPos((left?-1:1)*(root==slim?.5f:1f),0,0);
                        piece.render(pose,out,lit,OverlayTexture.NO_OVERLAY);
                    } finally {
                        piece.resetPose();
                        pose.popPose();
                    }
                }
            } finally {pose.popPose();}
        }
    }
    private static final String[] PARTS={"body","jacket","head","hat","left_arm","right_arm","left_sleeve","right_sleeve"};
}
