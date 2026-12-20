package flightblocks;

import static flightblocks.Deck.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class FlightHud {
    private static void row(GuiGraphics g,int y,String label,String value,int color){
        text(g,fit(tr(label),86-font().width(value)),10,y,GREY);
        right(g,value,98,y,color);
    }

    private static void compass(GuiGraphics g,float angle){
        int mid=g.guiWidth()/2,r=Math.min(113,mid-132);
        if(r<17)return;
        int heading=Math.floorMod(Math.round(angle),360);
        g.fill(mid-r,5,mid+r,25,GLASS);
        for(int mark=(int)Math.floor(angle/5)*5-60;mark<=angle+60;mark+=5){
            int x=mid+Math.round((mark-angle)*2);
            if(Math.abs(x-mid)>=r)continue;
            int value=Math.floorMod(mark,360);
            boolean major=value%15==0;
            g.fill(x,major?17:20,x+1,24,major?GREEN:DIM);
            if(!major||Math.abs(x-mid)>r-10||Math.abs(x-mid)<25)continue;
            String label=switch(value){
                case 0 -> "N"; case 90 -> "E"; case 180 -> "S"; case 270 -> "W";
                default -> Integer.toString(value);
            };
            center(g,label,x-12,8,24,value%90==0?GOLD:CYAN);
        }
        g.fill(mid-15,5,mid+16,18,ACTIVE);
        center(g,(heading<10?"00":heading<100?"0":"")+heading+"°",mid-15,8,30,WHITE);
        g.fill(mid-2,18,mid+3,20,GREEN);
        g.fill(mid,20,mid+1,25,GREEN);
    }

    static void camera(GuiGraphics g,Weapon weapon,int altitude,long speed,long distance){
        int w=g.guiWidth(),h=g.guiHeight(),span=Math.min(w-12,360),x=(w-span)/2;
        box(g,x,6,span,23,GLASS,LINE);
        icon(g,weapon.id,x+5,10,42,15);
        text(g,name(weapon),x+52,14,GREEN);
        String data="Y "+altitude+(speed<0?"":"    "+speed+" "+tr("kmh")+"    "+distance+" "+tr("metres"));
        right(g,fit(data,span-134),x+span-7,14,WHITE);
        for(int dx=-1;dx<=1;dx+=2)for(int dy=-1;dy<=1;dy+=2){
            int a=w/2+dx*54,b=h/2+dy*34;
            g.fill(a,b,a-dx*10,b+1,CYAN);
            g.fill(a,b,a+1,b-dy*10,CYAN);
        }
        box(g,w/2-60,h-25,120,17,GLASS,LINE);
        center(g,"J  /  "+tr("return"),w/2-60,h-20,120,GREEN);
    }

    static void draw(GuiGraphics g,Jet j){
        var s=j.systems;
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2;
        int hot=s.hot()?RED:s.heat()>=70?GOLD:CYAN;
        int fuel=s.fuel<15?RED:GREEN;
        compass(g,j.getYRot()+180);
        box(g,5,5,98,78,GLASS,LINE);
        g.fill(6,6,102,19,ACTIVE);
        text(g,FlightBlocks.NAMES[j.variant],10,9,WHITE);
        row(g,22,"speed",j.speed()+" "+tr("kmh"),WHITE);
        row(g,34,"alt",j.getBlockY()+" "+tr("metres"),WHITE);
        row(g,46,j.power>1?"burn":"power",Math.round(j.power*100)+"%",j.power>1?GOLD:GREEN);
        row(g,58,"fuel",Math.round(s.fuel)+"%",fuel);
        row(g,69,"gear",j.gear>=.99?tr("down"):j.gear<=.01?tr("up"):"...",j.gear>.01?GOLD:CYAN);
        bar(g,10,79,88,s.fuel/100,fuel);
        box(g,5,86,98,52,GLASS,LINE);
        text(g,fit(tr("hull")+" "+Math.round(s.hull)+"%",54),10,90,DamageState.tint(s.hull/100));
        text(g,fit(tr("heat")+" "+s.heat()+"°",54),10,101,hot);
        text(g,tr("flares")+" "+s.flares,10,112,s.flares==0?RED:WHITE);
        text(g,(Math.round(j.load*10)/10f)+" G",10,123,Math.abs(j.load)>6?RED:GREEN);
        bar(g,10,133,88,s.heat()/100f,hot);
        DamageState.diagram((a,b,c,d,shade)->g.fill(64+a,93+b,64+a+c,93+b+d,shade),s.hull/100,0);
        for(int part=0;part<4;part++){
            if(s.health(part)>=100)continue;
            int a=64+(part==0?3:part==1?24:13),b=93+(part==2?26:part==3?8:16);
            g.fill(a,b,a+7,b+3,DamageState.tint(s.health(part)/100f));
        }
        for(int side=0;side<2;side++)for(int i=0;i<3;i++){
            int loss=WingDamage.lost(s.wings,side*3+i);
            if(loss>0){
                int px=64+(side==0?10-i*4:20+i*4);
                g.fill(px,107+i,px+4,111,loss>=100?0xff471e27:loss>=50?RED:GOLD);
            }
        }

        int right=w-125;
        g.fill(right,5,w-5,19,GLASS);
        text(g,tr("stores"),right+5,8,GREY);
        right(g,"[Y]",w-10,8,GREEN);
        for(int i=0;i<s.slots.length;i++)store(g,s,i,right,21+i*27,120,25,false);
        if(s.cooldown>0)bar(g,right,22+27*s.selected,120,1-s.cooldown/14f,GOLD);
        String warning=s.incoming>0?tr("incoming")+" [M]":s.hot()?tr("hot"):s.fuel<10?tr("fuel"):
            j.speed()<95&&!j.onGround()&&j.tickCount>15?tr("stall"):Math.abs(j.load)>6?tr("load"):"";
        int room=Math.min(150,w-254);
        if(!warning.isEmpty()){
            box(g,x-room/2,29,room,16,0xde2a1b18,RED);
            center(g,warning,x-room/2,33,room,RED);
        }
        if(Tactical.armed)center(g,tr("camera")+" ...",x-room/2,51,room,GOLD);
        String status=s.weapon()==Weapon.STORM?"XYZ   "+Tactical.pos(s.target):"R   /   "+tr("noLock");
        if(s.weapon()!=Weapon.STORM&&s.locked>=0){
            status="#"+s.locked;
            for(var e:s.contacts)if(e.id()==s.locked){
                status=e.label()+"   "+(int)j.position().distanceTo(new Vec3(e.x(),e.y(),e.z()))+" "+tr("metres");
                double bearing=Math.toDegrees(Math.atan2(j.getX()-e.x(),e.z()-j.getZ()));
                int dx=(int)Math.clamp(Mth.wrapDegrees(bearing-j.getYRot())*2,-room*.45,room*.45);
                g.drawCenteredString(font(),"▼",x+dx,67,GOLD);
                break;
            }
        }
        if(s.waypoint!=null){
            String nav="NAV   "+Tactical.pos(s.waypoint)+"   "+(int)j.position().distanceTo(s.waypoint.getCenter())+" "+tr("metres");
            g.drawString(font(),fit(nav,w-18),9,h-34,GOLD);
        }
        box(g,5,h-22,w-10,17,GLASS,LINE);
        text(g,"[J] "+tr("map"),10,h-17,CYAN);
        String label=name(s.weapon());
        right(g,label,w-10,h-17,GREEN);
        text(g,fit(status,w-77-font().width(label)),64,h-17,WHITE);
    }
}
