package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

final class VehicleRound extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> GLOW=SynchedEntityData.defineId(VehicleRound.class,EntityDataSerializers.BOOLEAN);
    // Short, client-only history, released with this entity.
    Vec3[] path;
    int cursor;
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        return luminous()?distance<256*256:super.shouldRenderAtSqrDistance(distance);
    }
    private Vec3 mark;
    private double apex;
    private boolean climbing;
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(GLOW,false);
    }
    boolean luminous(){return entityData.get(GLOW);}
    VehicleRound(EntityType<? extends VehicleRound> type,Level level){super(type,level);}
    static boolean launch(ServerLevel level,Vec3 start,Vec3 end,Vehicle source,Player pilot){
        var round=Fleet.round.get().create(level);
        if(round==null)return false;
        round.setOwner(pilot==null?source:pilot);
        round.setPos(start);
        round.setNoGravity(true);
        var delta=end.subtract(start);
        round.entityData.set(GLOW,source.iskander()||source.buk());
        if(source.iskander()){
            round.mark=end;
            round.apex=start.y+FleetArc.RISE;
            round.climbing=true;
            round.setDeltaMovement(0,FleetArc.SPEED,0);
        }else round.shoot(delta.x,delta.y,delta.z,3,0);
        return level.addFreshEntity(round);
    }
    @Override protected Item getDefaultItem(){return BuiltInRegistries.ITEM.get(FlightBlocks.id("vehicle_round"));}
    @Override public void tick(){
        if(!level().isClientSide&&mark!=null){
            if(climbing&&getY()>=apex-.0001)climbing=false;
            Vec3 step=FleetArc.step(position(),mark,apex,climbing);
            if(!climbing&&step.lengthSqr()<.001){
                AircraftBlast.show((ServerLevel)level(),position(),2,true);
                discard();return;
            }
            setDeltaMovement(step);
            hasImpulse=true;
        }
        Vec3 old=position();
        super.tick();
        if(isRemoved())return;
        if(level().isClientSide){
            if(luminous())RoundTrail.emit(this,old);
            else level().addParticle(ParticleTypes.CLOUD,getX(),getY(),getZ(),0,.01,0);
        }else if(tickCount>(mark!=null?145:70))discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);
        t.putBoolean("FBGlow",luminous());
        if(mark!=null){
            t.putDouble("FBX",mark.x);t.putDouble("FBY",mark.y);t.putDouble("FBZ",mark.z);
            t.putDouble("FBTop",apex);t.putBoolean("FBRise",climbing);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);
        entityData.set(GLOW,t.getBoolean("FBGlow"));
        if(t.contains("FBTop")){
            apex=t.getDouble("FBTop");climbing=t.getBoolean("FBRise");
            mark=new Vec3(t.getDouble("FBX"),t.getDouble("FBY"),t.getDouble("FBZ"));
        }
    }
    @Override protected void onHit(HitResult hit){
        if(!(level() instanceof ServerLevel world)||isRemoved())return;
        if(hit instanceof EntityHitResult contact){
            var e=contact.getEntity();
            if(e!=getOwner()&&(getOwner()==null||!getOwner().isAlliedTo(e)))
                e.hurt(damageSources().thrown(this,getOwner()),20);
        }
        AircraftBlast.show(world,hit.getLocation(),2,true);

        discard();
    }
}
