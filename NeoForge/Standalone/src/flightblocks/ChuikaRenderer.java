package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.client.extensions.common.*;

final class ChuikaRenderer extends BlockEntityWithoutLevelRenderer {
    private static ModelResourceLocation model(String view){
        return ModelResourceLocation.standalone(FlightBlocks.id("item/chuika_"+view));
    }
    private static final ModelResourceLocation HAND=model("hand"), THIRD=model("third"),
        ICON=model("inventory"), FLOOR=model("ground");
    private static final ResourceLocation PIXEL=FlightBlocks.id("textures/item/monitor_pixel.png");
    private ChuikaRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}
    static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event){
        for(var id:new ModelResourceLocation[]{HAND,THIRD,ICON,FLOOR})event.register(id);
    }
    static void register(RegisterClientExtensionsEvent event){
        event.registerItem(new IClientItemExtensions(){
            private ChuikaRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new ChuikaRenderer(Minecraft.getInstance());
                return renderer;
            }
            @Override public boolean applyForgeHandTransform(PoseStack pose,LocalPlayer p,HumanoidArm arm,ItemStack stack,
                                                            float partial,float equip,float swing){
                int sign=arm==HumanoidArm.LEFT?-1:1;
                float raise=net.minecraft.util.Mth.lerp(partial,ChuikaFeed.previousRaise,ChuikaFeed.raise);
                raise=raise*raise*(3-2*raise);
                pose.translate(sign*(.38-.25*raise),-.18-.64*equip+.10*raise,-.77+.19*raise);
                pose.mulPose(Axis.YP.rotationDegrees(-sign*(12-10*raise)));
                pose.mulPose(Axis.XP.rotationDegrees(-6+raise*5));
                pose.scale(.46f,.46f,.46f);
                return true;
            }
        },BuiltInRegistries.ITEM.get(FlightBlocks.id("chuika")));
    }
    @Override public void renderByItem(ItemStack item,ItemDisplayContext context,PoseStack pose,
                                     MultiBufferSource buffers,int light,int overlay){
        var mc=Minecraft.getInstance();
        boolean first=context.firstPerson();
        var key=switch(context){
            case GUI,FIXED->ICON;
            case GROUND->FLOOR;
            case THIRD_PERSON_LEFT_HAND,THIRD_PERSON_RIGHT_HAND->THIRD;
            default->HAND;
        };
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(key),item,light,overlay,pose,
            buffers.getBuffer(RenderType.solid()));
        if(ChuikaFeed.drawing || !first || ChuikaFeed.fade<=0)return;
        pose.pushPose();
        pose.scale(.0625f,.0625f,.0625f);
        boolean live=ChuikaFeed.live(item);
        int a=(int)(255*ChuikaFeed.fade);
        quad(pose,buffers,PIXEL,6.85f,10.96f,2.3f,1.08f,9.82f,(a<<24)|0x0b282f,false);
        label(mc,pose,buffers,live?(ChuikaFeed.disturbed?"EW":"FPV"):"---",11.52f,9.85f,.075f,(a<<24)|0x86ffdd);
        if(live){
            float strength=ChuikaFeed.rangeNoise;
            float[] drift=ReceiverStatic.update(mc.player.tickCount,strength);
            video(pose,buffers,drift,(a<<24)|0xffffff);
            int opacity=(int)(a*strength*.974f);
            quad(pose,buffers,ReceiverStatic.ID,4.8f,1,6.4f,4.8f,9.63f,(opacity<<24)|0xffffff,false);
        }else quad(pose,buffers,PIXEL,4.8f,1,6.4f,4.8f,9.61f,(a<<24)|0x101e2b,false);
        if(live && ChuikaFeed.disturbed){
            for(int i=0;i<12;i++){
                float y=1+Math.floorMod(mc.player.tickCount*17+i*31,115)*.04f;
                quad(pose,buffers,PIXEL,4.8f,y,6.4f,.12f,9.64f,i%2==0?0x889cc8cf:0x99111d28,false);
            }
        }
        if(!live)label(mc,pose,buffers,Component.translatable("flightblocks.chuika.empty").getString(),
            3.4f,9.65f,.067f,(a<<24)|0xbdd7dd);
        if(!live || a<255 || ChuikaFeed.noise>0){
            float y=1+(mc.player.tickCount%30)*.15f;
            quad(pose,buffers,PIXEL,4.8f,y,6.4f,.095f,9.67f,0x4467c9dc,false);
        }
        pose.popPose();
    }
    private static void video(PoseStack pose,MultiBufferSource buffers,float[] drift,int color){
        var b=buffers.getBuffer(RenderType.text(ChuikaFeed.IMAGE));
        var m=pose.last().pose();
        int light=LightTexture.FULL_BRIGHT;
        // Move scan lines within the display, never sampling outside the framebuffer.
        for(int row=0;row<drift.length;row++){
            float v0=(float)row/drift.length,v1=(float)(row+1)/drift.length;
            float y=1+4.8f*v0,top=1+4.8f*v1;
            float left=Math.max(0,drift[row]),right=1+Math.min(0,drift[row]);
            b.addVertex(m,4.8f,y,9.61f).setColor(color).setUv(left,v0).setLight(light);
            b.addVertex(m,11.2f,y,9.61f).setColor(color).setUv(right,v0).setLight(light);
            b.addVertex(m,11.2f,top,9.61f).setColor(color).setUv(right,v1).setLight(light);
            b.addVertex(m,4.8f,top,9.61f).setColor(color).setUv(left,v1).setLight(light);
        }
    }
    private static void label(Minecraft mc,PoseStack pose,MultiBufferSource buffers,String text,float y,float z,float scale,int color){
        pose.pushPose();
        pose.translate(8,y,z);
        pose.scale(scale,-scale,scale);
        mc.font.drawInBatch(text,-mc.font.width(text)/2f,-4,color,false,pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    private static void quad(PoseStack pose,MultiBufferSource buffers,ResourceLocation id,float x,float y,float w,float h,float z,int color,boolean flip){
        var b=buffers.getBuffer(RenderType.text(id));
        var m=pose.last().pose();
        int light=LightTexture.FULL_BRIGHT;
        b.addVertex(m,x,y,z).setColor(color).setUv(0,flip?0:1).setLight(light);
        b.addVertex(m,x+w,y,z).setColor(color).setUv(1,flip?0:1).setLight(light);
        b.addVertex(m,x+w,y+h,z).setColor(color).setUv(1,flip?1:0).setLight(light);
        b.addVertex(m,x,y+h,z).setColor(color).setUv(0,flip?1:0).setLight(light);
    }
}
