package flightblocks;

import com.atsuishio.superbwarfare.client.renderer.projectile.BasicProjectileRenderer;
import com.atsuishio.superbwarfare.entity.projectile.Ru3m14MissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.joml.Quaternionf;

final class StormRenderer extends BasicProjectileRenderer<Ru3m14MissileEntity> {
    StormRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(Ru3m14MissileEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        stack.pushPose();
        // Mounted previews are one-tick dummy entities. Only animate the free visual model.
        if (entity.tickCount > 1) {
            double phase = (entity.tickCount+partial)*.14;
            var axis = entity.getLookAngle();
            stack.translate(0,.045*Math.sin(phase),0);
            stack.mulPose(new Quaternionf().rotationAxis((float)(.085*Math.sin(phase*.65)),
                (float)axis.x,(float)axis.y,(float)axis.z));
        }
        super.render(entity,yaw,partial,stack,buffers,light);
        stack.popPose();
    }
}
