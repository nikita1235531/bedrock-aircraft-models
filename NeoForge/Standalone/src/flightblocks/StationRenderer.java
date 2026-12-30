package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Vehicles built from the same mesh format as the aircraft. Bones move by name. */
final class StationRenderer {
    static final List<String> MODELS=List.of("pantsir_s1","tor_m2");
    private static final Map<String,Map<String,JetRenderer.Part>> models=new HashMap<>();
    static void reload(){models.clear();}

    static void draw(Vehicle v,float t,PoseStack pose,MultiBufferSource buffers,int light){
        var parts=models.computeIfAbsent(v.model,id->JetRenderer.load(FlightBlocks.id("aircraft/"+id+".mesh")));
        ResourceLocation skin=FlightBlocks.id("textures/bedrock/vehicle/"+v.model+".png");
        var mc=Minecraft.getInstance();
        boolean aboard=mc.player!=null&&mc.player.getVehicle()==v&&mc.options.getCameraType().isFirstPerson();
        pose.pushPose();
        pose.translate(0,Mth.lerp(t,v.drive.oldSink,v.drive.sink),0);
        // The mesh looks along -Z like the aircraft, so both share one attitude.
        pose.mulPose(v.body(t));
        boolean near=aboard||v.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<16*16;
        // Ceiling lamps of the operators' compartment, on while somebody works there or a door stands open.
        int lamps=v.operators()||v.doors[1]+v.doors[2]>0?LightTexture.pack(Math.max(13,LightTexture.block(light)),LightTexture.sky(light)):light;
        // From the seat the back of the armour has to be there as well.
        var out=buffers.getBuffer(aboard?RenderType.entityCutoutNoCull(skin):RenderType.entityCutout(skin));
        for(var part:parts.values()){
            if(part.vertices().length==0||part.material()!=0||part.name().equals("link"))continue;
            if(!near&&(part.name().startsWith("needle_")||part.name().startsWith("lamp_")))continue;
            pose.pushPose();
            if(place(v,parts,part,t,pose))emit(out,pose,part.vertices(),part.name().startsWith("lamp_")?LightTexture.FULL_BRIGHT:part.name().contains("ops_")?lamps:light);
            pose.popPose();
        }
        var belt=MotionTable.belt(v.model);
        if(belt!=null)for(int side=-1;side<=1;side+=2)belt(v,belt,parts.get("link").vertices(),side,t,out,pose,light);
        for(var rider:v.getPassengers()){
            if(!(rider instanceof net.minecraft.client.player.AbstractClientPlayer person)||person==mc.player&&aboard&&mc.getCameraEntity()==person)continue;
            int seat=v.seat(rider);
            float grip=seat>0?0:v.tor()?Mth.lerp(t,v.dash.oldLeft,v.dash.left)-Mth.lerp(t,v.dash.oldRight,v.dash.right):Mth.lerp(t,v.oldSteer,v.seenSteer)/33;
            var k=Mount.seated(v.tor(),seat,grip);
            Figure.draw(person,new Mount.Pose(k.hip(),k.yaw(),k.lean(),k.scale(),k.limbs(),new boolean[4]),
                Mth.wrapDegrees(Mth.rotLerp(t,person.yHeadRotO,person.yHeadRot)-v.getViewYRot(t)),person.getViewXRot(t),pose,buffers,seat>0&&!(v.tor()&&seat==1)?lamps:light);
        }
        // Screens glow by themselves. Only the own crew receives an air picture, other cabs show a standby page.
        if(near){
            boolean crew=mc.player!=null&&mc.player.getVehicle()==v;
            if(crew)StationPanel.update(v);
            out=buffers.getBuffer(RenderType.entityCutout(StationPanel.texture()));
            for(var part:parts.values())if(part.material()==2){
                float[] p=part.vertices().clone();
                if(!crew)for(int i=0;i<p.length;i+=9)p[i+4]+=StationPanel.IDLE;
                emit(out,pose,p,LightTexture.FULL_BRIGHT);
            }
        }
        out=buffers.getBuffer(RenderType.entityTranslucentCull(skin));
        for(var part:parts.values()){
            if(part.material()!=JetRenderer.PANE_MATERIAL)continue;
            pose.pushPose();
            if(place(v,parts,part,t,pose))emit(out,pose,part.vertices(),light);
            pose.popPose();
        }
        pose.popPose();
    }
    private static void emit(com.mojang.blaze3d.vertex.VertexConsumer out,PoseStack pose,float[] p,int light){
        var last=pose.last();
        for(int i=0;i<p.length;i+=9)
            out.addVertex(last,p[i],p[i+1],p[i+2]).setColor(0xff000000|(int)p[i+8]).setUv(p[i+3],p[i+4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last,p[i+5],p[i+6],p[i+7]);
    }
    /** One link of the track, copied to its place. */
    static float[] placed(float[] link,float x,float[] at){
        float[] v=link.clone();
        float c=Mth.cos(at[2]),s=Mth.sin(at[2]);
        for(int i=0;i<v.length;i+=9){
            v[i]+=x;
            for(int k:new int[]{1,6}){float y=v[i+k],z=v[i+k+1];v[i+k]=y*c-z*s+(k==1?at[0]:0);v[i+k+1]=y*s+z*c+(k==1?at[1]:0);}
        }
        return v;
    }
    /** Way of one side over the ground. A turning tracked vehicle runs its two sides at different speeds. */
    private static double way(Vehicle v,double x,float t){
        return Mth.lerp(t,v.previousTravel,v.travel)-(v.drive.profile.tracked()?Mth.lerp(t,v.previousTurn,v.turn)*x:0);
    }
    /** The links walk from place to place around the wheels, so the lower run stands still on the ground. */
    private static void belt(Vehicle v,MotionTable.Belt belt,float[] link,int side,float t,com.mojang.blaze3d.vertex.VertexConsumer out,PoseStack pose,int light){
        int n=belt.links().length;
        double steps=way(v,side*belt.x(),t)/belt.pitch();
        float f=(float)(steps-Math.floor(steps));
        for(int i=0;i<n;i++){
            float[] a=belt.links()[i],b=belt.links()[(i+1)%n];
            pose.pushPose();
            pose.translate(side*belt.x(),Mth.lerp(f,a[0],b[0]),Mth.lerp(f,a[1],b[1]));
            float turn=(float)Math.IEEEremainder(b[2]-a[2],Math.PI*2);
            pose.mulPose(Axis.XP.rotation(a[2]+turn*f));
            emit(out,pose,link,light);
            pose.popPose();
        }
    }
    /** Applies the joints from the hull outwards. False for a part that is not there. */
    private static boolean place(Vehicle v,Map<String,JetRenderer.Part> parts,JetRenderer.Part part,float t,PoseStack pose){
        var parent=part.parent().isEmpty()?null:parts.get(part.parent());
        if(parent!=null&&!place(v,parts,parent,t,pose))return false;
        String n=part.name();
        if(v.battery!=null){
            // A fired tube stays on the rack, open and empty. A new one slides in from behind.
            if(n.startsWith("cover_"))return v.battery.closed(Integer.parseInt(n.substring(6)));
            if(n.startsWith("bore_"))return !v.battery.closed(Integer.parseInt(n.substring(5)));
            if(n.startsWith("cap_")){
                int tube=Integer.parseInt(n.substring(4));
                float way=v.battery.slide(tube,t);
                if(v.tor()){
                    // Containers of the Tor come down from above and vanish from sight when they are empty.
                    pose.translate(0,way,0);
                    return v.battery.closed(tube)&&!v.battery.waiting(tube);
                }
                pose.translate(0,0,way);
                return true;
            }
            if(n.length()==6&&n.startsWith("gun_")){pose.translate(0,0,v.battery.recoil(n.charAt(5)-'0',t));return true;}
        }
        if(n.startsWith("cap_"))return Integer.parseInt(n.substring(4))<v.rounds();
        if(n.startsWith("lamp_"))return v.dash.lit(n.charAt(5)-'0',v.drive.profile.tracked());
        if(n.startsWith("jack_")){
            pose.translate(0,-JACK*ease(Mth.lerp(t,v.oldPark,v.park)),0);
            return true;
        }
        var turn=joint(v,part,t);
        if(turn==null)return true;
        pose.translate(part.x(),part.y(),part.z());
        pose.mulPose(turn);
        pose.translate(-part.x(),-part.y(),-part.z());
        return true;
    }
    private static final float JACK=.375f;
    private static final float[] AXLE={1,.68f,0,0};
    private static org.joml.Quaternionf joint(Vehicle v,JetRenderer.Part part,float t){
        String n=part.name();
        if(n.startsWith("wheel_")&&n.length()==9){
            int axle=n.charAt(6)-'0';
            boolean tracked=v.drive.profile.tracked();
            // Tyres stand on the ground, road wheels on the belt. The end wheels are smaller.
            double r=!tracked?part.y():axle==0?.3125:axle==8?.28:.3125;
            var spin=Axis.XP.rotation(-(float)(way(v,part.x(),t)/r));
            // The second axle steers along with a smaller angle, so all wheels share one turning centre.
            return tracked||axle>1?spin:Axis.YP.rotationDegrees(-Mth.lerp(t,v.oldSteer,v.seenSteer)*AXLE[axle]).mul(spin);
        }
        var d=v.dash;
        if(n.startsWith("needle_"))return MotionTable.turn(v.model,n,d.angle(n.charAt(7)-'0',t));
        if(n.startsWith("ctl_"))return switch(n){
            // Up to half a turn each way, about the sloped column.
            case "ctl_steering_wheel" -> new org.joml.Quaternionf().rotationAxis((float)(-Mth.lerp(t,v.oldSteer,v.seenSteer)/33*Math.toRadians(200)),0,.778f,.628f);
            case "ctl_steer_l" -> Axis.XP.rotationDegrees(22*Mth.lerp(t,d.oldLeft,d.left));
            case "ctl_steer_r" -> Axis.XP.rotationDegrees(22*Mth.lerp(t,d.oldRight,d.right));
            case "ctl_gear_lever" -> Axis.XP.rotationDegrees(16*Mth.lerp(t,d.oldReverse,d.reverse));
            case "ctl_control_grip" -> Axis.ZP.rotationDegrees(-16*Mth.lerp(t,d.oldGrip,d.grip));
            case "ctl_pedal_gas" -> Axis.XP.rotationDegrees(-16*Mth.lerp(t,d.oldGas,d.gas));
            case "ctl_pedal_brake" -> Axis.XP.rotationDegrees(-16*Mth.lerp(t,d.oldBrake,d.brake));
            default -> null;
        };
        float tilt=Mth.lerp(t,v.oldTilt,v.seenTilt),up=Mth.lerp(t,v.oldRaise,v.raise);
        return switch(n){
            // First the ladder comes down, then the door opens.
            case "crew_l" -> Axis.YP.rotationDegrees(102*swing(Mth.clamp((Mth.lerp(t,v.oldDoors[1],v.doors[1])-.4f)/.6f,0,1)));
            case "crew_r" -> Axis.YP.rotationDegrees(-102*swing(Mth.clamp((Mth.lerp(t,v.oldDoors[2],v.doors[2])-.4f)/.6f,0,1)));
            case "steps_l" -> Axis.ZP.rotationDegrees(-180*(1-ease(Mth.clamp(Mth.lerp(t,v.oldDoors[1],v.doors[1])/.55f,0,1))));
            case "steps_r" -> Axis.ZP.rotationDegrees(180*(1-ease(Mth.clamp(Mth.lerp(t,v.oldDoors[2],v.doors[2])/.55f,0,1))));
            case "hatch_r" -> Axis.XP.rotationDegrees(95*swing(Mth.lerp(t,v.oldDoors[2],v.doors[2])));
            case "whip_l","whip_r" -> v.battery==null?null:Axis.XP.rotationDegrees(v.battery.bend(t)).mul(Axis.ZP.rotationDegrees(-v.battery.lean(t)));
            case "door" -> {
                float o=swing(Mth.lerp(t,v.oldDoors[0],v.doors[0]));
                yield v.tor()?Axis.XP.rotationDegrees(95*o):Axis.YP.rotationDegrees(-82*o);
            }
            case "cell_l" -> Axis.ZP.rotationDegrees(92*ease(Mth.lerp(t,v.oldCells,v.cells)));
            case "cell_r" -> Axis.ZP.rotationDegrees(-92*ease(Mth.lerp(t,v.oldCells,v.cells)));
            case "turret" -> Axis.YP.rotationDegrees(-Mth.rotLerp(t,v.oldTurret,v.seenTurret));
            case "guns_l","guns_r" -> Axis.XP.rotationDegrees(tilt+v.battery.lift(n.endsWith("l")?0:1,t));
            case "tracker" -> v.battery==null?Axis.XP.rotationDegrees(tilt*.55f)
                :Axis.YP.rotationDegrees(v.battery.look(t)).mul(Axis.XP.rotationDegrees(tilt*.55f));
            case "antenna" -> Axis.YP.rotationDegrees(-Mth.lerp(t,v.oldScan,v.scan));
            case "antenna_fold" -> Axis.XP.rotationDegrees(80*(1-ease(up)));
            default -> null;
        };
    }
    private static float ease(float o){return o*o*(3-2*o);}
    /** A heavy door: a slow start, a little too far at the stop, and back. */
    private static float swing(float o){return ease(o)+.045f*(float)Math.sin(Math.PI*Mth.clamp((o-.72f)/.28f,0,1));}
}
