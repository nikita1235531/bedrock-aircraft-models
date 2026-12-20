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
    private static final KeyMapping GEAR=new KeyMapping("Flight Blocks • Gear",GLFW.GLFW_KEY_G,"key.categories.movement");
    @EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
    public static final class Registry {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(GEAR);Tactical.register(event);}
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
            if(o.keyRight.isDown()!=o.keyLeft.isDown())stickX=o.keyRight.isDown()?1:-1;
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
        if(mount()!=null&&(event.getName().equals(VanillaGuiLayers.CROSSHAIR)||event.getName().equals(VanillaGuiLayers.HOTBAR)))
            event.setCanceled(true);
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
                .rotateX(-7*Mth.DEG_TO_RAD).getEulerAnglesYXZ(new org.joml.Vector3f());
            pitch=-angles.x*Mth.RAD_TO_DEG;yaw=180-angles.y*Mth.RAD_TO_DEG;roll=-angles.z*Mth.RAD_TO_DEG;
        }else{

            yaw=Mth.rotLerp(t,prevYaw,camYaw)+(front?180:0);
            pitch=Mth.rotLerp(t,prevPitch,camPitch)*(front?-1:1)+16;
            roll=0;
            Vec3 center=pos.add(0,Jet.AXIS,0);
            Vec3 offset=Vec3.directionFromRotation(pitch,yaw).scale(j.variant<2?-17:-20);
            var hit=j.level().clip(new ClipContext(center,center.add(offset),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,j));
            pos=hit.getType()==HitResult.Type.MISS?center.add(offset):hit.getLocation().subtract(offset.scale(.012));
        }
        return new View(pos,yaw,pitch,roll);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        Jet j=mount();
        if(j==null||Minecraft.getInstance().options.hideGui)return;
        var g=event.getGuiGraphics();
        if(Tactical.hud(g,j))return;
        var font=Minecraft.getInstance().font;
        int mint=0xff91f9db,orange=0xffffc170;
        g.fill(7,7,118,66,0x8610202b);
        g.fill(7,7,9,66,mint);
        g.drawString(font,FlightBlocks.NAMES[j.variant],14,12,mint);
        g.drawString(font,"SPD   "+j.speed()+" km/h",14,23,0xffffffff);
        g.drawString(font,"ALT   "+(int)j.getY()+" m",14,33,0xffffffff);
        g.drawString(font,(j.power>1?"WEP   ":"THR   ")+Math.round(j.power*100)+"%",14,43,j.power>1?orange:mint);
        g.drawString(font,j.gear==1?"GEAR DOWN":j.gear==0?"GEAR UP":"GEAR ⋯",14,54,j.gear==0?mint:orange);
        if(j.getFirstPassenger()!=Minecraft.getInstance().player)return;
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        int mx=x+Math.round(stickX*45),my=y+Math.round(stickY*45);
        g.fill(mx-3,my,mx+4,my+1,mint);g.fill(mx,my-3,mx+1,my+4,mint);
        if(j.speed()<95&&!j.onGround()&&j.tickCount>15)g.drawCenteredString(font,"STALL",x,y-45,orange);
        else if(Math.abs(j.load)>6)g.drawCenteredString(font,"OVERLOAD  "+Math.round(j.load)+" G",x,y-45,orange);
    }
}