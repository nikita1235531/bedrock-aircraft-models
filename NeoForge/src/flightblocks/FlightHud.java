package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Flight readouts in scaled GUI pixels, shared by cockpit and chase view. */
final class FlightHud {
    private static final int LIGHT=0xffeffaff, MINT=0xff89f5ce, MUTED=0xffa6bdc9,
            WARN=0xffffbf54, RED=0xffff6554, PANEL=0xd008141e;
    static int radius(int width){return Math.clamp(width/2-106,36,113);}

    static void silhouette(DamageState.Paint paint,float hull,int faults,int damage,long wings){
        DamageState.diagram(paint,hull,faults);
        for(int i=0;i<4;i++){
            int hp=AirframeHealth.health(damage,i);
            if(hp==100)continue;
            int color=hp==0?0xff7c2530:hp<=30?RED:WARN;
            switch(i){
                case AirframeHealth.LEFT -> paint.box(3,16,7,3,color);
                case AirframeHealth.RIGHT -> paint.box(24,16,7,3,color);
                case AirframeHealth.TAIL -> paint.box(6,26,22,2,color);
                case AirframeHealth.BUS -> paint.box(15,6,4,5,color);
            }
        }
        WingPose.indicator(paint,wings);
    }

    static float bearing(float from,float to,float partial){
        return Mth.rotLerp(partial,from,to)+180;
    }

    private static void compass(GuiGraphics g,FlightPlane plane,float partial,boolean ru){
        var font=Minecraft.getInstance().font;
        int mid=g.guiWidth()/2, r=radius(g.guiWidth());
        float angle=bearing(plane.yRotO,plane.getYRot(),partial);
        int heading=Math.floorMod(Math.round(angle),360);
        g.fill(mid-r,3,mid+r,22,PANEL);
        int start=(int)Math.floor(angle/5)*5-60;
        for(int mark=start;mark<=angle+60;mark+=5){
            int x=mid+Math.round((mark-angle)*2);
            if(Math.abs(x-mid)>=r)continue;
            int value=Math.floorMod(mark,360);
            boolean major=value%15==0;
            g.fill(x,major?15:18,x+1,21,major?MINT:0xff617882);
            if(!major || Math.abs(x-mid)>r-10 || Math.abs(x-mid)<25)continue;
            String label=switch(value){
                case 0 -> ru?"С":"N";
                case 90 -> ru?"В":"E";
                case 180 -> ru?"Ю":"S";
                case 270 -> ru?"З":"W";
                default -> Integer.toString(value);
            };
            g.drawCenteredString(font,label,x,5,value%90==0?WARN:MUTED);
        }
        g.fill(mid-15,3,mid+16,16,0xff193940);
        g.drawCenteredString(font,(heading<10?"00":heading<100?"0":"")+heading+"°",mid,6,LIGHT);
        g.fill(mid-2,16,mid+3,18,MINT);
        g.fill(mid,18,mid+1,22,MINT);
    }

    private static void row(GuiGraphics g,int y,String key,String value,int color){
        var font=Minecraft.getInstance().font;
        int left=96-font.width(value);
        if(left>11+font.width(key))g.drawString(font,key,10,y,MUTED,false);
        g.drawString(font,value,Math.max(10,left),y,color,true);
    }

    static void draw(GuiGraphics g,FlightPlane p,float partial,boolean strip){
        var mc=Minecraft.getInstance();
        boolean ru="ru_ru".equals(mc.getLanguageManager().getSelected());
        int heat=p.hullHeat();
        int thermal=p.overheated()?RED:heat>=70?WARN:MUTED;
        boolean high=Math.abs(p.loads.g)>5 || p.strain()>=30;
        if(!strip){
            if(heat>=70 || p.overheated())g.drawString(mc.font,Component.translatable(
                    p.overheated()?"flightblocks.hull.hot":"flightblocks.hull.warming",heat),7,6,thermal);
            return;
        }
        compass(g,p,partial,ru);
        int power=Throttle.percent(p.getPower());
        int fuel=p.getMaxEnergy()>0?Math.clamp((int)Math.round(100.0*p.getEnergy()/p.getMaxEnergy()),0,100):-1;
        int powerColor=power>100?WARN:MINT;
        int fuelColor=fuel>=0 && fuel<=15?RED:LIGHT;
        g.fill(5,3,100,54,PANEL);
        g.fill(5,3,7,54,powerColor);
        row(g,6,ru?"СКОР":"SPD",FlightScale.kmh(p.getAbsoluteSpeed())+(ru?" км/ч":" km/h"),LIGHT);
        row(g,17,ru?"ВЫС":"ALT",Math.round(p.getY())+(ru?" м":" m"),LIGHT);
        row(g,28,power>100?(ru?"ФОРСАЖ":"WEP"):(ru?"ТЯГА":"THR"),power+"%",powerColor);
        row(g,39,ru?"ТОПЛ":"FUEL",fuel<0?"—":fuel+"%",fuelColor);
        if(fuel>=0){
            g.fill(10,50,96,52,0xff304853);
            g.fill(10,50,10+86*fuel/100,52,fuel<=15?RED:MINT);
        }
        float hull=Math.clamp(p.getHealth()/Math.max(1,p.getMaxHealth()),0f,1f);
        g.fill(5,56,100,106,PANEL);
        g.fill(5,56,7,106,thermal);
        DamageState.Paint paint=(x,y,w,h,c)->g.fill(62+x,58+y,62+x+w,58+y+h,c);
        silhouette(paint,hull,CrashEffects.faults(p),p.damage(),p.wings());
        g.drawString(mc.font,(ru?"КОРП ":"HP ")+Math.round(hull*100)+"%",10,60,DamageState.tint(hull));
        int tenths=Math.round(p.loads.g*10);
        String load=(tenths<0?"-":"")+Math.abs(tenths)/10+"."+Math.abs(tenths)%10+" G";
        g.drawString(mc.font,load,10,71,high?RED:MINT);
        String detail=p.isMig()?(ru?"КР ":"BNK ")+Math.round(p.getRoll())+"°":
                p.isSu24()?(ru?"КРЛ ":"SWP ")+Math.round(p.sweep(partial)*100)+"%":
                Math.round(20*p.getDeltaMovement().y)+(ru?" м/с":" m/s");
        g.drawString(mc.font,detail,10,82,MUTED,false);
        String key=p.overheated()?"hot":heat>=70?"warming":"heat";
        g.drawString(mc.font,Component.translatable("flightblocks.hull."+key,heat),10,94,thermal,true);
        g.fill(10,104,96,106,0xff304853);
        g.fill(10,104,10+86*heat/100,106,thermal);
    }
}
