package flightblocks;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Arcade map drop. A fixed Minecraft block is selected before release. */
final class Kab500 extends Entity {
    UUID source;
    private BlockPos mark;
    private Vec3 start;
    private int duration;

    Kab500(EntityType<? extends Kab500> type,Level level){super(type,level);}
    static boolean reachable(Vec3 from,BlockPos block){
        return block.getY()+2<from.y && block.getCenter().distanceToSqr(from)<=512*512;
    }
    static Kab500 drop(ServerLevel level,Jet jet,Vec3 pos,BlockPos target){
        var bomb=FlightBlocks.BOMB.get().create(level);
        if(bomb==null||target==null||!reachable(jet.position(),target))return null;
        bomb.source=jet.getUUID();
        bomb.start=pos;
        bomb.mark=target.immutable();
        bomb.duration=Math.clamp((int)(pos.distanceTo(target.getCenter())/3),25,165);
        bomb.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),0);
        return level.addFreshEntity(bomb)?bomb:null;
    }
    static Vec3 frame(Vec3 start,BlockPos mark,double t){
        var end=mark.getCenter().add(0,-1,0);
        return start.lerp(end,t).with(net.minecraft.core.Direction.Axis.Y,start.y+(end.y-start.y)*t*t);
    }
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel level))return;
        if(mark==null||start==null){discard();return;}
        double t=Math.min(1,tickCount/(double)duration);
        Vec3 next=frame(start,mark,t);
        if(!level.hasChunkAt(BlockPos.containing(next))){discard();return;}
        var hit=level.clip(new ClipContext(position(),next,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,this));
        Vec3 step=next.subtract(position());
        setDeltaMovement(step);
        setRot((float)Math.toDegrees(Math.atan2(-step.x,step.z)),(float)Math.toDegrees(Math.atan2(-step.y,step.horizontalDistance())));
        setPos(hit.getType()==HitResult.Type.MISS?next:hit.getLocation());
        if(hit.getType()!=HitResult.Type.MISS||t>=1){
            AircraftBlast.effect(level,position(),4f,
                ru.player.cruisemissiles.network.payload.ExplosionFxPayload.AMMUNITION_COOKOFF_ID);
            discard();
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){}
    @Override public boolean shouldBeSaved(){return false;}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
}
