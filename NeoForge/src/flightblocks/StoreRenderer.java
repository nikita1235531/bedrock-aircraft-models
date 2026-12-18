package flightblocks;
import java.util.*;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class StoreRenderer<T extends net.minecraft.world.entity.Entity> extends EntityRenderer<T> {
    private final ResourceLocation texture,geometry;
    private final float rear;
    private static final Map<ResourceLocation,BakedBedrockModel> fallback=new HashMap<>();
    static void invalidate(){fallback.clear();}
    StoreRenderer(EntityRendererProvider.Context ctx,String id){
        super(ctx);
        rear=(switch(id){case "r27"->27f;case "r77"->25.5f;case "r60"->17f;default->21.5f;})/16;
        texture=ResourceLocation.fromNamespaceAndPath("flightblocks","textures/bedrock/projectile/"+id+".png");
        geometry=ResourceLocation.fromNamespaceAndPath("flightblocks","models/bedrock/projectile/"+id+".geo.json");
    }
    static BakedBedrockModel model(ResourceLocation id){
        var loaded=com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener.INSTANCE.getModel(id);
        if(loaded!=null)return loaded;
        return localModel(id);
    }
    static BakedBedrockModel localModel(ResourceLocation id){
        if(!fallback.containsKey(id)){
            try(var source=Minecraft.getInstance().getResourceManager().openAsReader(id)){
                var json=new com.google.gson.GsonBuilder().registerTypeAdapter(CubesItem.class,new CubesItem.Deserializer()).create();
                fallback.put(id,BakedBedrockModel.bake(json.fromJson(source,BedrockModelPOJO.class),BakerOptions.defaults().withPreservedBoneRegexes(Set.of("^move_.*"))));
            }catch(Exception ex){
                fallback.put(id,null);
                System.getLogger("flightblocks").log(System.Logger.Level.ERROR,"Geometry unavailable: "+id,ex);
            }
        }
        return fallback.get(id);
    }
    @Override public ResourceLocation getTextureLocation(T e){return texture;}
    @Override public void render(T e,float yaw,float partial,PoseStack poses,MultiBufferSource buffers,int light){
        if(FlightMap.replaced(e))return;
        var baked=model(geometry);
        if(baked==null)return;
        var shift=FlightMap.shift(e,partial);
        poses.pushPose();
        poses.translate(shift.x,shift.y+e.getBbHeight()*.5,shift.z);
        poses.mulPose(Axis.YP.rotationDegrees(180-e.getViewYRot(partial)));
        poses.mulPose(Axis.XP.rotationDegrees(-e.getViewXRot(partial)));
        baked.createInstance().renderToBuffer(poses,buffers,RenderType.entityCutout(texture),BedrockModelRenderTypes.polyMeshCutout(texture),light,OverlayTexture.NO_OVERLAY);
        if (e instanceof AmwInterceptor && e.isAlive() && e.getDeltaMovement().lengthSqr()>.01)
            HeatHaze.add(poses,0,0,rear,1.8f,.21f,.85f,e.tickCount+partial);
        poses.popPose();
    }
}
