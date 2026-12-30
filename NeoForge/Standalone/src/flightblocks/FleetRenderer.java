package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

final class FleetRenderer<T extends Entity> extends EntityRenderer<T> {
    @Override protected int getSkyLightLevel(T entity,net.minecraft.core.BlockPos pos){return OpenSky.light(entity.level(),pos);}
    static void register(EntityRenderersEvent.RegisterRenderers e){
        StationRenderer.reload();
        Fleet.drones.values().forEach(type->e.registerEntityRenderer(type.get(),FleetRenderer::new));
        Fleet.vehicles.values().forEach(type->e.registerEntityRenderer(type.get(),FleetRenderer::new));
        e.registerEntityRenderer(Fleet.scrap.get(),FleetRenderer::new);
        e.registerEntityRenderer(Fleet.round.get(),RoundRenderer::new);
    }
    FleetRenderer(EntityRendererProvider.Context c){super(c);Crew.load(c);}
    @Override public ResourceLocation getTextureLocation(T e){return FlightBlocks.id("textures/item/field_kit.png");}
    @Override public void render(T e,float yaw,float t,PoseStack pose,MultiBufferSource buffers,int light){
        if(e instanceof Drone d && (PilotView.isViewing(e.getId())&&!PilotView.thirdPerson()
            ||ChuikaFeed.drawing&&ChuikaFeed.source(d)))return;
        if(e instanceof Scrap){
            pose.pushPose();
            pose.translate(0,.1,0);
            pose.mulPose(Axis.YP.rotationDegrees(e.getId()*31));
            pose.scale(1.3f,.21f,.54f);
            drawPart("rack0",new ItemStack(Items.IRON_INGOT),pose,buffers,light);
            pose.popPose();
            return;
        }
        String id;
        float scale;
        if(e instanceof Drone d){
            pose.pushPose();
            id=d.model;
            scale=id.startsWith("shahed")?2.6f:id.equals("molniya_2")?1.7f:.72f;
            pose.translate(0,.16,0);
            pose.mulPose(d.renderFrame(t).rotation());
        }else{
            Vehicle v=(Vehicle)e;
            var client=Minecraft.getInstance();
            if(client.player!=null&&client.player.getVehicle()==v&&client.options.getCameraType().isFirstPerson()&&(v.cab==null||StationHud.sight))return;
            if(v.cab!=null){
                if(entityRenderDispatcher.shouldRenderHitBoxes())outline(v,pose,buffers);
                StationRenderer.draw(v,t,pose,buffers,light);
                return;
            }
            pose.pushPose();
            id=v.model;
            scale=Chassis.scale(id);
            if(entityRenderDispatcher.shouldRenderHitBoxes())outline(v,pose,buffers);
            if(v.drive!=null)pose.translate(0,net.minecraft.util.Mth.lerp(t,v.drive.oldSink,v.drive.sink),0);
            pose.translate(0,scale*.45,0);
            pose.mulPose(Axis.YP.rotationDegrees(-e.getViewYRot(t)));
            tilt(v,t,pose);
        }
        pose.scale(scale,scale,scale);
        var mc=Minecraft.getInstance();
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(FlightBlocks.id(id)));
        if(e instanceof Vehicle v){
            for(var w:Chassis.wheels.get(id)){
                pose.pushPose();
                double x=(w.x()-8)/16,y=(w.y()-8)/16,z=(w.z()-8)/16;
                pose.translate(x,y,z);
                pose.mulPose(Axis.XP.rotation(v.wheelAngle(w,t)));
                pose.translate(-x,-y,-z);
                drawPart(w.name(),stack,pose,buffers,light);
                pose.popPose();
            }
            drawPart(id+"_fixed",stack,pose,buffers,light);
        }
        else mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,e.level(),e.getId());
        if(e instanceof Vehicle v&&(v.buk()||v.rotor())){
            drawPart(id+"_glass",stack,pose,buffers,light);
            if(v.rotor()){
                pose.pushPose();
                pose.translate(.0375,.1825,-1.248125);
                pose.mulPose(Axis.XP.rotationDegrees((e.tickCount+t)*(v.isVehicle()?43:0)));
                drawPart("tail_rotor",stack,pose,buffers,light);
                pose.popPose();
            }
            float up=net.minecraft.util.Mth.lerp(t,v.oldRaise,v.raise);
            pose.translate(0,v.rotor()?.26:.02+up*.12f,v.rotor()?0:-.0625);
            if(v.rotor()&&v.isVehicle()||v.radar()&&v.armed())pose.mulPose(Axis.YP.rotationDegrees((e.tickCount+t)*(v.rotor()?31:3)));
            if(v.buk()&&!v.radar()){
                pose.mulPose(Axis.YP.rotationDegrees(-net.minecraft.util.Mth.rotLerp(t,v.oldTurret,v.seenTurret)*up));
                pose.mulPose(Axis.XP.rotationDegrees(-net.minecraft.util.Mth.lerp(t,v.oldTilt,v.seenTilt)*up));
            }
            var part=v.rotor()?"main_rotor":v.radar()?"dish":"rack"+v.rounds();
            drawPart(part,stack,pose,buffers,light);
        }
        if(e instanceof Drone d && (d.isKvn()||id.equals("mavic_3t"))){
            for(int x:new int[]{-1,1})for(int z:new int[]{-1,1}){
                pose.pushPose();
                pose.translate(x*.334,.092,z*.334);
                pose.mulPose(Axis.YP.rotationDegrees((d.tickCount+t)*x*z*(d.onGround()?2:42)));
                pose.scale(.43f,.43f,.43f);
                drawPart("rotor",stack,pose,buffers,light);
                pose.popPose();
            }
        }
        pose.popPose();
    }
    private static void outline(Vehicle v,PoseStack pose,MultiBufferSource buffers){
        var lines=buffers.getBuffer(RenderType.lines());
        for(var box:Chassis.boxes(v)){
            var c=box.center();var h=box.extents();
            pose.pushPose();
            pose.translate(c.x-v.getX(),c.y-v.getY(),c.z-v.getZ());
            pose.mulPose(new org.joml.Quaternionf(box.rotation()));
            LevelRenderer.renderLineBox(pose,lines,-h.x,-h.y,-h.z,h.x,h.y,h.z,0,1,0,1);
            pose.popPose();
        }
    }
    /** Hull attitude on the ground, about the bottom of the tracks. */
    private static void tilt(Vehicle v,float t,PoseStack pose){
        if(v.drive==null)return;
        float s=Chassis.scale(v.model)*.45f;
        pose.translate(0,-s,0);
        pose.mulPose(Axis.XP.rotationDegrees(-net.minecraft.util.Mth.lerp(t,v.drive.oldPitch,v.drive.pitch)));
        pose.mulPose(Axis.ZP.rotationDegrees(-net.minecraft.util.Mth.lerp(t,v.drive.oldRoll,v.drive.roll)));
        pose.translate(0,s,0);
    }
    static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event){
        Chassis.wheels.forEach((id,wheels)->{
            event.register(part(id+"_fixed"));
            for(var wheel:wheels)event.register(part(wheel.name()));
        });
        for(String name:new String[]{"iskander_m_decor","iskander_k_decor","helicopter_glass","buk_radar_glass","buk_m2e_glass","buk_fire_station_glass","main_rotor","tail_rotor","rotor","dish","rack0","rack1","rack2","rack3","rack4"})
            event.register(part(name));
    }
    private static net.minecraft.client.resources.model.ModelResourceLocation part(String name){
        return net.minecraft.client.resources.model.ModelResourceLocation.standalone(FlightBlocks.id("item/"+name));
    }
    static void drawPart(String name,ItemStack item,PoseStack pose,MultiBufferSource buffers,int light){
        var mc=Minecraft.getInstance();
        pose.pushPose();pose.translate(-.5,-.5,-.5);
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(part(name)),item,light,OverlayTexture.NO_OVERLAY,
            pose,buffers.getBuffer(name.endsWith("_glass")||name.startsWith("iskander_")&&name.endsWith("_fixed")
                ? RenderType.entityTranslucent(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)
                : RenderType.solid()));
        pose.popPose();
    }
    static boolean consoleHeld,sightHeld;
    static void controls(Minecraft mc){
        if(mc.player==null||!(mc.player.getVehicle() instanceof Vehicle v))return;
        boolean z=GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_Z)==GLFW.GLFW_PRESS;
        if(z&&!consoleHeld&&v.iskander()&&mc.screen==null)mc.setScreen(LaunchScreen.open(v));
        if(z&&!consoleHeld&&v.sam()&&mc.screen==null)mc.setScreen(new AirDefenseScreen(v));
        consoleHeld=z;
        boolean x=GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_X)==GLFW.GLFW_PRESS;
        if(x&&!sightHeld&&v.sam()&&v.slots()>0&&v.armed()&&mc.screen==null)StationHud.sight=!StationHud.sight;
        sightHeld=x;
        int keys=0;
        if(mc.screen==null){
            var o=mc.options;
            keys=(o.keyUp.isDown()?1:0)|(o.keyDown.isDown()?2:0)|(o.keyLeft.isDown()?4:0)
                |(o.keyRight.isDown()?8:0)|(o.keyJump.isDown()?16:0)|(o.keySprint.isDown()?32:0)
                |(o.keyUse.isDown()?2048:0)|(o.keyAttack.isDown()?4096:0);
            int[] hotkeys={GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_B};
            for(int i=0;i<hotkeys.length;i++)
                if(GLFW.glfwGetKey(mc.getWindow().getWindow(),hotkeys[i])==GLFW.GLFW_PRESS)keys|=64<<i;
        }
        PacketDistributor.sendToServer(new Fleet.Control(v.getId(),keys,0,0));
    }
}
