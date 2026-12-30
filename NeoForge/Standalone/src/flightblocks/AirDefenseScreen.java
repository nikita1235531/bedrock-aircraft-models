package flightblocks;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import static flightblocks.FleetScope.*;

/** Operator console of an air defence vehicle: plan view, height view, track list and fire control. */
final class AirDefenseScreen extends Screen {
    private static final int[] SCALES=FleetScope.SCALES;
    private static final int PANEL=0xff1b1d1f,FIELD=0xff232629,BUTTON=0xff2a2d30,HOVER=0xff3a3e42,DARK=0xff141617;
    private final Vehicle station;
    private int scale=-1,panel,span,cx,cy,radius,strip,camX,camY,camW,camH,listTop,rows,page,filter;
    private Button fire;
    /** The scale follows the target until the operator picks one. */
    private boolean chosen;
    AirDefenseScreen(Vehicle v){super(v.getName());station=v;}
    private static Component tr(String key,Object... args){return Component.translatable("flightblocks.sam."+key,args);}
    @Override public boolean isPauseScreen(){return false;}
    private double range(){return SCALES[scale];}
    private void send(int action){PacketDistributor.sendToServer(new Fleet.Console(station.getId(),action,station.target()));}
    private boolean launcher(){return station.slots()>0;}

    private Button key(Component label,int x,int y,int w,int code,Runnable action){
        return addRenderableWidget(new Button(x,y,w,16,label,b->action.run(),s->s.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float t){
                boolean live=code<3?station.fireMode()==code:code==4?station.deploying():code==5&&station.powered()||code>=10&&code-10==filter;
                boolean red=code==3&&active;
                int fill=red?RED:live?OCHRE:isHoveredOrFocused()&&active?HOVER:BUTTON;
                g.fill(getX(),getY(),getX()+getWidth(),getY()+16,fill);
                boolean ink=live||red;
                g.drawString(font,getMessage(),getX()+(getWidth()-font.width(getMessage()))/2,getY()+4,ink?DARK:active?WHITE:0xff6b7074,!ink);
            }
        });
    }
    @Override protected void init(){
        if(scale<0){scale=0;while(scale<SCALES.length-1&&SCALES[scale]<FleetScope.fit(station))scale++;}
        int pw=Math.clamp(width*36/100,150,214);
        panel=width-pw;span=pw-16;strip=Math.clamp(height/6,34,64);
        radius=Math.max(30,Math.min((panel-20)/2,(height-strip-58)/2));
        cx=panel/2;cy=26+radius+4;
        camW=0;
        if(launcher()){
            // The camera stands beside the plan view. Where there is no room the circle gives way.
            int want=Math.clamp(panel*42/100,84,230);
            radius=Math.max(30,Math.min(radius,(panel-want-24)/2));
            cx=8+radius;cy=30+(height-strip-46)/2;
            camX=2*radius+16;camW=panel-camX-8;camH=Math.min(height-strip-44,camW*4/5);camY=cy-camH/2;
        }
        int x=panel+8,y=28,third=(span-4)/3;
        key(tr("deploy"),x,y,(span-2)/2,4,()->send(4));
        key(tr("radar"),x+(span-2)/2+2,y,span-(span-2)/2-2,5,()->send(5));
        y+=20;
        key(tr("manual"),x,y,third,0,()->send(0));
        if(launcher())key(tr("assist"),x+third+2,y,third,1,()->send(1));
        key(tr(launcher()?"auto":"scan"),x+2*(third+2),y,span-2*(third+2),2,()->send(2));
        y+=22;
        String[] names={"all","aircraft","missiles"};
        for(int i=0;i<3;i++){
            int n=i;
            key(tr(names[i]),x+i*(third+2),y,i==2?span-2*(third+2):third,10+i,()->{filter=n;page=0;});
        }
        listTop=y+20;
        rows=Math.max(1,(height-listTop-(launcher()?132:92))/18);
        if(launcher())fire=key(tr("fire"),x,height-40,span,3,()->send(3));
        key(tr("close"),x,height-20,span,-1,this::onClose);
        key(Component.literal("-"),8,5,16,-1,()->{chosen=true;scale=Math.min(SCALES.length-1,scale+1);});
        key(Component.literal("+"),26,5,16,-1,()->{chosen=true;scale=Math.max(0,scale-1);});
        tick();
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=station||station.isRemoved()){onClose();return;}
        if(!chosen){scale=0;while(scale<SCALES.length-1&&SCALES[scale]<FleetScope.fit(station))scale++;}
        if(fire!=null){
            var t=FleetScope.track(station,station.target());
            fire.active=station.armed()&&t!=null&&!station.waiting()&&station.rounds()>0&&!t.friend();
        }
    }
    private List<AirDefense.Track> list(){
        var all=new ArrayList<AirDefense.Track>();
        for(var t:FleetScope.tracks(station))
            if(filter==0||filter==1&&!t.missile()||filter==2&&t.missile())all.add(t);
        all.sort(Comparator.comparingDouble(t->t.pos().distanceToSqr(station.position())));
        return all;
    }
    private void pick(AirDefense.Track t,boolean shoot){
        if(t.friend())return;
        if(shoot&&t.id()==station.target()&&launcher()){send(3);return;}
        PacketDistributor.sendToServer(new Fleet.Pick(station.getId(),t.id()));
    }
    /** Left button locks a track, right button fires at the locked one. */
    @Override public boolean mouseClicked(double x,double y,int button){
        if(super.mouseClicked(x,y,button))return true;
        if(button>1)return false;
        if(x>=panel&&y>=listTop&&y<listTop+rows*18){
            int i=page*rows+(int)(y-listTop)/18;
            var all=list();
            if(i<all.size())pick(all.get(i),button==1);
            return true;
        }
        AirDefense.Track near=null;
        double best=11;
        for(var t:list()){
            Vec3 p=FleetScope.at(t,0).subtract(station.position());
            double d=Math.hypot(cx+p.x*radius/range()-x,cy+p.z*radius/range()-y);
            if(d<best){best=d;near=t;}
        }
        if(near!=null){pick(near,button==1);return true;}
        if(button==1&&x<panel&&launcher()&&station.target()>=0){send(3);return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(x<panel)chosen=true;
        if(x<panel)scale=Math.clamp(scale-(int)Math.signum(dy),0,SCALES.length-1);
        else page=Math.clamp(page-(int)Math.signum(dy),0,Math.max(0,(list().size()-1)/rows));
        return true;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        switch(code){
            case org.lwjgl.glfw.GLFW.GLFW_KEY_R -> send(5);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_G -> send(4);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_V -> send(station.auto()?0:2);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_Z -> onClose();
            default -> {return super.keyPressed(code,scan,mods);}
        }
        return true;
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,DARK);
        g.fill(panel,24,width,height,PANEL);
        FleetScope.draw(g,station,cx,cy,radius,range(),true,partial);
        for(int i=1;i<=4;i++)g.drawString(font,""+Math.round(range()*i/4),cx+3,cy+radius*i/4-9,0xff6b7074,false);
        String off=!station.healthy()?"broken":station.lift()<40?"folded":!station.armed()?"silent":null;
        if(off!=null){
            var text=tr(off);
            int w=font.width(text)/2+8;
            g.fill(cx-w,cy-9,cx+w,cy+10,0xf0141617);g.renderOutline(cx-w,cy-9,2*w,19,OCHRE);
            g.drawCenteredString(font,text,cx,cy-4,OCHRE);
        }
        heights(g,partial);
        if(camW>0){
            g.drawString(font,Component.translatable("flightblocks.camera.title"),camX,camY-11,GREY,false);
            TargetCamera.draw(g,station,camX,camY,camW,camH,partial);
        }
        g.fill(0,23,width,24,OCHRE);
        g.drawString(font,tr("range",(int)range()),48,9,GREY,false);
        g.drawString(font,font.plainSubstrByWidth(title.getString(),span),panel+8,9,WHITE,false);
        tracks(g,mx,my,partial);
        card(g,partial);
    }
    /** Side view: distance to the right, height upwards, with the engagement zone. */
    private void heights(GuiGraphics g,float partial){
        int x=10,y=height-strip-6,w=panel-20,h=strip;
        double top=range()<=512?256:range()<=3500?512:1024;
        g.fill(x,y,x+w,y+h,FIELD);
        for(int i=1;i<4;i++)g.fill(x+w*i/4,y,x+w*i/4+1,y+h,GRID);
        g.fill(x,y+h/2,x+w,y+h/2+1,GRID);
        g.drawString(font,"+"+(int)top,x+2,y+2,0xff6b7074,false);
        var spec=station.air.spec;
        if(spec.reach()>0&&spec.reach()<range()){
            int a=x+(int)(spec.reach()*w/range());
            for(int i=y;i<y+h;i+=4)g.fill(a,i,a+1,i+2,0xb0d2a550);
        }
        for(var t:list()){
            Vec3 p=FleetScope.at(t,partial).subtract(station.position());
            double d=p.horizontalDistance();
            if(d>range())continue;
            int a=x+(int)(d*w/range()),b=y+h-3-(int)(Math.clamp(p.y,0,top)*(h-6)/top),color=FleetScope.color(station,t);
            g.fill(a-1,b-1,a+2,b+2,color);
            if(t.id()==station.target())g.renderOutline(a-3,b-3,7,7,RED);
        }
    }
    private void tracks(GuiGraphics g,int mx,int my,float partial){
        var all=list();
        page=Math.clamp(page,0,Math.max(0,(all.size()-1)/rows));
        int x=panel+8;
        if(all.isEmpty())g.drawString(font,tr("none"),x,listTop+5,0xff6b7074,false);
        for(int row=0;row<rows&&page*rows+row<all.size();row++){
            var t=all.get(page*rows+row);
            int y=listTop+row*18,color=FleetScope.color(station,t);
            boolean chosen=t.id()==station.target();
            g.fill(x,y,x+span,y+16,chosen?0xff40241f:mx>=x&&my>=y&&my<y+16?HOVER:FIELD);
            g.fill(x,y,x+2,y+16,color);
            String far=Math.round(t.pos().distanceTo(station.position()))+" m";
            g.drawString(font,font.plainSubstrByWidth(FleetScope.name(t).getString(),span-font.width(far)-14),x+6,y+4,color,false);
            g.drawString(font,far,x+span-font.width(far)-4,y+4,WHITE,false);
        }
        int pages=(all.size()-1)/rows+1;
        if(pages>1)g.drawString(font,(page+1)+" / "+pages,x+span-font.width((page+1)+" / "+pages),listTop+rows*18+1,GREY,false);
    }
    /** Everything known about the locked target, and why the launcher is not ready. */
    private void card(GuiGraphics g,float partial){
        int x=panel+8,y=height-(launcher()?120:80),right=x+span;
        g.fill(x,y,right,y+1,GRID);
        var t=FleetScope.track(station,station.target());
        if(t==null)g.drawString(font,tr("no_target"),x,y+7,GREY,false);
        else{
            Vec3 p=t.pos().subtract(station.position());
            double d=p.length(),speed=t.motion().length()*72,closing=-t.motion().dot(p.scale(1/Math.max(1,d)))*72;
            int bearing=Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(p.x,-p.z))),360);
            g.drawString(font,FleetScope.name(t),x,y+5,FleetScope.color(station,t),false);
            var side=tr(t.friend()?"friend":t.hostile()?"foe":"unknown");
            g.drawString(font,side,right-font.width(side),y+5,FleetScope.color(station,t),false);
            row(g,x,y+17,span/2-4,"bearing",bearing+"\u00b0");row(g,x+span/2+4,y+17,span/2-4,"distance",Math.round(d)+" m");
            row(g,x,y+27,span/2-4,"height",Math.round(p.y)+" m");row(g,x+span/2+4,y+27,span/2-4,"speed",Math.round(speed)+"");
            if(launcher()){
                var spec=station.air.spec;
                String zone=d>spec.reach()?"far":d<spec.near()?(spec.guns()>0?"gun_zone":"near"):"in_zone";
                g.drawString(font,tr(zone),x,y+38,zone.equals("in_zone")||zone.equals("gun_zone")?GREEN:OCHRE,false);
                String pace=closing>20?"approaching":closing<-20?"leaving":"crossing";
                g.drawString(font,tr(pace),right-font.width(tr(pace)),y+38,GREY,false);
            }
        }
        if(!launcher())return;
        int slots=station.slots(),w=(span-font.width(tr("rounds"))-8)/slots;
        g.drawString(font,tr("rounds"),x,y+52,GREY,false);
        for(int i=0;i<slots;i++){
            int a=right-(slots-i)*w;
            g.fill(a,y+51,a+Math.max(2,w-2),y+60,i<station.rounds()?OCHRE:BUTTON);
        }
        int full=station.air.spec.shells();
        if(full>0){
            g.drawString(font,tr("shells"),x,y+64,GREY,false);
            String n=""+station.shells();
            g.drawString(font,n,right-font.width(n),y+64,station.shells()<200?RED:WHITE,false);
        }else if(station.waiting())g.drawString(font,tr("wait"),x,y+64,OCHRE,false);
    }
    private void row(GuiGraphics g,int x,int y,int w,String key,String value){
        g.drawString(font,tr(key),x,y,GREY,false);
        g.drawString(font,value,x+w-font.width(value),y,WHITE,false);
    }
}
