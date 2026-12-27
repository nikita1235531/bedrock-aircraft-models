package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import java.util.List;

final class FleetScope {
    private static List<Jet> contacts=List.of();
    private static int lastId=-1;
    private static long updated;
    static void reset(){contacts=List.of();lastId=-1;}
    static void tick(Vehicle v){
        long now=v.level().getGameTime();
        if(v.getId()==lastId&&now>=updated&&now-updated<5)return;
        updated=now;lastId=v.getId();
        contacts=v.level().getEntitiesOfClass(Jet.class,v.getBoundingBox().inflate(128),
            j->j.isAlive()&&!j.onGround()&&j.distanceToSqr(v)<=128*128);
    }
    static List<Jet> contacts(){return contacts;}
    static void draw(GuiGraphics g,Vehicle v,int x,int y,int r,boolean labels){
        var font=Minecraft.getInstance().font;
        for(int i=-r;i<=r;i++){
            int dx=(int)Math.sqrt(r*r-i*i);
            g.fill(x-dx,y+i,x+dx+1,y+i+1,0xdf0a1921);
        }
        ConsoleInk.ring(g,x,y,r,r,0xff42726e);
        ConsoleInk.ring(g,x,y,r*.5,r*.5,0xff42726e);
        g.fill(x-r,y,x+r,y+1,0xff315252);
        g.fill(x,y-r,x+1,y+r,0xff315252);
        double angle=(v.level().getGameTime()%80+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))*Math.PI/40;
        ConsoleInk.line(g,x,y,x+r*Math.cos(angle),y+r*Math.sin(angle),1.2,0xff65d5bf);
        g.fill(x-1,y-1,x+2,y+2,0xffffffff);
        ConsoleInk.center(g,"N",x,y-r+3,0xffb7e7db);
        for(Jet j:contacts){
            if(j.isRemoved()||j.onGround()||j.level()!=v.level()||v.distanceToSqr(j)>128*128)continue;
            int u=x+(int)((j.getX()-v.getX())*(r-3)/128),w=y+(int)((j.getZ()-v.getZ())*(r-3)/128);
            boolean selected=j.getId()==v.target();
            int color=selected?0xffffbb65:v.hostile(j,true)?0xff88ffe1:0xff899fa6;
            if(selected)g.renderOutline(u-5,w-5,11,11,color);
            g.fill(u-2,w-2,u+3,w+3,color);
            if(labels){
                String id="#"+j.getId();
                ConsoleInk.text(g,id,Math.min(x+r-ConsoleInk.width(id),u+5),w-10,color);
            }
        }
        ConsoleInk.center(g,"128 m",x,y+r-11,0xff98c8bc);
    }
}
