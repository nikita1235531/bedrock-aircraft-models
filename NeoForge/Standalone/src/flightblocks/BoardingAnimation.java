package flightblocks;

import java.util.WeakHashMap;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

public final class BoardingAnimation {
    private record Motion(int tick,int step,int approach,int climb,int settle,int side,float yaw){
        float age(Player p,float t){return step+Math.min(2,p.tickCount-tick+t);}
        float weight(float age){return ease((age+approach)/approach);}
        float crossing(float age){return ease((age-climb)/settle);}
    }
    private static final WeakHashMap<Player,Motion> motion=new WeakHashMap<>();
    private static float ease(float t){t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    static void track(Jet j,CompoundTag tag){
        if(!tag.contains("step")||!(j.level().getEntity(tag.getInt("climber")) instanceof Player p))return;
        int step=tag.getInt("step");
        Motion old=motion.get(p);
        if(old!=null&&old.step==step&&p.tickCount-old.tick<=3)return;
        motion.put(p,new Motion(p.tickCount,step,tag.getInt("approach"),Boarding.climbTime(j.boarding.spec),
            tag.getInt("settle"),tag.getInt("side"),j.getYRot()));
    }
    private static Motion current(Player p){
        Motion m=motion.get(p);
        return m==null||p.tickCount-m.tick>2||p.isPassenger()||p.isShiftKeyDown()?null:m;
    }
    static void face(RenderPlayerEvent.Pre event){
        Player p=event.getEntity();
        Motion m=current(p);
        if(m==null)return;
        float t=event.getPartialTick(),age=m.age(p,t);
        float body=Mth.rotLerp(t,p.yBodyRotO,p.yBodyRot);
        float facing=m.yaw-90*m.side*(1-m.crossing(age));
        event.getPoseStack().mulPose(Axis.YP.rotationDegrees(Mth.wrapDegrees(body-facing)*m.weight(age)));
    }
    public static void apply(PlayerModel<?> model,LivingEntity entity,float time){
        if(!(entity instanceof Player p))return;
        Motion m=current(p);
        if(m==null)return;
        float age=m.age(p,Mth.clamp(time-p.tickCount,0,1));
        float w=m.weight(age),sit=m.crossing(age);
        float phase=(float)(Math.PI*Math.round(m.climb/6f)*Boarding.travel(age/m.climb));
        float stride=Mth.sin(phase)*(1-sit);
        model.head.xRot=Mth.lerp(w,model.head.xRot,-.38f+.62f*sit);
        model.head.yRot*=1-w;
        model.body.xRot=Mth.lerp(w,model.body.xRot,.16f+.28f*sit);
        for(int side:new int[]{-1,1}){
            var arm=side<0?model.leftArm:model.rightArm;
            var leg=side<0?model.leftLeg:model.rightLeg;
            arm.xRot=Mth.lerp(w,arm.xRot,-1.96f+.63f*side*stride+1.12f*sit);
            arm.yRot=Mth.lerp(w,arm.yRot,-side*.14f);
            arm.zRot*=1-w;
            leg.xRot=Mth.lerp(w,leg.xRot,-.37f-.56f*side*stride-.87f*sit);
            leg.yRot=Mth.lerp(w,leg.yRot,side*.14f);
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }
}
