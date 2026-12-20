package flightblocks;

import static flightblocks.Deck.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class FlightHud {
    private static final int SHADOW=0x9a0a1018;
    private static void row(GuiGraphics g,int y,String label,String value,int color){
        g.drawString(font(),tr(label),8,y,WHITE);
        g.drawString(font(),value,49,y,color);
    }

    private static void compass(GuiGraphics g,float angle){
        int mid=g.guiWidth()/2,r=Math.min(116,mid-110);
        int heading=Math.floorMod(Math.round(angle),360);
        for(int mark=(int)Math.floor(angle/5)*5-60;mark<=angle+60;mark+=5){
            int x=mid+Math.round((mark-angle)*2);
            if(Math.abs(x-mid)>=r||Math.abs(x-mid)<17)continue;
            int value=Math.floorMod(mark,360);
            boolean major=value%15==0;
            g.fill(x,major?16:19,x+1,23,SHADOW);
            g.fill(x,major?15:18,x+1,22,WHITE);
            if(!major||Math.abs(x-mid)>r-10||Math.abs(x-mid)<25)continue;
            String label=switch(value){
                case 0 -> "N"; case 90 -> "E"; case 180 -> "S"; case 270 -> "W";
                default -> Integer.toString(value);
            };
            g.drawCenteredString(font(),label,x,5,WHITE);
        }
        g.fill(mid-15,4,mid+16,16,GLASS);
        center(g,(heading<10?"00":heading<100?"0":"")+heading+"°",mid-15,6,30,WHITE);
        for(int k=0;k<4;k++)g.fill(mid-3+k,16+k,mid+4-k,17+k,WHITE);
    }

    // The small circle follows the existing virtual stick, independent of the centre dot.
    static void sight(GuiGraphics g,int mx,int my){
        int cx=g.guiWidth()/2,cy=g.guiHeight()/2;
        for(int d=1;d>=0;d--){
            int c=d==0?WHITE:SHADOW,x=mx+d,y=my+d;
            for(int i=-7;i<=7;i++){
                int offset=(int)Math.round(Math.sqrt(100-i*i));
                for(int sign=-1;sign<=1;sign+=2){
                    int a=x+offset*sign,b=y+offset*sign;
                    g.fill(x+i,b,x+i+1,b+1,c);
                    g.fill(a,y+i,a+1,y+i+1,c);
                }
            }
            g.fill(x-16,y,x-7,y+1,c);
            g.fill(x+8,y,x+17,y+1,c);
            g.fill(x,y+8,x+1,y+14,c);
            g.fill(cx-1+d,cy+d,cx+2+d,cy+1+d,c);
            g.fill(cx+d,cy-1+d,cx+1+d,cy+2+d,c);
        }
    }

    static void camera(GuiGraphics g,Weapon weapon,int altitude,long speed,long distance){
        int w=g.guiWidth(),h=g.guiHeight();
        g.fillGradient(0,0,w,69,0x64091423,0x00091423);
        g.drawString(font(),name(weapon),8,8,WHITE);
        row(g,22,"alt",altitude+" "+tr("metres"),WHITE);
        if(speed>=0){
            row(g,33,"speed",speed+" "+tr("kmh"),WHITE);
            row(g,44,"dist",distance+" "+tr("metres"),WHITE);
        }
        for(int dx=-1;dx<=1;dx+=2)for(int dy=-1;dy<=1;dy+=2){
            int a=w/2+dx*54,b=h/2+dy*34;
            g.fill(a,b,a-dx*10,b+1,WHITE);
            g.fill(a,b,a+1,b-dy*10,WHITE);
        }
        String perspective=Minecraft.getInstance().options.keyTogglePerspective.getTranslatedKeyMessage().getString();
        g.drawCenteredString(font(),fit("["+perspective+"]  "+tr("view")+"     [J]  "+tr("return"),w-16),w/2,h-21,WHITE);
    }

    private static void damage(GuiGraphics g,Jet j){
        var s=j.systems;
        int left=16,top=g.guiHeight()-54;
        for(int k=-22;k<=22;k++){
            int r=(int)Math.sqrt(22*22-k*k);
            g.fill(left+17-r,top+16+k,left+18+r,top+17+k,0x6407101b);
        }
        DamageState.diagram((a,b,c,d,shade)->g.fill(left+a,top+b,left+a+c,top+b+d,
            shade==0xff9ad4db||shade==0xff5fe0ac?WHITE:shade),s.hull/100,0);
        for(int part=0;part<4;part++){
            if(s.health(part)>=100)continue;
            int a=left+(part==0?3:part==1?24:13),b=top+(part==2?26:part==3?8:16);
            g.fill(a,b,a+7,b+3,DamageState.tint(s.health(part)/100f));
        }
        for(int side=0;side<2;side++)for(int i=0;i<3;i++){
            int loss=WingDamage.lost(s.wings,side*3+i);
            if(loss>0){
                int px=left+(side==0?10-i*4:20+i*4);
                g.fill(px,top+14+i,px+4,top+18,loss>=100?0xff471e27:loss>=50?RED:GOLD);
            }
        }
        g.drawCenteredString(font(),Math.round(s.hull)+"%",left+17,top+40,s.hull<35?RED:WHITE);
    }

    private static void stores(GuiGraphics g,Avionics s,HudLayout ui){
        int y=ui.stripY(),w=ui.cell()-3;
        for(int i=0;i<ui.slots();i++){
            int x=ui.stripX()+ui.cell()*i+1;
            boolean selected=s.selected==i;
            int color=s.ammo[i]==0?RED:selected?GOLD:WHITE;
            g.fill(x,y,x+w,y+29,selected?0xcb202731:0x850e141c);
            if(selected)g.fill(x,y,x+w,y+2,ACCENT);
            int iw=Math.min(41,w-16);
            icon(g,s.slots[i].id,x+4,y+11-iw/8,iw,iw/4);
            right(g,""+s.ammo[i],x+w-4,y+7,color);
            String label=name(s.slots[i]);
            if(font().width(label)>w-4&&s.slots[i]==Weapon.STORM)label="Storm";
            center(g,label,x,y+18,w,color);
            if(selected&&s.cooldown>0)bar(g,x,y+27,w,1-s.cooldown/14f,ACCENT);
        }
    }

    private static void pin(GuiGraphics g,int x,int y,int side,int range,double dx,double dz,int color){
        double scale=MapPanel.edgeScale(dx,dz,range);
        int a=x+Math.clamp(side/2+HudLayout.pixel(dx*scale,side,range),4,side-5);
        int b=y+Math.clamp(side/2+HudLayout.pixel(dz*scale,side,range),4,side-5);
        g.renderOutline(a-3,b-3,7,7,color);
        g.fill(a,b,a+1,b+1,color);
    }
    private static void minimap(GuiGraphics g,Jet j,HudLayout ui){
        var s=j.systems;
        int x=ui.mapX(),y=ui.mapY(),side=ui.side(),range=Tactical.range;
        HudTerrain.draw(g,j,x,y,side,range);
        g.fill(x,y,x+side,y+side,0x4d101824);
        g.renderOutline(x-1,y-1,side+2,side+2,SHADOW);
        for(int i=1;i<4;i++){
            int n=side*i/4;
            g.fill(x+n,y,x+n+1,y+side,0x55ffffff);
            g.fill(x,y+n,x+side,y+n+1,0x55ffffff);
        }
        int cx=x+side/2,cy=y+side/2;
        for(var e:s.contacts){
            if(e.id()==j.getId())continue;
            double dx=e.x()-j.getX(),dz=e.z()-j.getZ();
            if(e.id()==s.locked)pin(g,x,y,side,range,dx,dz,RED);
            if(Math.max(Math.abs(dx),Math.abs(dz))>range)continue;
            int a=cx+Math.clamp(HudLayout.pixel(dx,side,range),3-side/2,side/2-4);
            int b=cy+Math.clamp(HudLayout.pixel(dz,side,range),3-side/2,side/2-4);
            int color=e.own()?CYAN:e.selectable()?RED:WHITE;
            g.fill(a-2,b-2,a+3,b+3,SHADOW);
            g.fill(a-1,b-1,a+2,b+2,color);
            if(e.kind()>=0)g.fill(a-3,b,a+4,b+1,color);
        }
        if(s.waypoint!=null)pin(g,x,y,side,range,s.waypoint.getX()-j.getX(),s.waypoint.getZ()-j.getZ(),CYAN);
        if(s.target!=null)pin(g,x,y,side,range,s.target.getX()-j.getX(),s.target.getZ()-j.getZ(),GOLD);
        double a=Math.toRadians(j.getYRot()),dx=-Math.sin(a),dz=Math.cos(a);
        for(int pass=1;pass>=0;pass--)for(int i=0;i<=7;i++)for(int sign=-1;sign<=1;sign+=2){
            int u=(int)Math.round(cx+dx*(5-i)+dz*i*.53*sign);
            int v=(int)Math.round(cy+dz*(5-i)-dx*i*.53*sign);
            g.fill(u-pass,v-pass,u+2+pass,v+2+pass,pass==0?WHITE:SHADOW);
        }
        g.drawString(font(),"[J]",x,y-12,WHITE);
        String scale=range+" "+tr("metres");
        g.drawString(font(),scale,x+side-font().width(scale),y-12,WHITE);
    }

    static void draw(GuiGraphics g,Jet j){
        var s=j.systems;
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2;
        var ui=HudLayout.of(w,h,s.slots.length);
        g.fillGradient(0,0,w,104,0x64091423,0x00091423);
        compass(g,j.getYRot()+180);
        row(g,7,j.power>1?"burn":"power",Math.round(j.power*100)+"%",j.power>1?RED:WHITE);
        row(g,18,"speed",j.speed()+" "+tr("kmh"),WHITE);
        row(g,29,"alt",j.getBlockY()+" "+tr("metres"),WHITE);
        row(g,40,"fuel",Math.round(s.fuel)+"%",s.fuel<15?RED:WHITE);
        row(g,51,"heat",s.heat()+"°",s.hot()?RED:s.heat()>=70?GOLD:WHITE);
        row(g,62,"gear",j.gear>=.99?tr("down"):j.gear<=.01?tr("up"):"...",j.gear>.01?GOLD:WHITE);
        row(g,73,"flares",""+s.flares,s.flares==0?RED:WHITE);
        row(g,84,"gforce",Math.round(j.load*10)/10f+" G",Math.abs(j.load)>6?RED:WHITE);
        String jet=FlightBlocks.NAMES[j.variant];
        g.drawString(font(),jet,w-8-font().width(jet),7,WHITE);
        String weapon=name(s.weapon())+"  ×"+s.ammo[s.selected];
        g.drawString(font(),weapon,w-8-font().width(weapon),19,WHITE);
        damage(g,j);
        minimap(g,j,ui);
        stores(g,s,ui);
        String warning=s.incoming>0?tr("incoming")+" [M]":s.hot()?tr("hot"):s.fuel<10?tr("fuel"):
            j.speed()<95&&!j.onGround()&&j.tickCount>15?tr("stall"):Math.abs(j.load)>6?tr("load"):"";
        if(!warning.isEmpty())g.drawCenteredString(font(),warning,x,30,RED);
        if(Tactical.armed)g.drawCenteredString(font(),tr("camera")+" ...",x,42,GOLD);
        String status=s.weapon()==Weapon.STORM?"XYZ   "+Tactical.pos(s.target):"R   /   "+tr("noLock");
        if(s.weapon()!=Weapon.STORM&&s.locked>=0){
            status="#"+s.locked;
            for(var e:s.contacts)if(e.id()==s.locked){
                status=e.label()+"   "+(int)j.position().distanceTo(new Vec3(e.x(),e.y(),e.z()))+" "+tr("metres");
                double bearing=Math.toDegrees(Math.atan2(j.getX()-e.x(),e.z()-j.getZ()));
                int span=Math.min(150,w-232);
                int dx=(int)Math.clamp(Mth.wrapDegrees(bearing-j.getYRot())*2,-span*.45,span*.45);
                g.drawCenteredString(font(),"▼",x+dx,53,RED);
                break;
            }
        }
        int room=Math.min(220,w/2-44);
        status=fit(status,room);
        g.drawString(font(),status,w-8-font().width(status),31,WHITE);
        if(s.waypoint!=null){
            String distance=(int)j.position().distanceTo(s.waypoint.getCenter())+" "+tr("metres");
            String nav="NAV   "+Tactical.pos(s.waypoint)+"   "+distance;
            if(font().width(nav)>room)nav="NAV   "+distance;
            g.drawString(font(),nav,w-8-font().width(nav),43,CYAN);
        }
    }
}
