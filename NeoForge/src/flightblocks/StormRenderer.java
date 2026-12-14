package flightblocks;

import java.util.function.Function;

import net.minecraft.client.renderer.entity.EntityRenderer;

import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.ResourceLocation;

public final class StormRenderer extends EntityRenderer<StormEntity> {
    static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath("flightblocks","textures/bedrock/projectile/storm_shadow.png");
    StormRenderer(EntityRendererProvider.Context context) { super(context); }

    // The map and world sample the same pose, even if a camera switches mid-shot.
    static float presentation(Entity e,float partial){
        long now=e.level().getGameTime();
        String marker=StormEntity.marker(e);
        int frame=e instanceof StormEntity storm ? storm.frame()
            : e instanceof AmwAnimation anim ? anim.flightblocks$frame() : -1;
        long start=SceneTime.start(marker,now,now-e.tickCount);
        float elapsed=(now-start)+partial;
        float age=frame<0 ? elapsed :
            frame<StormMotion.END_FRAME ? frame+partial :
            Math.max(StormMotion.END_FRAME,elapsed);
        return poses.computeIfAbsent(e,key->new VisualTimeline()).sample(now+(double)partial,age);
    }

    @Override public ResourceLocation getTextureLocation(StormEntity e){return SKIN;}
    @Override public void render(StormEntity e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        draw(e,presentation(e,partial),partial,stack,buffers,light);
    }
    static final ResourceLocation MODEL=ResourceLocation.fromNamespaceAndPath("flightblocks","models/bedrock/projectile/storm_shadow.geo.json");
    // Entity type is available in the spawn packet. The name and animation
    // metadata can arrive later. The override is cosmetic and type-specific.
    private static final ResourceLocation AMW_SKIN=ResourceLocation.fromNamespaceAndPath("cruisemissiles","missile_storm_shadow");
    public static boolean usesSkin(Entity e){
        return AMW_SKIN.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }
    public static boolean drawNative(Entity e,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        if (!usesSkin(e)) return false;
        return draw(e,presentation(e,partial),partial,stack,buffers,light);
    }
    private static final java.util.WeakHashMap<Entity,VisualTimeline> poses=new java.util.WeakHashMap<>();
    static void poseModel(Function<String, BoneState> bone, float age) {
        for (int side : new int[]{-1, 1}) {
            var panel = bone.apply("move_panel_" + side);
            if (panel != null) panel.rotation.rotationY(-side * StormMotion.swing(age));
        }
        float scale = StormMotion.tailScale(age);
        for (String name : new String[]{"move_tail_upper", "move_tail_lower"}) {
            var tail = bone.apply(name);
            if (tail != null) {
                tail.xScale = scale;
                tail.yScale = scale;
            }
        }
    }

    private static boolean draw(Entity entity,float age,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        var baked=StoreRenderer.localModel(MODEL);
        if(baked==null)return false;
        var model=baked.createInstance();
        poseModel(model::getBone, age);
        var look=entity.getViewVector(partial);
        stack.pushPose();
        var delta=FlightMap.shift(entity,partial);
        stack.translate(delta.x,delta.y+entity.getBbHeight()/2,delta.z);
        stack.mulPose(Axis.YP.rotationDegrees((float)VehicleVecUtils.getYRotFromVector(look)));
        stack.mulPose(Axis.XP.rotationDegrees(180-(float)VehicleVecUtils.getXRotFromVector(look)));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        stack.mulPose(Axis.XP.rotationDegrees(IntroPose.tilt(age)));
        model.renderToBuffer(stack,buffers,RenderType.entityCutout(SKIN),BedrockModelRenderTypes.polyMeshCutout(SKIN),light,OverlayTexture.NO_OVERLAY);
        float intensity=VisualTimeline.light(age);
        if (intensity>0f) {
            drawGlow(stack,buffers,intensity,age);
            HeatHaze.add(stack,0,.015f,2.69f,1.25f,.235f,intensity*.36f,age);
        }
        stack.popPose();
        return true;
    }

    private static void drawGlow(PoseStack stack,MultiBufferSource buffers,float strength,float frame){
        var out=buffers.getBuffer(RenderType.entityTranslucent(SKIN));
        var pose=stack.last();
        for(int layer=0;layer<5;layer++){
            float t=layer*.25f;
            float r=(.157f-.113f*t)*strength;
            float length=(.36f-.23f*t)*strength*(1+.025f*(float)Math.sin(frame*.38));
            for(int i=0;i<16;i++){
                for(int corner=0;corner<4;corner++){
                    boolean tip=corner>=2;
                    double angle=(i+(corner==1||corner==2?1:0))*Math.PI/8;
                    float radius=tip?.16f*r:r;
                    out.addVertex(pose,radius*(float)Math.cos(angle),.015f+radius*(float)Math.sin(angle),
                                2.642f+(tip?length:0f))
                        .setColor(255,(int)(163+82*t),(int)(88+124*t),tip?0:(int)((14+119*t*t)*strength))
                        .setUv(210.5f/256,55.5f/256).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xf000f0).setNormal(pose,0f,1f,0f);
                }
            }
        }
    }
}
