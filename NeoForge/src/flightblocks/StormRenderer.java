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
import net.minecraft.world.phys.Vec3;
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
        if (FlightMap.surrogate(e)) age = e.tickCount + partial;
        return poses.computeIfAbsent(e,key->new VisualTimeline()).sample(now+(double)partial,age);
    }

    private static Vec3 interpolatedPosition(Entity entity, float partial) {
        return new Vec3(entity.xOld, entity.yOld, entity.zOld).lerp(entity.position(), partial);
    }

    static Vec3 visualPosition(Entity entity, float partial) {
        Vec3 measured = interpolatedPosition(entity, partial);
        if (!(entity instanceof StormEntity) && !usesSkin(entity)) return measured;
        float age = presentation(entity, partial);
        if (entity instanceof AmwAnimation animation && Float.isFinite(animation.flightblocks$releaseHeight())) {
            double height = StormMotion.displayHeight(age, animation.flightblocks$releaseHeight(), measured.y);
            measured = new Vec3(measured.x, height, measured.z);
        }
        return StorePose.position(entity, partial, age, measured);
    }

    @Override public ResourceLocation getTextureLocation(StormEntity e){return SKIN;}
    @Override public void render(StormEntity e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        if(!FlightMap.replaced(e))draw(e,presentation(e,partial),partial,stack,buffers,light);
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
        if(FlightMap.replaced(e))return true;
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

        stack.pushPose();
        Vec3 delta = FlightMap.hasCameraFocus(entity)
            ? FlightMap.shift(entity, partial)
            : visualPosition(entity, partial).subtract(interpolatedPosition(entity, partial));
        stack.translate(delta.x,delta.y+entity.getBbHeight()/2,delta.z);
        var look = StorePose.facing(entity, partial, age);
        stack.mulPose(Axis.YP.rotationDegrees((float)VehicleVecUtils.getYRotFromVector(look)));
        stack.mulPose(Axis.XP.rotationDegrees(180-(float)VehicleVecUtils.getXRotFromVector(look)));
        stack.mulPose(Axis.ZP.rotationDegrees(180 + StorePose.roll(entity, age)));
        stack.mulPose(Axis.XP.rotationDegrees(IntroPose.tilt(age)));
        model.renderToBuffer(stack,buffers,RenderType.entityCutout(SKIN),BedrockModelRenderTypes.polyMeshCutout(SKIN),light,OverlayTexture.NO_OVERLAY);
        float exhaust = VisualTimeline.light(age);
        HeatHaze.addPlume(stack, 0, .015f, 2.69f,
            1.65f + 1.15f * exhaust, .32f, .84f * exhaust, entity.tickCount + partial);
        stack.popPose();
        return true;
    }
}
