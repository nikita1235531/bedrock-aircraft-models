package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import java.util.UUID;

public final class Missile extends Entity {
    static final EntityDataAccessor<Integer> SOURCE=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> BANK=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.FLOAT);
    private static final TicketType<ChunkPos> TRACK=TicketType.create("flightblocks_store",
        java.util.Comparator.comparingLong(ChunkPos::toLong),15);
    final Weapon weapon;
    private Entity target;
    private Jet source;
    private UUID targetId,sourceId;
    private Vec3 point,origin;
    private double age;
    private int steps;
    private Vec3 next;
    private float yaw,pitch;
    Missile(EntityType<? extends Missile> t,Level level,Weapon weapon){
        super(t,level);this.weapon=weapon;setNoGravity(true);
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(SOURCE,-1).define(AGE,0).define(BANK,0f);
    }
    boolean from(Jet j){return j.getUUID().equals(sourceId);}
    float bank(){return entityData.get(BANK)*(float)Math.max(0,1-age/16);}
    float age(float partial){return (float)Math.max(0,age-1+partial);}
    void release(Jet j,int slot,int index,Entity air,BlockPos ground){
        source=j;sourceId=j.getUUID();
        entityData.set(SOURCE,j.getId());entityData.set(BANK,j.roll);
        origin=j.position().add(Jet.transform(Weapon.mount(j.variant,slot,index,j.speed()),Jet.attitude(j.getYRot(),j.getXRot(),j.roll)));
        moveTo(origin.x,origin.y,origin.z,j.getYRot(),j.getXRot());
        if(weapon==Weapon.STORM)point=ground.getCenter();
        else {target=air;targetId=air.getUUID();}
        setDeltaMovement(j.getDeltaMovement());
    }
    @Override public void lerpTo(double x,double y,double z,float heading,float tilt,int ticks){
        next=new Vec3(x,y,z);yaw=heading;pitch=tilt;steps=2;
    }
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<512*512;}
    @Override public boolean isPickable(){return true;}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource damage,float value){
        if(!level().isClientSide&&value>0)discard();
        return true;
    }
    private void finish(Vec3 pos){
        if(isRemoved())return;
        discard();
        level().explode(source,pos.x,pos.y,pos.z,weapon==Weapon.STORM?4f:2.5f,Level.ExplosionInteraction.NONE);
    }
    public void tick(){
        super.tick();
        if(level().isClientSide){
            age=age==0?Math.max(1,entityData.get(AGE)):age+1;
            if(steps>0){
                setPos(position().lerp(next,1./steps));
                setRot(Mth.rotLerp(1f/steps,getYRot(),yaw),Mth.rotLerp(1f/steps,getXRot(),pitch));steps--;
            }
            if(age>(weapon==Weapon.STORM?120:5)){
                Vec3 end=position().subtract(Vec3.directionFromRotation(getXRot(),getYRot()).scale(weapon==Weapon.STORM?2.63:1.55));
                level().addParticle(ParticleTypes.FLAME,end.x,end.y,end.z,0,0,0);
                if(tickCount%2==0)level().addParticle(ParticleTypes.SMOKE,end.x,end.y,end.z,0,0,0);
            }
            return;
        }
        var world=(ServerLevel)level();
        age++;
        if(age>1050||origin==null||position().distanceToSqr(origin)>6144.*6144){discard();return;}
        if(age%5==1)entityData.set(AGE,(int)age);
        if(source==null&&sourceId!=null&&world.getEntity(sourceId) instanceof Jet j){
            source=j;j.systems.launches.add(this);entityData.set(SOURCE,j.getId());
        }
        Vec3 delta;
        if(weapon==Weapon.STORM){
            if(point==null){discard();return;}
            if(age<=StormMotion.END_FRAME){
                Vec3 drift=getDeltaMovement().multiply(.97,0,.97);
                delta=new Vec3(drift.x,origin.y+StormMotion.offsetY((int)age)-getY(),drift.z);
            }else{
                Vec3 to=point.subtract(position());
                double speed=Math.min(5.5,1+(age-120)*.1);
                if(to.length()<=speed){finish(point);return;}
                delta=to.normalize().scale(speed);
            }
        }else{
            if(target==null&&targetId!=null)target=world.getEntity(targetId);
            if(target==null||!target.isAlive()||age>260||target.level()!=level()){discard();return;}
            if(target instanceof Jet j){
                j.systems.incoming=10;
                if(j.systems.flareTicks>0){discard();return;}
            }
            Vec3 to=target.getBoundingBox().getCenter().subtract(position());
            if(age<5)delta=getDeltaMovement().add(0,-.045,0);
            else{
                double speed=weapon==Weapon.R60?7:weapon==Weapon.R73?7.5:weapon==Weapon.R77?8.5:8;
                if(to.length()<=speed){
                    if(target instanceof Missile m)m.discard();
                    finish(target.getBoundingBox().getCenter());return;
                }
                delta=to.normalize().scale(speed);
            }
        }
        if(!Double.isFinite(delta.lengthSqr())){discard();return;}
        Vec3 dest=position().add(delta);
        if(tickCount%3==1){
            var ahead=new ChunkPos(BlockPos.containing(dest.add(delta.scale(3))));
            world.getChunkSource().addRegionTicket(TRACK,ahead,3,ahead);
            world.getChunkSource().addRegionTicket(TRACK,chunkPosition(),3,chunkPosition());
        }
        var hit=world.clip(new ClipContext(position(),dest,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,this));
        if(hit.getType()!=HitResult.Type.MISS){finish(hit.getLocation());return;}
        setDeltaMovement(delta);
        setPos(dest);
        if(delta.lengthSqr()>.001){
            setRot(Mth.rotLerp(.4f,getYRot(),(float)Math.toDegrees(Math.atan2(-delta.x,delta.z))),
                Mth.rotLerp(.4f,getXRot(),(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()))));
        }
    }
    protected void addAdditionalSaveData(CompoundTag t){
        if(origin!=null){t.putDouble("ox",origin.x);t.putDouble("oy",origin.y);t.putDouble("oz",origin.z);}
        if(point!=null)t.putLong("mark",BlockPos.containing(point).asLong());
        t.putInt("age",(int)age);
        if(sourceId!=null)t.putUUID("owner",sourceId);
        if(targetId!=null)t.putUUID("lock",targetId);
    }
    protected void readAdditionalSaveData(CompoundTag t){
        origin=new Vec3(t.getDouble("ox"),t.getDouble("oy"),t.getDouble("oz"));
        if(t.contains("mark"))point=BlockPos.of(t.getLong("mark")).getCenter();
        age=t.getInt("age");entityData.set(AGE,(int)age);
        if(t.hasUUID("owner"))sourceId=t.getUUID("owner");
        if(t.hasUUID("lock"))targetId=t.getUUID("lock");
    }
}