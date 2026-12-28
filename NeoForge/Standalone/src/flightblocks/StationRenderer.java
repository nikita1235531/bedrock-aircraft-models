package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Vehicles built from the same mesh format as the aircraft. Bones move by name. */
final class StationRenderer {
    private static final double WHEEL=.69;
    private static Map<String,JetRenderer.Part> parts;
    private static final ResourceLocation SKIN=FlightBlocks.id("textures/bedrock/vehicle/pantsir_s1.png");
    static void reload(){parts=null;}

    static void draw(Vehicle v,float t,PoseStack pose,MultiBufferSource buffers,int light){
        if(parts==null)parts=JetRenderer.load(FlightBlocks.id("aircraft/pantsir_s1.mesh"));
        pose.pushPose();
        pose.translate(0,Mth.lerp(t,v.drive.oldSink,v.drive.sink),0);
        // The mesh looks along -Z like the aircraft, so both share one attitude.
        pose.mulPose(Jet.attitude(v.getViewYRot(t),-Mth.lerp(t,v.drive.oldPitch,v.drive.pitch),-Mth.lerp(t,v.drive.oldRoll,v.drive.roll)));
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        for(var part:parts.values()){
            pose.pushPose();
            if(place(v,part,t,pose)){
                float[] p=part.vertices();
                var last=pose.last();
                for(int i=0;i<p.length;i+=9)
                    out.addVertex(last,p[i],p[i+1],p[i+2]).setColor(0xff000000|(int)p[i+8]).setUv(p[i+3],p[i+4])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last,p[i+5],p[i+6],p[i+7]);
            }
            pose.popPose();
        }
        for(var rider:v.getPassengers())Crew.draw(rider,-.58f,3.10f,-3.62f,.55f,v.getViewYRot(t),0,.18f*v.seenSteer/33,pose,buffers,light);
        pose.popPose();
    }
    /** Applies the joints from the hull outwards. False for a part that is not there. */
    private static boolean place(Vehicle v,JetRenderer.Part part,float t,PoseStack pose){
        var parent=part.parent().isEmpty()?null:parts.get(part.parent());
        if(parent!=null&&!place(v,parent,t,pose))return false;
        String n=part.name();
        if(n.startsWith("cap_"))return Integer.parseInt(n.substring(4))<v.rounds();
        float up=Mth.lerp(t,v.oldRaise,v.raise);
        if(n.startsWith("jack_")){
            pose.translate(0,-.46f*Mth.lerp(t,v.oldPark,v.park),0);
            return true;
        }
        if(!n.startsWith("wheel_")&&!n.equals("turret")&&!n.equals("guns")&&!n.equals("tracker")&&!n.equals("antenna")&&!n.equals("door"))return true;
        pose.translate(part.x(),part.y(),part.z());
        if(n.startsWith("wheel_")){
            int axle=n.charAt(6)-'0';
            // The second axle steers along with a smaller angle, so all wheels share one turning centre.
            if(axle<2)pose.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(t,v.oldSteer,v.seenSteer)*(axle==0?1:.68f)));
            pose.mulPose(Axis.XP.rotation(-(float)(Mth.lerp(t,v.previousTravel,v.travel)/WHEEL)));
        }else switch(n){
            case "door" -> {float o=Mth.lerp(t,v.oldDoor,v.door);pose.mulPose(Axis.YP.rotationDegrees(-84*o*o*(3-2*o)));}
            case "turret" -> pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(t,v.oldTurret,v.seenTurret)));
            case "guns" -> pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(t,v.oldTilt,v.seenTilt)));
            case "tracker" -> pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(t,v.oldTilt,v.seenTilt)*.55f));
            default -> {
                pose.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(t,v.oldScan,v.scan)));
                pose.mulPose(Axis.XP.rotationDegrees(88*(1-up)));
            }
        }
        pose.translate(-part.x(),-part.y(),-part.z());
        return true;
    }
}
