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
            g.fill(x-dx,y+i,x+dx+1,y+i+1,0xdf141617);
        }
        for(int n:new int[]{r,r/2}){
            for(int i=-n;i<=n;i++){
                int a=(int)Math.round(Math.sqrt(n*n-i*i));
                for(int s=-1;s<=1;s+=2){
                    g.fill(x+i,y+s*a,x+i+1,y+s*a+1,0xff4a4f54);
                    g.fill(x+s*a,y+i,x+s*a+1,y+i+1,0xff4a4f54);
                }
            }
        }
        g.fill(x-r,y,x+r,y+1,0xff33373b);
        g.fill(x,y-r,x+1,y+r,0xff33373b);
        double angle=(v.level().getGameTime()%80)*Math.PI/40;
        for(int i=1;i<r;i++){
            int u=x+(int)(Math.cos(angle)*i),w=y+(int)(Math.sin(angle)*i);
            g.fill(u,w,u+1,w+1,0xffd2a550);
        }
        g.fill(x-1,y-1,x+2,y+2,0xffffffff);
        g.drawCenteredString(font,"N",x,y-r+3,0xffe9ebec);
        for(Jet j:contacts){
            if(j.isRemoved()||j.onGround()||j.level()!=v.level()||v.distanceToSqr(j)>128*128)continue;
            int u=x+(int)((j.getX()-v.getX())*(r-3)/128),w=y+(int)((j.getZ()-v.getZ())*(r-3)/128);
            boolean selected=j.getId()==v.target();
            int color=selected?0xffd8564a:v.hostile(j,true)?0xffd2a550:0xff9cc27f;
            if(selected)g.renderOutline(u-5,w-5,11,11,color);
            g.fill(u-2,w-2,u+3,w+3,color);
            if(labels){
                String id="#"+j.getId();
                g.drawString(font,id,Math.min(x+r-font.width(id),u+5),w-10,color);
            }
        }
        g.drawCenteredString(font,"128 m",x,y+r-11,0xffa4aaae);
    }
}
