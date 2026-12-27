package flightblocks;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class FleetConsole extends Screen {
    private static final int CYAN=0xff85e5d6,GOLD=0xffffbf72,WHITE=0xffedf6fd,FAINT=0xff9fbbc8;
    private final Vehicle station;
    private final LaunchTerrain map;
    private final ArrayList<Jet> contacts=new ArrayList<>();
    private int panel,span,rows,page,age,drag=-1;
    private double startX,startY;
    private boolean moved;
    private Button launch,prev,next;
    private static Component tr(String id){return Component.translatable("flightblocks.buk."+id);}
    FleetConsole(Vehicle v){
        super(tr("scope"));station=v;map=new LaunchTerrain(v,CYAN);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){map.close();super.removed();}
    private int pages(){return Math.max(1,(contacts.size()+rows-1)/rows);}
    private void command(int action){
        PacketDistributor.sendToServer(new Fleet.Console(station.getId(),action,station.target()));
    }
    private void pick(Jet j){
        if(valid(j)&&station.hostile(j,true))PacketDistributor.sendToServer(new Fleet.Pick(station.getId(),j.getId()));
    }
    private boolean valid(Jet j){
        return j.isAlive()&&!j.onGround()&&j.level()==station.level()&&station.distanceToSqr(j)<=128*128;
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=station||!station.armed()){onClose();return;}
        map.scan(age++<7?32:4);
        FleetScope.tick(station);
        if(age%5==1){
            contacts.clear();
            for(var j:FleetScope.contacts())if(valid(j))contacts.add(j);
            contacts.sort(Comparator.comparingInt(Jet::getId));
        }
        page=Math.min(page,pages()-1);
        prev.visible=next.visible=pages()>1;
        if(!station.radar()){
            launch.active=!station.auto()&&!station.waiting()&&station.rounds()>0&&station.target()>=0;
            launch.setMessage(tr(station.auto()?"automatic":station.rounds()==0?"empty":station.waiting()?"wait":"launch"));
        }
    }
    private Button key(Component label,int x,int y,int w,int code,Runnable action){
        return addRenderableWidget(new Button(x,y,w,18,label,b->action.run(),s->s.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float t){
                boolean live=code>=0&&code<=2&&station.fireMode()==code||code==4&&!map.relief||code==5&&map.relief;
                int fill=live?CYAN:code==3&&active?GOLD:isHoveredOrFocused()?0xff335061:0xff203847;
                g.fill(getX(),getY(),getX()+getWidth(),getY()+18,fill);
                if(isHoveredOrFocused()&&active)g.renderOutline(getX(),getY(),getWidth(),18,WHITE);
                ConsoleInk.button(g,getMessage(),getX(),getY(),getWidth(),live||code==3&&active,active?WHITE:FAINT);
            }
        });
    }
    @Override protected void init(){
        drag=-1;
        int pw=Math.clamp(width/3,136,188);
        panel=width-pw;span=pw-18;
        map.bounds(0,29,panel,height-50);
        int x=panel+9;
        key(Component.literal("2D"),panel-94,5,26,4,()->{map.relief=false;map.dirty=true;});
        key(Component.literal("3D"),panel-65,5,26,5,()->{map.relief=true;map.dirty=true;});
        key(Component.literal("1:1"),panel-36,5,29,-1,()->{map.zoom=1;map.cx=map.cz=0;map.pitch=.68;map.yaw=.65;map.dirty=true;});
        key(tr("manual_mode"),x,34,span,0,()->command(0));
        if(!station.radar())key(tr("assist"),x,54,span,1,()->command(1));
        key(tr(station.radar()?"scan":"automatic"),x,station.radar()?54:74,span,2,()->command(2));
        rows=Math.max(1,(height-196)/22);
        prev=key(Component.literal("<"),x,height-86,24,-1,()->page=Math.floorMod(page-1,pages()));
        next=key(Component.literal(">"),x+span-24,height-86,24,-1,()->page=(page+1)%pages());
        if(!station.radar())launch=key(tr("launch"),x,height-63,span,3,()->command(3));
        key(tr("close"),x,height-42,span,-1,this::onClose);
        tick();
    }
    private int px(Jet j){return map.sx(j.getX()-map.ox,j.getZ()-map.oz);}
    private int py(Jet j){return map.sy(j.getX()-map.ox,j.getZ()-map.oz,j.getY()-map.oy);}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(map.inside(x,y))map.magnify(Math.pow(1.17,dy),x,y);
        else page=Math.clamp(page+(dy>0?-1:1),0,pages()-1);
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(map.inside(x,y)&&(b==0||b==1)){
            drag=b;startX=x;startY=y;moved=false;return true;
        }
        if(b==0&&x>panel&&y>=110&&y<110+rows*22){
            int i=page*rows+(int)(y-110)/22;
            if(i<contacts.size())pick(contacts.get(i));
            return true;
        }
        return super.mouseClicked(x,y,b);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(b!=drag)return super.mouseDragged(x,y,b,dx,dy);
        moved|=Math.hypot(x-startX,y-startY)>2;
        if(!moved)return true;
        if(b==1&&map.relief){
            map.yaw+=dx*.016;map.pitch=Math.clamp(map.pitch+dy*.01,.36,1.35);map.dirty=true;
        }else map.move(dx,dy);
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(drag!=b)return super.mouseReleased(x,y,b);
        drag=-1;
        if(b==0&&!moved&&map.inside(x,y)){
            Jet near=null;double best=10;
            for(var j:contacts){
                double d=Math.hypot(px(j)-x,py(j)-y);
                if(d<best&&station.hostile(j,true)){best=d;near=j;}
            }
            if(near!=null)pick(near);
        }
        return true;
    }
    private void line(GuiGraphics g,double x,double y,double u,double v,int color){
        ConsoleInk.line(g,x,y,u,v,1.2,color);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){
        g.fill(0,0,width,height,0xff0c1b27);
        g.fill(panel,29,width,height-21,0xff122634);
        map.draw(g);
        g.enableScissor(0,29,panel,height-21);
        int a=map.sx(0,0),b=map.sy(0,0,0);
        double r=128*map.scale(),z=r*map.tilt();
        double originX=map.projectX(0,0),originY=map.projectY(0,0,0);
        ConsoleInk.ring(g,originX,originY,r,z,0x899be6d6);
        ConsoleInk.ring(g,originX,originY,r*.5,z*.5,0x899be6d6);
        double angle=(station.level().getGameTime()%80+t)*Math.PI/40+map.angle();
        for(int i=0;i<18;i++){
            double q=angle-i*.012;
            line(g,originX,originY,originX+r*Math.cos(q),originY+z*Math.sin(q),i==0?CYAN:((19-i)<<24)|0x85e5d6);
        }
        g.fill(a-3,b-3,a+4,b+4,WHITE);
        for(var j:contacts){
            if(!valid(j))continue;
            int u=px(j),v=py(j);
            boolean selected=station.target()==j.getId();
            int color=selected?GOLD:station.hostile(j,true)?CYAN:FAINT;
            if(map.depth()>0)line(g,u,v,u,map.sy(j.getX()-map.ox,j.getZ()-map.oz,0),0x799abccc);
            if(selected){
                for(int n=0;n<20;n+=2)line(g,a+(u-a)*n/20d,b+(v-b)*n/20d,a+(u-a)*(n+1)/20d,b+(v-b)*(n+1)/20d,GOLD);
                g.renderOutline(u-7,v-7,15,15,GOLD);
            }
            g.fill(u-3,v-3,u+4,v+4,color);
            ConsoleInk.text(g,"#"+j.getId(),u+8,v-5,color);
        }
        g.disableScissor();
        g.fill(0,27,width,29,CYAN);
        ConsoleInk.text(g,ConsoleInk.fit(title.getString(),panel-105),8,10,CYAN);
        int x=panel+9;
        ConsoleInk.text(g,ConsoleInk.fit(station.getName().getString(),span-35),x,10,WHITE);
        if(!station.radar())ConsoleInk.text(g,station.rounds()+"/"+station.slots(),width-29,10,GOLD);
        ConsoleInk.text(g,tr("list"),x,97,FAINT);
        if(contacts.isEmpty())ConsoleInk.text(g,tr("none"),x,114,FAINT);
        for(int row=0;row<rows&&page*rows+row<contacts.size();row++){
            var j=contacts.get(page*rows+row);
            int y=110+row*22;
            boolean selected=j.getId()==station.target();
            int color=selected?GOLD:station.hostile(j,true)?CYAN:FAINT;
            g.fill(x,y,x+span,y+20,selected?0xff423527:mx>=x&&my>=y&&my<y+20?0xff305162:0xff1a3140);
            g.fill(x,y,x+2,y+20,color);
            String dist=station.hostile(j,true)?Math.round(station.distanceTo(j))+" m":tr("friend").getString();
            String label="#"+j.getId()+" "+j.getName().getString();
            int available=span-ConsoleInk.width(dist)-14;
            if(ConsoleInk.width(label)>available)label=ConsoleInk.fit(label,available);
            ConsoleInk.text(g,label,x+6,y+6,color);
            ConsoleInk.text(g,dist,x+span-ConsoleInk.width(dist)-4,y+6,WHITE);
        }
        if(pages()>1)ConsoleInk.center(g,(page+1)+" / "+pages(),x+span/2,height-81,WHITE);
        if(station.radar())ConsoleInk.text(g,tr("sensor"),x,height-57,FAINT);
        ConsoleInk.text(g,tr(station.auto()?(station.radar()?"scan_hint":"full_hint"):station.assisted()?"assist_hint":"manual_hint"),8,height-14,WHITE);
    }
}
