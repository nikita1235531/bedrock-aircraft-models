package flightblocks;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class JetParticles {
    private JetParticles() {}

    // count=0 gives one particle with an explicit velocity on each client.
    private static void launch(ServerLevel level,ParticleOptions type,Vec3 p,Vec3 v){
        level.sendParticles(type,p.x,p.y,p.z,0,v.x,v.y,v.z,1);
    }

    private static final DustColorTransitionOptions FLARE_TRAIL=new DustColorTransitionOptions(
        new Vector3f(1,.52f,.14f),new Vector3f(.33f,.19f,.15f),1.25f);

    static void flares(ServerLevel level,Jet jet){
        var pose=Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll);
        // Keep the entire visual burst on the server particle path so nearby
        // observers receive it even when nobody is in the cockpit.
        for(int side:new int[]{-1,1}){
            for(int i=0;i<5;i++){
                var local=new Vec3(side*(.65+i*.23),1.74,2.4+i*.13);
                var origin=jet.position().add(Jet.transform(local,pose));
                var direction=new Vec3(side*(.23+i*.073),-.11-i*.023,.22+i*.056);
                Vec3 velocity=new Vec3(pose.transform(direction.toVector3f()));
                launch(level,ParticleTypes.END_ROD,origin,velocity);
                launch(level,ParticleTypes.FLAME,origin,velocity.scale(.87));
                level.sendParticles(FLARE_TRAIL,origin.x,origin.y,origin.z,3,.18,.12,.18,.022);
                // Seed the colored trail behind the bright core. Vanilla dust
                // transitions toward the darker color and shrinks before removal.
                var tail=origin.add(velocity.scale(1.8));
                level.sendParticles(FLARE_TRAIL,tail.x,tail.y,tail.z,2,.15,.1,.15,.02);
            }
        }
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

    static void shot(ServerLevel level,Vec3 muzzle,Vec3 end){
        var ray=end.subtract(muzzle);
        double distance=ray.length();
        var forward=ray.normalize();
        var flash=muzzle.add(forward.scale(Math.min(.35,distance)));
        // Keep the flash local to the barrel, even during sustained fire.
        var side=forward.cross(Math.abs(forward.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
        for(int sign:new int[]{-1,1})
            launch(level,ParticleTypes.SMALL_FLAME,flash,forward.scale(.11).add(side.scale(sign*.14)));
        level.sendParticles(ParticleTypes.FLAME,muzzle.x,muzzle.y,muzzle.z,4,.09,.09,.09,.035);
        launch(level,ParticleTypes.FLAME,flash,forward.scale(.34));
        launch(level,ParticleTypes.SMOKE,muzzle,forward.scale(.06).add(0,.035,0));
        launch(level,ParticleTypes.SMOKE,flash,forward.scale(.13).add(0,.02,0));
        // The same occasional muzzle sparks for every nearby observer.
        int seed=level.random.nextInt(4)==0?level.random.nextInt()|1:0;
        var trace=new Avionics.Trace(muzzle,end,seed);
        for(var observer:level.players())
            if(observer.position().distanceToSqr(muzzle)<256*256)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(observer,trace);
    }
}
