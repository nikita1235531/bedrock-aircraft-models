package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Local, temporary top view of the latest release from this aircraft. */
final class WingMonitor {
    private static final ModelCard card=ModelCard.planView();
    private static Entity shown;
    private static FlightPlane source;

    static void tick(FlightPlane plane) {
        source=plane;
        shown=null;
        if(plane==null || !plane.isSu24())return;
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        long now=level.getGameTime(), newest=now-105;
        String prefix="flightblocks/"+plane.getUUID()+"/";
        for(Entity e:level.entitiesForRendering()){
            if(e.isRemoved() || !(e instanceof AmwAnimation || e instanceof StormEntity))continue;
            String id=StormEntity.marker(e);
            if(!(id!=null && id.startsWith(prefix)) && !(e instanceof StormEntity s &&
                s.getOwner()!=null && s.getOwner().getRootVehicle()==plane))continue;
            long time=SceneTime.start(id,now,now-e.tickCount);
            if(time>=newest){shown=e;newest=time;}
        }
        if(shown!=null)FlightMap.offerRelease(plane,shown,newest);
    }

    static boolean visible(FlightPlane plane){return plane==source && shown!=null && !shown.isRemoved();}

    static void draw(GuiGraphics g,FlightPlane plane,float partial) {
        if(plane!=source || shown==null || shown.isRemoved())return;
        float age=StormRenderer.presentation(shown,partial);
        if(age>100)return;
        int w=Math.clamp(g.guiWidth()/4,88,136),h=Math.min(w*3/4,g.guiHeight()/3);
        int x=g.guiWidth()-w-8,y=24;
        var font=Minecraft.getInstance().font;
        g.fill(x-1,y-1,x+w+1,y+h+16,0xdf0a1926);
        if(!card.render(g,x,y,w,h,age))return;
        float open=StormMotion.swing(age)/StormMotion.swing(100);
        g.fill(x,y+h,x+Math.round(w*open),y+h+2,0xffffffff);
        g.drawCenteredString(font,Component.translatable("flightblocks.storm.wings",Math.round(open*100)),
            x+w/2,y+h+5,0xffffffff);
    }
}
