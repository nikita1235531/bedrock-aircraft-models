package flightblocks;

import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
public final class Client {
    private static final Pursuit camera=new Pursuit();
    private static CameraType previousView;
    public static CameraType perspective(CameraType next){
        return Pursuit.allowedView(Tactical.perspective(next),mount()!=null);
    }
    private static void externalView(Minecraft mc,Jet jet){
        if(jet==null){
            if(previousView!=null)mc.options.setCameraType(previousView);
            previousView=null;
        }else if(previousView==null){
            previousView=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){
        ChuikaFeed.clear();
        MissileSound.clear();
        FleetSound.clear();
        externalView(Minecraft.getInstance(),null);
        climbing=false;
        ladder=null;
        previousStep=currentStep=null;
        active=-1;
    }
    @EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
    public static final class Registry {
        @SubscribeEvent public static void receiverModels(ModelEvent.RegisterAdditional e){ChuikaRenderer.models(e);FleetRenderer.models(e);}
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){Tactical.register(event);}
        @SubscribeEvent public static void decorations(RegisterItemDecorationsEvent event){
            Hangar.decorate(event);
            FiberDisplay.icons(event);
        }
        @SubscribeEvent public static void miniatures(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event){
            Miniatures.register(event);
            ChuikaRenderer.register(event);
        }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
            Miniatures.clear();
            FleetRenderer.register(event);
            event.registerEntityRenderer(FlightBlocks.CART.get(),CartRenderer::new);
            event.registerEntityRenderer(FlightBlocks.BOMB.get(),KabRenderer::new);
            event.registerEntityRenderer(FlightBlocks.PARACHUTE.get(),ParachuteRenderer::new);
            for(var type:FlightBlocks.MISSILES.values())event.registerEntityRenderer(type.get(),StoreRenderer::new);
            for(int i=0;i<FlightBlocks.types.size();i++){
                int variant=i;
                event.registerEntityRenderer(FlightBlocks.types.get(i).get(),ctx->new JetRenderer(ctx,variant));
            }
        }
    }
    private static Jet ladder;
    private static Vec3 previousStep,currentStep;
    private static boolean climbing;
    static void trackClimb(Jet jet,int playerId){
        var player=Minecraft.getInstance().player;
        if(player!=null&&player.getId()==playerId){
            if(ladder!=jet)currentStep=null;
            ladder=jet;
            climbing=true;
        }
    }
    private static void sampleClimb(Minecraft mc){
        if(mc.isPaused())return;
        if(!climbing||mc.player==null||mc.player.isPassenger()||ladder.isRemoved()||ladder.level()!=mc.level){
            ladder=null;
            previousStep=currentStep=null;
        }else{
            Vec3 feet=mc.player.position();
            previousStep=currentStep==null||currentStep.distanceToSqr(feet)>1?feet:currentStep;
            currentStep=previousStep.lerp(feet,.72);
        }
        climbing=false;
    }
    // Server corrections reset vanilla interpolation. Smooth only the local climber's camera.
    public static Vec3 climbOffset(Entity rider,float t){
        if(currentStep==null||rider!=Minecraft.getInstance().player||rider.isPassenger())return Vec3.ZERO;
        Vec3 delta=previousStep.lerp(currentStep,t).subtract(rider.getPosition(t));
        return delta.lengthSqr()<1?delta:Vec3.ZERO;
    }
    private static int active=-1;
    private static float lastYaw,stickX,stickY,camYaw,camPitch,prevYaw,prevPitch;
    private static Jet mount(){
        var player=Minecraft.getInstance().player;
        return player!=null && player.getVehicle() instanceof Jet j?j:null;
    }
    private static final GunTrigger trigger=new GunTrigger();
    @SubscribeEvent public static void reserveChat(ClientTickEvent.Pre event){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        boolean active=j!=null&&j.getFirstPassenger()==mc.player&&mc.screen==null&&!Tactical.follow&&mc.isWindowActive()&&!mc.isPaused();
        boolean pressed=false;
        if(j!=null&&mc.screen==null)while(mc.options.keyAttack.consumeClick())pressed=true;
        int action=trigger.poll(active,j!=null&&j.systems.gunMode,pressed,mc.options.keyAttack.isDown());
        if(action!=0)Tactical.send(action,1,0,0);
        if(active&&Tactical.flightKey(mc.options.keyChat))
            while(mc.options.keyChat.consumeClick()){} // Only the pilot uses T for the IR slot.
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        ChuikaFeed.tick(mc);
        FleetRenderer.controls(mc);
        FleetSound.update(mc);
        StationHud.tick(mc);
        if(mc.player==null||!(mc.player.getVehicle() instanceof Parachute))externalView(mc,j);
        sampleClimb(mc);
        RoundTrail.tick(mc);
        FlareDisplay.tick(mc);
        Tactical.tick(mc,j);
        MissileFx.tick(mc);
        if(j==null){
            active=-1;
            return;
        }
        var player=mc.player;
        if(active!=j.getId()){
            active=j.getId();
            FlightHud.board();
            camera.reset();
            lastYaw=player.getYRot();
            player.setXRot(0);
            stickX=stickY=0;
            camYaw=j.getYRot();camPitch=j.getXRot();
        }
        prevYaw=camYaw;prevPitch=camPitch;
        Vec3 v=j.flightVelocity();
        float course=j.getYRot(),climb=j.getXRot();
        if(v.horizontalDistance()>.35){
            course=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
            climb=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));
        }
        camYaw=Mth.rotLerp(.32f,camYaw,course);
        camPitch=Mth.rotLerp(.30f,camPitch,Mth.clamp(climb,-68,68));
        float dx=Mth.wrapDegrees(player.getYRot()-lastYaw),dy=player.getXRot();
        lastYaw=player.getYRot();
        player.setXRot(0);player.xRotO=0;
        var o=mc.options;
        boolean look=mc.screen==null&&mc.isWindowActive()&&!Tactical.follow&&Tactical.looking();
        camera.update(look,dx,dy,j.roll,j.speed());
        camera.turn(o.getCameraType()==CameraType.THIRD_PERSON_FRONT);
        if(j.getFirstPassenger()!=player)return;
        int keys=0;
        float rollCommand=0;
        if(mc.screen==null&&mc.isWindowActive()&&!Tactical.follow){
            // The mouse is a stick: sideways sets the roll rate, back and forth the load. The bank stays when it centres.
            stickX=Pursuit.input(stickX,look?0:dx,true);
            stickY=Pursuit.input(stickY,look?0:dy,false);
            boolean keyboard=o.keyRight.isDown()!=o.keyLeft.isDown();
            // Do not feed a held key into the mouse accumulator on release.
            rollCommand=stickX;
            if(keyboard){
                rollCommand=o.keyRight.isDown()?1:-1;
                stickX=0;
                keys|=32;
            }
            if(o.keyUp.isDown())keys|=1;
            if(o.keyDown.isDown())keys|=2;
            if(o.keyJump.isDown())keys|=4;
            if(o.keySprint.isDown())keys|=16;
        }else stickX=stickY=0;
        PacketDistributor.sendToServer(new FlightBlocks.Input((byte)Math.round(rollCommand*127),(byte)Math.round(stickY*127),(byte)keys));
    }
    @SubscribeEvent public static void exit(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event){
        if(MissileItem.restricted(event.getEntity())){
            var input=event.getInput();
            if(input.forwardImpulse!=0||input.leftImpulse!=0)
                Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable("flightblocks.heavy_missile"),false);
            input.forwardImpulse=input.leftImpulse=0;
            input.up=input.down=input.left=input.right=false;
        }
        if(event.getEntity().getVehicle() instanceof Jet jet&&jet.hood<1&&event.getInput().shiftKeyDown){
            event.getInput().shiftKeyDown=false;
            Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.literal(
                "Сначала откройте кабину на стоянке ["+Tactical.keyLabel(260)+"]"),false);
        }
    }
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered event){
        var mc=Minecraft.getInstance();
        if((event.isUseItem()||event.isAttack())&&mc.player!=null&&mc.player.getVehicle() instanceof Vehicle){
            event.setCanceled(true);event.setSwingHand(false);return;
        }
        if(event.isUseItem()&&event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                &&mc.player!=null&&!mc.player.isPassenger()&&mc.screen==null){
            if(Fiber.target(mc.player)!=null){
                event.setCanceled(true);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Fiber.Cut());
                return;
            }
            var hit=Pylon.target(mc.player);
            if(hit!=null){
                event.setCanceled(true);
                Tactical.send(Avionics.PYLON,hit.jet().getId(),hit.slot(),hit.station());
                return;
            }
            if(mc.player.isShiftKeyDown())return;
            Jet target=Boarding.target(mc.player);
            if(target!=null){
                event.setCanceled(true);
                Tactical.send(Avionics.BOARD,target.getId(),0,0);
            }
        }
        if(event.isAttack()&&mount()!=null&&Minecraft.getInstance().screen==null){
            event.setCanceled(true);event.setSwingHand(false);
            // The pre-tick handler owns the trigger, including clicks on blocks.
        }
    }
    @SubscribeEvent public static void zoom(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov event){
        if(event.usedConfiguredFov()&&StationHud.zoom()<.99f)event.setFOV(event.getFOV()*StationHud.zoom());
    }
    @SubscribeEvent public static void rider(RenderPlayerEvent.Pre event){
        if(event.getEntity().getVehicle() instanceof Jet||event.getEntity().getVehicle() instanceof Vehicle)event.setCanceled(true);
        else BoardingAnimation.face(event);
    }
    @SubscribeEvent public static void hand(RenderHandEvent event){
        var player=Minecraft.getInstance().player;
        if(mount()!=null||PilotView.isActive()||player!=null&&player.getVehicle() instanceof Vehicle)event.setCanceled(true);
    }
    @SubscribeEvent public static void layer(RenderGuiLayerEvent.Pre event){
        var layer=event.getName();
        if(mount()!=null&&(layer.equals(VanillaGuiLayers.CROSSHAIR)||layer.equals(VanillaGuiLayers.HOTBAR)
                ||layer.equals(VanillaGuiLayers.EXPERIENCE_BAR)||layer.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)
                ||layer.equals(VanillaGuiLayers.SELECTED_ITEM_NAME)))
            event.setCanceled(true);
    }
    public record View(Vec3 position,float yaw,float pitch,float roll){}
    public static View view(Entity rider,boolean detached,boolean front,float t){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        if(rider==mc.player && mc.screen instanceof PilotView view)return view.camera(t);
        if(rider==mc.player&&rider.getVehicle() instanceof Vehicle v){
            if(StationHud.sight&&v.sam())return StationHud.view(v,t);
            float yaw=rider.getViewYRot(t)+(front?180:0);
            float pitch=rider.getViewXRot(t)*(front?-1:1);
            Vec3 center=v.getPosition(t).add(0,v.rotor()?2.45:2.05,0);
            if(!detached)return new View(center,yaw,pitch,0);
            pitch=Mth.clamp(pitch+12,-80,80);
            Vec3 delta=Vec3.directionFromRotation(pitch,yaw).scale(v.rotor()?-9:v.pantsir()?-11:v.iskander()?-10:-8);
            var hit=v.level().clip(new ClipContext(center,center.add(delta),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,v));
            return new View(hit.getType()==HitResult.Type.MISS?center.add(delta):hit.getLocation().subtract(delta.scale(.02)),yaw,pitch,0);
        }
        if(rider==mc.player&&rider.getVehicle() instanceof Parachute chute&&!mc.options.getCameraType().isFirstPerson()){
            float yaw=rider.getViewYRot(t)+(front?180:0);
            float pitch=Mth.clamp(rider.getViewXRot(t)*(front?-1:1)+10,-80,80);
            Vec3 center=chute.getPosition(t).add(0,2.7,0);
            Vec3 delta=Vec3.directionFromRotation(pitch,yaw).scale(-8);
            var hit=chute.level().clip(new ClipContext(center,center.add(delta),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,chute));
            return new View(hit.getType()==HitResult.Type.MISS?center.add(delta):hit.getLocation().subtract(delta.scale(.02)),yaw,pitch,0);
        }
        // Face the aisle as the climber clears the hatch under the Su-34.
        if(!detached&&rider==mc.player&&!rider.isPassenger()&&ladder!=null&&ladder.variant==6&&currentStep!=null){
            float height=(float)(previousStep.lerp(currentStep,t).y-ladder.getY());
            float blend=Mth.clamp(height/.85f,0,1);
            float pitch=-24+24*Mth.clamp((height-1.15f)/.6f,0,1);
            return new View(rider.getEyePosition(t).add(climbOffset(rider,t)),
                Mth.rotLerp(blend,rider.getViewYRot(t),ladder.getYRot()),
                Mth.lerp(blend,rider.getViewXRot(t),pitch),0);
        }
        if(j==null||rider!=mc.player)return null;
        float kick=j.systems.cooldown>8&&j.systems.lastShot>=0?
            (float)Math.sin((j.tickCount+t)*2.6)*Math.min(1,(j.systems.cooldown-8)/6f)*.55f:0;
        var follow=Tactical.camera(j,t);
        if(follow!=null)return follow;
        if(!detached){
            // Seat and attitude use the very same interpolated pose as JetRenderer.
            var pose=j.rotation(t);
            var angles=pose.getEulerAnglesYXZ(new org.joml.Vector3f());
            Vec3 eye=j.getPosition(t).add(Jet.transform(j.eye(rider!=j.getFirstPassenger()),pose));
            float look=Mth.lerp(t,camera.oldOrbit,camera.orbit);
            float tilt=Mth.lerp(t,camera.oldTilt,camera.tilt);
            return new View(eye,180-angles.y*Mth.RAD_TO_DEG+look,
                Mth.clamp(-angles.x*Mth.RAD_TO_DEG+tilt,-89,89),angles.z*Mth.RAD_TO_DEG+kick);
        }
        // A mount can be rendered just before its first client tick.
        boolean ready=active==j.getId();
        float course=ready?Mth.rotLerp(t,prevYaw,camYaw):j.getYRot();
        float climb=ready?Mth.lerp(t,prevPitch,camPitch):j.getXRot();
        var frame=ready?camera.frame(j.variant,t):Pursuit.frame(j.variant,0,0,0,0,0);
        float yaw=course+frame.yaw();
        float pitch=Mth.clamp(climb*frame.pitchScale()+16+frame.tilt(),-84,84);
        Vec3 pos=j.getPosition(t);
        Vec3 center=pos.add(0,Jet.AXIS,0);
        Vec3 offset=Vec3.directionFromRotation(pitch,yaw).scale(-frame.distance());
        var hit=j.level().clip(new ClipContext(center,center.add(offset),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,j));
        pitch=Math.max(-89,pitch-frame.trim());
        pos=hit.getType()==HitResult.Type.MISS?center.add(offset):hit.getLocation().subtract(offset.scale(.012));
        return new View(pos,yaw,pitch,frame.bank()+kick);
    }
    @SubscribeEvent public static void projection(RenderLevelStageEvent event){
        // Distant clouds must not paint over a nearby, depth-tested transparent trail.
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_WEATHER&&!ChuikaFeed.drawing)
            RoundTrail.render(event);
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES){
            if(ChuikaFeed.drawing)return;
            FiberDisplay.render(event);
            HudContacts.frame(event,mount());
            Tracer.render(event);
            FlareDisplay.render(event);
            WreckTrail.render(event);
        }
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES&&!ChuikaFeed.drawing)MissileFx.render(event);
    }
    static float stickX(){return stickX;}
    static float stickY(){return stickY;}
    @SubscribeEvent public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event){
        Hangar.tooltip(event);
        FiberDisplay.tooltip(event);
    }
    @SubscribeEvent public static void droneHud(ScreenEvent.Render.Post event){
        if(event.getScreen() instanceof PilotView)
            FiberDisplay.hud(event.getGuiGraphics());
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        Jet j=mount();
        if(Minecraft.getInstance().options.hideGui)return;
        var g=event.getGuiGraphics();
        if(j!=null)Tactical.hud(g,j);
        else{
            var mc=Minecraft.getInstance();
            if(mc.player==null||mc.screen!=null)return;
            if(StationHud.draw(mc,g,event.getPartialTick().getGameTimeDeltaPartialTick(false)))return;
            if(mc.player.getVehicle() instanceof Vehicle v){
                var label=v.getName().copy().append("   "+v.health()+"%  •  "+v.rounds()+"/"+v.slots());
                var help=net.minecraft.network.chat.Component.translatable(v.rotor()?"flightblocks.rotor":v.iskander()?"flightblocks.launch.help":"flightblocks.ground");
                g.fill(7,7,23+Math.max(mc.font.width(label),mc.font.width(help)),37,0xd2141617);
                g.drawString(mc.font,label,14,12,0xffd2a550);
                g.drawString(mc.font,help,14,24,0xffb7bfc4);
                return;
            }
            var hit=Pylon.target(mc.player);
            if(hit==null){
                if(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult target
                        &&target.getEntity() instanceof Jet parked&&parked.systems.parked()&&!mc.player.isSpectator())
                    Hangar.inspect(g,parked);
                return;
            }
            String error=hit.problem();
            g.drawCenteredString(mc.font,hit.name()+"  "+(error==null?(hit.removing()?"Снять • ":"ПКМ • ")+hit.store().label:error),
                g.guiWidth()/2,g.guiHeight()/2+18,error==null?0xffabffcb:0xffffb869);
        }
    }
}
