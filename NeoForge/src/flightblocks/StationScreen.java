package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Both views read the pilot's real SBW slots. Browsing never changes selection. */
final class StationScreen extends Screen {
    private final FlightPlane plane;
    private final ModelCard card=new ModelCard();
    private boolean stores;
    private int selected,left,top;
    private Button apply;

    StationScreen(FlightPlane plane,boolean stores){
        super(Component.translatable("key.flightblocks.console"));
        this.plane=plane;
        this.stores=stores;
        selected=Math.clamp(plane.getWeaponIndex(0),0,plane.stores().size()-1);
    }
    private static Component tr(String key){return Component.translatable("flightblocks.station."+key);}
    private String item(int slot){
        return plane.stores().get(slot);
    }
    private void button(String key,int x,int w,Runnable run){
        addRenderableWidget(Button.builder(tr(key),b->run.run()).bounds(left+x,top+152,w,20).build());
    }
    @Override protected void init(){
        left=(width-300)/2;
        top=(height-180)/2;
        button(stores?"panels":"racks",8,96,()->{stores=!stores;rebuildWidgets();});
        if(stores){
            apply=addRenderableWidget(Button.builder(tr("choose"),b->{
                PacketDistributor.sendToServer(new FlightLink.Rack(plane.getId(),selected));
            }).bounds(left+108,top+152,102,20).build());
            updateState();
        }else button("reset",108,102,()->{Cockpit.seat(plane).reset();Cockpit.invalidate();});
        button("close",214,78,this::onClose);
    }
    private void updateState(){
        if(!stores)return;
        boolean pilot=minecraft.player!=null && plane.getSeatIndex(minecraft.player)==0;
        boolean current=plane.getWeaponIndex(0)==selected;
        apply.active=pilot && !current;
        apply.setMessage(tr(!pilot?"pilot":current?"active":"choose"));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(minecraft.player==null || minecraft.player.getVehicle()!=plane || plane.isWreck()){onClose();return;}
        updateState();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        boolean load=Cockpit.RACKS.matches(key,scan);
        if(load || Cockpit.CONSOLE.matches(key,scan)){
            if(load==stores)onClose();
            else{stores=load;rebuildWidgets();}
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    private boolean preview(double x,double y){
        return stores && x>=left+8 && x<left+192 && y>=top+28 && y<top+130;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(preview(x,y)){
            if(button==0)card.press();
            if(button==1)card.reset();
            return true;
        }
        if(stores){
            for(int i=0;i<plane.stores().size();i++){
                if(x>=left+198 && x<left+292 && y>=top+28+i*39 && y<top+64+i*39){
                    selected=i;
                    updateState();
                    return true;
                }
            }
        }else if(y>=top+32 && y<top+119 && (button==0 || button==1)){
            for(int i=0;i<4;i++)if(x>=left+8+72*i && x<left+76+72*i){
                Cockpit.seat(plane).cycle(i,button==0?1:-1);
                Cockpit.invalidate();
                return true;
            }
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button==0 && card.held){card.release();return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(card.held && button==0){card.rotate(dx,dy);return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!preview(x,y))return super.mouseScrolled(x,y,dx,dy);
        card.zoom(dy);
        return true;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        Stations seat=Cockpit.seat(plane);
        int accent=switch(seat){
            case MIG -> 0xff61f5aa;
            case FLANKER -> 0xff68ddff;
            case PILOT -> 0xffffcc79;
            case NAV -> 0xff7ef1e3;
        };
        g.fill(left,top,left+300,top+180,0xfa081722);
        g.fill(left,top,left+300,top+2,accent);
        g.drawString(font,(plane.isSu34()?"Su-34":plane.isSu30()?"Su-30SM":seat.type)+"  /  "+tr(seat==Stations.NAV?"nav":"pilot").getString(),left+9,top+11,accent,false);
        g.drawString(font,tr(stores?"racks":"panels"),left+199,top+11,0xffcfdee9,false);
        if(stores){
            if(!card.render(g,left+8,top+28,184,102,(plane.tickCount+partial)%120,item(selected)))
                g.drawCenteredString(font,Component.translatable("weapon.flightblocks."+item(selected)),left+100,top+70,accent);
            for(int i=0;i<plane.stores().size();i++){
                int x=left+198,y=top+28+i*39;
                g.fill(x,y,x+94,y+36,i==selected?0xff22404f:0xff112833);
                if(i==selected)g.renderOutline(x,y,94,36,accent);
                g.drawString(font,Component.translatable("weapon.flightblocks."+item(i)),x+6,y+7,0xffffffff,false);
                int count=Cockpit.ammo(plane,i);
                g.drawString(font,"× "+count,x+6,y+21,count==0?0xffffa759:accent,false);
                if(plane.getWeaponIndex(0)==i)g.drawString(font,tr("active"),x+36,y+21,accent,false);
            }
        }else{
            for(int i=0;i<4;i++){
                int x=left+8+i*72;
                g.fill(x,top+32,x+68,top+119,0xff183344);
                Cockpit.tile(g,plane,i,x+2,top+34,64);
                if(mx>=x && mx<x+68 && my>=top+32 && my<top+119)g.renderOutline(x,top+32,68,87,accent);
                g.drawCenteredString(font,tr("page."+seat.page(i)),x+34,top+104,accent);
            }
            if(seat==Stations.NAV)g.drawCenteredString(font,tr("share"),left+150,top+123,accent);
        }
        g.drawCenteredString(font,tr(stores?"drag":"cycle"),left+150,top+137,0xffa0bdcc);
        super.render(g,mx,my,partial);
    }
}
