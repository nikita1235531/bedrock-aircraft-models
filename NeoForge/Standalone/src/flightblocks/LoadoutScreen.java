package flightblocks;

import static flightblocks.Deck.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Only the aircraft occupied by this player. Every edit is confirmed by server state. */
final class LoadoutScreen extends Screen {
    private final Jet jet;
    private final Avionics s;
    private final List<Rack> stations=new ArrayList<>();
    private record Rack(Key key,int slot,int index){}
    private final ModelCard model=new ModelCard();
    private final List<Key> groups=new ArrayList<>();
    private int x,y,rows,viewX,viewY;
    private boolean compact,showModel;
    private boolean preview(){return !compact||showModel;}
    private boolean over(double mx,double my){
        return preview()&&mx>=viewX&&mx<viewX+144&&my>=viewY&&my<viewY+114;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0&&over(mx,my)){model.press();return true;}
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(button==0&&model.held){model.release();return true;}
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(button==0&&model.held){model.rotate(dx,dy);return true;}
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(over(mx,my)){model.zoom(dy);return true;}
        return super.mouseScrolled(mx,my,dx,dy);
    }

    LoadoutScreen(Jet jet){
        super(Component.translatable("flightblocks.ui.stores"));
        this.jet=jet;
        s=jet.systems;
    }
    public boolean isPauseScreen(){return false;}
    private boolean pilot(){return jet.getFirstPassenger()==minecraft.player;}
    protected void init(){
        compact=width<474;
        x=(width-300)/2+(compact?0:81);y=(height-212)/2;
        viewX=compact?x+10:x-153;
        viewY=compact?y+35:y+29;
        model.held=false;
        groups.clear();
        if(compact)addRenderableWidget(new Key(x+122,y+7,53,18,showModel?tr("listView"):"3D",()->{
            showModel=!showModel;
            rebuildWidgets();
        },()->showModel));
        rows=s.slots.length;
        stations.clear();
        if(!compact||!showModel)for(int i=0;i<rows;i++){
            int slot=i,top=y+35+31*i;
            var group=addRenderableWidget(new Key(x+9,top,103,23,typed(s,i),()->{
                Tactical.send(Avionics.SLOT,slot,0,0);
                onClose();
            },()->!s.gunMode&&s.selected==slot));
            group.active=pilot();
            groups.add(group);
            int count=Weapon.capacity(jet.variant,i),step=144/count;
            for(int j=0;j<count;j++){
                int n=j,bit=1<<n;
                var key=addRenderableWidget(new Key(x+148+j*step,top,step-3,23,"",()->{
                    if(s.parked()&&pilot())Tactical.send(Avionics.STATION,slot,n,(s.racks[slot]&bit)==0?1:0);
                },()->(s.racks[slot]&bit)!=0));
                stations.add(new Rack(key,i,j));
            }
        }
        addRenderableWidget(new Key(x+9,y+184,135,19,tr("service"),()->minecraft.setScreen(new CabinScreen(jet,2))));
        addRenderableWidget(new Key(x+155,y+184,135,19,tr("map")+"   J",()->minecraft.setScreen(new FlightMap(jet))));
        tick();
    }
    public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=jet){onClose();return;}
        for(int i=0;i<groups.size();i++){
            groups.get(i).active=pilot();
            groups.get(i).setMessage(Component.literal(typed(s,i)));
        }
        for(var rack:stations){
            int i=rack.slot,n=rack.index;
            rack.key.active=pilot()&&s.parked()&&Weapon.validStation(jet.variant,i,n,s.wings);
            rack.key.setMessage(Component.literal((n%2==0?"L":"R")+(1+n/2)+((s.racks[i]&(1<<n))!=0?"−":"+")));
        }
    }
    public void render(GuiGraphics g,int mx,int my,float t){
        backdrop(g,width,height);
        box(g,x,y,300,212,PANEL,SOFT);
        panel(g,x+9,y+29,281,1,SOFT);
        g.fill(x,y,x+300,y+2,ACCENT);
        text(g,FlightBlocks.NAMES[jet.variant],x+10,y+13,WHITE);
        right(g,tr("stores"),x+289,y+13,ACCENT);
        if(preview())renderModel(g);
        for(int i=0;i<groups.size();i++){
            int top=y+35+i*31;
            center(g,s.ammo[i]+"/"+Weapon.capacity(jet.variant,i),x+113,top+2,34,s.ammo[i]==0?GOLD:WHITE);
            icon(g,s.slots[i].id,x+115,top+12,30,8);
        }
        if(rows==0)text(g,tr("gunOnly"),x+10,y+48,GREY);
        boolean ready=pilot()&&s.parked();
        text(g,fit(tr(!pilot()?"crew":ready?"parked":"lockedBay"),280),x+10,y+164,ready?ACCENT:GOLD);
        if(ready)right(g,Tactical.keyLabel(61)+"  ALT",x+289,y+164,GOLD);
        super.render(g,mx,my,t);
    }
    private void renderModel(GuiGraphics g){
        int group=s.gunMode?-1:s.selected,station=-1;
        for(int i=0;i<groups.size();i++)if(groups.get(i).isHovered())group=i;
        for(var r:stations)if(r.key.isHovered()){
            group=r.slot;
            station=r.index;
        }
        if(!compact){
            box(g,x-162,y,156,212,PANEL,SOFT);
            panel(g,x-162,y,156,2,GOLD);
            text(g,"FB  /  3D",viewX,y+12,GOLD);
            right(g,tr("orbit"),viewX+144,y+12,GREY);
        }
        box(g,viewX-1,viewY-1,146,116,FIELD,SOFT);
        for(int i=12;i<144;i+=12)panel(g,viewX+i,viewY,1,114,0x40527384);
        for(int i=12;i<114;i+=12)panel(g,viewX,viewY+i,144,1,0x40527384);
        model.aircraft(g,s,viewX,viewY,group,station);
        int left=compact?x+155:viewX,top=compact?y+47:y+152;
        Hangar.gauges(g,s,left,top);
        center(g,tr("wingStatus"),left,top+22,144,GREY);
        for(int i=0;i<6;i++){
            int damage=WingDamage.lost(s.wings,i);
            int k=i<3?2-i:i;
            panel(g,left+(k<3?0:99)+15*(k%3),top+23,13,5,damage>=50?RED:damage>0?GOLD:ACCENT);
        }
        if(group>=0&&group<rows)center(g,typed(s,group)+"   ×"+s.ammo[group],left,top+39,144,WHITE);
        if(compact)center(g,tr("orbit"),left,top+72,144,DIM);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){}
}
