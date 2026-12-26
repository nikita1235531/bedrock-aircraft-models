package flightblocks;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** A short fire tail and a wind-dispersed wake which survives its source. */
final class WreckTrail {
    private record Sample(Vec3 pos,long time,double seed){}
    private static final ArrayDeque<Sample> smoke=new ArrayDeque<>();
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);
    private static final int LIFE=92;

    static void emit(ClientLevel level,Vec3 from,Vec3 to){
        if(world.get()!=level){
            world=new WeakReference<>(level);
            smoke.clear();
        }
        int count=Math.clamp((int)Math.ceil(from.distanceTo(to)/.85),1,8);
        for(int i=1;i<=count;i++){
            if(smoke.size()>=2048)smoke.removeFirst();
            smoke.addLast(new Sample(from.lerp(to,i/(double)count),level.getGameTime(),level.random.nextDouble()*6.28));
        }
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(mc.level==null||world.get()!=mc.level){smoke.clear();return;}
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        while(!smoke.isEmpty()&&now-smoke.getFirst().time>=LIFE)smoke.removeFirst();
        if(smoke.isEmpty())return;
        var out=PlumeBatch.begin();
        var matrix=event.getPoseStack().last().pose();
        var camera=event.getCamera();
        var eye=camera.getPosition();
        Vec3 right=new Vec3(camera.getLeftVector()).reverse(),up=new Vec3(camera.getUpVector());
        for(var s:smoke){
            double age=now-s.time;
            if(age<0||s.pos.distanceToSqr(eye)>640*640)continue;
            double n=s.seed,spread=.14+.015*age;
            var center=s.pos.subtract(eye).add(.038*age+spread*Math.sin(n),
                .065*age+spread*Math.cos(n),spread*Math.sin(n*2));
            double r=(1.34+.039*age)*(.95+.22*Math.sin(n*3));
            int alpha=(int)(178*Math.min(1,age/7)*Math.pow(1-age/LIFE,1.35));
            FlareDisplay.glow(out,matrix,center,right,up,r,(alpha<<24)|0x262428,12);
            if(age<9){
                double fire=(1-age/9)*(.93+.22*Math.cos(n+age));
                FlareDisplay.glow(out,matrix,center,right,up,2.4*fire,0xbaff4d0b,12);
                FlareDisplay.glow(out,matrix,center,right,up,1.4*fire,0xffffa52e,12);
                FlareDisplay.glow(out,matrix,center,right,up,.68*fire,0xfffff8bf,6);
            }
        }
        PlumeBatch.end(out);
    }
}
