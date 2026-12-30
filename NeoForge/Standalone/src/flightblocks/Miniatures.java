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
    private record Shape(List<float[]> hull,List<float[]> glazing,List<float[]> racks,float length,float centerY,float centerZ){}

    private Miniatures(Minecraft mc){
        super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());
    }
    static void clear(){models.clear();panels.clear();}
    static void register(RegisterClientExtensionsEvent event){
        var ids=new ArrayList<>(List.of(FlightBlocks.IDS));
        ids.addAll(StationRenderer.MODELS);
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
        var racks=new ArrayList<float[]>();
        float lo=Float.MAX_VALUE,hi=-lo,top=hi,bottom=lo;
        boolean table=MotionTable.exists(id);
        for(var part:JetRenderer.load(FlightBlocks.id("aircraft/"+id+".mesh")).values()){
            if(part.material()==JetRenderer.PYLON_MATERIAL){
                racks.add(part.vertices());
                continue;
            }
            if(part.name().equals("detail_drag_chute")||part.name().startsWith("antenna")||part.name().equals("radar_mirror")||part.name().equals("iff_comb")||part.name().equals("link")||part.name().startsWith("jack_")||part.name().startsWith("inner_")||part.name().startsWith("move_boarding_")||part.name().equals("carrier_rack")||part.material()>1&&part.material()!=JetRenderer.PANE_MATERIAL||part.material()==0&&JetRenderer.pylon(part.name())&&table
                    ||part.name().startsWith("move_fb_scar")||part.name().startsWith("move_fb_breakcap"))continue;
            float[] v=part.vertices();
            (part.material()==1||part.material()==JetRenderer.PANE_MATERIAL?glazing:hull).add(v);
            for(int i=0;i<v.length;i+=9){
                lo=Math.min(lo,v[i+2]); hi=Math.max(hi,v[i+2]);
                bottom=Math.min(bottom,v[i+1]); top=Math.max(top,v[i+1]);
            }
        }
        var belt=MotionTable.belt(id);
        if(belt!=null){
            float[] link=JetRenderer.load(FlightBlocks.id("aircraft/"+id+".mesh")).get("link").vertices();
            for(int side=-1;side<=1;side+=2)for(float[] at:belt.links())hull.add(StationRenderer.placed(link,side*belt.x(),at));
        }
        return new Shape(hull,glazing,racks,hi-lo,(top+bottom)/2,(lo+hi)/2);
    }
    /** The whole aircraft around the origin, its length filling size. Used by the tracking camera of the launchers. */
    static void portrait(String id,float size,PoseStack pose,MultiBufferSource buffers,int light){
        var shape=models.computeIfAbsent(id,Miniatures::load);
        float k=size/shape.length;
        pose.pushPose();
        pose.scale(k,k,k);pose.translate(0,-shape.centerY,-shape.centerZ);
        draw(shape.hull,FlightBlocks.id("textures/bedrock/vehicle/"+id+".png"),pose,buffers,light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,false);
        pose.popPose();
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
            if(!shape.racks.isEmpty())draw(shape.racks,JetRenderer.PYLON,pose,buffers,light,overlay,false);
            draw(shape.glazing,FlightBlocks.id("textures/canopy.png"),pose,buffers,light,overlay,true);
        }finally{pose.popPose();}
    }
    // A static inspection pose with the live rack masks. Keep the world entity untouched.
    static void hangar(net.minecraft.client.gui.GuiGraphics g,Avionics s,int x,int y,float yaw,float tilt,
                       float zoom,int group,int station){
        int v=s.jet.variant;
        String id=FlightBlocks.IDS[v];
        Shape shape=models.computeIfAbsent(id.replace("_ua",""),Miniatures::load);
        var pose=g.pose();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        g.flush();
        g.enableScissor(x,y,x+144,y+114);
        pose.pushPose();
        try{
            float scale=110*zoom/shape.length;
            pose.translate(x+72,y+57,140);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(tilt));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(0,-shape.centerY,-shape.centerZ);
            draw(shape.hull,FlightBlocks.id("textures/bedrock/vehicle/"+id+".png"),pose,buffers,0xf000f0,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,false);
            if(!shape.racks.isEmpty())draw(shape.racks,JetRenderer.PYLON,pose,buffers,0xf000f0,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,false);
            draw(shape.glazing,FlightBlocks.id("textures/canopy.png"),pose,buffers,0xf000f0,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,true);
            for(int i=0;i<s.slots.length;i++)for(int n=0;n<Weapon.capacity(v,i);n++){
                var at=s.slots[i].storePosition(v,i,n,0);
                if(v!=FlightBlocks.F22&&(s.racks[i]&(1<<n))!=0){
                    pose.pushPose();
                    pose.translate(at.x,at.y,at.z);
                    StoreRenderer.draw(s.slots[i],0,pose,buffers,0xf000f0);
                    pose.popPose();
                }
            }
            buffers.endBatch();
            if(group>=0&&group<s.slots.length)for(int n=0;n<Weapon.capacity(v,group);n++){
                if(station>=0&&n!=station)continue;
                var at=s.slots[group].storePosition(v,group,n,0);
                var pt=pose.last().pose().transformPosition((float)at.x,(float)at.y,(float)at.z,new org.joml.Vector3f());
                pose.pushPose();
                pose.setIdentity();
                pose.translate(0,0,260);
                int color=!Weapon.validStation(v,group,n,s.wings)?Deck.RED:(s.racks[group]&(1<<n))!=0?Deck.ACCENT:Deck.GOLD;
                g.renderOutline(Math.round(pt.x)-3,Math.round(pt.y)-3,7,7,color);
                pose.popPose();
            }
        }finally{
            pose.popPose();
            g.disableScissor();
        }
    }
    private static final Map<String,List<JetRenderer.Part>> panels=new HashMap<>();
    static void review(net.minecraft.client.gui.GuiGraphics g,HudInk ink,HudLayout ui,Avionics s){
        String id=FlightBlocks.IDS[s.reviewType],base=id.replace("_ua","");
        var shape=models.computeIfAbsent(base,Miniatures::load);
        var parts=panels.computeIfAbsent(base,k->List.copyOf(JetRenderer.load(FlightBlocks.id("aircraft/"+k+".mesh")).values()));
        int x=ui.width()-158,y=48;
        Deck.box(g,x,y,146,104,0xe5141617,Deck.SOFT);
        ink.label("HIT   "+FlightBlocks.NAMES[s.reviewType],x+73,y+5,.88f,Deck.WHITE);
        String part=switch(s.reviewPart){case 1->"L WING";case 2->"R WING";case 3->"TAIL";case 4->"ENGINE";default->"HULL";};
        ink.label(part+(s.reviewFire?"   FIRE":""),x+73,y+90,.92f,Deck.GOLD);
        g.flush();
        var pose=g.pose();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        try{
            pose.translate(x+73,y+50,145);
            float scale=91/shape.length;
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(42));
            pose.mulPose(Axis.YP.rotationDegrees(-55+(60-s.review)*.36f));
            pose.translate(0,-shape.centerY,-shape.centerZ);
            var skin=FlightBlocks.id("textures/bedrock/vehicle/"+id+".png");
            for(var partMesh:parts){
                String name=partMesh.name();
                boolean rack=partMesh.material()==JetRenderer.PYLON_MATERIAL;
                if(name.equals("detail_drag_chute")||(partMesh.material()>1&&!rack&&partMesh.material()!=JetRenderer.PANE_MATERIAL)||name.startsWith("move_boarding_")||name.startsWith("move_fb_scar")||name.startsWith("move_fb_breakcap")||name.equals("carrier_rack"))continue;
                int tail=Breakup.tailPart(name);
                boolean lost=(JetRenderer.pylon(name)&&WingDamage.missing(s.reviewWings,name.endsWith("_l")?0:1))||tail>=0&&(s.reviewTail&(1<<tail))!=0||
                    !WingDamage.visible(name,s.reviewWings,s.reviewType>=4&&s.reviewType<=6);
                if(lost&&s.review<38)continue;
                pose.pushPose();
                if(lost){
                    float dt=(60-s.review)*.25f;
                    pose.translate(s.reviewPart==1?-dt:dt,-dt*.7,dt);
                    pose.mulPose(Axis.ZP.rotationDegrees(dt*8));
                }
                boolean glass=partMesh.material()==1||partMesh.material()==JetRenderer.PANE_MATERIAL;
                draw(List.of(partMesh.vertices()),rack?JetRenderer.PYLON:glass?FlightBlocks.id("textures/canopy.png"):skin,pose,buffers,0xf000f0,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,glass);
                pose.popPose();
            }
            buffers.endBatch();
        }finally{pose.popPose();}
    }
    private static void draw(List<float[]> mesh,ResourceLocation texture,PoseStack pose,
                             MultiBufferSource buffers,int light,int overlay,boolean glass){
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        for(float[] v:mesh)for(int i=0;i<v.length;i+=9)
            out.addVertex(pose.last(),v[i],v[i+1],v[i+2])
                .setColor(glass?0xff484c4f:0xff000000|(int)v[i+8])
                .setUv(glass?33.5f/512:v[i+3],glass?16.5f/512:v[i+4])
                .setOverlay(overlay).setLight(light).setNormal(pose.last(),v[i+5],v[i+6],v[i+7]);
    }
}
