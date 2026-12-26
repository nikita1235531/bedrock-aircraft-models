package flightblocks;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import ru.player.cruisemissiles.entity.Mavic3TEntity;

/** A cosmetic tether. The server independently checks the held tool, reach and line of sight. */
final class Fiber {
    record Cut() implements CustomPacketPayload {
        static final Type<Cut> TYPE=new Type<>(FlightBlocks.id("cut_fiber"));
        public Type<Cut> type(){return TYPE;}
    }
    record Line(Mavic3TEntity drone,Vec3 start,Vec3 end){
        Vec3 point(double fraction){
            return start.lerp(end,fraction).add(0,-1.2*fraction*(1-fraction),0);
        }
    }
    static Line line(Mavic3TEntity d,float partial){
        if(!d.isAlive()||!DroneLink.optical(d)||DroneLink.of(d).flightblocks$cut())return null;
        var origin=DroneLink.of(d).flightblocks$anchor().getCenter();
        return new Line(d,origin,d.getPosition(partial).add(0,.1,0));
    }
    static Line target(Player player){
        if(!player.getMainHandItem().is(Items.SHEARS)||player.isSpectator()||!player.mayBuild())return null;
        var eye=player.getEyePosition();
        Vec3 end=eye.add(player.getLookAngle().scale(player.entityInteractionRange()));
        var level=player.level();
        end=level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getLocation();
        Line best=null;
        double distance=Double.MAX_VALUE;
        for(var drone:level.getEntitiesOfClass(Mavic3TEntity.class,player.getBoundingBox().inflate(136))){
            Line line=line(drone,1);
            if(line==null||line.start.distanceToSqr(line.end)>128*128)continue;
            int steps=(int)Math.ceil(line.start.distanceTo(line.end)*6)+1;
            for(int i=0;i<=steps;i++){
                var pos=line.point((double)i/steps);
                if(pos.distanceToSqr(eye)>25)continue;
                var hit=new AABB(pos,pos).inflate(.16).clip(eye,end);
                if(hit.isPresent()&&hit.get().distanceToSqr(eye)<distance){
                    distance=hit.get().distanceToSqr(eye);
                    best=line;
                }
            }
        }
        return best;
    }
    static void cut(Player player){
        var line=target(player);
        if(line==null)return;
        var link=DroneLink.of(line.drone);
        link.flightblocks$wire(link.flightblocks$anchor(),true);
        player.getMainHandItem().hurtAndBreak(1,player,EquipmentSlot.MAINHAND);
        player.level().playSound(null,player.blockPosition(),SoundEvents.SHEEP_SHEAR,SoundSource.PLAYERS,.65f,1.2f);
        var message=Component.translatable("flightblocks.chuika.cut");
        player.displayClientMessage(message,true);
    }
}
