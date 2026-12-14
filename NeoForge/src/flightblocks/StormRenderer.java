package flightblocks;

import net.minecraft.client.renderer.entity.EntityRenderer;

import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.ResourceLocation;

public final class StormRenderer extends EntityRenderer<StormEntity> {
    private static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath("flightblocks","textures/bedrock/projectile/storm_shadow.png");
    StormRenderer(EntityRendererProvider.Context context) { super(context); }

    private static final java.util.WeakHashMap<Entity,StormMotion> clocks=new java.util.WeakHashMap<>();
    private static float age(Entity entity,long initial,float partial){
        long now=entity.level().getGameTime();
        return clocks.computeIfAbsent(entity,key->new StormMotion(now,initial)).age(now,partial);
    }

    @Override public ResourceLocation getTextureLocation(StormEntity e){return SKIN;}
    @Override public void render(StormEntity e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        float age = e.frame() < StormMotion.END_FRAME ? e.frame() + partial
            : StormMotion.END_FRAME + age(e, e.getSyncedTick(), partial);
        draw(e, age, partial, stack, buffers, light);
    }
    private static final ResourceLocation MODEL=ResourceLocation.fromNamespaceAndPath("flightblocks","models/bedrock/projectile/storm_shadow.geo.json");
    public static boolean drawNative(Entity e,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        if (e instanceof AmwAnimation animation) {
            int frame = animation.flightblocks$frame();
            if (frame < 0 && StormEntity.marker(e) == null) return false;
            float age = frame <= StormMotion.END_FRAME
                ? Math.clamp(frame + partial, 0f, (float)StormMotion.END_FRAME)
                : StormMotion.END_FRAME + age(e, 0, partial);
            return draw(e, age, partial, stack, buffers, light);
        }
        String marker=StormEntity.marker(e);
        if(marker==null)return false;
        long start;
        try {start=Long.parseLong(marker.substring(marker.lastIndexOf('/')+1));}
        catch(NumberFormatException ex){return false;}
        return draw(e,age(e,e.level().getGameTime()-start,partial),partial,stack,buffers,light);
    }
    private static boolean draw(Entity entity,float age,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        var baked=StoreRenderer.model(MODEL);
        if(baked==null)return false;
        var model=baked.createInstance();
        for(int side=-1;side<=1;side+=2){
            var panel=model.getBone("move_panel_"+side);
            if(panel!=null)panel.rotation.rotationY(-side*StormMotion.swing(age));
        }
        var look=entity.getViewVector(partial);
        stack.pushPose();
        var delta=FlightMap.shift(entity,partial);
        stack.translate(delta.x,delta.y+entity.getBbHeight()/2,delta.z);
        stack.mulPose(Axis.YP.rotationDegrees((float)VehicleVecUtils.getYRotFromVector(look)));
        stack.mulPose(Axis.XP.rotationDegrees(180-(float)VehicleVecUtils.getXRotFromVector(look)));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        model.renderToBuffer(stack,buffers,RenderType.entityCutout(SKIN),BedrockModelRenderTypes.polyMeshCutout(SKIN),light,OverlayTexture.NO_OVERLAY);
        float lightAge = age - StormMotion.END_FRAME;
        float pulse = StormMotion.pulse(lightAge);
        if (pulse > 0) drawPulse(stack, buffers, lightAge / 12f, pulse);
        float intensity=StormMotion.glow(lightAge);
        if (intensity>0f) {
            drawGlow(stack,buffers,intensity,age);
            HeatHaze.add(stack,0,.015f,2.69f,2.1f,.26f,intensity,age);
        }
        stack.popPose();
        return true;
    }

    // A luminous expanding circle with a trailing translucent rim, in model space.
    private static void drawPulse(PoseStack stack, MultiBufferSource buffers, float t, float strength) {
        var out = buffers.getBuffer(RenderType.entityTranslucent(SKIN));
        var pose = stack.last();
        float radius = .14f + .62f * t;
        float z = 2.67f + .9f * t;
        for (int i = 0; i < 24; i++) {
            for (int corner = 0; corner < 4; corner++) {
                double angle = (i + (corner == 1 || corner == 2 ? 1 : 0)) * Math.PI / 12;
                boolean rim = corner >= 2;
                float r = rim ? radius + .11f : radius;
                out.addVertex(pose, r * (float)Math.cos(angle), r * (float)Math.sin(angle), rim ? z + .24f : z)
                    .setColor(255, rim ? 142 : 238, rim ? 68 : 190, rim ? 0 : (int)(225 * strength))
                    .setUv(210.5f/256, 55.5f/256).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xf000f0).setNormal(pose, 0f, 1f, 0f);
            }
        }
    }

    private static void drawGlow(PoseStack stack,MultiBufferSource buffers,float strength,float frame){
        var out=buffers.getBuffer(RenderType.entityTranslucent(SKIN));
        var pose=stack.last();
        for(int layer=0;layer<2;layer++){
            float r=(layer==0?.106f:.061f)*strength;
            float length=(layer==0?.66f:.32f)*strength*(1+.045f*(float)Math.sin(frame*1.6));
            for(int i=0;i<8;i++){
                for(int corner=0;corner<4;corner++){
                    boolean tip=corner>=2;
                    double angle=(i+(corner==1||corner==2?1:0))*Math.PI/4;
                    float radius=tip?.16f*r:r;
                    out.addVertex(pose,radius*(float)Math.cos(angle),.015f+radius*(float)Math.sin(angle),
                                2.64f+(tip?length:0f))
                        .setColor(255,layer==0?130:240,layer==0?50:165,tip?0:(int)((layer==0?170:255)*strength))
                        .setUv(210.5f/256,55.5f/256).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xf000f0).setNormal(pose,0f,1f,0f);
                }
            }
        }
    }
}
