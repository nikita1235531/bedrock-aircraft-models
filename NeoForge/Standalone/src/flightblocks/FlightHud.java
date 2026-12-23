package flightblocks;

import static flightblocks.Deck.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class FlightHud {
    private static final int AMBER=0xffffba56;
    private static void row(GuiGraphics g,int y,String label,String value,int color){
        g.drawString(font(),tr(label),10,y,GREY);
        g.drawString(font(),value,99-font().width(value),y,color);
    }

    static void camera(GuiGraphics g,Weapon weapon,int altitude,long speed,long distance){
        int w=g.guiWidth(),h=g.guiHeight();
        g.fillGradient(0,0,w,69,0x64091423,0x00091423);
        rounded(g,5,4,100,53,7,0xd013171d);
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
        String perspective=Minecraft.getInstance().options.keyTogglePerspective.getTranslatedKeyMessage().getString();
        g.drawCenteredString(font(),fit("["+perspective+"]  "+tr("view")+"     [J]  "+tr("return"),w-16),w/2,h-21,WHITE);
    }

    static final int GREEN=0xff4bff68, MINT=0xffabefcf;
    private static final int[] PLANE={0,-10,2,-3,9,1,9,5,2,2,2,6,5,8,5,10,0,8,-5,10,-5,8,-2,6,-2,2,-9,5,-9,1,-2,-3,0,-10};

    private static void compass(HudInk p,HudLayout ui,float angle){
        int x=ui.width()/2,span=ui.compassHalf();
        for(int i=(int)Math.floor(angle/5)-6;i<=(int)Math.ceil(angle/5)+6;i++){
            float pos=x+(5*i-angle)*3.75f;
            if(Math.abs(pos-x)>span)continue;
            boolean major=i%2==0;
            p.stroke(pos,major?16:18,pos,21,WHITE);
            if(major)p.label(""+Math.floorMod(i/2,36),pos,6,.83f,WHITE);
        }
        p.stroke(x-3,27,x,24,WHITE);p.stroke(x,24,x+3,27,WHITE);
        p.box(x-15,29,30,13,WHITE);
        int heading=Math.floorMod(Math.round(angle),360);
        p.label((heading<10?"00":heading<100?"0":"")+heading,x,32,1,WHITE);
    }

    private static void sight(HudInk p,HudLayout ui,Jet j,HudLayout.Point lock){
        int x=ui.width()/2,y=ui.height()/2;
        boolean tracking=!j.systems.gunMode&&lock!=null&&!j.systems.weapon().ground();
        var s=j.systems;
        if(s.airSelected()){
            boolean ir=s.weapon().mode==Weapon.Mode.IR;
            int color=s.seeker.lost>0?RED:s.locked>=0?GREEN:GOLD;
            int required=s.seeker.duration(s.weapon().mode);
            String state=s.ammo[s.selected]==0?"noAmmo":s.seeker.lost>0?"lost":s.locked>=0?"locked":s.seeker.candidate>=0?"acquiring":"search";
            int bar=y+39;
            p.g.fill(x-56,bar-3,x+56,bar+12,0xb0111b24);
            p.label((ir?"IR":"RAD")+"  "+s.weapon().shortName()+"  "+tr(state),x,bar,.86f,color);
            if(s.seeker.progress>0)p.line(x-54,bar+10,x-54+108f*s.seeker.progress/required,bar+10,1.5f,color);
            if(s.locked<0&&s.ammo[s.selected]>0){
                if(ir)p.ring(x,y,27,color);
                else for(int i:new int[]{-1,1})for(int k:new int[]{-1,1}){
                    p.stroke(x+26*i,y+12*k,x+26*i,y+19*k,color);
                    p.stroke(x+26*i,y+19*k,x+18*i,y+19*k,color);
                }
            }
        }
        if(Pursuit.enabled){
            if(tracking&&Math.hypot(lock.x(),lock.y())>40){
                var tip=HudLayout.within(lock.x(),lock.y(),34);
                float dx=tip.x()/34,dy=tip.y()/34;
                for(int sign:new int[]{-1,1})
                    p.stroke(x+tip.x(),y+tip.y(),x+26*dx+5*sign*dy,y+26*dy-5*sign*dx,GOLD);
            }
            return;
        }
        var offset=tracking?HudLayout.within(lock.x(),lock.y(),6):
            HudLayout.within(Client.stickX()*7,4+Client.stickY()*7,6);
        float a=x+offset.x(),b=y+offset.y();
        p.ring(x,y,13,GREEN);
        int cue=tracking&&j.systems.weapon().mode==Weapon.Mode.IR?RED:GREEN;
        p.ring(a,b,6,cue);
        p.line(a-1,b,a+1,b,2,cue);
        if(tracking&&Math.hypot(lock.x(),lock.y())>14){
            float dx=offset.x()/6,dy=offset.y()/6;
            for(int k=-1;k<=1;k+=2)p.stroke(x+19*dx,y+19*dy,x+15*dx+k*3*dy,y+15*dy-k*3*dx,cue);
        }
    }

    private static void radar(HudInk p,HudLayout ui,Jet j){
        int side=ui.side(),l=ui.mapX(),t=ui.mapY(),x=l+side/2,y=t+side/2;
        int range=Tactical.range;
        p.g.fill(l,t,l+side,t+side,0x23112f32);
        for(int i=1;i<3;i++){
            int v=side*i/3;
            p.line(l+v,t,l+v,t+side,.8f,0x829fe6c8);
            p.line(l,t+v,l+side,t+v,.8f,0x829fe6c8);
        }
        p.box(l,t,side,side,MINT);
        double heading=Tactical.north?Math.toRadians(j.getYRot()+180):0;
        double sweep=heading+.65*Math.sin(j.level().getGameTime()*.105);
        for(int i=-8;i<=8;i++){
            double a=sweep+i*.009;
            p.line(x,y,x+(float)Math.sin(a)*side*.49f,y-(float)Math.cos(a)*side*.49f,.95f,0x2454e09e);
        }
        for(int sign=-1;sign<=1;sign+=2){
            double a=heading+sign*Math.PI/4;
            float dx=(float)Math.sin(a),dy=-(float)Math.cos(a);
            float max=(side*.5f-1)/Math.max(Math.abs(dx),Math.abs(dy));
            for(int r=4;r<max-3;r+=6)p.line(x+dx*r,y+dy*r,x+dx*(r+3),y+dy*(r+3),1.2f,0xb0a5edc7);
        }
        var s=j.systems;
        for(var e:s.contacts){
            if(e.id()==j.getId())continue;
            var pt=HudLayout.radar(e.x()-j.getX(),e.z()-j.getZ(),j.getYRot(),Tactical.north);
            boolean selected=e.id()==s.locked;
            float ratio=Math.max(Math.abs(pt.x()),Math.abs(pt.y()))/range;
            if(!selected&&ratio>1)continue;
            float scale=(side*.5f-5)/range/Math.max(1,ratio);
            float a=x+pt.x()*scale,b=y+pt.y()*scale;
            int color=selected?RED:e.own()?CYAN:GREEN;
            if(selected)p.diamond(a,b,4,color);
            else p.ring(a,b,e.kind()<0?1.6f:2.4f,color);
        }
        if(s.waypoint!=null)pin(p,j,s.waypoint,x,y,side,range);
        if(s.target!=null)pin(p,j,s.target,x,y,side,range);
        float dx=(float)Math.sin(heading),dy=-(float)Math.cos(heading);
        for(int k=-1;k<=1;k+=2)p.stroke(x+dx*4,y+dy*4,x-dx*2+k*dy*3,y-dy*2-k*dx*3,WHITE);
        p.label("RDR",l+8,t+side+6,.78f,MINT);
        p.label(Tactical.north?"N":"SRC",x-5,t+side+6,.78f,MINT);
        p.label(range+" M",l+side-13,t+side+6,.78f,MINT);
    }

    private static void pin(HudInk p,Jet j,net.minecraft.core.BlockPos pos,int x,int y,int side,int range){
        var pt=HudLayout.radar(pos.getX()-j.getX(),pos.getZ()-j.getZ(),j.getYRot(),Tactical.north);
        float scale=(side*.5f-4)/Math.max(range,Math.max(Math.abs(pt.x()),Math.abs(pt.y())));
        p.box(x+pt.x()*scale-2,y+pt.y()*scale-2,4,4,GOLD);
    }
    private static void dial(HudInk p,HudLayout ui,Jet j){
        int r=ui.dialRadius(),x=15+r,y=ui.height()-12-r;
        var s=j.systems;
        int col=s.hull<35?RED:s.hull<70?AMBER:GREEN;
        p.ring(x,y,r,col);
        p.ring(x,y,16,col);
        for(int i=0;i<12;i++){
            float a=(float)Math.sin(i*Math.PI/6),b=(float)Math.cos(i*Math.PI/6);
            p.stroke(x+a*r,y+b*r,x+a*(r-3),y+b*(r-3),col);
        }
        for(int i=2;i<PLANE.length;i+=2){
            int c=col;
            int side=PLANE[i]>0?1:0;
            if(Math.abs(PLANE[i])+Math.abs(PLANE[i-2])>10){
                for(int n=0;n<3;n++)if(WingDamage.lost(s.wings,side*3+n)>0)c=RED;
            }
            p.stroke(x+PLANE[i-2],y+PLANE[i-1],x+PLANE[i],y+PLANE[i+1],c);
        }
        p.label(FlightBlocks.NAMES[j.variant],x,y-r+8,.83f,col);
        p.label(Math.round(s.hull)+"%",x,y+r-15,.82f,col);
        for(int side=0;side<2;side++)if(s.engines.health(side)<100){
            int a=s.engines.single?x:x+(side==0?-5:5);
            int mark=s.engines.burning(side)?(j.tickCount%10<5?RED:GOLD):s.engines.offline(side)?RED:AMBER;
            p.line(a,y+4,a,y+10,3,mark);
            p.label((s.engines.single?"":side==0?"L ":"R ")+s.engines.health(side)+"%",x+(side==0?-26:26),y+18,.72f,mark);
        }
        for(int k=0;k<4;k++)if(s.health(k)<100){
            int a=x+(k==0?0:k==1?-8:k==2?8:0),b=y+(k==0?-6:k==3?6:1);
            p.line(a-2,b,a+2,b,4,DamageState.tint(s.health(k)/100f));
        }
    }

    private static void stores(HudInk p,HudLayout ui,Avionics s){

        int x=ui.stripX(),y=ui.stripY();
        if(s.jet.variant!=FlightBlocks.F16C){
            String hint=Tactical.keyLabel(89)+"  NEXT     "+Tactical.keyLabel(72)+"  GUN";
            if(font().width(hint)<148)p.label(hint,x+65,y-11,.8f,GREY);
        }
        if(s.bay.opening>0)p.label("BAY "+Math.round(100*s.bay.opening)+"%",x+70,y+4,.85f,AMBER);
        else if(s.jet.variant==FlightBlocks.F22&&!s.gunMode&&s.weapon()==Weapon.AIM9)
            p.label("AIM-9 ×"+s.selectedTotal(),x+73,y+4,.85f,WHITE);
        if(s.gunMode)p.box(x,y,130,17,WHITE);
        if(s.cannon.barrel.heat>0)p.line(x,y+17,x+1.3f*s.cannon.barrel.heat,y+17,2,s.cannon.barrel.heat>=80?RED:AMBER);
        int gun=s.rounds==0?RED:s.rounds<25?AMBER:WHITE;
        String keyName=Tactical.keyLabel(67);
        if(keyName.length()<=2)p.label(keyName,x-9,y+5,.85f,GREY);
        p.label(s.slots==Weapon.RAFALE?"30 M 791":"GUN",x+(s.slots==Weapon.RAFALE?43:26),y+4,1f,gun);
        String rounds=Integer.toString(s.rounds);
        p.label(rounds,x+125-font().width(rounds)*.58f,y+4,1.16f,gun);
        y+=21;
        for(int i=0;i<=s.slots.length;i++,y+=21){
            boolean flares=i==s.slots.length;
            if(s.jet.variant==FlightBlocks.F16C&&!flares)continue;
            int count=flares?s.flares:s.ammo[i];
            int color=count==0?RED:WHITE;
            if(!s.gunMode&&i==s.selected){
                p.g.fill(x,y,x+130,y+17,0x241c2a35);
                p.box(x,y,130,17,WHITE);
                for(int k=0;k<4;k++)p.line(x+6+k,y+5+k,x+6+k,y+12-k,1,WHITE);
                if(s.cooldown>0)p.line(x,y+17,x+130*(1-s.cooldown/14f),y+17,2,AMBER);
            }
            int key=flares?77:s.slots[i]==Weapon.KAB500?44:Weapon.shortcut(s.jet.variant,82)==i?82:Weapon.shortcut(s.jet.variant,84,s.gunMode?-1:s.selected,s.ammo)==i?84:0;
            if(key!=0){
                String hint=Tactical.keyLabel(key);
                if(hint.length()<=2)p.label(hint,x-9,y+5,.85f,!s.gunMode&&i==s.selected?WHITE:GREY);
            }
            String label=flares?"FLR":storeName(s,i);
            p.label(label,x+16+font().width(label)*.51f,y+4,1.02f,color);
            if(!flares && !s.slots[i].ground()&&s.slots[i]!=Weapon.MICA)
                p.label(s.slots[i].mode.name(),x+73,y+5,.84f,!s.gunMode&&i==s.selected?WHITE:GREY);
            String n=""+count;
            p.label(n,x+125-font().width(n)*.58f,y+4,1.16f,color);
        }
    }
    private static void tape(HudInk p,int x,int y,int sign,int value,int step,String unit){
        int base=Math.floorDiv(value,step);
        for(int i=base-4;i<=base+4;i++){
            int dy=Math.round(12f*(value-i*step)/step);
            if(Math.abs(dy)<11||Math.abs(dy)>44)continue;
            int n=(i&1)==0?9:5;
            p.stroke(x,y+dy,x+sign*n,y+dy,WHITE);
            if(n==9)p.label(""+(i*step),x+sign*25,y+dy-3,.74f,WHITE);
        }
        int cx=x+sign*21;
        p.g.fill(cx-21,y-9,cx+21,y+9,0xc0081620);
        p.box(cx-21,y-9,42,18,CYAN);
        p.label(""+value,cx,y-5,1.15f,WHITE);
        p.label(unit,cx,y+51,.77f,CYAN);
    }
    private static void data(HudInk p,HudLayout ui,Jet j){
        var s=j.systems;
        var v=Jet.attitude(j.getYRot(),j.getXRot(),j.roll).transformInverse(j.flightVelocity().toVector3f());
        int aoa=v.length()<.05f?0:Math.round((float)Math.toDegrees(Math.atan2(-v.y,-v.z)));
        String line="SPD "+j.speed()+"   ALT "+j.getBlockY()+"   G "+(Math.round(j.load*10)/10f)
            +"   AOA "+aoa+"°   THR "+Math.round(j.power*100)+"%   FUEL "+Math.round(s.fuel)+"%";
        if(Pursuit.enabled){
            int span=Math.min(ui.width()/5,157);
            tape(p,ui.width()/2-span,ui.height()/2,-1,j.speed(),10,"KM/H");
            tape(p,ui.width()/2+span,ui.height()/2,1,j.getBlockY(),20,"ALT M");
            line=line.substring(line.indexOf("G "));
        }
        float scale=Math.min(1.17f,ui.telemetryWidth()/(float)font().width(line));
        int x=ui.width()/2,y=ui.height()-24;
        if(scale<.9f){
            int cut=line.indexOf("AOA");
            p.label(line.substring(0,cut).trim(),x,y-8,1,WHITE);
            p.label(line.substring(cut),x,y+5,1,WHITE);
        }else p.label(line,x,y,scale,WHITE);
        String extra=j.gear>.02?tr("gear")+" "+(j.gear>.98?tr("down"):"..."):"";
        if(s.flaps>0)extra+="   FLAPS "+Math.round(s.flaps*100)+"%";
        if(s.heat()>0)extra+="   "+tr("heat")+" "+s.heat()+"°";
        if(!extra.isEmpty())p.label(extra.trim(),x,y-24,.9f,s.heat()>70?AMBER:WHITE);
    }

    private static int activeJet=-1,started=-100;
    private static boolean running;
    private static void messages(HudInk p,HudLayout ui,Jet j){
        var s=j.systems;
        int x=ui.width()/2;
        if(activeJet!=j.getId()){activeJet=j.getId();running=false;started=-100;}
        if(!running&&j.power>.01f)started=j.tickCount;
        running=j.power>.01f;
        String warning=s.incoming>0?tr("incoming")+(s.incomingIR>0?" IR":" SARH"):s.hot()?tr("hot"):s.fuel<10?tr("fuel"):
            j.speed()<95&&!j.onGround()&&j.tickCount>15?tr("stall"):Math.abs(j.load)>6?tr("load"):"";
        if(s.engines.fire()){
            String side=s.engines.burning(0)?(s.engines.burning(1)?"L+R":"L"):"R";
            String fire=tr("engine_fire")+(s.engines.single?"":" "+side)+(s.engines.charges>0?" ["+Tactical.keyLabel(66)+"]":"");
            if(s.incoming>0)p.label(fire,x,82,1.1f,RED);
            else warning=fire;
        }
        boolean start=warning.isEmpty()&&running&&j.tickCount-started<45;
        if(start)warning=tr("engines");
        if(!warning.isEmpty()){
            int r=Math.min(ui.compassHalf(),Math.max(85,font().width(warning)/2+16));
            p.g.fill(x-r,54,x+r,76,start?0x9b131d27:0xbc5f181b);
            p.line(x-r,54,x+r,54,1,WHITE);
            p.line(x-r,76,x+r,76,1,WHITE);
            p.label(warning,x,60,Math.min(1.24f,(2*r-8f)/font().width(warning)),start?WHITE:GOLD);
        }
        if(s.damage.lost()!=0)p.label(tr("tail_lost"),15+ui.dialRadius(),ui.height()-2*ui.dialRadius()-61,.78f,RED);
        if(!s.engines.fire()&&(s.engines.offline(0)||s.engines.offline(1))){
            String side=s.engines.offline(0)?(s.engines.offline(1)?"L+R":"L"):"R";
            p.label(tr("engine_out")+(s.engines.single?"":" "+side),x,96,1,RED);
        }
        if(WingDamage.missing(s.wings,0)||WingDamage.missing(s.wings,1)){
            String side=WingDamage.missing(s.wings,0)?(WingDamage.missing(s.wings,1)?"L+R":"L"):"R";
            p.label(tr("wing_lost")+" "+side,15+ui.dialRadius(),ui.height()-2*ui.dialRadius()-49,.85f,RED);
        }
        if(s.tracked>0||s.incoming>0){
            int left=15+ui.dialRadius(),top=ui.height()-2*ui.dialRadius()-35;
            p.g.fill(left-28,top,left+28,top+14,0x99061217);
            p.box(left-28,top,56,14,GREEN);
            p.label(s.incoming>0?"LAUNCH":"TRACK",left,top+3,1,GREEN);
            if(s.incomingIR>0&&s.flares>0)
                p.label("PRESS "+Tactical.keyLabel(77)+" TO FLARE",x,ui.height()/2+47,1.08f,AMBER);
        }
        if(Tactical.armed)p.label(tr("camera")+" ...",x,82,1,AMBER);
        if(!s.gunMode&&s.weapon().ground()&&s.target!=null)p.label("XYZ   "+Tactical.pos(s.target),ui.width()-85,ui.stripY()-14,.85f,GOLD);
        if(s.waypoint!=null)p.label("NAV   "+HudContacts.distance(j.position().distanceTo(s.waypoint.getCenter())),ui.width()-85,ui.stripY()-27,.85f,GOLD);
    }

    static void draw(GuiGraphics g,Jet j){
        var ui=HudLayout.of(g.guiWidth(),g.guiHeight(),j.systems.slots.length);
        var p=new HudInk(g);
        g.pose().pushPose();
        try{
            g.pose().scale(g.guiWidth()/(float)ui.width(),g.guiHeight()/(float)ui.height(),1);
            WarningDisplay.draw(p,ui,j);
            var lock=HudContacts.draw(p,ui,j);
            compass(p,ui,j.getYRot()+180);
            radar(p,ui,j);
            dial(p,ui,j);
            data(p,ui,j);
            stores(p,ui,j.systems);
            messages(p,ui,j);
            Briefing.status(p,ui,j.systems.mission.run);
            if(j.getFirstPassenger()==net.minecraft.client.Minecraft.getInstance().player){
                sight(p,ui,j,lock);
                HudContacts.gunSight(p,ui,j);
            }
        }finally{g.pose().popPose();}
    }
}
