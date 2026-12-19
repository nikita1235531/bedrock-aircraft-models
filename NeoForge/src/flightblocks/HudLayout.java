package flightblocks;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Collision boxes are in scaled GUI coordinates, even inside SBW pose transforms. */
@EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
public final class HudLayout {
    private static GuiGraphics gui;
    private static final Presentation.Boxes boxes=new Presentation.Boxes();
    @SubscribeEvent public static void start(RenderGuiEvent.Pre event){
        boxes.clear();
        var mc=Minecraft.getInstance();
        gui=event.getGuiGraphics();
        if(mc.player!=null && mc.player.getVehicle() instanceof FlightPlane plane){
            int w=gui.guiWidth();
            if(plane.getSeatIndex(mc.player)==0)boxes.add(9,24,94,32);
            if(AlertDisplay.active(plane) && mc.options.getCameraType().isFirstPerson())boxes.add(w/2-69,23,138,19);
            if(Cockpit.strip && mc.options.getCameraType().isFirstPerson())
                boxes.add(w/2-(w>=340?150:92),4,w>=340?300:184,17);
            if(plane.getHealth()<plane.getMaxHealth() || plane.getMainEngineDamaged() || plane.getSubEngineDamaged()
                    || plane.getLeftWheelDamaged() || plane.getRightWheelDamaged())boxes.add(9,58,153,60);
            if(WingMonitor.visible(plane)){
                int width=Math.clamp(w/4,88,136);
                boxes.add(w-width-9,23,width+2,Math.min(width*3/4,gui.guiHeight()/3)+18);
            }
        }
    }
    @SubscribeEvent public static void end(RenderGuiEvent.Post event){gui=null;}
    private static boolean active(){
        var player=Minecraft.getInstance().player;
        return player!=null && player.getVehicle() instanceof VehicleEntity;
    }
    private static boolean aircraft(){
        var player=Minecraft.getInstance().player;
        return player!=null && player.getVehicle() instanceof FlightPlane;
    }
    public static int white(int color){
        return active() ? color|0xffffff : color;
    }
    public static void tint(Args args){
        if(!active())return;
        boolean jet=aircraft();
        args.set(0,jet?.73f:1f);
        args.set(1,1f);
        args.set(2,jet?.87f:1f);
    }
    public static void text(Args args){
        if(!active())return;
        Font font=args.get(0);
        Object value=args.get(1);
        String raw=value instanceof Component c?c.getString():(String)value;
        if(raw==null || raw.isEmpty())return;
        String plain=net.minecraft.ChatFormatting.stripFormatting(raw);
        if(plain==null || plain.isBlank())return;
        if(value instanceof Component)args.set(1,Component.literal(plain));
        else args.set(1,plain);
        int color=args.get(4);
        args.set(4,aircraft()?(color&0xff000000)|0xbaffde:white(color));
        args.set(5,true);
        if(gui==null)return;
        var m=gui.pose().last().pose();
        double sx=m.m00(),sy=m.m11();
        if(sx<=.01 || sy<=.01 || Math.abs(m.m01())>.001 || Math.abs(m.m10())>.001)return;
        Number ax=args.get(2),ay=args.get(3);
        int width=font.width(plain), w=(int)Math.ceil(width*sx)+4;
        int x=(int)Math.round(ax.doubleValue()*sx+m.m30());
        int y=(int)Math.round(ay.doubleValue()*sy+m.m31());
        if(x+w<0 || y< -12 || x>gui.guiWidth() || y>gui.guiHeight())return;
        int left=Math.clamp(x,3,Math.max(3,gui.guiWidth()-w));
        int h=(int)Math.ceil(font.lineHeight*sy)+2;
        int top=boxes.place(left-2,y-1,w,h,gui.guiHeight());
        if(top<0){
            left=left<gui.guiWidth()/2?Math.max(3,gui.guiWidth()-w):3;
            top=boxes.place(left-2,y-1,w,h,gui.guiHeight());
            if(top<0)return;
        }
        int px=(int)Math.round((left-m.m30())/sx);
        int py=(int)Math.round((top+1-m.m31())/sy);
        if(ax instanceof Float){args.set(2,(float)px);args.set(3,(float)py);}
        else {args.set(2,px);args.set(3,py);}
        gui.fill(px-2,py-1,px+width+2,py+font.lineHeight,0x68101820);
    }
}
