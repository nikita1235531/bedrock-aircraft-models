package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** A server-driven rescue harness. The rider keeps the ordinary player model and inventory. */
public final class Parachute extends Entity {
    private int age,steps;
    private Vec3 target;
    Parachute(EntityType<? extends Parachute> type,Level level){
        super(type,level);
        setNoGravity(true);
    }
    static void eject(Jet jet,ServerPlayer pilot){
        if(pilot.getVehicle()!=jet||!pilot.isAlive()||jet.isRemoved())return;
        if(jet.onGround()){Avionics.note(pilot,"Катапультирование доступно в полёте");return;}
        var level=pilot.serverLevel();
        var chute=FlightBlocks.PARACHUTE.get().create(level);
        if(chute==null)return;
        var seat=jet.position().add(Jet.transform(jet.eye(jet.getFirstPassenger()!=pilot),
            Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
        var pos=new Vec3(seat.x,Math.max(jet.getY()+4,seat.y+.6),seat.z);
        chute.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),0);
        if(!level.noCollision(chute,chute.getBoundingBox().expandTowards(0,1.8,0))
                ||!level.getWorldBorder().isWithinBounds(chute.blockPosition())){
            Avionics.note(pilot,"Над кабиной препятствие");return;
        }
        var velocity=jet.getDeltaMovement();
        chute.setDeltaMovement(velocity.x*.22,.91,velocity.z*.22);
        if(!level.addFreshEntity(chute))return;
        jet.boarding.emergency=true;
        try{
            if(!pilot.startRiding(chute,true)){chute.discard();return;}
        }finally{jet.boarding.emergency=false;}
        pilot.resetFallDistance();
        pilot.setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ParticleTypes.POOF,pos.x,pos.y,pos.z,22,.45,.32,.45,.15);
        chute.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH,1,.75f);
    }

    static float opening(float age){
        float t=Math.clamp((age-7)/11f,0f,1f);
        return t*t*(3-2*t);
    }
    float openness(float t){return opening(age+t);}
    @Override public void tick(){
        super.tick();
        age++;
        if(level().isClientSide){
            if(steps>0)setPos(position().lerp(target,1./steps--));
            return;
        }
        if(!(getFirstPassenger() instanceof ServerPlayer pilot)||!pilot.isAlive()){
            discard();return;
        }
        pilot.resetFallDistance();
        var v=getDeltaMovement();
        float open=opening(age);
        double drag=.975-.10*open;
        double vy=Math.max(-.88+.58*open,v.y-.095);
        if(age==10)playSound(SoundEvents.WOOL_PLACE,1.4f,.55f);
        setDeltaMovement(v.x*drag,vy,v.z*drag);
        // Minecraft forwards the vehicle's accumulated fall damage to its passengers on impact.
        resetFallDistance();
        move(MoverType.SELF,getDeltaMovement());
        if(onGround()||isInWater()||isInLava()){
            setDeltaMovement(Vec3.ZERO);
            pilot.stopRiding();
            pilot.setDeltaMovement(Vec3.ZERO);
            pilot.resetFallDistance();
            discard();
        }
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int duration){
        target=new Vec3(x,y,z);steps=Math.clamp(duration,1,3);
        setRot(yaw,pitch);
    }
    @Override protected void positionRider(Entity rider,MoveFunction move){
        move.accept(rider,getX(),getY(),getZ());
        rider.resetFallDistance();
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){return position().add(0,.04,0);}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(4,6,4);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putInt("openTicks",age);}
    @Override protected void readAdditionalSaveData(CompoundTag t){age=t.getInt("openTicks");}
}
