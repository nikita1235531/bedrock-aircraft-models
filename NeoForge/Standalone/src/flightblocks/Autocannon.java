package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** The two 30 mm guns of an air defence vehicle. Every round flies its own path, two leave per tick. */
final class Autocannon implements Shells.Rules {
    static final double RANGE=230;
    private final Vehicle source;
    private final Shells shells=new Shells(Shells.Gun.TWIN);
    int heat;
    Autocannon(Vehicle source){this.source=source;}

    /** Aim point that lets a round meet the target, with the drop of the round added. */
    static Vec3 lead(Vec3 from,Vec3 target,Vec3 motion){
        Vec3 point=MissileFlight.intercept(from,GunBallistics.SPEED*.95,target,motion);
        double time=point.distanceTo(from)/(GunBallistics.SPEED*.95);
        return point.add(0,.5*GunBallistics.GRAVITY*time*time,0);
    }
    void fire(ServerLevel level,Vec3 muzzle,Vec3 direction){
        heat=Math.min(120,heat+2);
        double spread=.0045+.00006*heat;
        var rng=level.random;
        Vec3 aim=direction.add(rng.nextGaussian()*spread,rng.nextGaussian()*spread,rng.nextGaussian()*spread);
        shells.add(muzzle,GunBallistics.velocity(aim,source.getDeltaMovement()),GunBallistics.RANGE,null);
    }
    void tick(ServerLevel level){
        if(heat>0)heat--;
        shells.tick(level,source,this);
    }
    @Override public boolean eligible(Entity e){
        return e.isAlive()&&!e.isSpectator()&&e.getRootVehicle()!=source&&!(e.getVehicle() instanceof Jet)
            &&(e instanceof Jet||e instanceof Missile m&&!m.weapon.station()||e instanceof Kab500||e instanceof Drone||e instanceof Vehicle||e instanceof LivingEntity&&e.isPickable());
    }
    // The fuzes of the shells cover small targets that a straight line would miss.
    @Override public double entry(Entity e,Vec3 from,Vec3 to){return contact(e,from,to,1);}
    @Override public void damage(ServerLevel level,Entity e,Vec3 point,Vec3 velocity,float force,java.util.UUID owner){
        strike(level,e,point,velocity,Shells.Gun.TWIN.jet*force,Shells.Gun.TWIN.other*force,source.gunner() instanceof ServerPlayer p?p:null);
    }
    static double contact(Entity e,Vec3 from,Vec3 to,double fuze){
        double hit=Double.POSITIVE_INFINITY;
        if(e instanceof Jet j){
            for(var box:PlaneCollision.partsOf(j))hit=Math.min(hit,box.entry(from,to));
            return hit;
        }
        var box=e.getBoundingBox();
        if(e instanceof Missile m)box=box.move(m.track().subtract(m.position()));
        box=box.inflate(e instanceof Missile||e instanceof Drone||e instanceof Kab500?fuze:0);
        if(box.contains(from))return 0;
        var contact=box.clip(from,to);
        return contact.map(p->from.distanceTo(p)/Math.max(.001,from.distanceTo(to))).orElse(hit);
    }
    /** One shell meets something. False when it may not hurt it. */
    static boolean strike(ServerLevel level,Entity e,Vec3 point,Vec3 velocity,float jet,float other,ServerPlayer gunner){
        Entity crew=e instanceof Vehicle v?v.gunner():e instanceof Jet?e.getFirstPassenger():e;
        if(gunner!=null&&crew!=null&&(gunner.isAlliedTo(crew)||crew instanceof Player p&&!gunner.canHarmPlayer(p)))return false;
        if(e instanceof Jet j){
            if(j.isInvulnerable()||gunner!=null&&j.isInvulnerableTo(gunner.damageSources().playerAttack(gunner)))return false;
            j.impact(point,jet,gunner,velocity.scale(-1));
        }else if(e instanceof Missile m){
            if(level.random.nextFloat()<.12f*jet)m.shootDown();
        }else if(e instanceof Kab500){
            if(level.random.nextFloat()<.10f*jet){e.discard();MissileBlast.show(level,point,2.6f,MissileBlast.INTERCEPT,velocity);}
        }else return e.hurt(gunner!=null?gunner.damageSources().playerAttack(gunner):level.damageSources().generic(),e instanceof Drone?other*8:other);
        return true;
    }
}
