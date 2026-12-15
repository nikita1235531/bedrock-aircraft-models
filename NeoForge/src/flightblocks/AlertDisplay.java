package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;

final class AlertDisplay {
    private static final CabinAlert status=new CabinAlert();
    private static FlightPlane source;
    private static int previous,beats;
    private static SimpleSoundInstance voice;
    private static int spoken, cooldown;

    private static boolean flanker(FlightPlane p){
        return p.getType()==FlightBlocks.FLANKER.get();
    }
    private static String clip(int mode){
        return mode==2?"su_33_incoming":"su_33_lock";
    }
    static boolean speaking(FlightPlane plane){
        return plane==source && voice!=null && Minecraft.getInstance().getSoundManager().isActive(voice);
    }
    private static void stopVoice(){
        if(voice!=null)Minecraft.getInstance().getSoundManager().stop(voice);
        voice=null;
        spoken=cooldown=0;
    }
    private static void speak(FlightPlane plane,int mode){
        if(cooldown>0)cooldown--;
        if(mode==0 || mode==spoken && cooldown>0)return;
        if(mode!=2 && (speaking(plane) || VoiceOverlay.speaking(plane)))return;
        if(mode==spoken && speaking(plane))return;
        stopVoice();
        VoiceOverlay.interrupt(plane);
        var id=ResourceLocation.fromNamespaceAndPath("flightblocks",clip(mode));
        voice=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id),1f,.88f);
        Minecraft.getInstance().getSoundManager().play(voice);
        spoken=mode;
        cooldown=mode==2?32:60;
    }

    static void receive(FlightLink.Alert msg){
        var player=Minecraft.getInstance().player;
        if(player==null || !(player.getVehicle() instanceof FlightPlane p) || msg.id()!=p.getId())return;
        if(source!=p)reset(p);
        status.receive(msg.incoming());
    }
    private static void reset(FlightPlane p){
        stopVoice();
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
        if(flanker(plane)){
            if(mc.options.getCameraType().isFirstPerson())speak(plane,mode);
            else stopVoice();
        }else if(mode!=0 && mc.options.getCameraType().isFirstPerson()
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
        var text=Component.translatable(flanker(plane)?"voice.flightblocks."+clip(status.mode()):red?"flightblocks.alert.incoming":"flightblocks.alert.lock");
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
