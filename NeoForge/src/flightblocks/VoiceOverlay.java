package flightblocks;

import com.atsuishio.superbwarfare.client.overlay.GPWSOverlay.GPWSWarning;
import com.atsuishio.superbwarfare.client.overlay.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import java.util.Locale;

public final class VoiceOverlay {
    private static FlightPlane source;
    private static SimpleSoundInstance sound;
    private static SimpleSoundInstance chime;
    private static int delay;
    private static GPWSWarning line;
    static boolean speaking(FlightPlane plane) {
        return source == plane && (delay > 0 || Minecraft.getInstance().getSoundManager().isActive(sound));
    }
    private static void stopAudio() {
        var manager = Minecraft.getInstance().getSoundManager();
        if (chime != null) manager.stop(chime);
        if (sound != null) manager.stop(sound);
        delay = 0;
    }
    private static int since;
    private static String key;
    public static void resetIfNeeded(FlightPlane plane){
        if(source!=null && (source!=plane || source.onGround() || source.isRemoved() || source.isWreck())){
            stopAudio();
            source=null; sound=null; chime=null; line=null;
        } else if (source != null && delay > 0 && --delay == 0) {
            since = source.tickCount;
            Minecraft.getInstance().getSoundManager().play(sound);
        }
    }
    public static boolean speak(Player player,GPWSWarning warning){
        if(!(player.getVehicle() instanceof FlightPlane p))return false;
        if (source != p) resetIfNeeded(p);
        if(p.onGround() || p.isWreck() || warning==GPWSWarning.NONE)return true;
        var manager=Minecraft.getInstance().getSoundManager();
        if(line!=null){
            int dt=p.tickCount-since;
            if(warning==line && dt<switch(line){
                case PULL_UP -> 30;
                case SINK_RATE -> 40;
                case TERRAIN_AHEAD -> 50;
                default -> 60;
            })return true;
            if(warning.getPriority()<=line.getPriority() && (dt<4 || speaking(p)))return true;
            stopAudio();
        }
        source=p; line=warning; since=p.tickCount;
        String id=p.getType()==FlightBlocks.MIG.get()?"mig_29":p.getType()==FlightBlocks.FLANKER.get()?"su_33":"su_24m";
        key=id+"_"+warning.name().toLowerCase(Locale.ROOT);
        float tone = id.equals("mig_29") ? 1.045f : id.equals("su_24m") ? .95f : 1f;
        sound=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",key)),tone,1f);
        chime=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",id+"_chime")),1f,.45f);
        manager.play(chime);
        delay = id.equals("su_33") ? 8 : 6;
        return true;
    }
    public static boolean display(RenderContext ctx){
        if(!(ctx.getPlayer().getVehicle() instanceof FlightPlane plane))return false;
        if(source==plane && line!=null && !plane.onGround() && !plane.isWreck()){
            var mc=Minecraft.getInstance();
            if(plane.tickCount-since<26 || mc.getSoundManager().isActive(sound)){
                String msg=Component.translatable("voice.flightblocks."+key).getString().toUpperCase(Locale.ROOT);
                var gui=ctx.getGuiGraphics();
                int x=ctx.getScreenWidth()/2,y=ctx.getScreenHeight()/3,w=mc.font.width(msg)/2+7;
                int color=line.getPriority()>=5?0xffff5850:0xffffc05b;
                gui.fill(x-w,y-4,x+w,y+12,0xa810151a);
                gui.fill(x-w,y-4,x-w+2,y+12,color);
                gui.drawCenteredString(mc.font,msg,x,y,color);
            }
        }
        return true;
    }
}
