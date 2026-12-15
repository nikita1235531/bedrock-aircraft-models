package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

final class CabinControls extends Screen {
    private final FlightPlane plane;

    CabinControls(FlightPlane plane){
        super(Component.translatable("key.flightblocks.controls"));
        this.plane=plane;
    }

    private Component label(String id,boolean on){
        return Component.translatable("flightblocks.cabin."+id).append("   ")
            .append(Component.translatable(on?"options.on":"options.off").withColor(on?0x65efbd:0xe6b074));
    }

    private void toggle(int row,String id,BooleanSupplier get,Runnable flip){
        addRenderableWidget(Button.builder(label(id,get.getAsBoolean()),b->{
            flip.run();
            Cockpit.invalidate();
            b.setMessage(label(id,get.getAsBoolean()));
        }).bounds(width/2-106,height/2-51+row*23,212,20).build());
    }

    private Component brightnessLabel(){
        return Component.translatable("flightblocks.cabin.brightness",Cockpit.brightness+"%");
    }

    @Override protected void init(){
        toggle(0,"night",()->Cockpit.night,()->Cockpit.night=!Cockpit.night);
        toggle(1,"analog",()->Cockpit.analog,()->Cockpit.analog=!Cockpit.analog);
        toggle(2,"hands",()->Cockpit.hands,()->Cockpit.hands=!Cockpit.hands);
        toggle(3,"strip",()->Cockpit.strip,()->Cockpit.strip=!Cockpit.strip);
        addRenderableWidget(Button.builder(brightnessLabel(),b->{
            Cockpit.brightness=Cockpit.brightness%100+25;
            Cockpit.invalidate();
            b.setMessage(brightnessLabel());
        }).bounds(width/2-106,height/2+41,212,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose())
            .bounds(width/2-106,height/2+64,212,20).build());
    }

    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(minecraft.player==null || minecraft.player.getVehicle()!=plane || plane.isWreck())onClose();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Cockpit.CONTROLS.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g,x,y,partial);
        g.fill(width/2-114,height/2-75,width/2+114,height/2+103,0xef0b1c28);
        g.drawCenteredString(font,title,width/2,height/2-67,0xff85e4df);
        int normal=plane.isMig()?245:plane.isSu24()?195:220;
        int boost=plane.isMig()?360:plane.isSu24()?288:324;
        g.drawCenteredString(font,Component.translatable("flightblocks.speed.profile",normal,boost),width/2,height/2+89,0xff85e4df);
        super.render(g,x,y,partial);
    }
}
