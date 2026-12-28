package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import ru.player.cruisemissiles.entity.BukFireStationEntity;
import ru.player.cruisemissiles.entity.BukRadarEntity;

final class BukHud {
    private static int vehicle=-1,mask,count,flash;
    private static String state;
    private static Component status,hint;
    private static final Component AUTO=text("auto"), MANUAL=text("manual"), SELECT=text("select"), STALE=text("stale");
    private static Component text(String key){return Component.translatable("flightblocks.buk."+key);}

    static void tick(Minecraft mc){
        Entity e=mc.player==null?null:mc.player.getVehicle();
        String deploy,mode;
        boolean healthy;
        int slots=0,loaded=0;
        hint=null;
        if(e instanceof BukFireStationEntity s){
            deploy=s.getDeployState().name();
            mode=s.getRadarMode().name();
            healthy=s.vehicleDamage().radarOperational();
            slots=s.tubeCount();
            for(int i=0;i<slots;i++)if(s.isTubeLoaded(i))loaded|=1<<i;
            if(s.usesExternalRadarFeed()){mode="REMOTE";healthy=true;}
            if(healthy && loaded!=0 && deploy.equals("DEPLOYED") && !mode.equals("OFF")){
                var locked=ru.player.cruisemissiles.radar.BukRadarClientState.radarEntityId()==s.getId()
                    ?ru.player.cruisemissiles.radar.BukRadarClientState.lockedContact():null;
                if(locked!=null){
                    mode="LOCKED";
                    hint=!locked.isFresh()?STALE:locked.iff()==2 && s.isAutoFire()?AUTO:
                        Component.translatable("flightblocks.buk.fire",mc.options.keyUse.getTranslatedKeyMessage());
                }else if(!s.isAutoFire())hint=MANUAL;
                else hint=ru.player.cruisemissiles.radar.BukRadarClientState.contacts().stream()
                    .anyMatch(c->c.iff()==0 && c.isFresh())?SELECT:AUTO;
            }
        }else if(e instanceof BukRadarEntity r){
            deploy=r.getDeployState().name();
            mode=r.getRadarMode().name();
            healthy=r.vehicleDamage().radarOperational();
        }else{vehicle=-1;status=null;return;}
        String next=switch(deploy){
            case "FOLDED" -> "folded";
            case "DEPLOYING" -> "deploying";
            case "UNDEPLOYING" -> "undeploying";
            default -> !healthy?"fault":switch(mode){
                case "OFF" -> "off";
                case "SPINNING" -> "spinning";
                case "REMOTE" -> "remote";
                case "LOCKED" -> "locked";
                default -> "align";
            };
        };
        if(flash>0)flash--;
        if(vehicle!=e.getId() || !next.equals(state) || mask!=loaded || slots!=count){
            if(vehicle==e.getId()){
                mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(),.26f,loaded!=mask?.8f:1.28f);
                flash=10;
            }else flash=0;
            vehicle=e.getId();mask=loaded;count=slots;state=next;
            status=text(next);
        }
    }

    static boolean draw(Minecraft mc,GuiGraphics g){
        if(status==null || mc.player.getVehicle()==null || mc.player.getVehicle().getId()!=vehicle)return false;
        int w=Math.max(112,mc.font.width(status)+20);
        if(count>0)w=Math.max(w,mc.font.width(text(mask==0?"empty":"ammo"))+count*6+18);
        if(hint!=null)w=Math.max(w,mc.font.width(hint)+16);
        int bottom=count==0?26:hint==null?41:54;
        int color=state.equals("fault")||state.equals("off")||state.equals("folded")?0xffd2a550:0xff9cc27f;
        g.fill(7,7,7+w,bottom,0xd2141617);
        g.fill(7,7,9,bottom,color);
        if(hint!=null)g.drawString(mc.font,hint,14,39,0xffb7bfc4);
        g.drawString(mc.font,status,14,12,0xffe9ebec);
        if(count>0){
            g.drawString(mc.font,text(mask==0?"empty":"ammo"),14,26,mask==0?0xffd8564a:0xffb4b9bc);
            for(int i=0;i<count;i++){
                int x=w+1-(count-i)*6;
                g.fill(x,26,x+4,34,(mask&(1<<i))==0?0xff484c4f:color);
            }
        }
        if(state.equals("deploying")||state.equals("undeploying")||state.equals("spinning")||flash>0){
            int x=10+(mc.player.tickCount*3)%(w-20);
            g.fill(x,22,x+14,23,color);
        }
        return true;
    }
}
