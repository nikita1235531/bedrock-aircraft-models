package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class FleetConsole extends Screen {
    private final Vehicle station;
    private int age,page;
    FleetConsole(Vehicle v){
        super(Component.translatable("flightblocks.buk.contacts"));
        station=v;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=station||!station.armed()){onClose();return;}
        if(++age%20==0)rebuildWidgets();
    }
    @Override protected void init(){
        int rows=Math.clamp((height-78)/22,1,8);
        var jets=station.level().getEntitiesOfClass(Jet.class,station.getBoundingBox().inflate(128),
            j->j.isAlive()&&!j.onGround()&&j.distanceToSqr(station)<=128*128);
        jets.sort(java.util.Comparator.comparingInt(Jet::getId));
        int pages=Math.max(1,(jets.size()+rows-1)/rows);
        page=Math.min(page,pages-1);
        for(int i=0;i<rows&&i+rows*page<jets.size();i++){
            var j=jets.get(i+rows*page);
            var label=j.getName().copy().append("  #"+j.getId()+"   "+(int)station.distanceTo(j)+" m");
            var row=addRenderableWidget(Button.builder(label,b->{
                PacketDistributor.sendToServer(new Fleet.Pick(station.getId(),j.getId()));onClose();
            }).bounds(width/2-120,39+22*i,240,20).build());
            row.active=station.hostile(j,true);
        }
        if(pages>1)addRenderableWidget(Button.builder(Component.literal((page+1)+" / "+pages+"  >"),b->{
            page=(page+1)%pages;rebuildWidgets();
        }).bounds(width/2-40,height-30,80,20).build());
        if(jets.isEmpty())addRenderableWidget(Button.builder(Component.translatable("flightblocks.buk.stale"),b->onClose())
            .bounds(width/2-100,40,200,20).build());
    }
    @Override public void render(GuiGraphics g,int x,int y,float t){
        super.render(g,x,y,t);
        g.drawCenteredString(font,title,width/2,20,0xff85e5d6);
    }
}