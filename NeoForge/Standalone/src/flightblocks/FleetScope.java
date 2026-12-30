package flightblocks;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Client copy of the air picture, and the round indicator that shows it. North is up. */
final class FleetScope {
    static final int BACK=0xdf141617,RING=0xff3f4347,GRID=0xff2c3033,OCHRE=0xffd2a550,RED=0xffd8564a,GREEN=0xff9cc27f,GREY=0xffa4aaae,WHITE=0xffe9ebec;
    private static Fleet.Air picture;
    private static long stamp;
    private static final Map<Integer,Vec3> shown=new HashMap<>();
    static void receive(Fleet.Air air){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        picture=air;stamp=mc.level.getGameTime();
        shown.keySet().removeIf(id->air.tracks().stream().noneMatch(t->t.id()==id));
    }
    static void reset(){picture=null;shown.clear();TargetCamera.reset();}
    static List<AirDefense.Track> tracks(Vehicle v){
        return picture==null||picture.station()!=v.getId()||v.level().getGameTime()-stamp>30?List.of():picture.tracks();
    }
    static AirDefense.Track track(Vehicle v,int id){
        for(var t:tracks(v))if(t.id()==id)return t;
        return null;
    }
    /** The server reports four times per second. Extend each track in between. */
    static Vec3 at(AirDefense.Track t,float partial){
        var mc=Minecraft.getInstance();
        double age=Math.clamp(mc.level.getGameTime()-stamp+partial,0,12);
        Vec3 want=t.pos().add(t.motion().scale(age)),old=shown.get(t.id());
        Vec3 now=old==null||old.distanceToSqr(want)>900?want:old.lerp(want,.22);
        shown.put(t.id(),now);
        return now;
    }
    static final int[] SCALES={64,128,256,512,1000,2000,3500,6000,10000,16000};
    /** Scale that shows the target, or else the nearest hostile contact. */
    static int fit(Vehicle v){
        double need=0;
        var target=track(v,v.target());
        if(target!=null)need=target.pos().subtract(v.position()).horizontalDistance();
        else for(var t:tracks(v)){
            double d=t.pos().subtract(v.position()).horizontalDistance();
            if(!t.friend()&&(need==0||d<need))need=d;
        }
        for(int s:SCALES)if(s>=256&&s>=need*1.05)return s;
        return SCALES[SCALES.length-1];
    }
    static int color(Vehicle v,AirDefense.Track t){return t.id()==v.target()?RED:t.friend()?GREEN:t.hostile()?OCHRE:GREY;}
    static Component name(AirDefense.Track t){
        String code=t.code();
        return code!=null?Component.literal(code):Component.translatable("flightblocks.sam.kind."+switch(t.kind()){
            case AirDefense.BOMB -> "bomb";
            case AirDefense.DRONE -> "drone";
            case AirDefense.ROTOR -> "rotor";
            default -> "rocket";
        });
    }

