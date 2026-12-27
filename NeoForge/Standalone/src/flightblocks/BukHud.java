package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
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
        if(e instanceof Vehicle active&&active.buk()&&active.armed())FleetScope.tick(active);else FleetScope.reset();
        if(!(e instanceof Vehicle s)||!s.buk()){vehicle=-1;status=null;return;}
        deploy=s.deploy();
        mode=s.mode();
        healthy=s.healthy();
        slots=s.slots();
        loaded=(1<<s.rounds())-1;
        if(s.armed()&&!s.radar())hint=s.auto()?AUTO:mode.equals("LOCKED")?
            Component.translatable("flightblocks.buk.fire",mc.options.keyUse.getTranslatedKeyMessage()):MANUAL;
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
        if(s.armed()&&s.assisted())hint=text(s.target()<0?"seek":"assist_ready");
        if(s.armed()&&s.radar())hint=text("scope_hint");
        if(!s.armed()&&healthy)hint=text(s.deploying()?"power":"deploy");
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
        if(mc.player.getVehicle() instanceof Vehicle v&&v.armed()){
            int r=Math.clamp(g.guiHeight()/6,31,54);
            FleetScope.draw(g,v,g.guiWidth()-r-10,r+10,r,false);
        }
        int w=Math.max(112,ConsoleInk.width(status)+20);
        if(count>0)w=Math.max(w,ConsoleInk.width(text(mask==0?"empty":"ammo"))+count*6+18);
        if(hint!=null)w=Math.max(w,ConsoleInk.width(hint)+16);
        int bottom=hint!=null?54:count==0?26:41;
        int color=state.equals("fault")||state.equals("off")||state.equals("folded")?0xffffbf72:0xff7ee8d7;
        g.fill(7,7,7+w,bottom,0xd3101924);
        g.fill(7,7,9,bottom,color);
        if(hint!=null)ConsoleInk.text(g,hint,14,39,0xffa4d6ec);
        ConsoleInk.text(g,status,14,12,0xffeff6ff);
        if(count>0){
            ConsoleInk.text(g,text(mask==0?"empty":"ammo"),14,26,mask==0?0xffff9779:0xffcedde9);
            for(int i=0;i<count;i++){
                int x=w+1-(count-i)*6;
                g.fill(x,26,x+4,34,(mask&(1<<i))==0?0xff455261:color);
            }
        }
        if(state.equals("deploying")||state.equals("undeploying")||state.equals("spinning")||flash>0){
            int x=10+(mc.player.tickCount*3)%(w-20);
            g.fill(x,22,x+14,23,color);
        }
        return true;
    }
}
