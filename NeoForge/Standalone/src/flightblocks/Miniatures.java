package flightblocks;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.client.extensions.common.*;

/** Inventory, hand and dropped items share the actual vehicle and store meshes. */
final class Miniatures extends BlockEntityWithoutLevelRenderer {
    private static final Map<String,Weapon> stores=new HashMap<>();
    private static final Map<String,Shape> models=new HashMap<>();
    private record Shape(List<float[]> hull,List<float[]> glazing,float length,float centerY,float centerZ){}

    private Miniatures(Minecraft mc){
        super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());
    }
    static void clear(){models.clear();}
    static void register(RegisterClientExtensionsEvent event){
        var ids=new ArrayList<>(List.of(FlightBlocks.IDS));
        for(var w:Weapon.values()){
            stores.put(w.id,w);
            ids.add(w.id);
        }
        event.registerItem(new IClientItemExtensions(){
            private Miniatures renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new Miniatures(Minecraft.getInstance());
                return renderer;
            }
        },ids.stream().map(FlightBlocks::id).map(BuiltInRegistries.ITEM::get).toArray(Item[]::new));
    }
    private static Shape load(String id){
        var hull=new ArrayList<float[]>();
        var glazing=new ArrayList<float[]>();
        float lo=Float.MAX_VALUE,hi=-lo,top=hi,bottom=lo;
        for(var part:JetRenderer.load(FlightBlocks.id("aircraft/"+id+".mesh")).values()){
            if(part.name().startsWith("move_boarding_")||part.name().equals("carrier_rack")||part.material()>1
                    ||part.name().startsWith("move_fb_scar")||part.name().startsWith("move_fb_breakcap"))continue;
            float[] v=part.vertices();
            (part.material()==1?glazing:hull).add(v);
            for(int i=0;i<v.length;i+=9){
                lo=Math.min(lo,v[i+2]); hi=Math.max(hi,v[i+2]);
                bottom=Math.min(bottom,v[i+1]); top=Math.max(top,v[i+1]);
            }
        }
        return new Shape(hull,glazing,hi-lo,(top+bottom)/2,(lo+hi)/2);
    }
    @Override public void renderByItem(ItemStack item,ItemDisplayContext context,PoseStack pose,
                                     MultiBufferSource buffers,int light,int overlay){
        String id=BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        Weapon weapon=stores.get(id);
        Shape shape=models.computeIfAbsent(id.replace("_ua",""),Miniatures::load);
        pose.pushPose();
        try{
            pose.translate(.5,.5,.5);
            boolean gui=context==ItemDisplayContext.GUI;
            if(gui){
                if(weapon==null){
                    // Offset the swept wings relative to the bounding box of the fuselage.
                    pose.translate(.065,.075,0);
                    pose.mulPose(Axis.XP.rotationDegrees(53));
                    pose.mulPose(Axis.YP.rotationDegrees(-43));
                }else{
                    pose.mulPose(Axis.ZP.rotationDegrees(41));
                    pose.mulPose(Axis.YP.rotationDegrees(-83));
                }
            }
            float scale=(gui?(weapon==null?1.08f:1.0f):1f)/shape.length;
            float width=gui&&weapon!=null?1.55f:1;
            pose.scale(scale*width,scale*width,scale);
            if(weapon!=null){
                StoreRenderer.draw(weapon,0,pose,buffers,light);
                return;
            }
            pose.translate(0,-shape.centerY,-shape.centerZ);
            draw(shape.hull,FlightBlocks.id("textures/bedrock/vehicle/"+id+".png"),pose,buffers,light,overlay,false);
            draw(shape.glazing,FlightBlocks.id("textures/canopy.png"),pose,buffers,light,overlay,true);
        }finally{pose.popPose();}
    }
    private static void draw(List<float[]> mesh,ResourceLocation texture,PoseStack pose,
                             MultiBufferSource buffers,int light,int overlay,boolean glass){
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        for(float[] v:mesh)for(int i=0;i<v.length;i+=9)
            out.addVertex(pose.last(),v[i],v[i+1],v[i+2])
                .setColor(glass?0xff425463:0xff000000|(int)v[i+8])
                .setUv(glass?33.5f/512:v[i+3],glass?16.5f/512:v[i+4])
                .setOverlay(overlay).setLight(light).setNormal(pose.last(),v[i+5],v[i+6],v[i+7]);
    }
}
