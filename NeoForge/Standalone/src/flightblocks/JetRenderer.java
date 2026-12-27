package flightblocks;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class JetRenderer extends EntityRenderer<Jet> {
    private static final ResourceLocation TRIM=FlightBlocks.id("textures/avionics.png");
    private static final ResourceLocation LINING=FlightBlocks.id("textures/cockpit/trim.png");
    private static final ResourceLocation GLASS=FlightBlocks.id("textures/canopy.png");
    static final ResourceLocation PYLON=FlightBlocks.id("textures/pylon.png");
    static final int PYLON_MATERIAL=8;
    private static final ResourceLocation METAL=FlightBlocks.id("textures/metal.png");
    private static final Set<String> GLOW=Set.of("move_fb_dials","move_fb_lenses","move_fb_ready","move_fb_switches","move_fb_warn","move_fb_gear");
    record Part(String name,String parent,float x,float y,float z,int material,float[] vertices,TrailingEdge.Hinge hinge){}
    private final Scorch scorch=new Scorch();
    final Map<String,Part> parts=new LinkedHashMap<>();
    private final PanelPixels canvas=new PanelPixels();
    private final PlayerModel<AbstractClientPlayer> pilot, slimPilot;
    private DynamicTexture display;
    private ResourceLocation displayId;
    private int frame=-1,plane=-1;
    private final ResourceLocation skin,cabinSkin;
    private final Map<String,List<TrailingEdge.Piece>> spoilers=new HashMap<>();
    JetRenderer(EntityRendererProvider.Context context,int variant){
        super(context);
        pilot=seatedModel(context,false);
        slimPilot=seatedModel(context,true);
        String model=FlightBlocks.IDS[variant];
        cabinSkin=FlightBlocks.id("textures/cockpit/"+model+".png");
        skin=FlightBlocks.id("textures/bedrock/vehicle/"+model+".png");
        var path=FlightBlocks.id("aircraft/"+model.replace("_ua","")+".mesh");
        parts.putAll(load(path));
        parts.putAll(load(FlightBlocks.id("aircraft/cab_"+model+".mesh")));
        if(variant==2||variant==3){
            for(String key:List.of("move_fb_sweep_l","move_fb_sweep_r")){
                Part wing=parts.get(key);
                if(wing!=null)spoilers.put(key,FencerSpoilers.panels(wing.vertices));
            }
        }
        shadowRadius=2.4f;
    }
    private static PlayerModel<AbstractClientPlayer> seatedModel(EntityRendererProvider.Context context,boolean slim){
        var model=new PlayerModel<AbstractClientPlayer>(context.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim);
        model.riding=true;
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

    private static void highlightStations(Jet jet,PoseStack pose,MultiBufferSource buffers){
        var player=Minecraft.getInstance().player;
        if(player==null||player.isPassenger()||player.isSpectator()||player.isShiftKeyDown())return;
        var weapon=Pylon.held(player);
        if(weapon==null)return;
        var target=Pylon.target(player);
        for(int slot=0;slot<jet.systems.slots.length;slot++){
            for(int i=0;i<Weapon.capacity(jet.variant,slot);i++){
                var station=new Pylon(jet,slot,i,weapon,false);
                if(station.problem()!=null)continue;
                var at=weapon.storePosition(jet.variant,slot,i,jet.speed());
                boolean selected=station.equals(target);
                double r=selected?.23:.15;
                LevelRenderer.renderLineBox(pose,buffers.getBuffer(RenderType.lines()),
                    at.x-r,at.y-r,at.z-.52,at.x+r,at.y+r,at.z+.52,
                    selected?1f:.22f,1f,selected?.35f:.66f,selected?1f:.72f);
            }
        }
    }
    private void renderCrew(Jet jet,PoseStack stack,MultiBufferSource buffers,int light){
        var mc=Minecraft.getInstance();
        for(var rider:jet.getPassengers()){
            if(!(rider instanceof AbstractClientPlayer person)||person.isInvisible())continue;
            if(person==mc.player&&mc.options.getCameraType().isFirstPerson()&&!Tactical.follow)continue;
            var seat=CockpitSeat.of(jet.variant,rider!=jet.getFirstPassenger());
            var skin=person.getSkin();
            var model=skin.model()==PlayerSkin.Model.SLIM?slimPilot:pilot;
            model.head.yRot=Mth.clamp(Mth.wrapDegrees(person.getYHeadRot()-jet.getYRot()),-58,58)*Mth.DEG_TO_RAD;
            model.head.xRot=Mth.clamp(person.getXRot()-jet.getXRot(),-30,35)*Mth.DEG_TO_RAD;
            model.hat.copyFrom(model.head);
            boolean pilotSeat=rider==jet.getFirstPassenger();
            model.rightArm.xRot=-1.1f+(pilotSeat?jet.playback.elevator(1)*.18f:0);
            model.rightArm.zRot=pilotSeat?jet.playback.bank(1)*.17f:0;
            model.leftArm.xRot=-1.04f-(pilotSeat?jet.power*.23f:0);
            model.leftSleeve.copyFrom(model.leftArm);model.rightSleeve.copyFrom(model.rightArm);
            model.hat.visible=person.isModelPartShown(PlayerModelPart.HAT);
            model.jacket.visible=person.isModelPartShown(PlayerModelPart.JACKET);
            model.leftSleeve.visible=person.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            model.rightSleeve.visible=person.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
            model.leftPants.visible=person.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
            model.rightPants.visible=person.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
            stack.pushPose();
            stack.translate(seat.x(),seat.neckY(),seat.torsoZ());
            stack.scale(seat.scale(),-seat.scale(),seat.scale());
            model.renderToBuffer(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture())),light,OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }

    // Continue the shell projection over the radome, including the shared UA mesh.
    static void finishFencer(String name,float[] data){
        if(!name.equals("pilot_shell_body"))return;
        for(int i=0;i<data.length;i+=36){
            if(data[i+2]>-8.66f||Math.abs(data[i+3]-.95f)>.001f||
                    Math.abs(data[i+4]-.342f)>.001f)continue;
            boolean side=Math.abs(data[i+5])>Math.abs(data[i+6]);
            for(int k=i;k<i+36;k+=9){
                data[k+3]=(500+40*data[k+2])/1024;
                data[k+4]=(side?1015-40*data[k+1]:360+40*data[k])/1024;
                data[k+8]=!side&&data[i+6]<0?0xe2e4e6:0xffffff;
            }
        }
    }

    static Map<String,Part> load(ResourceLocation path){
        Map<String,Part> parts=new LinkedHashMap<>();
        try(var stream=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                Minecraft.getInstance().getResourceManager().open(path))))){
            int count=stream.readInt();
            if(count<1||count>512)throw new IOException("invalid bone count");
            for(int i=0;i<count;i++){
                String name=stream.readUTF(),parent=stream.readUTF();
                float x=stream.readFloat(),y=stream.readFloat(),z=stream.readFloat();
                int material=stream.readInt(),size=stream.readInt();
                if(size<0||size>500000||size%4!=0)throw new IOException(name);
                float[] data=new float[size*9];
                for(int j=0;j<data.length;j++)data[j]=stream.readFloat();
                if(path.getPath().equals("aircraft/su_24m.mesh"))
                    finishFencer(name,data);
                // Cabin inserts have their own pixel atlas. Keep the exterior UVs untouched.
                if(material==0&&path.getPath().startsWith("aircraft/cab_"))material=7;
                if(name.startsWith("fine_trim_"))material=6;
                else if(name.equals("fine_avionics")||name.endsWith("_raptor_controls")
                        ||name.equals("move_fb_stick_operator"))material=5;
                if(name.startsWith("move_fb_pylon_")||name.startsWith("move_fb_tip_rail_"))material=PYLON_MATERIAL;
                for(var piece:TrailingEdge.bind(name,data,9)){
                    parts.put(piece.key(),new Part(name,parent,x,y,z,material,piece.vertices(),piece.hinge()));
                }
            }
        }catch(IOException ex){throw new UncheckedIOException(path.toString(),ex);}
        // Cutouts in the visible skin only. BlockStrike still reads the original collision mesh.
        if(path.equals(FlightBlocks.id("aircraft/rafale_c.mesh")))
            parts.putAll(load(FlightBlocks.id("visual/rafale_c.mesh")));
        return parts;
    }
    public ResourceLocation getTextureLocation(Jet jet){return skin;}
    private ResourceLocation instruments(Jet j){
        var mc=Minecraft.getInstance();
        if(display==null){
            display=new DynamicTexture(512,512,true);
            displayId=FlightBlocks.id("dynamic/panel_"+j.variant);
            mc.getTextureManager().register(displayId,display);
        }
        if(frame==j.tickCount && plane==j.getId())return displayId;
        canvas.advance(j.getId()==plane?j.tickCount-frame:-1,Math.round(j.speed()/1.852f),j.power);
        frame=j.tickCount;plane=j.getId();
        int knots=Math.round(j.speed()/1.852f);
        canvas.russian="ru_ru".equals(mc.getLanguageManager().getSelected());
        canvas.draw(frame,j.getYRot()+180,j.getXRot(),j.roll,knots,(int)j.getY(),j.flightVelocity().y*20,
            j.power,j.load,1-j.gear,Tactical.range,Tactical.north);
        for(var e:j.systems.contacts)canvas.contact(e.x()-j.getX(),e.z()-j.getZ(),Tactical.north?180:j.getYRot(),Tactical.range,
            e.id()==j.systems.locked?-1:e.own()?0:1);
        canvas.remember();
        canvas.custom(j.variant,j.systems,knots,(int)j.getY(),j.power,Tactical.analog);
        canvas.instruments(j.variant==FlightBlocks.F16C?PanelPixels.Layout.VIPER:j.variant==FlightBlocks.F22?PanelPixels.Layout.RAPTOR:j.variant==FlightBlocks.RAFALE?PanelPixels.Layout.RAFALE:j.variant<2?PanelPixels.Layout.MIG:j.variant<4?PanelPixels.Layout.FENCER:j.variant==5?PanelPixels.Layout.NAVY:j.variant==6?PanelPixels.Layout.FULLBACK:PanelPixels.Layout.FLANKER,
            knots,(int)j.getY(),j.power,j.systems.fuel/100,Tactical.analog^(j.variant==0||j.variant==2),Tactical.night&&j.variant!=7);
        canvas.pages(j,Tactical.pages(j));
        if(j.variant==FlightBlocks.RAFALE)canvas.rafale(j.systems,Tactical.night);
        canvas.standby(knots,(int)j.getY(),j.power,j.systems.fuel,j.load,Tactical.night);
        if(j.variant!=FlightBlocks.F22)
            canvas.flightDials(j.getYRot()+180,j.flightVelocity().y*20,1-j.gear,Tactical.night);
        var pixels=display.getPixels();
        for(int i=0;i<canvas.pixels.length;i++){
            int c=canvas.pixels[i];
            pixels.setPixelRGBA(i%512,i/512,0xff000000|(c&255)<<16|(c&65280)|(c>>>16&255));
        }
        display.upload();
        return displayId;
    }
    private static float ease(float x){x=Mth.clamp(x,0,1);return x*x*(3-2*x);}
    // Local X follows the sloped hinge, before the parent applies wing sweep.
    private static void sweptHinge(PoseStack stack,int side,float slope,float angle){
        float yaw=side*(float)Math.atan(slope);
        stack.mulPose(Axis.YP.rotation(yaw));
        stack.mulPose(Axis.XP.rotation(angle));
        stack.mulPose(Axis.YP.rotation(-yaw));
    }
    private static void rotatePanel(PoseStack stack,TrailingEdge.Hinge h,float angle){
        if(angle==0)return;
        stack.translate(h.x(),h.y(),h.z());
        stack.mulPose(new org.joml.Quaternionf().rotationAxis(angle,h.ax(),h.ay(),h.az()));
        stack.translate(-h.x(),-h.y(),-h.z());
    }

    private void drawSpoilers(PoseStack stack,VertexConsumer out,Part wing,Jet j,float time,int light){
        int side=wing.name.endsWith("_l")?0:1;
        float angle=FencerSpoilers.angle(j.playback.speed(time),j.playback.brake(time),
                j.playback.rollInput(time),side,j.systems.wings);
        if(Math.abs(angle)<.001f)return;
        for(var panel:spoilers.get(wing.name)){
            stack.pushPose();
            rotatePanel(stack,panel.hinge(),angle);
            float[] v=panel.vertices();
            for(int i=0;i<v.length;i+=9){
                out.addVertex(stack.last(),v[i],v[i+1],v[i+2]).setColor(0xff000000|(int)v[i+8])
                        .setUv(v[i+3],v[i+4]).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
            }
            stack.popPose();
        }
    }

    boolean apply(PoseStack stack,Part p,Jet j,float time,int depth){
        if(depth>16)return false;
        Part parent=parts.get(p.parent);
        if(parent!=null&&!apply(stack,parent,j,time,depth+1))return false;
        String n=p.name;
        if(j.systems.damage.gone(Breakup.tailPart(n)))return false;
        if(n.equals("detail_drag_chute")){
            float extension=Mth.lerp(time,j.oldDragChute,j.dragChute);
            if(extension<=.01f)return false;
            // Pay out the lines before the canopy fills with air.
            float length=ease(extension*1.65f);
            float radius=.06f*length+.94f*ease((extension-.25f)/.75f);
            stack.translate(p.x,p.y,p.z);
            stack.scale(radius,radius,length);
            stack.translate(-p.x,-p.y,-p.z);
            return true;
        }
        if(!n.startsWith("move_"))return true;
        if(!WingDamage.visible(n,j.systems.wings,j.variant>=4&&j.variant<=6))return false;
        if(p.hinge!=null){
            var h=p.hinge;
            float angle=h.radians(j.variant,j.playback.rollInput(time),j.playback.elevator(time),
                    Mth.lerp(time,j.systems.oldFlaps,j.systems.flaps),
                    Mth.lerp(time,j.systems.oldFold,j.systems.fold),j.systems.wings,j.playback.speed(time));
            rotatePanel(stack,h,angle);
            return true;
        }
        if(TrailingEdge.surface(n)&&p.vertices.length==0)return true;
        float retract=1-Mth.lerp(time,j.oldGear,j.gear);
        boolean flanker=j.variant==4||j.variant==5;
        int side=n.endsWith("-1")||n.endsWith("_r")?-1:n.endsWith("0")?0:1;
        stack.translate(p.x,p.y,p.z);
        boolean falcon=j.variant==FlightBlocks.F16C;
        boolean raptor=j.variant==FlightBlocks.F22;
        if(n.startsWith("move_bb_")){
            if(!n.contains("Hatch")){
                if(retract>=.7f)return false;
                stack.translate(0,Atmosphere.compression(j,time),0);
            }
            stack.mulPose(ImportedRig.pose(FlightBlocks.IDS[j.variant],n,retract));
        }else if(n.equals("move_fb_hook")){
            stack.mulPose(Axis.XP.rotation(.64f*ease(1-retract)));
        }else if(n.startsWith("move_fb_louvre_")){
            stack.mulPose(Axis.XP.rotation(-.51f*ease(1-retract)*ease(Mth.lerp(time,j.oldPower,j.power))));
        }else if(raptor&&n.startsWith("move_bay_")){
            float travel=n.charAt(9)-'0'!=j.systems.bay.display?0:ease(Mth.lerp(time,j.systems.bay.previous,j.systems.bay.opening));
            stack.mulPose(Axis.ZP.rotationDegrees(-side*89*travel));
        }else if(LandingGear.moving(n)){
            var pose=LandingGear.pose(j.variant,n,retract);
            if(pose==null)return false;
            if(n.startsWith("move_gear_"))stack.translate(0,Atmosphere.compression(j,time),0);
            stack.translate(pose.x(),pose.y(),0);
            stack.mulPose(pose.rotation());
            if(pose.scaleX()!=1||pose.scaleYZ()!=1)stack.scale(pose.scaleX(),pose.scaleYZ(),pose.scaleYZ());
        }else if(n.startsWith("move_fb_fold_")){
            stack.mulPose(Axis.ZP.rotation(-side*1.57f*Mth.lerp(time,j.systems.oldFold,j.systems.fold)));
        }else if(Boarding.hatch(n)){
            float angle=Boarding.degrees(j.variant,n,Mth.lerp(time,j.oldHood,j.hood));
            stack.mulPose((Boarding.lateral(j.variant)?Axis.ZP:Axis.XP).rotationDegrees(angle));
        }else if(n.startsWith("move_boarding_")){
            float extension=ease(Mth.clamp((Mth.lerp(time,j.oldHood,j.hood)-.15f)/.85f,0,1));
            if(extension<.01f||j.gear<.95f)return false;
            stack.scale(1,extension,1);
        }else if(n.contains("wheel_")){
            float radius=falcon?(side==0?.239f:.342f):flanker?(side==0?.368f:.542f):(side==0?.257f:.357f);
            stack.mulPose(Axis.XP.rotation(-Mth.lerp(time,j.oldWheel,j.wheel)/radius));
        }else if(n.startsWith("move_fb_canard_")){
            stack.mulPose(Axis.XP.rotation(-(j.variant==FlightBlocks.RAFALE?.41f:.31f)*j.playback.elevator(time)+.09f*j.playback.brake(time)));
        }else if(n.startsWith("move_fb_tail_")){
            float angle=j.playback.elevator(time)*(j.variant==2||j.variant==3?.24f:.125f)+.30f*j.playback.aileronAngle(side,time);
            if(!falcon&&!raptor&&j.variant!=2&&j.variant!=3)stack.translate(0,-Math.abs(Math.sin(angle)),0);
            stack.mulPose(Axis.XP.rotation(angle));
        }
        else if(n.startsWith("move_fb_ail_"))stack.mulPose(Axis.XP.rotation(((j.variant==FlightBlocks.RAFALE?.18f*j.playback.elevator(time):0)+j.playback.aileronAngle(side,time))*WingDamage.control(j.systems.wings,side==1?0:1)*(1-ease(j.systems.fold*10))));
        else if(n.startsWith("move_fb_gauge_")){
            float value=n.startsWith("move_fb_gauge_speed_")?j.playback.speed(time)/500f:Mth.lerp(time,j.oldPower,j.power);
            stack.mulPose(Axis.ZP.rotationDegrees(135-270*Mth.clamp(value,0f,1f)));
        }else if(n.startsWith("move_fb_slat_")){
            float travel=TrailingEdge.flapTravel(j.variant,Mth.lerp(time,j.systems.oldFlaps,j.systems.flaps),j.playback.speed(time));
            stack.translate(0,-.045f*travel,-.14f*travel);
            sweptHinge(stack,side,.494f,-27*Mth.DEG_TO_RAD*travel);
        }else if(n.startsWith("move_fb_flap_")){
            float travel=ease(Mth.lerp(time,j.systems.oldFlaps,j.systems.flaps));
            if(j.variant==2||j.variant==3){
                stack.translate(0,-.045f*travel,.105f*travel);
                sweptHinge(stack,side,.178f,.36f*travel);
            }else stack.mulPose(Axis.XP.rotation(.28f*travel));
        }
        else if(n.startsWith("move_fb_rudder_"))stack.mulPose(Axis.YP.rotation(-j.playback.bank(time)*.23f));
        else if(n.startsWith("move_fb_selector_"))stack.mulPose(Axis.XP.rotation(.41f-.82f*retract));
        else if(n.startsWith("move_fb_pedal"))stack.mulPose(Axis.XP.rotation(.22f*j.playback.brake(time)+side*.14f*j.playback.bank(time)));
        else if(n.startsWith("move_fb_stick_")){
            stack.mulPose(Axis.XP.rotation(-j.playback.elevator(time)*.24f));stack.mulPose(Axis.ZP.rotation(-j.playback.bank(time)*.24f));
        }else if(n.startsWith("move_fb_power_"))stack.mulPose(Axis.XP.rotation(-Mth.lerp(time,j.oldPower,j.power)*.52f));
        else if(n.startsWith("move_fb_brake_")||n.equals("move_fb_recess")){
            float travel=j.playback.brake(time);
            // The unbroken stock spine is the closed surface on both Flankers.
            if(Airbrake.dorsal(j.variant)&&travel<=.001f)return false;
            if(!n.equals("move_fb_recess"))stack.mulPose(Axis.XP.rotationDegrees(Airbrake.degrees(j.variant,n,travel)));
        }
        else if(n.startsWith("move_fb_inner_")||n.startsWith("move_fb_mid_")||n.startsWith("move_fb_outer_")){
            var offset=Weapon.sweepOffset(p.x,j.playback.speed(time));
            stack.translate(offset.x,0,offset.z);
        }else if(n.startsWith("move_fb_span_")||n.startsWith("move_fb_sweep_")){
            double angle=.49*FlightProfile.fencerSweep(j.playback.speed(time));
            if(angle>0){
                double a=Math.cos(angle)-.46*Math.sin(angle), b=Math.sin(angle)+.46*(Math.cos(angle)-1);
                boolean span=n.startsWith("move_fb_span_");
                stack.mulPose(Axis.YP.rotation(side*(float)((Math.atan2(b,a+1)+(span?1:-1)*Math.atan2(b,a-1))/2)));
                if(span){
                    double hi=Math.hypot(a+1,b),lo=Math.hypot(a-1,b);
                    stack.scale((float)((hi+lo)/2),1,(float)((hi-lo)/2));
                }
            }
        }
        stack.translate(-p.x,-p.y,-p.z);
        return true;
    }
    @Override public void render(Jet j,float yaw,float time,PoseStack stack,MultiBufferSource buffers,int light){
        if(Tactical.obstructs(j))return;
        stack.pushPose();
        if(entityRenderDispatcher.shouldRenderHitBoxes()){
            var lines=buffers.getBuffer(RenderType.lines());
            for(var box:PlaneCollision.partsOf(j)){
                var c=box.center();
                var h=box.extents();
                stack.pushPose();
                stack.translate(c.x-j.getX(),c.y-j.getY(),c.z-j.getZ());
                stack.mulPose(new org.joml.Quaternionf(box.rotation()));
                LevelRenderer.renderLineBox(stack,lines,-h.x,-h.y,-h.z,h.x,h.y,h.z,0,1,0,1);
                stack.popPose();
            }
        }
        stack.translate(0,Jet.AXIS,0);
        stack.mulPose(j.rotation(time));
        stack.translate(0,-Jet.AXIS-LandingGear.settle(j.variant,Mth.lerp(time,j.oldGear,j.gear))-Atmosphere.compression(j,time),0);
        var mc=Minecraft.getInstance();
        var lod=j.tickCount==0?AircraftLod.CLOSE:AircraftLod.at(entityRenderDispatcher.distanceToSqr(j));
        boolean near=lod==AircraftLod.CLOSE;
        // Use the same aircraft transform as the seat, before translucent glazing.
        if(lod!=AircraftLod.FAR){
            renderCrew(j,stack,buffers,light);
            AirframeMotion.draw(j,time,stack,buffers,light);
        }
        EngineLights lights=j.tickCount>0?Atmosphere.lights(j):null;
        float left=lights==null||j.systems.engines.burning(0)?0:lights.burn(false,time);
        float rightBurn=lights==null||j.systems.engines.burning(1)?0:lights.burn(true,time);
        boolean raptor=j.variant==FlightBlocks.F22;
        float leftHeat=raptor&&lights!=null?lights.heat(false,time):0;
        float rightHeat=raptor&&lights!=null?lights.heat(true,time):0;
        float leftOpen=AircraftEffects.aperture(j.variant,leftHeat,left);
        float rightOpen=AircraftEffects.aperture(j.variant,rightHeat,rightBurn);
        Part leftPort=parts.get("move_fb_jet_l"),rightPort=parts.get("move_fb_jet_r");
        float vector=AirframeMotion.vector(j,time);
        for(int mat:new int[]{0,3,PYLON_MATERIAL,5,6,7,2,1}){
            if(!near&&(mat==2||mat==5||mat==6))continue;
            var texture=mat==PYLON_MATERIAL?PYLON:mat==7?cabinSkin:mat==6?LINING:mat==5?TRIM:mat==0?skin:mat==2?instruments(j):mat==1?GLASS:METAL;
            var out=buffers.getBuffer(mat==1?RenderType.entityTranslucent(texture):RenderType.entityCutoutNoCull(texture));
            for(var p:parts.values()){
                if(p.material!=mat||p.vertices.length==0)continue;
                if(!lod.visible(p.name,mat))continue;
                if(p.name.equals("move_fb_warn")&&Math.abs(j.load)<6&&!j.systems.hot()&&j.systems.incoming==0)continue;
                if(p.name.equals("move_fb_gear")&&j.gear<.95)continue;
                stack.pushPose();
                if(apply(stack,p,j,time,0)){
                    boolean nav=p.name.startsWith("nav_lens_")&&lights!=null&&lights.electrical(time)>1;
                    int packed=mat==2||nav||GLOW.contains(p.name)?LightTexture.FULL_BRIGHT:light;
                    float[] v=p.vertices;
                    // Retain the painted glints, with a light neutral film beneath them.
                    if(mat==1&&!(mc.player!=null&&mc.player.getVehicle()==j&&mc.options.getCameraType().isFirstPerson())){
                        for(int i=0;i<v.length;i+=9){
                            // Let the upper panes pick up the sky, keeping side windows clear.
                            float sky=Math.abs(v[i+6]);
                            int film=Mth.color(.24f+.46f*sky,.26f+.46f*sky,.27f+.46f*sky);
                            int alpha=24+(int)(24*sky);
                            out.addVertex(stack.last(),v[i],v[i+1],v[i+2]).setColor(alpha<<24|(film&0xffffff))
                                .setUv(33.5f/512,16.5f/512).setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(light).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
                        }
                    }
                    boolean bell=AircraftEffects.nozzle(p.name);
                    boolean wash=near&&(left>.01f||rightBurn>.01f)&&(bell||AircraftEffects.exterior(p.name));
                    for(int i=0;i<v.length;i+=9){
                        int color=mat==1?0xebffffff:0xff000000|(int)v[i+8];
                        int vertexLight=packed;
                        float x=v[i],y=v[i+1],z=v[i+2];
                        if(vector!=0&&z>8.35f&&Math.abs(Math.abs(x)-1.2f)<.64f&&Math.abs(y-2.08f)<.64f)
                            y+=vector*(z-8.35f);
                        if(bell||wash){
                            boolean useLeft=x<0||rightPort==null;
                            Part port=useLeft?leftPort:rightPort;
                            float flame=useLeft?left:rightBurn;
                            if(port!=null){
                                float dx=x-port.x,dy=y-port.y,dz=z-port.z;
                                if(bell){
                                    float lip=AircraftEffects.lip(j.variant,z,port.z);
                                    // Some nozzle petals sample a shared white texel. Tint only their metal.
                                    int r=color>>16&255,g=color>>8&255,b=color&255;
                                    color=0xff000000|(int)(r*(.94f-.16f*lip))<<16
                                        |(int)(g*(.90f-.15f*lip))<<8|(int)(b*(.85f-.06f*lip));
                                    float scale=1+((useLeft?leftOpen:rightOpen)-1)*lip;
                                    if(!raptor)x=port.x+dx*scale;
                                    y=port.y+dy*scale;
                                }
                                if(wash&&dz> -2.4f){
                                    float amount=flame*EngineLights.ease(1-(dx*dx+dy*dy+.7f*dz*dz)/4f);
                                    if(raptor&&bell){
                                        // Keep the outside graphite, with a warmer recessed lining.
                                        float inner=EngineLights.ease((.44f-Math.abs(dy))/.14f);
                                        amount*=.18f+.70f*inner;
                                    }
                                    color=AircraftEffects.warm(color,amount*.78f);
                                    vertexLight=(packed&0xffff0000)|Math.max(packed&65535,(int)(240*amount));
                                }
                            }
                        }
                        out.addVertex(stack.last(),x,y,z).setColor(color).setUv(v[i+3],v[i+4])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(vertexLight).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
                    }
                    if(!spoilers.isEmpty()&&spoilers.containsKey(p.name)&&lod!=AircraftLod.FAR)
                        drawSpoilers(stack,out,p,j,time,light);
                }
                stack.popPose();
            }
        }
        if(entityRenderDispatcher.distanceToSqr(j)<96*96)scorch.render(j,this,time,stack,buffers,light);
        if(entityRenderDispatcher.distanceToSqr(j)<16*16)highlightStations(j,stack,buffers);
        boolean internal=j.variant==FlightBlocks.F22;
        float opening=Mth.lerp(time,j.systems.bay.previous,j.systems.bay.opening);
        for(int slot=0;(!internal||opening>0)&&slot<j.systems.slots.length;slot++){
            if(internal&&j.systems.bay.display!=slot)continue;
            for(int i=0;i<Weapon.capacity(j.variant,slot);i++){
                boolean loaded=(j.systems.racks[slot]&(1<<i))!=0;
                boolean rack=j.systems.slots[slot]==Weapon.KAB500&&!WingDamage.missing(j.systems.wings,i);
                if(!loaded&&!rack)continue;
                var at=j.systems.slots[slot].storePosition(j.variant,slot,i,j.playback.speed(time));
                stack.pushPose();
                if(j.variant==5&&Math.abs(at.x)>5.875){
                    var wing=parts.get(at.x<0?"move_fb_fold_l":"move_fb_fold_r");
                    if(wing!=null)apply(stack,wing,j,time,0);
                }
                float raised=internal?-.75f*opening:0;
                if(!internal&&loaded)raised-=j.systems.mountLift(slot,i,time);
                stack.translate(at.x,at.y+raised,at.z);
                if(internal)stack.scale(.78f,.78f,.78f);
                if(rack)StoreRenderer.draw(Weapon.KAB500,0,stack,buffers,light,true);
                if(loaded)StoreRenderer.draw(j.systems.slots[slot],0,stack,buffers,light);
                stack.popPose();
            }
        }
        if(j.tickCount>0){
            float mist=Atmosphere.condensation(j,time);
            float shock=Atmosphere.shock(j,time);
            double distance=entityRenderDispatcher.distanceToSqr(j);
            if((mist>.01f||shock>0)&&distance<96*96)
                WingMist.draw(j,stack,buffers,light,time,mist,shock,distance<48*48);
            float clock=j.tickCount+time;
            if(near)AircraftLights.beacon(j,stack,buffers,EngineLights.flash(clock)*ease(lights.electrical(time)/6));
            var plume=j.variant==FlightBlocks.RAFALE?Afterburner.Plume.M88:j.variant<2?Afterburner.Plume.MIG:j.variant<4?Afterburner.Plume.FENCER:Afterburner.Plume.FLANKER;
            var out=buffers.getBuffer(RenderType.lightning());
            var delta=entityRenderDispatcher.camera.getPosition().subtract(j.getPosition(time)).add(0,-Jet.AXIS,0);
            var view=j.rotation(time).transformInverse(delta.toVector3f());
            double rangeSq=entityRenderDispatcher.distanceToSqr(j);
            boolean fast=mc.options.graphicsMode().get()==net.minecraft.client.GraphicsStatus.FAST;
            int detail=rangeSq>96*96?2:fast||!near?1:0;
            for(String suffix:new String[]{"l","r"}){
                Part nozzle=parts.get("move_fb_jet_"+suffix);
                if(nozzle==null)continue;
                float dx=view.x-nozzle.x,dy=view.y+Jet.AXIS-nozzle.y,dz=view.z-nozzle.z;
                float dist=Math.max(.35f,(float)Math.sqrt(dx*dx+dy*dy+.029f*dz*dz));
                boolean right=suffix.equals("r");
                Atmosphere.nozzle(j,right?1:0,nozzle.x,nozzle.y,nozzle.z);
                boolean fire=j.systems.engines.burning(right?1:0);
                float flame=fire?0:lights.burn(right,time);
                float heat=lights.heat(right,time);
                float glow=heat*(.68f+.32f*ease(heat*1.6f));
                float rear=dz/Math.max(.001f,(float)Math.sqrt(dx*dx+dy*dy+dz*dz));
                Afterburner.Vertex emit=(x,y,z,r,g,b,a)->out.addVertex(stack.last(),nozzle.x+x,nozzle.y+y+vector*(z+.76f),nozzle.z+z).setColor(r,g,b,a);
                if(raptor)RaptorExhaust.glow(heat,flame,rear,clock+nozzle.x,emit);
                else AircraftLights.nozzle(stack,buffers,nozzle.x,nozzle.y,nozzle.z+.025f,glow,flame,right?rightOpen:leftOpen,rear,clock+nozzle.x,detail);
                // Fast graphics keeps only local mesh effects, with no colour-buffer copy.
                if(!fast&&rangeSq<64*64){
                    float strength=(.46f*heat+.18f*flame)*ease((4096f-(float)rangeSq)/2048f);
                    HeatHaze.addPlume(stack,nozzle.x,nozzle.y,nozzle.z+.18f,
                        1.3f+strength*plume.length,plume.width*(.36f+.22f*heat),
                        strength,clock*plume.rate+nozzle.x*17);
                }
                if(fire){
                    float flare=.83f+.11f*(float)Math.sin(clock*1.35)+.05f*(float)Math.sin(clock*.58);
                    float drift=1.1f-Math.min(.94f,j.speed()/220f);
                    Afterburner.draw(plume,flare,clock*2,detail,dx/dist,dy/dist,(x,y,z,r,g,b,a)->{
                        float wave=(float)Math.sin(clock*1.13-z*3.1);
                        float spread=1.7f+.31f*wave;
                        out.addVertex(stack.last(),nozzle.x+x*spread+wave*.08f*z,
                            nozzle.y+y*spread+z*(drift+.08f*wave),nozzle.z+z*(1.15f-.6f*drift))
                            .setColor(255,Math.clamp(172-(int)(z*52),38,172),12,Math.min(255,a*2));
                    });
                }
                if(flame>.005f)Afterburner.draw(plume,flame,clock+nozzle.x,detail,dx/dist,dy/dist,
                    raptor?RaptorExhaust.plume(emit):emit);
            }
        }
        stack.popPose();
        if(near){
            AircraftEffects.spill(j,leftPort,time,left,stack,buffers);
            AircraftEffects.spill(j,rightPort,time,rightBurn,stack,buffers);
        }
    }
}