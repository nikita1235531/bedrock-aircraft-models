package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

final class AlertDisplay {
    private static final CabinAlert status=new CabinAlert();
    private static FlightPlane source;
    private static int previous,beats;

    static void receive(FlightLink.Alert msg){
        var player=Minecraft.getInstance().player;
        if(player==null || !(player.getVehicle() instanceof FlightPlane p) || msg.id()!=p.getId())return;
        if(source!=p)reset(p);
        status.receive(msg.incoming());
    }
    private static void reset(FlightPlane p){
        source=p;
        status.clear();
        previous=beats=0;
    }
    static void tick(FlightPlane plane){
        var mc=Minecraft.getInstance();
        if(plane!=source || plane==null || plane.isRemoved() || plane.isWreck()){
            reset(null);
            return;
        }
        if(mc.isPaused())return;
        int mode=status.mode();
        if(mode!=previous)beats=0;
        if(mode!=0 && mc.options.getCameraType().isFirstPerson()
                && (beats==0 || mode==2 && (beats%16==0 || beats%16==4)))
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(),
                    mode==2?1.55f:1.04f,.46f));
        previous=mode;
        beats++;
        status.tick();
    }
    static boolean active(FlightPlane plane){return plane==source && status.mode()!=0;}
    static boolean lamp(FlightPlane plane){return active(plane) && (status.mode()==1 || beats%10<6);}
    static void draw(GuiGraphics gui,FlightPlane plane){
        var mc=Minecraft.getInstance();
        if(!active(plane) || !mc.options.getCameraType().isFirstPerson())return;
        boolean red=status.mode()==2;
        var text=Component.translatable(red?"flightblocks.alert.incoming":"flightblocks.alert.lock");
        int x=gui.guiWidth()/2,w=mc.font.width(text)/2+13;
        int color=red?0xffff5140:0xffffbf43;
        gui.fill(x-w,24,x+w,41,red?0xe0481010:0xe038290c);
        gui.fill(x-w,40,x+w,41,color);
        if(lamp(plane)){
            gui.fill(x-w+4,29,x-w+7,36,color);
            gui.fill(x+w-7,29,x+w-4,36,color);
        }
        gui.drawCenteredString(mc.font,text,x,29,red?0xffffeeee:color);
    }
}
