package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class LaunchTrail {
    private Vec3 last;
    void draw(Entity shot,int poweredTicks,double offset){
        if(poweredTicks<=0)return;
        int burn=shot instanceof Missile m&&m.weapon.cruise()?160:65;
        if(poweredTicks>burn+12)return;
        Vec3 tail=shot.position().subtract(shot.getLookAngle().scale(offset));
        var level=shot.level();
        if(last==null&&poweredTicks<=3){
            for(int i=0;i<8;i++){
                double angle=i*Math.PI/4;
                level.addParticle(ParticleTypes.FLAME,tail.x,tail.y,tail.z,
                    .09*Math.cos(angle),.04*(i%3-1),.09*Math.sin(angle));
            }
            level.addParticle(ParticleTypes.CLOUD,tail.x,tail.y,tail.z,0,.02,0);
        }
        if(last!=null&&!last.equals(tail)&&last.distanceToSqr(tail)<1024){
            int n=Math.clamp((int)Math.ceil(last.distanceTo(tail)),1,6);
            if(poweredTicks>burn)n=Math.max(1,n*(burn+12-poweredTicks)/12);
            if(poweredTicks<burn&&poweredTicks%2==0)
                level.addParticle(ParticleTypes.CLOUD,tail.x,tail.y,tail.z,0,.01,0);
            for(int i=1;i<=n;i++){
                Vec3 p=last.lerp(tail,i/(double)n);
                level.addParticle(ParticleTypes.SMOKE,p.x,p.y,p.z,0,.01,0);
            }
            if(poweredTicks<=burn)level.addParticle(ParticleTypes.FLAME,tail.x,tail.y,tail.z,0,0,0);
        }
        last=tail;
    }
}
