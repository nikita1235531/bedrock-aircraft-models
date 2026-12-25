package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class Cannon {
    static final int CAPACITY=150;
    final GunBallistics barrel=new GunBallistics();
    private record Round(java.util.UUID owner,Vec3 start,Vec3 velocity,double remaining,boolean tracer){}
    private final java.util.ArrayDeque<Round> rounds=new java.util.ArrayDeque<>();
    static int capacity(int variant){return variant==FlightBlocks.F16C?CAPACITY:variant==FlightBlocks.F22?480: variant==FlightBlocks.RAFALE?125:CAPACITY;}


    static Vec3 muzzle(int variant){
        // Position just ahead of the skin on each current mesh, in model space.
        return switch(variant){
            case 0,1 -> new Vec3(-.76,2.1,-4.70);
            case 2,3 -> new Vec3(-.74,2.1,-4.76);
            case 4,5 -> new Vec3(.86,2.6,-5.25);
            case 6 -> new Vec3(1.18,2.8,-3.20);
            case FlightBlocks.RAFALE -> new Vec3(.89,2.32,-3.60);
            case FlightBlocks.F16C -> new Vec3(-.84,2.05,-2.21);
            case FlightBlocks.F22 -> new Vec3(.89,2.32,-4.14);
            default -> throw new IllegalArgumentException("Aircraft "+variant);
        };
    }
    private static boolean eligible(Jet source,Entity other){
        if(!other.isAlive()||other.isSpectator()||other.getRootVehicle()==source)return false;
        if(other instanceof Jet)return true;
        return other instanceof LivingEntity&&!(other.getVehicle() instanceof Jet)&&other.isPickable();
    }
    static void fire(Jet source,ServerPlayer pilot){
        var s=source.systems;
        var gun=s.cannon;
        if(s.rounds<=0||s.fold>.01f||s.blackout()||source.getFirstPassenger()!=pilot||!gun.barrel.fire())return;
        var level=pilot.serverLevel();
        var rotation=Jet.attitude(source.getYRot(),source.getXRot(),source.roll);
        var muzzle=source.position().add(Jet.transform(muzzle(source.variant),rotation));
        double radius=gun.barrel.spread()*Math.sqrt(level.random.nextDouble());
        double angle=level.random.nextDouble()*2*Math.PI;
        var direction=rotation.transform(new org.joml.Vector3f((float)(radius*Math.cos(angle)),(float)(radius*Math.sin(angle)),-1));
        var v=source.flight.velocity;
        var velocity=GunBallistics.velocity(new Vec3(direction.x,direction.y,direction.z),new Vec3(v.x,v.y,v.z));
        gun.rounds.add(new Round(pilot.getUUID(),muzzle,velocity,GunBallistics.RANGE,(capacity(source.variant)-s.rounds)%4==0));
        s.rounds--;
        level.broadcastEntityEvent(source,Jet.GUN_SOUND);
        JetParticles.flash(level,muzzle,velocity.normalize());
    }

    void tick(Jet source){
        barrel.tick();
        if(rounds.isEmpty())return;
        var level=(net.minecraft.server.level.ServerLevel)source.level();
        for(int i=rounds.size();i>0;i--){
            Round round=rounds.removeFirst();
            if(level.getPlayerByUUID(round.owner) instanceof ServerPlayer pilot)
                advance(source,pilot,round);
        }
    }

    private void advance(Jet source,ServerPlayer pilot,Round round){
        var level=pilot.serverLevel();
        var axis=round.start;
        var step=GunBallistics.segment(round.velocity,round.remaining);
        var end=axis.add(step);
        if(step.lengthSqr()<.0001||!level.hasChunkAt(net.minecraft.core.BlockPos.containing(end)))return;
        var block=level.clip(new ClipContext(axis,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source));
        if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        Entity target=null;
        double nearest=1;
        for(var e:level.getEntities(source,new AABB(axis,end).inflate(13),other->eligible(source,other)&&other!=pilot)){
            double hit=Double.POSITIVE_INFINITY;
            if(e instanceof Jet j){
                for(var box:PlaneCollision.partsOf(j))hit=Math.min(hit,box.entry(axis,end));
            }else{
                var contact=e.getBoundingBox().clip(axis,end);
                if(e.getBoundingBox().contains(axis))hit=0;
                else if(contact.isPresent())hit=axis.distanceTo(contact.get())/Math.max(.001,axis.distanceTo(end));
            }
            if(hit<nearest){nearest=hit;target=e;}
        }
        Vec3 point=axis.lerp(end,nearest);
        if(round.tracer)JetParticles.trace(level,axis,point,round.remaining==GunBallistics.RANGE);
        if(target==null&&block.getType()==HitResult.Type.MISS){
            double left=round.remaining-step.length();
            if(left>.001)rounds.add(new Round(round.owner,end,GunBallistics.step(round.velocity),left,round.tracer));
            return;
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,6,.12,.12,.12,.12);
        if(target==null)return;
        Entity crew=target instanceof Jet?target.getFirstPassenger():target;
        if(crew!=null&&(pilot.isAlliedTo(crew)||crew instanceof Player p&&!pilot.canHarmPlayer(p)))return;
        if(target instanceof Jet j){
            if(j.isInvulnerableTo(pilot.damageSources().playerAttack(pilot)))return;
            j.impact(point,8,pilot,round.velocity.scale(-1));
        }else if(!target.hurt(pilot.damageSources().playerAttack(pilot),5))return;
        source.systems.gunHit=5;
    }
}
