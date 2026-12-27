package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

final class RoundTrail {
    static void emit(VehicleRound round,Vec3 old){
        if(round.path==null)round.path=new Vec3[34];
        round.path[round.cursor]=old;
        round.cursor=(round.cursor+1)%round.path.length;
        var mc=Minecraft.getInstance();
        if(mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL)return;
        double d=mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(old);
        if(d>256*256)return;
        int n=d>160*160?1:2;
        for(int i=0;i<n;i++){
            Vec3 at=old.lerp(round.position(),(double)i/n);
            var p=mc.particleEngine.createParticle(ParticleTypes.CLOUD,at.x,at.y,at.z,0,0,0);
            if(p!=null){
                p.setParticleSpeed(0,.003,0);
                p.scale(.56f);
                p.setColor(.89f,.94f,1);
                p.setLifetime(38);
            }
        }
    }
}
