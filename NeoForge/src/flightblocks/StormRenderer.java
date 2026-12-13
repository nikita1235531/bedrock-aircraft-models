package flightblocks;

import com.atsuishio.superbwarfare.client.renderer.projectile.BasicProjectileRenderer;
import com.atsuishio.superbwarfare.entity.projectile.Ru3m14MissileEntity;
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

public final class StormRenderer extends BasicProjectileRenderer<Ru3m14MissileEntity> {
    private static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath("flightblocks","textures/bedrock/projectile/storm_shadow.png");
    StormRenderer(EntityRendererProvider.Context context) { super(context); }

    private static final java.util.WeakHashMap<Entity,StormMotion> clocks=new java.util.WeakHashMap<>();
    private static float age(Entity entity,long initial,float partial){
        long now=entity.level().getGameTime();
        return clocks.computeIfAbsent(entity,key->new StormMotion(now,initial)).age(now,partial);
    }

    @Override public void render(Ru3m14MissileEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        if (!draw(entity,entity,age(entity,entity.getSyncedTick(),partial),stack,buffers,light))
            super.render(entity,yaw,partial,stack,buffers,light);
    }

    private static final java.util.WeakHashMap<Entity,java.lang.ref.WeakReference<Ru3m14MissileEntity>> visuals=new java.util.WeakHashMap<>();
    public static boolean drawNative(Entity e,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        String marker=StormEntity.marker(e);
        if(marker==null)return false;
        long start;
        try {start=Long.parseLong(marker.substring(marker.lastIndexOf('/')+1));}
        catch(NumberFormatException ex){return false;}
        var ref=visuals.get(e);
        var visual=ref==null?null:ref.get();
        if(visual==null){
            visual=FlightBlocks.STORM.get().create(e.level());
            if(visual==null)return false;
            visuals.put(e,new java.lang.ref.WeakReference<>(visual));
        }
        return draw(e,visual,age(e,e.level().getGameTime()-start,partial),stack,buffers,light);
    }

    public static boolean draw(Entity entity, Ru3m14MissileEntity visual,float age,PoseStack stack,
                               MultiBufferSource buffers,int light) {
        var model=visual.getModelInstance();
        if(model==null)return false;
        for(int side=-1;side<=1;side+=2){
            var panel=model.getBone("move_panel_"+side);
            if(panel!=null)panel.rotation.rotationY(-side*StormMotion.swing(age));
        }
        var look=entity.getLookAngle();
        stack.pushPose();
        stack.translate(0,entity.getBbHeight()/2,0);
        stack.mulPose(Axis.YP.rotationDegrees((float)VehicleVecUtils.getYRotFromVector(look)));
        stack.mulPose(Axis.XP.rotationDegrees(180-(float)VehicleVecUtils.getXRotFromVector(look)));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        model.renderToBuffer(stack,buffers,RenderType.entityCutout(SKIN),BedrockModelRenderTypes.polyMeshCutout(SKIN),light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
        return true;
    }
}
