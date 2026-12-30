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
    @Override protected int getSkyLightLevel(Missile entity,net.minecraft.core.BlockPos pos){return OpenSky.light(entity.level(),pos);}
    private static final Map<Weapon,Collection<JetRenderer.Part>> MODELS=new EnumMap<>(Weapon.class);
    StoreRenderer(EntityRendererProvider.Context ctx){
        super(ctx);
        MODELS.clear();WRECKS.clear();
    }
    private static ResourceLocation texture(Weapon w){
        return FlightBlocks.id("textures/bedrock/projectile/"+w.id+".png");
    }
    public ResourceLocation getTextureLocation(Missile m){return texture(m.weapon);}
    public void render(Missile m,float yaw,float t,PoseStack stack,MultiBufferSource buffers,int light){
        if(Tactical.replaced(m.getId()))return;
        stack.pushPose();
        stack.mulPose(Jet.attitude(Mth.rotLerp(t,m.yRotO,m.getYRot()),Mth.lerp(t,m.xRotO,m.getXRot()),0));
        stack.mulPose(Axis.XP.rotationDegrees(-MissileVisual.lean(m.weapon,m.lit()<0?Math.min(0,age(m,t)-MissileVisual.ignition(m.weapon)):m.lit()+t)));
        // Around the axis of the body, not around the foot of the entity.
        double axis=MissileVisual.height(m.weapon);
        stack.translate(0,axis,0);
        stack.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(t,m.oldBank,m.bank)));
        stack.translate(0,-axis,0);
        int lit=m.lit();
        flight(m.weapon,age(m,t),lit<0?-1:lit+t,m.burn(),stack,buffers,light);
        stack.popPose();
    }
    static float age(net.minecraft.world.entity.Entity m,float t){
        return (m instanceof Missile round?round.age():m.tickCount)+t;
    }
    // Only world missiles and their remote camera proxies carry a burning motor.
    static void flight(Weapon w,float age,float lit,int burn,PoseStack stack,MultiBufferSource buffers,int light){
        stack.pushPose();
        stack.translate(0,MissileVisual.release(w,age),0);
        draw(w,age,stack,buffers,light);
        MotorPlume.draw(w,lit,burn,stack,buffers);
        stack.popPose();
    }
    /** A see-through missile where the one in hand would hang. */
    static void ghost(Weapon w,float alpha,PoseStack stack,MultiBufferSource buffers){
        var model=MODELS.computeIfAbsent(w,key->JetRenderer.load(FlightBlocks.id("aircraft/"+key.id+".mesh")).values());
        var out=buffers.getBuffer(RenderType.entityTranslucent(texture(w)));
        int color=(int)(alpha*255)<<24|0xb8ffc8;
        for(var part:model){
            if(part.name().equals("carrier_rack"))continue;
            float[] v=part.vertices();
            for(int i=0;i<v.length;i+=9)
                out.addVertex(stack.last(),v[i],v[i+1],v[i+2]).setColor(color).setUv(v[i+3],v[i+4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
        }
    }
    private static final Map<Weapon,MissileWreck> WRECKS=new EnumMap<>(Weapon.class);
    /** The round cut into the pieces it breaks into. */
    static MissileWreck wreck(Weapon w){
        return WRECKS.computeIfAbsent(w,key->{
            var parts=MODELS.computeIfAbsent(w,k->JetRenderer.load(FlightBlocks.id("aircraft/"+k.id+".mesh")).values());
            return new MissileWreck(parts.stream().map(JetRenderer.Part::name).toArray(String[]::new),
                parts.stream().map(p->new float[]{p.x(),p.y(),p.z()}).toArray(float[][]::new),
                parts.stream().map(JetRenderer.Part::vertices).toArray(float[][]::new),MissileVisual.height(w),MissileVisual.swing(w,900));
        });
    }
    static void draw(Weapon w,float age,PoseStack stack,MultiBufferSource buffers,int light){
        draw(w,age,stack,buffers,light,false);
    }
    static void draw(Weapon w,float age,PoseStack stack,MultiBufferSource buffers,int light,boolean rackOnly){draw(w,age,stack,buffers,light,rackOnly,-1);}
    static void draw(Weapon w,float age,PoseStack stack,MultiBufferSource buffers,int light,boolean rackOnly,int piece){
        var model=MODELS.computeIfAbsent(w,key->JetRenderer.load(FlightBlocks.id("aircraft/"+key.id+".mesh")).values());
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture(w)));
        stack.pushPose();
        if(w==Weapon.KAB500 && !rackOnly && age>0){
            float sway=KabMotion.sway(age);
            stack.mulPose(Axis.YP.rotationDegrees(1.7f*sway));
            stack.mulPose(Axis.ZP.rotationDegrees(3.2f*sway));
        }
        if(w.foldingCruise())stack.mulPose(Axis.XP.rotationDegrees(IntroPose.tilt(age)));
        int index=-1;
        for(var part:model){
            index++;
            if(rackOnly!=part.name().equals("carrier_rack"))continue;
            stack.pushPose();
            String name=part.name();
            stack.translate(part.x(),part.y(),part.z());
            if(name.startsWith("move_panel_")){
                int side=name.endsWith("-1")?-1:1;
                stack.mulPose(Axis.YP.rotation(-side*MissileVisual.swing(w,age)));
            }else if(name.startsWith("move_tail_")){
                float scale=StormMotion.tailScale(age);
                stack.scale(scale,scale,1);
            }
            stack.translate(-part.x(),-part.y(),-part.z());
            float[] v=piece<0?part.vertices():wreck(w).vertices[index][piece];
            for(int i=0;i<v.length;i+=9)
                out.addVertex(stack.last(),v[i],v[i+1],v[i+2]).setColor(0xff000000|(int)v[i+8]).setUv(v[i+3],v[i+4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(stack.last(),v[i+5],v[i+6],v[i+7]);
            stack.popPose();
        }
        stack.popPose();
    }
}
