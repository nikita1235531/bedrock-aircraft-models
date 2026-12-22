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
        ImpactView.clear();
        externalView(Minecraft.getInstance(),null);
        active=-1;
    }
    @EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
    public static final class Registry {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){Tactical.register(event);}
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
            event.registerEntityRenderer(FlightBlocks.BOMB.get(),KabRenderer::new);
            event.registerEntityRenderer(FlightBlocks.PARACHUTE.get(),ParachuteRenderer::new);
            for(var type:FlightBlocks.MISSILES.values())event.registerEntityRenderer(type.get(),StoreRenderer::new);
            for(int i=0;i<FlightBlocks.types.size();i++){
                int variant=i;
                event.registerEntityRenderer(FlightBlocks.types.get(i).get(),ctx->new JetRenderer(ctx,variant));
            }
        }
    }
    private static int active=-1;
    private static float lastYaw,stickX,stickY,camYaw,camPitch,prevYaw,prevPitch;
    private static Jet mount(){
        var player=Minecraft.getInstance().player;
        return player!=null && player.getVehicle() instanceof Jet j?j:null;
    }
    @SubscribeEvent public static void reserveChat(ClientTickEvent.Pre event){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        if(j!=null&&j.getFirstPassenger()==mc.player&&mc.screen==null&&!Tactical.follow&&Tactical.flightKey(mc.options.keyChat))
            while(mc.options.keyChat.consumeClick()){} // Only the pilot uses T for the IR slot.
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        if(mc.player==null||!(mc.player.getVehicle() instanceof Parachute))externalView(mc,j);
        Tactical.tick(mc,j);
        if(j==null){
            active=-1;
            return;
        }
        var player=mc.player;
        if(active!=j.getId()){
            active=j.getId();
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
        camYaw=Mth.rotLerp(.19f,camYaw,course);
        camPitch=Mth.rotLerp(.17f,camPitch,Mth.clamp(climb,-68,68));
        float dx=Mth.wrapDegrees(player.getYRot()-lastYaw),dy=player.getXRot();
        lastYaw=player.getYRot();
        player.setXRot(0);player.xRotO=0;
        var o=mc.options;
        boolean look=mc.screen==null&&mc.isWindowActive()&&!Tactical.follow&&Tactical.looking();
        camera.update(look,dx,dy,j.roll,j.speed());
        if(j.getFirstPassenger()!=player)return;
        int keys=0;
        if(mc.screen==null&&mc.isWindowActive()&&!Tactical.follow){
            // Mouse steers towards a bank angle. A/D bypass that limit for full rolls.
            stickX=Pursuit.input(stickX,look?0:dx,true);
            stickY=Pursuit.input(stickY,look?0:dy,false);
            boolean keyboard=o.keyRight.isDown()!=o.keyLeft.isDown();
            if(keyboard)stickX=o.keyRight.isDown()?1:-1;
            if(keyboard)keys|=32;
            if(o.keyUp.isDown())keys|=1;
            if(o.keyDown.isDown())keys|=2;
            if(o.keyJump.isDown())keys|=4;
            if(o.keySprint.isDown())keys|=16;
        }else stickX=stickY=0;
        PacketDistributor.sendToServer(new FlightBlocks.Input((byte)Math.round(stickX*127),(byte)Math.round(stickY*127),(byte)keys));
    }
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered event){
        if(event.isAttack()&&mount()!=null&&Minecraft.getInstance().screen==null){
            event.setCanceled(true);event.setSwingHand(false);
            if(!Tactical.follow)Tactical.order(Avionics.FIRE);
        }
    }
    @SubscribeEvent public static void rider(RenderPlayerEvent.Pre event){
        if(event.getEntity().getVehicle() instanceof Jet)event.setCanceled(true);
    }
    @SubscribeEvent public static void hand(RenderHandEvent event){
        if(mount()!=null)event.setCanceled(true);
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
        if(rider==mc.player&&rider.getVehicle() instanceof Parachute chute&&!mc.options.getCameraType().isFirstPerson()){
            float yaw=rider.getViewYRot(t)+(front?180:0);
            float pitch=Mth.clamp(rider.getViewXRot(t)*(front?-1:1)+10,-80,80);
            Vec3 center=chute.getPosition(t).add(0,2.7,0);
            Vec3 delta=Vec3.directionFromRotation(pitch,yaw).scale(-8);
            var hit=chute.level().clip(new ClipContext(center,center.add(delta),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,chute));
            return new View(hit.getType()==HitResult.Type.MISS?center.add(delta):hit.getLocation().subtract(delta.scale(.02)),yaw,pitch,0);
        }
        if(j==null||rider!=mc.player||active!=j.getId())return null;
        var follow=Tactical.camera(j,t);
        if(follow!=null)return follow;
        float yaw,pitch,roll;
        Vec3 pos=j.getPosition(t);
        float orbit=Mth.lerp(t,camera.oldOrbit,camera.orbit),tilt=Mth.lerp(t,camera.oldTilt,camera.tilt);
        if(!detached){
            var rotation=j.rotation(t);
            pos=pos.add(Jet.transform(j.eye(j.getFirstPassenger()!=mc.player),rotation));
            float buffet=j.onGround()?0:Math.clamp((Math.abs(j.load)-4f)*.04f,0f,.26f);
            float shake=buffet*Mth.sin((j.tickCount+t)*1.69f);
            var angles=rotation.rotateX(shake*Mth.DEG_TO_RAD).rotateY(-orbit*Mth.DEG_TO_RAD).rotateX((-7-tilt)*Mth.DEG_TO_RAD).getEulerAnglesYXZ(new org.joml.Vector3f());
            return new View(pos,180-angles.y*Mth.RAD_TO_DEG,-angles.x*Mth.RAD_TO_DEG,-angles.z*Mth.RAD_TO_DEG);
        }
        yaw=Mth.rotLerp(t,prevYaw,camYaw)+(front?180:0);
        pitch=Mth.rotLerp(t,prevPitch,camPitch)*(front?-1:1)+16;
        yaw+=orbit;
        pitch=Mth.clamp(pitch+tilt,-84,84);
        boolean chase=Pursuit.enabled&&!front;
        float zoom=Mth.lerp(t,camera.oldZoom,camera.zoom);
        roll=chase?Mth.lerp(t,camera.oldBank,camera.bank):0;
        float distance=j.variant==FlightBlocks.F16C?(front?13:17):front?(j.variant<2?17:20):(j.variant<2?23:26);
        if(chase)distance+=5*zoom-3;
        Vec3 center=pos.add(0,Jet.AXIS,0);
        Vec3 offset=Vec3.directionFromRotation(pitch,yaw).scale(-distance);
        var hit=j.level().clip(new ClipContext(center,center.add(offset),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,j));
        if(!front)pitch=Math.max(-89,pitch-(j.variant==FlightBlocks.F16C?6:chase?12:11)); // Frame the aircraft below the aiming point in chase view.
        pos=hit.getType()==HitResult.Type.MISS?center.add(offset):hit.getLocation().subtract(offset.scale(.012));
        return new View(pos,yaw,pitch,roll);
    }
    @SubscribeEvent public static void projection(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)HudContacts.frame(event,mount());
    }
    static float stickX(){return stickX;}
    static float stickY(){return stickY;}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        Jet j=mount();
        if(Minecraft.getInstance().options.hideGui)return;
        var g=event.getGuiGraphics();
        if(j!=null)Tactical.hud(g,j);
        ImpactView.draw(g,j!=null);
    }
}
