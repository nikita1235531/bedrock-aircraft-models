package flightblocks;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class StoreRenderer extends EntityRenderer<Missile> {
    private static final Map<net.minecraft.world.entity.Entity,Weapon> skins=new WeakHashMap<>();
    private static final Map<Weapon,Collection<JetRenderer.Part>> MODELS=new EnumMap<>(Weapon.class);
    private static final Map<net.minecraft.world.entity.Entity,VisualTimeline> clocks=new WeakHashMap<>();
    private static final Map<net.minecraft.world.entity.Entity,Integer> proxyFrames=new WeakHashMap<>();

    // AMW sets the dummy's tickCount to the player's age. Preserve the actual wing pose.
    public static void proxyFrame(net.minecraft.world.entity.Entity dummy,net.minecraft.world.entity.Entity source){
        skins.put(dummy,Missile.store(source));
        if(source instanceof AmwAnimation a && a.flightblocks$frame()>=0)
            proxyFrames.put(dummy,a.flightblocks$frame());
        else proxyFrames.remove(dummy);
    }
    StoreRenderer(EntityRendererProvider.Context ctx){
        super(ctx);
        MODELS.clear();
        clocks.clear();
        proxyFrames.clear();
    }
    private static ResourceLocation texture(Weapon w){
        return FlightBlocks.id("textures/bedrock/projectile/"+w.id+".png");
    }
    public ResourceLocation getTextureLocation(Missile m){return texture(m.weapon);}
    public void render(Missile m,float yaw,float t,PoseStack stack,MultiBufferSource buffers,int light){
        if(Tactical.replaced(m.getId()))return;
        stack.pushPose();
        stack.mulPose(Jet.attitude(Mth.rotLerp(t,m.yRotO,m.getYRot()),Mth.lerp(t,m.xRotO,m.getXRot()),0));
        draw(m.weapon,age(m,t),stack,buffers,light);
        stack.popPose();
    }
    public static boolean usesSkin(net.minecraft.world.entity.Entity e){
        // AMW may recreate the client entity before its animation metadata arrives.
        // Match the native type on the very first frame, as 0.5.30 did.
        return Missile.storm(e);
    }
    static float age(net.minecraft.world.entity.Entity m,float t){
        if(!Missile.storm(m))return m.tickCount+t;
        int frame=proxyFrames.getOrDefault(m,m instanceof AmwAnimation a?a.flightblocks$frame():-1);
        if(frame<0)return m.tickCount<=2?0:StormMotion.END_FRAME;
        return clocks.computeIfAbsent(m,key->new VisualTimeline()).sample(m.level().getGameTime()+(double)t,frame+t);
    }
    public static void drawNative(net.minecraft.world.entity.Entity e,float t,PoseStack stack,MultiBufferSource buffers,int light){
        stack.mulPose(Jet.attitude(Mth.rotLerp(t,e.yRotO,e.getYRot()),Mth.lerp(t,e.xRotO,e.getXRot()),0));
        draw(skins.getOrDefault(e,Missile.store(e)),age(e,t),stack,buffers,light);
    }
    private static java.lang.ref.WeakReference<ru.player.cruisemissiles.entity.MissileEntity> display=new java.lang.ref.WeakReference<>(null);

    // Reuse the embedded AMW renderer, without spawning a live missile in the world.
    private static void drawKh59(PoseStack pose,MultiBufferSource buffers,int light){
        var client=net.minecraft.client.Minecraft.getInstance();
        if(client.level==null)return;
        var model=display.get();
        if(model==null||model.level()!=client.level){
            var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(Missile.KH59M).orElseThrow();
            if(!(type.create(client.level) instanceof ru.player.cruisemissiles.entity.MissileEntity entity))return;
            model=entity;
            display=new java.lang.ref.WeakReference<>(model);
        }
        pose.pushPose();
        try{
            pose.translate(0,-.55,0);
            client.getEntityRenderDispatcher().getRenderer(model).render(model,180,0,pose,buffers,light);
        }finally{pose.popPose();}
    }
    static void draw(Weapon w,float age,PoseStack stack,MultiBufferSource buffers,int light){
        draw(w,age,stack,buffers,light,false);
    }
    static void draw(Weapon w,float age,PoseStack stack,MultiBufferSource buffers,int light,boolean rackOnly){
        if(w==Weapon.KH59M){drawKh59(stack,buffers,light);return;}
        var model=MODELS.computeIfAbsent(w,key->JetRenderer.load(FlightBlocks.id("aircraft/"+key.id+".mesh")).values());
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture(w)));
        stack.pushPose();
        if(w==Weapon.KAB500 && !rackOnly && age>0){
            float sway=KabMotion.sway(age);
            stack.mulPose(Axis.YP.rotationDegrees(1.7f*sway));
            stack.mulPose(Axis.ZP.rotationDegrees(3.2f*sway));
        }
        if(w==Weapon.STORM||w==Weapon.SCALP)stack.mulPose(Axis.XP.rotationDegrees(IntroPose.tilt(age)));
        for(var part:model){
            if(rackOnly!=part.name().equals("carrier_rack"))continue;
            stack.pushPose();
            String name=part.name();
            stack.translate(part.x(),part.y(),part.z());
            if(name.startsWith("move_panel_")){
                int side=name.endsWith("-1")?-1:1;
                stack.mulPose(Axis.YP.rotation(-side*StormMotion.swing(age)));
            }else if(name.startsWith("move_tail_")){
                float scale=StormMotion.tailScale(age);
                stack.scale(scale,scale,1);
            }
            stack.translate(-part.x(),-part.y(),-part.z());
            float[] v=part.vertices();
            for(int i=0;i<v.length;i+=9)
                out.addVertex(stack.last(),v[i],v[i+1],v[i+2]).setColor(0xff000000|(int)v[i+8]).setUv(v[i+3],v[i+4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
            stack.popPose();
        }
        stack.popPose();
    }
}