    static void circle(GuiGraphics g,int x,int y,int r,int color){
        int dx=r,dy=0,error=1-r;
        while(dx>=dy){
            for(int s=-1;s<=1;s+=2)for(int c=-1;c<=1;c+=2){
                g.fill(x+s*dx,y+c*dy,x+s*dx+1,y+c*dy+1,color);
                g.fill(x+s*dy,y+c*dx,x+s*dy+1,y+c*dx+1,color);
            }
            dy++;
            if(error<0)error+=2*dy+1;else{dx--;error+=2*(dy-dx)+1;}
        }
    }
    static void disc(GuiGraphics g,int x,int y,int r,int color){
        for(int i=-r;i<=r;i++){
            int w=(int)Math.sqrt(r*r-i*i);
            g.fill(x-w,y+i,x+w+1,y+i+1,color);
        }
    }
    static void line(GuiGraphics g,double x,double y,double u,double v,int color){
        int n=(int)Math.ceil(Math.max(Math.abs(u-x),Math.abs(v-y)));
        for(int i=0;i<=n;i++){
            int a=(int)Math.round(x+(u-x)*i/Math.max(1,n)),b=(int)Math.round(y+(v-y)*i/Math.max(1,n));
            g.fill(a,b,a+1,b+1,color);
        }
    }
    /** Aircraft are chevrons along their course, missiles darts, drones crosses, bombs squares. */
    static void symbol(GuiGraphics g,int x,int y,AirDefense.Track t,int color){
        double angle=Math.atan2(t.motion().x,-t.motion().z);
        double sx=Math.sin(angle),sy=-Math.cos(angle);
        if(t.kind()==AirDefense.DRONE||t.kind()==AirDefense.ROTOR){
            line(g,x-2,y-2,x+2,y+2,color);line(g,x-2,y+2,x+2,y-2,color);
        }else if(t.kind()==AirDefense.BOMB||t.kind()==AirDefense.ROCKET)g.renderOutline(x-2,y-2,5,5,color);
        else if(t.missile()){
            line(g,x-sx*3,y-sy*3,x+sx*3,y+sy*3,color);
            g.fill(x-1,y-1,x+1,y+1,color);
        }else{
            line(g,x+sx*4,y+sy*4,x-sx*3-sy*3,y-sy*3+sx*3,color);
            line(g,x+sx*4,y+sy*4,x-sx*3+sy*3,y-sy*3-sx*3,color);
            line(g,x-sx*3-sy*3,y-sy*3+sx*3,x-sx*3+sy*3,y-sy*3-sx*3,color);
        }
    }
    static void draw(GuiGraphics g,Vehicle v,int x,int y,int r,double range,boolean labels,float partial){
        var font=Minecraft.getInstance().font;
        disc(g,x,y,r,BACK);
        g.fill(x-r,y,x+r+1,y+1,GRID);g.fill(x,y-r,x+1,y+r+1,GRID);
        for(int i=1;i<=(labels?4:2);i++)circle(g,x,y,r*i/(labels?4:2),i==(labels?4:2)?RING:GRID);
        var spec=v.air.spec;
        if(spec.reach()>0){
            int zone=(int)Math.round(spec.reach()*r/range),near=(int)Math.round((spec.guns()>0?spec.guns():spec.near())*r/range);
            if(zone<=r)for(int i=0;i<180;i+=2)dot(g,x,y,zone,i*2,0xb0d2a550);
            if(near>4&&near<=r)for(int i=0;i<180;i+=3)dot(g,x,y,near,i*2,0x90d2a550);
        }
        if(v.armed()){
            double angle=Math.toRadians((v.level().getGameTime()%80+partial)*4.5);
            for(int i=0;i<14;i++){
                double a=angle-i*.022;
                line(g,x,y,x+Math.sin(a)*r,y-Math.cos(a)*r,(Math.max(6,120-i*9)<<24)|0xd2a550);
            }
        }
        // Launcher direction.
        double aim=Math.toRadians(v.getYRot()+v.seenTurret);
        line(g,x,y,x-Math.sin(aim)*r*.24,y+Math.cos(aim)*r*.24,WHITE);
        g.fill(x-1,y-1,x+2,y+2,WHITE);
        g.drawCenteredString(font,"N",x,y-r+3,GREY);
        for(var t:tracks(v)){
            Vec3 p=at(t,partial).subtract(v.position());
            double u=p.x*r/range,w=p.z*r/range;
            if(u*u+w*w>(r-2)*(r-2))continue;
            int a=x+(int)Math.round(u),b=y+(int)Math.round(w),color=color(v,t);
            line(g,a,b,a+t.motion().x*r/range*20,b+t.motion().z*r/range*20,(color&0xffffff)|0x80000000);
            symbol(g,a,b,t,color);
            if(t.engaged())circle(g,a,b,6,RED);
            if(t.id()==v.target())g.renderOutline(a-7,b-7,15,15,RED);
            if(labels){
                g.drawString(font,name(t),a+9,b-9,color,false);
                g.drawString(font,Math.round(p.y)+" m",a+9,b,GREY,false);
            }
        }
        if(!labels)g.drawCenteredString(font,Math.round(range)+" m",x,y+r-11,GREY);
    }
    private static void dot(GuiGraphics g,int x,int y,int r,int degrees,int color){
        double a=Math.toRadians(degrees);
        int u=x+(int)Math.round(Math.sin(a)*r),v=y-(int)Math.round(Math.cos(a)*r);
        g.fill(u,v,u+1,v+1,color);
    }
}
