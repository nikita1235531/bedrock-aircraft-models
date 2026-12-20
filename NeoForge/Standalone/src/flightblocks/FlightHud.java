package flightblocks;

import static flightblocks.Deck.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class FlightHud {
    private static final int SHADOW=0xeb101317;
    private static final int HUD=0xd013171d, AMBER=0xffffba56;
    private static void panel(GuiGraphics g,int x,int y,int w,int h){
        rounded(g,x,y,w,h,7,HUD);
    }
    private static void row(GuiGraphics g,int y,String label,String value,int color){
        g.drawString(font(),tr(label),10,y,GREY);
        g.drawString(font(),value,99-font().width(value),y,color);
    }

    private static void compass(GuiGraphics g,float angle){
        int mid=g.guiWidth()/2,r=Math.min(86,mid-107);
        rounded(g,mid-r,4,r*2,20,9,HUD);
        int heading=Math.floorMod(Math.round(angle),360);
        for(int mark=(int)Math.floor(angle/5)*5-60;mark<=angle+60;mark+=5){
            int x=mid+Math.round((mark-angle)*2);
            if(Math.abs(x-mid)>=r-6||Math.abs(x-mid)<17)continue;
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
        rounded(g,mid-15,5,31,12,5,0xff43321c);
        center(g,(heading<10?"00":heading<100?"0":"")+heading+"°",mid-15,6,30,AMBER);
        for(int k=0;k<4;k++)g.fill(mid-3+k,16+k,mid+4-k,17+k,AMBER);
    }

    // Short, split pitch bars leave the pilot's aiming point visible.
    private static void horizon(GuiGraphics g,Jet j){
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        if(y<100)return;
        int span=Math.min(61,x-97);
        float pitch=-j.getXRot();
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-j.roll));
        boolean full=net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson();
        int nearest=Math.round(pitch/10)*10;
        for(int mark=nearest-20;mark<=nearest+20;mark+=10){
            int dy=Math.round((pitch-mark)*2.5f);
            if((!full&&mark!=0)||Math.abs(dy)>34||Math.abs(mark)>90)continue;
            for(int sign:new int[]{-1,1}){
                int edge=sign*span,inner=sign*(mark==0?22:span-12);
                for(int d=1;d>=0;d--){
                    int color=d==0?WHITE:SHADOW;
                    if(mark<0){
                        for(int k=0;k<12;k+=6)g.fill(edge-sign*k,dy+d,edge-sign*(k+4),dy+d+1,color);
                    }else g.fill(inner,dy+d,edge,dy+d+1,color);
                    g.fill(edge,dy+d,edge+1,dy+d+(mark<0?-4:5),color);
                }
                if(mark!=0)g.drawCenteredString(font(),Integer.toString(Math.abs(mark)),edge+sign*9,dy-4,AMBER);
            }
        }
        g.pose().popPose();
    }

    private static final net.minecraft.resources.ResourceLocation SIGHT=FlightBlocks.id("textures/gui/sight.png");

    // The ring follows the virtual stick. The dot stays on the aircraft centreline.
    static void sight(GuiGraphics g,int mx,int my){
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(SIGHT,mx-12,my-12,24,24,0,0,96,96,128,96);
        g.blit(SIGHT,g.guiWidth()/2-4,g.guiHeight()/2-4,8,8,96,0,32,32,128,96);
        RenderSystem.disableBlend();
    }

    static void camera(GuiGraphics g,Weapon weapon,int altitude,long speed,long distance){
        int w=g.guiWidth(),h=g.guiHeight();
        g.fillGradient(0,0,w,69,0x64091423,0x00091423);
        panel(g,5,4,100,53);
        g.drawString(font(),name(weapon),10,8,AMBER);
        row(g,22,"alt",altitude+" "+tr("metres"),WHITE);
        if(speed>=0){
            row(g,33,"speed",speed+" "+tr("kmh"),WHITE);
            row(g,44,"dist",distance+" "+tr("metres"),WHITE);
        }
        for(int dx=-1;dx<=1;dx+=2)for(int dy=-1;dy<=1;dy+=2){
            int a=w/2+dx*54,b=h/2+dy*34;
            g.fill(a,b,a-dx*10,b+1,AMBER);
            g.fill(a,b,a+1,b-dy*10,AMBER);
        }
        g.drawCenteredString(font(),"[J]  "+tr("return"),w/2,h-21,WHITE);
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
                g.fill(px,top+14+i,px+4,top+18,loss>=100?0xff471e27:loss>=50?RED:AMBER);
            }
        }
        g.drawCenteredString(font(),Math.round(s.hull)+"%",left+17,top+40,s.hull<35?RED:WHITE);
    }

    private static void stores(GuiGraphics g,Avionics s,HudLayout ui){
        int y=ui.stripY()-22,w=ui.cell()-3;
        for(int i=0;i<ui.slots();i++){
            int x=ui.stripX()+ui.cell()*i+1;
            boolean selected=s.selected==i;
            int color=s.ammo[i]==0?RED:selected?AMBER:WHITE;
            rounded(g,x,y,w,29,6,selected?0xe3413020:HUD);
            if(selected)rounded(g,x+w/4,y,w/2,2,1,AMBER);
            int iw=Math.min(41,w-16);
            icon(g,s.slots[i].id,x+4,y+11-iw/8,iw,iw/4);
            right(g,""+s.ammo[i],x+w-4,y+7,color);
            String label=name(s.slots[i]);
            if(font().width(label)>w-4&&s.slots[i]==Weapon.STORM)label="Storm";
            center(g,label,x,y+18,w,color);
            if(selected&&s.cooldown>0)bar(g,x+5,y+26,w-10,1-s.cooldown/14f,AMBER);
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
        int x=ui.mapX()+2,y=ui.mapY()+2,side=ui.side()-5,range=Tactical.range;
        panel(g,x-5,y-17,side+10,side+22);
        HudTerrain.draw(g,j,x,y,side,range);
        g.fill(x,y,x+side,y+side,0x4d101824);
        g.renderOutline(x-1,y-1,side+2,side+2,0x99ffba56);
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
            int color=e.own()?AMBER:e.selectable()?RED:WHITE;
            g.fill(a-2,b-2,a+3,b+3,SHADOW);
            g.fill(a-1,b-1,a+2,b+2,color);
            if(e.kind()>=0)g.fill(a-3,b,a+4,b+1,color);
        }
        if(s.waypoint!=null)pin(g,x,y,side,range,s.waypoint.getX()-j.getX(),s.waypoint.getZ()-j.getZ(),AMBER);
        if(s.target!=null)pin(g,x,y,side,range,s.target.getX()-j.getX(),s.target.getZ()-j.getZ(),AMBER);
        double a=Math.toRadians(j.getYRot()),dx=-Math.sin(a),dz=Math.cos(a);
        for(int pass=1;pass>=0;pass--)for(int i=0;i<=7;i++)for(int sign=-1;sign<=1;sign+=2){
            int u=(int)Math.round(cx+dx*(5-i)+dz*i*.53*sign);
            int v=(int)Math.round(cy+dz*(5-i)-dx*i*.53*sign);
            g.fill(u-pass,v-pass,u+2+pass,v+2+pass,pass==0?WHITE:SHADOW);
        }
        g.drawString(font(),"[J]",x,y-12,AMBER);
        String scale=range+" "+tr("metres");
        g.drawString(font(),scale,x+side-font().width(scale),y-12,WHITE);
    }

    private static void dial(GuiGraphics g,boolean left,String label,String unit,int number){
        int x=left?7:g.guiWidth()-75,y=g.guiHeight()/2-17;
        rounded(g,x,y,68,34,10,HUD);
        int edge=left?x+66:x+1;
        g.fill(edge,y+6,edge+1,y+28,AMBER);
        for(int i=-3;i<=3;i++){
            int length=i==0?6:2;
            g.fill(edge,y+17+i*4,edge+(left?-length:length),y+18+i*4,i==0?AMBER:GREY);
        }
        center(g,tr(label)+" "+tr(unit),x+4,y+4,60,AMBER);
        g.pose().pushPose();
        g.pose().translate(x+34,y+16,0);
        g.pose().scale(1.5f,1.5f,1);
        g.drawCenteredString(font(),Integer.toString(number),0,0,WHITE);
        g.pose().popPose();
    }

    private static void gauge(GuiGraphics g,int x,String label,float fraction){
        int y=g.guiHeight()-24;
        rounded(g,x,y,78,19,6,HUD);
        g.drawString(font(),tr(label),x+5,y+4,WHITE);
        right(g,Math.round(fraction*100)+"%",x+73,y+4,WHITE);
        for(int i=0;i<14;i++){
            int u=x+5+i*5;
            g.fill(u,y+14,u+4,y+16,i<Math.round(fraction*14)?AMBER:0xff555962);
        }
    }

    private static void instruments(GuiGraphics g,Jet j){
        var s=j.systems;
        int x=7,y=g.guiHeight()/2-94;
        rounded(g,x,y,92,70,8,HUD);
        center(g,tr("gforce"),x+2,y+6,44,GREY);
        center(g,tr("bank"),x+46,y+6,44,GREY);
        center(g,Math.round(j.load*10)/10f+" G",x+2,y+17,44,AMBER);
        center(g,Math.round(j.roll)+"°",x+46,y+17,44,AMBER);
        g.fill(x+46,y+7,x+47,y+24,0x45ffffff);
        g.fill(x+7,y+29,x+85,y+30,0x45ffffff);
        text(g,tr("gear"),x+7,y+34,GREY);
        right(g,j.gear>=.99?tr("down"):j.gear<=.01?tr("up"):"…",x+85,y+34,WHITE);
        text(g,tr("flares"),x+7,y+45,GREY);
        right(g,""+s.flares,x+85,y+45,s.flares==0?AMBER:WHITE);
        text(g,tr("heat"),x+7,y+56,GREY);
        right(g,s.heat()+"°",x+85,y+56,s.hot()?RED:WHITE);
    }

    static void draw(GuiGraphics g,Jet j){
        var s=j.systems;
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2;
        boolean full=net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson();
        var ui=HudLayout.of(w,h,s.slots.length);
        horizon(g,j);
        compass(g,j.getYRot()+180);
        dial(g,true,"speed","kmh",j.speed());
        dial(g,false,"alt","metres",j.getBlockY());
        gauge(g,x-80,j.power>1?"burn":"power",j.power);
        gauge(g,x+2,"fuel",s.fuel/100f);
        if(full){
            instruments(g,j);
            damage(g,j);
            minimap(g,j,ui);
            stores(g,s,ui);
        }
        String warning=s.incoming>0?tr("incoming")+" [M]":s.hot()?tr("hot"):s.fuel<10?tr("fuel"):
            j.speed()<95&&!j.onGround()&&j.tickCount>15?tr("stall"):Math.abs(j.load)>6?tr("load"):"";
        if(!warning.isEmpty()){
            int r=font().width(warning)/2+9;
            rounded(g,x-r,28,2*r,15,7,0xe68c1923);
            g.drawCenteredString(font(),warning,x,32,WHITE);
        }
        if(Tactical.armed)g.drawCenteredString(font(),tr("camera")+" ...",x,45,AMBER);
        if(!full&&s.locked<0&&s.waypoint==null&&s.weapon()!=Weapon.STORM)return;
        int room=s.locked>=0||s.waypoint!=null||s.weapon()==Weapon.STORM?Math.clamp(x-108,90,145):90;
        panel(g,w-room-15,3,room+10,s.waypoint==null?41:53);
        right(g,FlightBlocks.NAMES[j.variant],w-10,8,AMBER);
        right(g,name(s.weapon())+"  ×"+s.ammo[s.selected],w-10,20,WHITE);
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
        status=fit(status,room);
        g.drawString(font(),status,w-10-font().width(status),32,s.locked>=0?AMBER:GREY);
        if(s.waypoint!=null){
            String distance=(int)j.position().distanceTo(s.waypoint.getCenter())+" "+tr("metres");
            String nav="NAV   "+Tactical.pos(s.waypoint)+"   "+distance;
            if(font().width(nav)>room)nav="NAV   "+distance;
            g.drawString(font(),nav,w-10-font().width(nav),44,AMBER);
        }
    }
}
