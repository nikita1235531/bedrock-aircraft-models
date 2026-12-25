package flightblocks;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class JetParticles {
    private JetParticles() {}

    // count=0 gives one particle with an explicit velocity on each client.
    private static void launch(ServerLevel level,ParticleOptions type,Vec3 p,Vec3 v){
        level.sendParticles(type,p.x,p.y,p.z,0,v.x,v.y,v.z,1);
    }

    static void scrape(ServerLevel level,Vec3 point,Vec3 motion){
        var rng=level.getRandom();
        var origin=point.add(0,.06,0).subtract(motion.normalize().scale(.08));
        var back=new Vec3(-motion.x,0,-motion.z).normalize();
        var across=new Vec3(-back.z,0,back.x);
        double speed=Math.min(1,motion.length()/4);
        for(int i=0;i<10+8*speed;i++){
            double drift=(rng.nextDouble()-.5)*.48;
            var velocity=back.scale(.08+(.22+.45*speed)*rng.nextDouble())
                .add(across.scale(drift)).add(0,.04+.24*rng.nextDouble(),0);
            launch(level,i%3==0?ParticleTypes.ELECTRIC_SPARK:ParticleTypes.SMALL_FLAME,origin,velocity);
        }
        level.sendParticles(ParticleTypes.SMOKE,origin.x,origin.y,origin.z,5,.25,.06,.25,.035);
    }

    static void flash(ServerLevel level,Vec3 muzzle,Vec3 forward){
        var flash=muzzle.add(forward.scale(.35));
        // Keep the flash local to the barrel, even during sustained fire.
        var side=forward.cross(Math.abs(forward.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
        for(int sign:new int[]{-1,1})
            launch(level,ParticleTypes.SMALL_FLAME,flash,forward.scale(.11).add(side.scale(sign*.14)));
        level.sendParticles(ParticleTypes.FLAME,muzzle.x,muzzle.y,muzzle.z,4,.09,.09,.09,.035);
        launch(level,ParticleTypes.FLAME,flash,forward.scale(.34));
        launch(level,ParticleTypes.SMOKE,muzzle,forward.scale(.06).add(0,.035,0));
        launch(level,ParticleTypes.SMOKE,flash,forward.scale(.13).add(0,.02,0));
    }
    static void trace(ServerLevel level,Vec3 muzzle,Vec3 end,boolean first){
        // Never spawn muzzle sparks halfway along a tracer.
        int seed=first&&level.random.nextInt(4)==0?level.random.nextInt()|1:0;
        var trace=new Avionics.Trace(muzzle,end,seed);
        for(var observer:level.players())
            if(observer.position().distanceToSqr(muzzle)<256*256)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(observer,trace);
    }
}
