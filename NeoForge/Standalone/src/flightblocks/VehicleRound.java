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
    static final byte BUK=1, M=2, K=3;
    private static final EntityDataAccessor<Byte> BODY=SynchedEntityData.defineId(VehicleRound.class,EntityDataSerializers.BYTE);
    byte body(){return entityData.get(BODY);}
    double length(){return body()==BUK?3.58:body()==K?4.6:4.58;}
    Vec3 tailOffset(){return getDeltaMovement().normalize().scale(-length()*.5);}
    // Client-only sample to bridge network interpolation steps.
    Vec3 lastSmoke;
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        return luminous()?distance<256*256:super.shouldRenderAtSqrDistance(distance);
    }
    private Vec3 mark;
    private Vec3 origin;
    private int frame;
    private boolean legacy;
    private java.util.UUID follow,station;

    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(GLOW,false);b.define(BODY,BUK);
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
            round.entityData.set(BODY,source.model.equals("iskander_k")?K:M);
            round.mark=end;
            round.origin=start;
            round.setDeltaMovement(FleetArc.point(start,end,1d/FleetArc.TICKS).subtract(start));
        }else{
            round.shoot(delta.x,delta.y,delta.z,3,0);
            if(source.buk()&&source.fireMode()!=0&&level.getEntity(source.target()) instanceof Jet j){
                round.follow=j.getUUID();
                round.station=source.getUUID();
            }
        }
        boolean added=level.addFreshEntity(round);
        if(added&&round.luminous()){
            source.launched(round.getId());
            FleetAudio.station(source,source.buk()?FleetAudio.BUK_LAUNCH:FleetAudio.LAUNCH);
        }
        return added;
    }
    @Override protected Item getDefaultItem(){return BuiltInRegistries.ITEM.get(FlightBlocks.id("vehicle_round"));}
    @Override public void tick(){
        if(!level().isClientSide&&mark!=null){
            if(frame>=FleetArc.TICKS||legacy&&position().distanceToSqr(mark)<.001){
                AircraftBlast.show((ServerLevel)level(),position(),2,true);
                discard();return;
            }
            Vec3 next=FleetArc.point(origin,mark,++frame/(double)FleetArc.TICKS);
            Vec3 delta=legacy?mark.subtract(position()):next.subtract(position());
            setDeltaMovement(legacy&&delta.lengthSqr()>9?delta.normalize().scale(3):delta);
            hasImpulse=true;
        }
        // Game-only following of the selected entity. Never switch to a different contact.
        if(follow!=null&&level() instanceof ServerLevel world){
            if(world.getEntity(station) instanceof Vehicle v&&v.armed()&&v.fireMode()!=0
                    &&v.target()>=0&&world.getEntity(v.target()) instanceof Jet j
                    &&follow.equals(j.getUUID())&&v.hostile(j,false)){
                setDeltaMovement(j.getBoundingBox().getCenter().subtract(position()).normalize().scale(getDeltaMovement().length()));
                hasImpulse=true;
            }else follow=null;
        }
        // A missed Buk shot must not be suspended indefinitely in an inactive chunk.
        if(luminous()&&mark==null&&level() instanceof ServerLevel world
                &&!world.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(position().add(getDeltaMovement())))){
            discard();return;
        }
        Vec3 old=position();
        super.tick();
        if(isRemoved())return;
        if(level().isClientSide){
            if(luminous())RoundTrail.emit(this,old);
            else level().addParticle(ParticleTypes.CLOUD,getX(),getY(),getZ(),0,.01,0);
        }else if(tickCount>(mark!=null?FleetArc.TICKS+1:70))discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);
        t.putBoolean("FBGlow",luminous());t.putByte("FBBody",body());
        if(follow!=null){t.putUUID("FBContact",follow);t.putUUID("FBStation",station);}
        if(mark!=null){
            t.putDouble("FBX",mark.x);t.putDouble("FBY",mark.y);t.putDouble("FBZ",mark.z);
            t.putDouble("FBStartX",origin.x);t.putDouble("FBStartY",origin.y);t.putDouble("FBStartZ",origin.z);
            t.putInt("FBFrame",frame);t.putBoolean("FBLegacy",legacy);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);
        entityData.set(GLOW,t.getBoolean("FBGlow"));
        byte body=t.contains("FBBody")?t.getByte("FBBody"):(t.contains("FBX")?M:BUK);
        entityData.set(BODY,body==K||body==M?body:BUK);
        if(t.hasUUID("FBContact")&&t.hasUUID("FBStation")){
            follow=t.getUUID("FBContact");station=t.getUUID("FBStation");
        }
        if(t.contains("FBFrame")||t.contains("FBTop")){
            legacy=t.contains("FBTop")||t.getBoolean("FBLegacy");
            origin=new Vec3(t.getDouble("FBStartX"),t.getDouble("FBStartY"),t.getDouble("FBStartZ"));
            frame=Math.clamp(t.getInt("FBFrame"),0,FleetArc.TICKS);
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
