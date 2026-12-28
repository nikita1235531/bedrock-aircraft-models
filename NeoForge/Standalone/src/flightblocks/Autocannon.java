package flightblocks;

import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** The two 30 mm guns of an air defence vehicle. Every round flies its own path, two leave per tick. */
final class Autocannon {
    static final double RANGE=132;
    private record Round(Vec3 at,Vec3 velocity,double left,boolean tracer){}
    private final Vehicle source;
    private final ArrayDeque<Round> rounds=new ArrayDeque<>();
    private int count;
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
        rounds.addLast(new Round(muzzle,GunBallistics.velocity(aim,source.getDeltaMovement()),RANGE,count++%3==0));
    }
    void tick(ServerLevel level){
        if(heat>0)heat--;
        for(int i=rounds.size();i>0;i--)advance(level,rounds.removeFirst());
    }
    private void advance(ServerLevel level,Round round){
        Vec3 from=round.at,step=GunBallistics.segment(round.velocity,round.left),to=from.add(step);
        if(step.lengthSqr()<1e-4||level.getChunkSource().getChunkNow(BlockPos.containing(to).getX()>>4,BlockPos.containing(to).getZ()>>4)==null
            ||level.getChunkSource().getChunkNow(BlockPos.containing(from).getX()>>4,BlockPos.containing(from).getZ()>>4)==null)return;
        var block=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source));
        if(block.getType()!=HitResult.Type.MISS)to=block.getLocation();
        Entity struck=null;
        double nearest=1;
        for(var e:level.getEntities(source,new AABB(from,to).inflate(12),this::eligible)){
            double hit=entry(e,from,to);
            if(hit<nearest){nearest=hit;struck=e;}
        }
        Vec3 point=from.lerp(to,nearest);
        boolean impact=struck!=null||block.getType()!=HitResult.Type.MISS;
        if(round.tracer||impact)JetParticles.trace(level,from,point,round.tracer,impact);
        if(struck!=null){damage(level,struck,point,round.velocity);return;}
        double left=round.left-step.length();
        if(!impact&&left>.01)rounds.addLast(new Round(to,GunBallistics.step(round.velocity),left,round.tracer));
    }
    private boolean eligible(Entity e){
        return e.isAlive()&&!e.isSpectator()&&e.getRootVehicle()!=source&&!(e.getVehicle() instanceof Jet)
            &&(e instanceof Jet||e instanceof Missile m&&!m.weapon.station()||e instanceof Kab500||e instanceof Drone||e instanceof Vehicle||e instanceof LivingEntity&&e.isPickable());
    }
    private static double entry(Entity e,Vec3 from,Vec3 to){
        double hit=Double.POSITIVE_INFINITY;
        if(e instanceof Jet j){
            for(var box:PlaneCollision.partsOf(j))hit=Math.min(hit,box.entry(from,to));
            return hit;
        }
        // The fuzes of the shells cover small targets that a straight line would miss.
        var box=e.getBoundingBox().inflate(e instanceof Missile||e instanceof Drone||e instanceof Kab500?1.0:0);
        if(box.contains(from))return 0;
        var contact=box.clip(from,to);
        return contact.map(p->from.distanceTo(p)/Math.max(.001,from.distanceTo(to))).orElse(hit);
    }
    private void damage(ServerLevel level,Entity e,Vec3 point,Vec3 velocity){
        ServerPlayer gunner=source.getFirstPassenger() instanceof ServerPlayer p?p:null;
        Entity crew=e instanceof Jet||e instanceof Vehicle?e.getFirstPassenger():e;
        if(gunner!=null&&crew!=null&&(gunner.isAlliedTo(crew)||crew instanceof Player p&&!gunner.canHarmPlayer(p)))return;
        if(e instanceof Jet j){
            if(!j.isInvulnerable())j.impact(point,4,gunner,velocity.scale(-1));
        }else if(e instanceof Missile m){
            if(level.random.nextFloat()<.55f)m.shootDown();
        }else if(e instanceof Kab500){
            if(level.random.nextFloat()<.4f){e.discard();MissileBlast.show(level,point,2.6f,MissileBlast.INTERCEPT,velocity);}
        }else e.hurt(gunner!=null?gunner.damageSources().playerAttack(gunner):level.damageSources().generic(),e instanceof Drone?40:5);
    }
}
