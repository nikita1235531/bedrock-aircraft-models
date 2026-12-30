package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/** Small sparks and gun smoke. Client only. */
final class CombatParticles {
    private static final SimpleParticleType GLINT=ParticleTypes.END_ROD,SPARK=ParticleTypes.ELECTRIC_SPARK,SMOKE=ParticleTypes.SMOKE;

    // Direct creation allows per-particle size and lifetime. Respect client settings and distance.
    private static void puff(Minecraft mc,SimpleParticleType type,Vec3 p,Vec3 v,float size,int life){
        if(mc.level==null||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p)>96*96)return;
        switch(mc.options.particles().get()){
            case MINIMAL -> {return;}
            case DECREASED -> {if(mc.level.random.nextBoolean())return;}
            default -> {}
        }
        var particle=mc.particleEngine.createParticle(type,p.x,p.y,p.z,v.x,v.y,v.z);
        if(particle!=null){
            particle.scale(size);
            particle.setLifetime(Math.min(life,particle.getLifetime()));
        }
    }

    static void muzzle(Jet jet){
        var pose=jet.rotation(1);
        Vec3 muzzle=jet.position().add(Jet.transform(Cannon.muzzle(jet.variant),pose));
        Vec3 forward=new Vec3(pose.transform(new org.joml.Vector3f(0,0,-1)));
        MissileFx.cannon(jet.level(),muzzle,forward,jet.flightVelocity(),Shells.Gun.of(jet.variant).explosive?1.15f:.95f,true);
    }
}
