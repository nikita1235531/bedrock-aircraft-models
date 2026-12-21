package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class Cannon {
    static final int CAPACITY=150;
    private static final int RANGE=160;
    static int capacity(int variant){return variant==FlightBlocks.F16C?CAPACITY:variant==FlightBlocks.F22?480: variant==FlightBlocks.RAFALE?125:CAPACITY;}
    private Cannon(){}

    static Vec3 muzzle(int variant){
        if(variant==FlightBlocks.F16C)return new Vec3(-.84,2.75,-2.62);
        if(variant==FlightBlocks.F22)return new Vec3(.89,2.85,-4.06);
        if(variant==FlightBlocks.RAFALE)return new Vec3(.89,2.52,-3.15);
        return new Vec3(0,Jet.AXIS,variant==2||variant==3?-12.1:-10.1);
    }
    private static boolean eligible(ServerPlayer pilot,Jet source,Entity other){
        if(!other.isAlive()||other.isSpectator()||other.getRootVehicle()==source)return false;
        if(other instanceof Jet)return true;
        return other instanceof LivingEntity&&!(other.getVehicle() instanceof Jet)&&other.isPickable();
    }
    static void fire(Jet source,ServerPlayer pilot){
        var s=source.systems;
        if(s.rounds<=0||s.gunDelay>0||s.fold>.01f||s.blackout()||source.getFirstPassenger()!=pilot)return;
        var level=pilot.serverLevel();
        var axis=source.position().add(0,Jet.AXIS,0);
        var muzzle=source.position().add(Jet.transform(muzzle(source.variant),Jet.attitude(source.getYRot(),source.getXRot(),source.roll)));
        var end=axis.add(source.getLookAngle().scale(RANGE));
        var block=level.clip(new ClipContext(axis,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source));
        if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        Entity target=null;
        double nearest=1;
        for(var e:level.getEntities(source,new AABB(axis,end).inflate(13),other->eligible(pilot,source,other))){
            double hit=Double.POSITIVE_INFINITY;
            if(e instanceof Jet j){
                for(var box:PlaneCollision.partsOf(j))hit=Math.min(hit,box.entry(axis,end));
            }else{
                var contact=e.getBoundingBox().clip(axis,end);
                if(contact.isPresent())hit=axis.distanceTo(contact.get())/Math.max(.001,axis.distanceTo(end));
            }
            if(hit<nearest){nearest=hit;target=e;}
        }
        Vec3 point=axis.lerp(end,nearest);
        s.rounds--;s.gunDelay=2;
        source.playSound(SoundEvents.FIREWORK_ROCKET_BLAST,1.05f,.66f+source.getRandom().nextFloat()*.1f);
        if(point.distanceToSqr(axis)>muzzle.distanceToSqr(axis)){
            level.sendParticles(ParticleTypes.FLAME,muzzle.x,muzzle.y,muzzle.z,5,.11,.11,.11,.065);
            int steps=(int)Math.ceil(point.distanceTo(muzzle)/4);
            for(int i=1;i<=steps;i++){
                var pos=muzzle.lerp(point,(double)i/steps);
                level.sendParticles(ParticleTypes.CRIT,pos.x,pos.y,pos.z,1,0,0,0,0);
            }
        }
        if(target!=null||block.getType()!=HitResult.Type.MISS)
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,6,.12,.12,.12,.12);
        if(target==null)return;
        Entity crew=target instanceof Jet?target.getFirstPassenger():target;
        if(crew!=null&&(pilot.isAlliedTo(crew)||crew instanceof Player p&&!pilot.canHarmPlayer(p)))return;
        if(target instanceof Jet j){
            if(j.isInvulnerableTo(pilot.damageSources().playerAttack(pilot)))return;
            j.impact(point,8,pilot,muzzle.subtract(point));
        }else if(!target.hurt(pilot.damageSources().playerAttack(pilot),5))return;
        s.gunHit=5;
    }
}
