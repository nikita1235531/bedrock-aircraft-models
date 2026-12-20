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
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
public final class Client {
    static final KeyMapping VIEW=new KeyMapping("key.flightblocks.forward_view",GLFW.GLFW_KEY_F6,"key.categories.movement");
    private static boolean forward;
    private static final KeyMapping GEAR=new KeyMapping("Flight Blocks • Gear",GLFW.GLFW_KEY_G,"key.categories.movement");
    @EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
    public static final class Registry {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(GEAR);event.register(VIEW);Tactical.register(event);}
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
            for(var type:FlightBlocks.MISSILES)event.registerEntityRenderer(type.get(),StoreRenderer::new);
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
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        Tactical.tick(mc,j);
        if(j==null||active!=j.getId())forward=false;
        while(VIEW.consumeClick()){
            if(j==null||mc.screen!=null||Tactical.follow||!mc.options.getCameraType().isFirstPerson())continue;
            forward=!forward;
        }
        if(j==null){
            active=-1;
            return;
        }
        var player=mc.player;
        if(active!=j.getId()){
            active=j.getId();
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
        if(j.getFirstPassenger()!=player)return;
        float dx=Mth.wrapDegrees(player.getYRot()-lastYaw),dy=player.getXRot();
        lastYaw=player.getYRot();
        player.setXRot(0);player.xRotO=0;
        var o=mc.options;
        int keys=0;
        if(mc.screen==null&&mc.isWindowActive()&&!Tactical.follow){
            // A spring-centred virtual stick. The mouse can roll past 90 degrees.
            stickX=Mth.clamp(stickX*.85f+dx/22f,-1,1);
            stickY=Mth.clamp(stickY*.87f+dy/18f,-1,1);
            boolean keyboard=o.keyRight.isDown()!=o.keyLeft.isDown();
            if(keyboard)stickX=o.keyRight.isDown()?1:-1;
            // Keep the spring stick for physics, but release the surfaces independently.
            keys|=FlightPlayback.encodeRoll(keyboard?stickX:dx/22f);
            if(o.keyUp.isDown())keys|=1;
            if(o.keyDown.isDown())keys|=2;
            if(o.keyJump.isDown())keys|=4;
            if(GEAR.isDown())keys|=8;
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
    static boolean clearView(Jet j){
        var mc=Minecraft.getInstance();
        return forward&&j==mount()&&mc.getCameraEntity()==mc.player
            &&mc.options.getCameraType().isFirstPerson()&&!Tactical.follow;
    }
    public record View(Vec3 position,float yaw,float pitch,float roll){}
    public static View view(Entity rider,boolean detached,boolean front,float t){
        var mc=Minecraft.getInstance();
        Jet j=mount();
        if(j==null||rider!=mc.player||active!=j.getId())return null;
        var follow=Tactical.camera(j,t);
        if(follow!=null)return follow;
        float yaw,pitch,roll;
        Vec3 pos=j.getPosition(t);
        if(!detached){
            var rotation=j.rotation(t);
            pos=pos.add(Jet.transform(j.eye(j.getFirstPassenger()!=mc.player),rotation));
            // Tilt the camera with the cockpit, even when inverted.
            var angles=rotation
                .rotateX(clearView(j)?0:-7*Mth.DEG_TO_RAD).getEulerAnglesYXZ(new org.joml.Vector3f());
            pitch=-angles.x*Mth.RAD_TO_DEG;yaw=180-angles.y*Mth.RAD_TO_DEG;roll=-angles.z*Mth.RAD_TO_DEG;
        }else{

            yaw=Mth.rotLerp(t,prevYaw,camYaw)+(front?180:0);
            pitch=Mth.rotLerp(t,prevPitch,camPitch)*(front?-1:1)+16;
            roll=0;
            Vec3 center=pos.add(0,Jet.AXIS,0);
            Vec3 offset=Vec3.directionFromRotation(pitch,yaw).scale(j.variant<2?-17:-20);
            var hit=j.level().clip(new ClipContext(center,center.add(offset),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,j));
            if(!front)pitch-=11; // Frame the aircraft below the aiming point in chase view.
            pos=hit.getType()==HitResult.Type.MISS?center.add(offset):hit.getLocation().subtract(offset.scale(.012));
        }
        return new View(pos,yaw,pitch,roll);
    }
    @SubscribeEvent public static void projection(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)HudContacts.frame(event,mount());
    }
    static float stickX(){return stickX;}
    static float stickY(){return stickY;}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        Jet j=mount();
        if(j==null||Minecraft.getInstance().options.hideGui)return;
        var g=event.getGuiGraphics();
        Tactical.hud(g,j);
    }
}
