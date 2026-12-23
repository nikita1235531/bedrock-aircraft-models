package fbc;

import java.util.*;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid="fb_campaign",value=Dist.CLIENT)
public final class AssemblyView {
    private static String cached="";
    private static boolean legacyRaptor;
    private static List<AircraftMesh.Part> parts=List.of();
    private static ResourceLocation path(String s){return ResourceLocation.fromNamespaceAndPath("flightblocks",s);}
    private static void load(String name){
        var res=Minecraft.getInstance().getResourceManager();
        try{
            legacyRaptor=name.equals("f22") && res.getResource(path("aircraft/f22.gear.json")).isEmpty();
            var mesh=AircraftMesh.read(res.open(path("aircraft/"+name.replace("_ua","")+".mesh")),false);
            mesh.addAll(AircraftMesh.read(res.open(path("aircraft/cab_"+name+".mesh")),true));
            parts=mesh;
        }catch(IOException ex){
            parts=List.of();
            System.getLogger("fb_campaign").log(System.Logger.Level.WARNING,"Assembly mesh "+name,ex);
        }
        cached=name;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD)return;
        var eye=e.getCamera().getPosition();
        var p=Region.belt(eye.x<0?0:1,2).east(23).below();
        if(p.distToCenterSqr(eye)>96*96||!mc.level.getChunkSource().hasChunk(p.getX()>>4,p.getZ()>>4))return;
        var state=mc.level.getBlockState(p);
        if(!state.is(Stand.TYPE.get()))return;
        int code=state.getValue(Stand.PHASE)-1;
        if(code<0)return;
        String id=Campaign.AIR[code/5];
        if(!id.equals(cached))load(id);
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        int light=LevelRenderer.getLightColor(mc.level,p.above(2));
        pose.pushPose();
        try{
            pose.translate(p.getX()+.5-eye.x,p.getY()+1.03-eye.y,p.getZ()+.5-eye.z);
            for(int m:new int[]{0,3,5,6,7,1}){
                String file=switch(m){
                    case 1->legacyRaptor?"bedrock/vehicle/f22":"canopy";
                    case 3->"metal";
                    case 5->"avionics";
                    case 6->"cockpit/trim";
                    case 7->"cockpit/"+id;
                    default->"bedrock/vehicle/"+id;
                };
                var tex=path("textures/"+file+".png");
                var type=m==1?RenderType.entityTranslucent(tex):RenderType.entityCutoutNoCull(tex);
                var out=buffers.getBuffer(type);
                for(var part:parts){
                    if(part.phase()>code%5+1||part.material()!=m)continue;
                    float[] v=part.data();
                    for(int i=0;i<v.length;i+=9)
                        out.addVertex(pose.last(),v[i],v[i+1],v[i+2]).setColor(m==1?0xebffffff:0xff000000|(int)v[i+8])
                            .setUv(v[i+3],v[i+4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                            .setNormal(pose.last(),v[i+5],v[i+6],v[i+7]);
                }
                buffers.endBatch(type);
            }
        }finally{pose.popPose();}
    }
}
