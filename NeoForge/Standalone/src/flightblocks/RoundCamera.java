package flightblocks;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Optical chase view. The player stays seated and the saved perspective is unchanged. */
final class RoundCamera {
    private static Vehicle seat;
    private static int shot=-1;
    private static boolean viaCycle;
    private static float yaw,oldYaw,pitch,oldPitch;

    static Vehicle station(){
        var player=Minecraft.getInstance().player;
        if(player==null||!player.isAlive()||!(player.getVehicle() instanceof Vehicle v)
            ||!v.isAlive()||v.getFirstPassenger()!=player)return null;
        return v.iskander()||v.buk()&&!v.radar()?v:null;
    }
    static boolean watching(){return shot>=0;}
    static boolean waiting(){return seat!=null&&!watching();}
    static void clear(){seat=null;shot=-1;viaCycle=false;}

    private static VehicleRound resolve(Vehicle v,int id){
        return id>=0&&v.level().getEntity(id) instanceof VehicleRound r&&r.isAlive()&&r.luminous()?r:null;
    }
    private static void watch(Vehicle v,VehicleRound r,boolean cycle){
        seat=v;shot=r.getId();viaCycle=cycle;
        yaw=v.getYRot()+30;
        updateAngles(r,true);
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof LaunchScreen||mc.screen instanceof FleetConsole)mc.screen.onClose();
    }
    static void toggle(){
        var v=station();
        if(v==null||v==seat){clear();return;}
        clear();
        var r=resolve(v,v.lastRound());
        if(r==null)seat=v; // Wait for the next successful launch, including a delayed spawn packet.
        else watch(v,r,false);
    }
    static CameraType perspective(CameraType next){
        var current=Minecraft.getInstance().options.getCameraType();
        var v=station();
        if(v==null||seat!=v)clear();
        if(v==null)return next;
        var r=resolve(v,v.lastRound());
        return switch(MissilePerspective.action(current,watching(),viaCycle,r==null?-1:r.getId())){
            case VANILLA -> next;
            case WATCH -> {watch(v,r,true);yield current;}
            case ADVANCE -> {clear();yield next;}
            case RETURN -> {clear();yield current;}
        };
    }
    static void tick(Minecraft mc){
        if(seat==null)return;
        if(seat!=station()||seat.level()!=mc.level){clear();return;}
        if(mc.isPaused())return;
        if(waiting()){
            var next=resolve(seat,seat.lastRound());
            if(next!=null)watch(seat,next,false);
            return;
        }
        // A later automatic launch must not steal the camera from the watched round.
        var r=resolve(seat,shot);
        if(r==null){clear();return;}
        updateAngles(r,false);
    }
    private static void updateAngles(VehicleRound r,boolean first){
        var motion=r.getDeltaMovement();
        double horizontal=motion.horizontalDistance();
        float targetYaw=horizontal<1e-5?yaw:(float)Math.toDegrees(Math.atan2(-motion.x,motion.z))+30;
        float targetPitch=(float)-Math.toDegrees(Math.atan2(motion.y,horizontal))+9;
        oldYaw=first?targetYaw:yaw;
        oldPitch=first?targetPitch:pitch;
        yaw=Mth.rotLerp(.48f,oldYaw,targetYaw);
        pitch=Mth.lerp(.48f,oldPitch,targetPitch);
    }
    static Client.View frame(Vec3 center,float heading,float elevation,float age){
        // Ease the camera below a climbing round only once it has cleared the launcher.
        float u=Mth.clamp(age/8,0,1);
        float angle=Mth.clamp(elevation,7-61*u*u*(3-2*u),68);
        Vec3 eye=center.subtract(Vec3.directionFromRotation(angle,heading).normalize().scale(10));
        return new Client.View(eye,heading,angle,0);
    }
    static Client.View view(Vehicle v,float t){
        if(v!=seat||!watching()||ChuikaFeed.drawing)return null;
        var r=resolve(v,shot);
        if(r==null)return null;
        var center=r.getPosition(t);
        var frame=frame(center,Mth.rotLerp(t,oldYaw,yaw),Mth.lerp(t,oldPitch,pitch),r.tickCount+t);
        var hit=v.level().clip(new ClipContext(center,frame.position(),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,r));
        if(hit.getType()==HitResult.Type.MISS)return frame;
        return new Client.View(hit.getLocation().lerp(center,.04),frame.yaw(),frame.pitch(),0);
    }
    static Component label(){
        var v=station();
        String key=watching()?"return":waiting()?"waiting":v!=null&&resolve(v,v.lastRound())!=null?"watch":"next";
        return Component.translatable("flightblocks.round_camera."+key,Tactical.keyLabel(92));
    }
    static boolean hud(Minecraft mc,GuiGraphics g){
        var v=station();
        if(v==null||seat==null&&resolve(v,v.lastRound())==null)return false;
        var text=label();
        int w=mc.font.width(text)+16,x=(g.guiWidth()-w)/2,y=watching()?9:g.guiHeight()-70;
        g.fill(x,y,x+w,y+19,0xd3101924);
        g.fill(x,y,x+2,y+19,waiting()?0xffffbf72:0xff85e5d6);
        g.drawString(mc.font,text,x+8,y+6,0xffedf6fd);
        return watching();
    }
}
