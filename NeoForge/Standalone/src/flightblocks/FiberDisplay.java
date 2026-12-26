package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import ru.player.cruisemissiles.client.gui.MavicRemoteView;
import ru.player.cruisemissiles.entity.Mavic3TEntity;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class FiberDisplay {
    private static final ResourceLocation RADIO=ResourceLocation.parse("cruisemissiles:kvn");
    private static final ResourceLocation OPTICAL=FlightBlocks.id("fpv_fiber");
    private static void icon(GuiGraphics g,int x,int y,boolean optical){
        g.fill(x,y,x+9,y+9,0xee101c23);
        if(optical){
            g.fill(x+1,y+1,x+8,y+8,0xffffa641);
            g.fill(x+3,y+3,x+6,y+6,0xff15252b);
            g.fill(x+6,y+6,x+9,y+8,0xffffa641);
        }else for(int i=0;i<3;i++)g.fill(x+1+i*2,y+5-i*2,x+2+i*2,y+8,0xff64e6e3);
    }
    static void icons(RegisterItemDecorationsEvent e){
        for(var id:java.util.List.of(RADIO,OPTICAL))
            e.register(BuiltInRegistries.ITEM.get(id),(g,font,stack,x,y)->{
                g.pose().pushPose();
                g.pose().translate(x,y,201);
                g.pose().scale(.65f,.65f,1);
                icon(g,0,0,id.equals(OPTICAL));
                g.pose().popPose();
                return true;
            });
    }
    static void tooltip(ItemTooltipEvent e){
        var id=BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem());
        if(id.equals(RADIO)||id.equals(OPTICAL))
            e.getToolTip().add(Component.translatable(id.equals(RADIO)?"flightblocks.link.optical":"flightblocks.link.radio"));
    }
    static void hud(GuiGraphics g){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.options.hideGui||!MavicRemoteView.isActive()||!MavicRemoteView.isKvn())return;
        var state=MavicRemoteView.state();
        if(state==null||!(mc.level.getEntity(state.id()) instanceof Mavic3TEntity d))return;
        boolean optical=DroneLink.optical(d);
        boolean noise=DroneLink.interference(d);
        if(noise){
            int h=g.guiHeight();
            for(int i=0;i<36;i++){
                int y=Math.floorMod(d.tickCount*13+i*47,h);
                g.fill(0,y,g.guiWidth(),y+1,i%3==0?0x5586d7dc:0x49101a25);
            }
        }
        String key=optical?(DroneLink.of(d).flightblocks$cut()?"cut":"optical"):noise?"noise":"radio";
        var text=Component.translatable("flightblocks.link."+key);
        int x=g.guiWidth()-mc.font.width(text)-29,y=g.guiHeight()/3;
        g.fill(x,y,x+mc.font.width(text)+22,y+15,0xc80c171f);
        icon(g,x+3,y+3,optical);
        g.drawString(mc.font,text,x+15,y+4,noise?0xffffca65:0xffe6f4f4,false);
    }
    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.lines();
        var pose=event.getPoseStack().last();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var e:mc.level.entitiesForRendering()){
            if(!(e instanceof ru.player.cruisemissiles.entity.Mavic3TEntity d))continue;
            if(!DroneLink.optical(d))continue;
            if(MavicRemoteView.isViewing(d.getId())&&!MavicRemoteView.thirdPerson())continue;
            var frame=d.renderFrame(partial);
            if(frame.position().distanceToSqr(eye)<48*48){
                var stack=event.getPoseStack();
                stack.pushPose();
                var offset=frame.position().subtract(eye);
                stack.translate(offset.x,offset.y,offset.z);
                stack.mulPose(frame.rotation());
                stack.translate(0,.14,-.095);
                stack.scale(.22f,.22f,.22f);
                mc.getItemRenderer().renderStatic(new net.minecraft.world.item.ItemStack(
                    BuiltInRegistries.ITEM.get(FlightBlocks.id("fiber_spool"))),
                    net.minecraft.world.item.ItemDisplayContext.NONE,
                    net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,d.blockPosition()),
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,stack,buffers,mc.level,d.getId());
                stack.popPose();
            }
            var line=Fiber.line(d,partial);
            if(line==null||line.start().distanceToSqr(line.end())>128*128)continue;
            var out=buffers.getBuffer(type);
            var a=line.start().subtract(eye);
            for(int i=1;i<=16;i++){
                var b=line.point(i/16.).subtract(eye);
                var n=b.subtract(a).normalize().toVector3f();
                int color=i==1||i==16?0xffede1a1:0xffe08332;
                out.addVertex(pose,a.toVector3f()).setColor(color).setNormal(pose,n.x,n.y,n.z);
                out.addVertex(pose,b.toVector3f()).setColor(color).setNormal(pose,n.x,n.y,n.z);
                a=b;
            }
            buffers.endBatch(type);
        }
    }
}
