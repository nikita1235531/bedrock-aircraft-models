package flightblocks;

import static flightblocks.Deck.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class FlightHud {
    private static final int AMBER=GOLD;
    private static void row(GuiGraphics g,int y,String label,String value,int color){
        g.drawString(font(),tr(label),10,y,GREY);
        g.drawString(font(),value,99-font().width(value),y,color);
    }

    static void camera(GuiGraphics g,Weapon weapon,int altitude,long speed,long distance){
        int w=g.guiWidth(),h=g.guiHeight();
        box(g,5,4,100,53,GLASS,LINE);
        g.fill(6,5,8,19,AMBER);
        g.fill(9,18,101,19,LINE);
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

    static final int TRACK=0xff86cf63, SEEK=0xffe2503f;
    static final int GREEN=0xffa4cf8a, MINT=0xffc9cfd2;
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
            var weapon=s.weapon();
            int count=s.selectedTotal();
            boolean empty=count==0,lost=s.seeker.lost>0,held=s.locked>=0;
            boolean acquiring=s.seeker.candidate>=0&&!held&&!lost;
            String state=empty?"noAmmo":lost?"lost":held?"locked":acquiring?"acquiring":"search";
            boolean infrared=weapon.mode==Weapon.Mode.IR;
            int color=empty||lost?RED:held?(infrared?SEEK:TRACK):acquiring?GOLD:WHITE;
            if(!empty){
                if(infrared){
                    float radius=Math.min(.402f*ui.width(),.714f*ui.height());
                    p.ring(x,y,radius,held?SEEK:WHITE);
                    if(!held&&!lost){
                        float progress=Math.clamp(s.seeker.progress/(float)s.seeker.duration(weapon.mode),0f,1f);
                        var center=tracking?HudLayout.within(lock.x(),lock.y(),radius-16):new HudLayout.Point(0,0);
                        p.ring(x+center.x(),y+center.y(),14-4*progress,WHITE);
                    }
                }else if(!tracking){
                    p.box(x-13,y-13,26,26,WHITE);
                }
                p.ring(x,y,6,TRACK);
                p.line(x-1,y,x+1,y,2,TRACK);
            }
            int bar=ui.height()/2+Math.min(89,ui.height()/6);
            p.label(weapon.seekerName()+"  "+weapon.label+"  ×"+count,x,bar,.94f,WHITE);
            p.label(tr(state),x,bar+11,.86f,color);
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
        if(s.airSelected())return;
        var offset=tracking?HudLayout.within(lock.x(),lock.y(),6):
            HudLayout.within(Client.stickX()*7,4+Client.stickY()*7,6);
        float a=x+offset.x(),b=y+offset.y();
        if(!s.airSelected())p.ring(x,y,13,GREEN);
        int cue=tracking&&j.systems.weapon().mode==Weapon.Mode.IR?RED:GREEN;
        if(!s.airSelected())p.ring(a,b,6,cue);
        p.line(a-1,b,a+1,b,2,cue);
        if(tracking&&Math.hypot(lock.x(),lock.y())>14){
            float dx=offset.x()/6,dy=offset.y()/6;
            for(int k=-1;k<=1;k+=2)p.stroke(x+19*dx,y+19*dy,x+15*dx+k*3*dy,y+15*dy-k*3*dx,cue);
        }
    }

    private static void radar(HudInk p,HudLayout ui,Jet j){
        int side=ui.side(),l=ui.mapX(),t=ui.mapY(),x=l+side/2,y=t+side/2;
        var mark=j.systems.target;
        int range=mark==null?Tactical.range:FlightScale.radarScale(Tactical.range,
            mark.getX()+.5-j.getX(),mark.getZ()+.5-j.getZ());
        p.g.fill(l,t,l+side,t+side,0x5a0d0f10);
        for(int i=1;i<3;i++){
            int v=side*i/3;
            p.line(l+v,t,l+v,t+side,.8f,0x60a4aaae);
            p.line(l,t+v,l+side,t+v,.8f,0x60a4aaae);
        }
        p.box(l,t,side,side,MINT);
        double heading=Tactical.north?Math.toRadians(j.getYRot()+180):0;
        double sweep=heading+.65*Math.sin(j.level().getGameTime()*.105);
        for(int i=-8;i<=8;i++){
            double a=sweep+i*.009;
            p.line(x,y,x+(float)Math.sin(a)*side*.49f,y-(float)Math.cos(a)*side*.49f,.95f,0x2ab4c8a0);
        }
        for(int sign=-1;sign<=1;sign+=2){
            double a=heading+sign*Math.PI/4;
            float dx=(float)Math.sin(a),dy=-(float)Math.cos(a);
            float max=(side*.5f-1)/Math.max(Math.abs(dx),Math.abs(dy));
            for(int r=4;r<max-3;r+=6)p.line(x+dx*r,y+dy*r,x+dx*(r+3),y+dy*(r+3),1.2f,0xa0c4cacd);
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
        var pt=HudLayout.radar(pos.getX()+.5-j.getX(),pos.getZ()+.5-j.getZ(),j.getYRot(),Tactical.north);
        float scale=(side*.5f-4)/Math.max(range,Math.max(Math.abs(pt.x()),Math.abs(pt.y())));
        float tx=x+pt.x()*scale,ty=y+pt.y()*scale;
        int color=GOLD;
        if(pos.equals(j.systems.target)&&!j.systems.gunMode&&LaunchCourse.required(j.systems.weapon())){
            if(LaunchCourse.aligned(LaunchCourse.correction(j,pos)))color=GREEN;
            p.stroke(x,y,tx,ty,color);
        }
        p.box(tx-2,ty-2,4,4,color);
    }
    private static void dial(HudInk p,HudLayout ui,Jet j){
        int r=ui.dialRadius(),x=15+r,y=ui.height()-12-r;
        var s=j.systems;
        int col=s.hull<35?RED:s.hull<70?AMBER:TRACK;
        p.ring(x,y,r,col);
        p.ring(x,y,16,col);
        for(int i=0;i<12;i++){
            float a=(float)Math.sin(i*Math.PI/6),b=(float)Math.cos(i*Math.PI/6);
            p.stroke(x+a*r,y+b*r,x+a*(r-3),y+b*(r-3),col);
            boolean incoming=(s.scope.mask&(1<<(12+i)))!=0;
            if(incoming||(s.scope.mask&(1<<i))!=0){
                int tint=incoming?SEEK:TRACK;
                for(int d=18;d<r-8;d+=5)
                    p.stroke(x+a*d,y-b*d,x+a*(d+3),y-b*(d+3),tint);
                p.ring(x+a*(r-6),y-b*(r-6),3,tint);
            }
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

    private static long boarded;
    static void board(){boarded=System.nanoTime();}
    private static void stores(HudInk p,HudLayout ui,Avionics s){

        int x=ui.stripX(),y=ui.stripY();
        String controls=Tactical.keyLabel(89)+"  NEXT     "+Tactical.keyLabel(72)+"  GUN";
        p.label(controls,x+65,ui.controlsY(),HudLayout.fitStrip(font().width(controls),.8f),GREY);
        if(!s.gunMode&&s.weapon().ground()&&s.target!=null){
            String xyz="XYZ   "+Tactical.pos(s.target);
            p.label(xyz,x+65,ui.coordinatesY(),HudLayout.fitStrip(font().width(xyz),.85f),GOLD);
        }
        if(s.waypoint!=null)p.label("NAV   "+HudContacts.distance(s.jet.position().distanceTo(s.waypoint.getCenter())),
            x+65,ui.navigationY(),.85f,GOLD);
        if(s.bay.opening>0)p.label("BAY "+Math.round(100*s.bay.opening)+"%",x+65,ui.bayY(),.85f,AMBER);
        else if(s.jet.variant==FlightBlocks.F22&&!s.gunMode&&s.weapon().mode==Weapon.Mode.IR)
            p.label(s.weapon().label+" ×"+s.selectedTotal(),x+65,ui.bayY(),.85f,WHITE);
        if(s.gunMode)p.box(x,y,130,17,WHITE);
        if(s.cannon.barrel.heat>0)p.line(x,y+17,x+1.3f*s.cannon.barrel.heat,y+17,2,s.cannon.barrel.heat>=80?RED:AMBER);
        int gun=s.rounds==0?RED:s.rounds<25?AMBER:WHITE;
        String keyName=Tactical.keyLabel(67);
        if(keyName.length()<=2)p.label(keyName,x-9,y+5,.85f,GREY);
        p.label(s.jet.variant==FlightBlocks.RAFALE?"30 M 791":"GUN",x+(s.jet.variant==FlightBlocks.RAFALE?43:26),y+4,1f,gun);
        String rounds=Integer.toString(s.rounds);
        p.label(rounds,x+125-font().width(rounds)*.58f,y+4,1.16f,gun);
        y+=21;
        for(int i=0;i<=s.slots.length;i++,y+=21){
            boolean flares=i==s.slots.length;
            int count=flares?s.flares:s.ammo[i];
            int color=count==0?RED:WHITE;
            if(flares){
                int age=s.jet.tickCount-s.jet.lastFlare;
                if(age>=0&&age<FlarePath.BURN){
                    p.g.fill(x,y,x+130,y+17,0x823a2c14);
                    p.line(x,y+17,x+130f*(1-age/(float)FlarePath.BURN),y+17,2,AMBER);
                    p.label(">>>",x+72,y+4,1f,AMBER);
                    if(count>0)color=AMBER;
                }
            }
            if(!s.gunMode&&i==s.selected){
                p.g.fill(x,y,x+130,y+17,0x6a141617);
                p.box(x,y,130,17,WHITE);
                for(int k=0;k<4;k++)p.line(x+6+k,y+5+k,x+6+k,y+12-k,1,WHITE);
                if(s.cooldown>0)p.line(x,y+17,x+130*(1-s.cooldown/14f),y+17,2,AMBER);
            }
            int key=flares?77:s.slots[i]==Weapon.KH69?44:s.slots[i].ground()?0:s.shortcut(82)==i?82:s.shortcut(84)==i?84:0;
            if(key!=0){
                String hint=Tactical.keyLabel(key);
                if(hint.length()<=2)p.label(hint,x-9,y+5,.85f,!s.gunMode&&i==s.selected?WHITE:GREY);
            }
            String label=flares?"FLR":storeName(s,i);
            p.label(label,x+16+font().width(label)*.51f,y+4,1.02f,color);
            if(!flares && !s.slots[i].ground()&&s.slots[i]!=Weapon.MICA)
                p.label(s.slots[i].seekerName(),x+73,y+5,.84f,!s.gunMode&&i==s.selected?WHITE:GREY);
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
        p.g.fill(cx-21,y-9,cx+21,y+9,GLASS);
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
        String warning=s.incoming>0?tr("incoming")+(s.incomingIR>0?" IR":s.activeThreat?" ARH":" SARH"):s.hot()?tr("hot"):s.fuel<10?tr("fuel"):
            j.speed()<FlightProfile.of(j.variant).warning(j.gear)&&!j.onGround()&&j.tickCount>15?tr("stall"):j.load>.93f*FlightProfile.of(j.variant).maxLoad()||j.load<-2?tr("load"):"";
        if(s.blaze.burning()){
            var b=s.blaze;
            String where=b.burning(Blaze.BODY)?tr("fire_tank"):b.burning(0)&&b.burning(1)?tr("fire_wings"):tr(b.burning(0)?"fire_left":"fire_right");
            float worst=Math.max(b.fire[Blaze.BODY],Math.max(b.fire[0],b.fire[1]));
            String text=where+" "+Math.round(worst)+"%"+(s.engines.charges>0?" ["+Tactical.keyLabel(66)+"]":"");
            if(worst<60||j.tickCount%10<6)p.label(text,x,s.engines.fire()?58:70,1,worst<45?GOLD:RED);
        }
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
            p.g.fill(x-r,54,x+r,76,start?GLASS:0xc05a1c18);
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
        if(s.tracked>0||s.incoming>0||s.scope.mask!=0){
            int left=15+ui.dialRadius(),top=ui.height()-2*ui.dialRadius()-35;
            boolean launch=s.incoming>0||(s.scope.mask>>>12)!=0;
            int tint=launch?SEEK:TRACK;
            int half=launch?26:19;
            p.g.fill(left-half,top,left+half,top+14,GLASS);
            p.box(left-half,top,half*2,14,tint);
            p.label(launch?"MISSILE":"TRACK",left,top+3,1,tint);
            if(s.incoming>0){
                double a=Math.toRadians(s.threatAngle-j.getYRot());
                float dx=(float)Math.sin(-a),dy=-(float)Math.cos(a);
                int y=ui.height()/2;
                for(int k=-1;k<=1;k+=2)p.line(x+dx*86,y+dy*86,x+dx*75+k*dy*6,y+dy*75-k*dx*6,2,RED);
                p.label(s.incomingIR>0?Tactical.keyLabel(77)+"  FLR ×"+s.flares:Tactical.keyLabel(59)+"  CHF ×"+s.chaff,
                    x,y+100,1,AMBER);
            }
        }
        if(Tactical.armed)p.label(tr("camera")+" ...",x,82,1,AMBER);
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
            if(!j.systems.gunMode&&LaunchCourse.required(j.systems.weapon())&&j.systems.target!=null){
                double delta=LaunchCourse.correction(j,j.systems.target);
                if(Double.isFinite(delta)){
                    float center=ui.width()/2;
                    float offset=Math.clamp((float)delta*3.75f,-ui.compassHalf()+4f,ui.compassHalf()-4f);
                    int color=LaunchCourse.aligned(delta)?GREEN:GOLD;
                    p.stroke(center,24,center+offset,24,color);
                    p.diamond(center+offset,24,3,color);
                    if(!LaunchCourse.aligned(delta)){
                        String deg=Math.round(Math.abs(delta))+"°";
                        p.label(delta<0?"< "+deg:deg+" >",center+Math.copySign(42f,offset),32,.92f,color);
                    }
                }
            }
            radar(p,ui,j);
            dial(p,ui,j);
            data(p,ui,j);
            // Slide the equipment strip only. Targeting cues stay screen-aligned.
            float remaining=Math.clamp(1-(System.nanoTime()-boarded)/300000000f,0f,1f);
            g.pose().pushPose();
            g.pose().translate(22*remaining*remaining,0,0);
            stores(p,ui,j.systems);
            g.pose().popPose();
            messages(p,ui,j);
            p.label(Tactical.keyLabel(59)+"  CHF ×"+j.systems.chaff,ui.width()-75,ui.height()-13,.82f,WHITE);
            if(j.systems.review>0)Miniatures.review(g,p,ui,j.systems);
            Briefing.status(p,ui,j.systems.mission.run);
            if(j.getFirstPassenger()==net.minecraft.client.Minecraft.getInstance().player){
                sight(p,ui,j,lock);
                if(!j.systems.airSelected())HudContacts.gunSight(p,ui,j);
            }
        }finally{g.pose().popPose();}
    }
}
