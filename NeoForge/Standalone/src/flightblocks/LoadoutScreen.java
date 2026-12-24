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
    private int x,y,rows;

    LoadoutScreen(Jet jet){
        super(Component.translatable("flightblocks.ui.stores"));
        this.jet=jet;
        s=jet.systems;
    }
    public boolean isPauseScreen(){return false;}
    private boolean pilot(){return jet.getFirstPassenger()==minecraft.player;}
    protected void init(){
        x=(width-300)/2;y=(height-212)/2;
        rows=s.slots.length;
        stations.clear();
        for(int i=0;i<rows;i++){
            int slot=i,top=y+35+31*i;
            addRenderableWidget(new Key(x+9,top,103,23,typed(s,i),()->{
                Tactical.send(Avionics.SLOT,slot,0,0);
                onClose();
            },()->!s.gunMode&&s.selected==slot)).active=pilot();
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
        for(var rack:stations){
            int i=rack.slot,n=rack.index;
            rack.key.active=pilot()&&s.parked()&&Weapon.validStation(jet.variant,i,n,s.wings);
            rack.key.setMessage(Component.literal((n%2==0?"L":"R")+(1+n/2)+((s.racks[i]&(1<<n))!=0?"−":"+")));
        }
    }
    public void render(GuiGraphics g,int mx,int my,float t){
        g.fill(x,y,x+300,y+212,DARK);
        g.fill(x,y,x+300,y+2,ACCENT);
        text(g,FlightBlocks.NAMES[jet.variant],x+10,y+13,WHITE);
        right(g,tr("stores"),x+289,y+13,ACCENT);
        for(int i=0;i<rows;i++)right(g,s.ammo[i]+" / "+Weapon.capacity(jet.variant,i),x+142,y+42+i*31,WHITE);
        if(rows==0)text(g,tr("gunOnly"),x+10,y+48,GREY);
        boolean ready=pilot()&&s.parked();
        text(g,fit(tr(!pilot()?"crew":ready?"parked":"lockedBay"),280),x+10,y+164,ready?ACCENT:GOLD);
        if(ready)right(g,Tactical.keyLabel(61)+"  ALT",x+289,y+175,GOLD);
        super.render(g,mx,my,t);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){}
}
