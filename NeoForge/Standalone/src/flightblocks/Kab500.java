package flightblocks;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Arcade map drop. A fixed Minecraft block is selected before release. */
final class Kab500 extends Entity {
    UUID source;
    private BlockPos mark;
    private Vec3 start;
    private int duration,progress,waiting;
    private static final TicketType<Integer> PATH=TicketType.create("flightblocks_kab",Integer::compare,12);

    Kab500(EntityType<? extends Kab500> type,Level level){super(type,level);}
    static boolean reachable(Vec3 from,BlockPos block){
        return KabMotion.reachable(from.y-block.getY(),block.getCenter().distanceToSqr(from));
    }
    static Kab500 drop(ServerLevel level,Jet jet,Vec3 pos,BlockPos target){
        var bomb=FlightBlocks.BOMB.get().create(level);
        if(bomb==null||target==null||!reachable(jet.position(),target))return null;
        bomb.source=jet.getUUID();
        if(jet.getFirstPassenger()!=null)bomb.getPersistentData().putUUID("FlightBlocksPilot",jet.getFirstPassenger().getUUID());
        bomb.start=pos;
        bomb.mark=target.immutable();
        bomb.duration=KabMotion.duration(pos.distanceTo(target.getCenter()));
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
        double t=Math.min(1,(progress+1)/(double)duration);
        Vec3 next=frame(start,mark,t);
        BlockPos at=BlockPos.containing(next);
        if(!level.getWorldBorder().isWithinBounds(at)){discard();return;}
        // Short-lived tickets move with the entity, independently of F5.
        // Never request the entire path or synchronously generate terrain.
        if((tickCount&3)==1){
            var cache=level.getChunkSource();
            var current=chunkPosition();
            cache.addRegionTicket(PATH,current,2,getId());
            var step=new ChunkPos(at);
            if(!step.equals(current))cache.addRegionTicket(PATH,step,2,getId());
            var ahead=frame(start,mark,Math.min(1,(progress+6)/(double)duration));
            var future=new ChunkPos(BlockPos.containing(ahead));
            if(!future.equals(current)&&!future.equals(step))cache.addRegionTicket(PATH,future,2,getId());
        }
        if(!level.isPositionEntityTicking(at)){
            setDeltaMovement(Vec3.ZERO);
            if(++waiting>=200)discard();
            return;
        }
        waiting=0;
        progress++;
        var hit=level.clip(new ClipContext(position(),next,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,this));
        Vec3 step=next.subtract(position());
        setDeltaMovement(step);
        setRot((float)Math.toDegrees(Math.atan2(-step.x,step.z)),(float)Math.toDegrees(Math.atan2(-step.y,step.horizontalDistance())));
        setPos(hit.getType()==HitResult.Type.MISS?next:hit.getLocation());
        if(hit.getType()!=HitResult.Type.MISS||t>=1){
            MissileBlast.ground(level,this,position(),step,6f,1.5,null);
            discard();
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){}
    @Override public boolean shouldBeSaved(){return false;}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
}
