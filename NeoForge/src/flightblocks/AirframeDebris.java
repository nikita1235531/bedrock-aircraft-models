package flightblocks;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import ru.player.cruisemissiles.registry.ModParticles;

/** Independent visual fragment. No aircraft reference, entity, drops or server simulation. */
final class AirframeDebris extends Particle {
    private final BakedModelInstance mesh;
    private static final ResourceLocation PAINT=ResourceLocation.fromNamespaceAndPath(
            "cruisemissiles","textures/particle/explosion_debris.png");
    private final int bone;
    private final Vec3 center;
    private final Quaternionf attitude;
    private final float spin;
    private float phase,previous;

    AirframeDebris(ClientLevel level, BakedBedrockModel model,
                   String name, Vec3 center, Vec3 pos, Vec3 velocity, Quaternionf rotation,float spin){
        super(level,pos.x,pos.y,pos.z);
        this.center=center;
        this.attitude=rotation;
        this.spin=spin;
        mesh=model.createInstance();
        bone=mesh.getIndex(name);
        xd=velocity.x;yd=velocity.y;zd=velocity.z;
        lifetime=110;
        friction=.976f;
        gravity=.92f;
        setSize(1.3f,.28f);
    }

    @Override public void tick(){
        previous=phase;
        super.tick();
        if(onGround || removed)return;
        phase+=spin;
        if(age<32 && age%2==0)level.addParticle(ParticleTypes.FLAME,x,y,z,0,.03,0);
        if(age<52 && age%3==0)level.addParticle(ModParticles.EXPLOSION_SMOKE.get(),x,y,z,0,.05,0);
    }

    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.CUSTOM;}

    @Override public void render(VertexConsumer unused, Camera camera,float partial){
        if(bone<0)return;
        var stack=new PoseStack();
        var eye=camera.getPosition();
        stack.translate(Mth.lerp(partial,xo,x)-eye.x,Mth.lerp(partial,yo,y)-eye.y,Mth.lerp(partial,zo,z)-eye.z);
        stack.mulPose(attitude);
        float angle=Mth.lerp(partial,previous,phase);
        stack.mulPose(new Quaternionf().rotateZ(angle).rotateX(angle*.57f));
        float scale=Math.clamp((lifetime-age-partial)/10f,0f,1f);
        stack.scale(scale,scale,scale);
        stack.translate(-center.x,-center.y,-center.z);
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var quads=RenderType.entityCutoutNoCull(PAINT);
        var triangles=BedrockModelRenderTypes.polyMeshCutout(PAINT);
        MultiBufferSource brown=type->new DebrisUV(buffers.getBuffer(type));
        float heat=Math.max(0,1-(age+partial)/25f);
        mesh.renderSingleBone(stack,bone,brown,quads,triangles,getLightColor(partial),
                OverlayTexture.NO_OVERLAY,1f,.88f-.28f*heat,.72f-.4f*heat,1,true);
        buffers.endBatch(quads);
        buffers.endBatch(triangles);
    }
}
