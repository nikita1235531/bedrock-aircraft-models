package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class AircraftBlast {
    static void detonate(ServerLevel level,Jet plane){
        effect(level,plane,plane.position().add(0,Math.min(1,plane.getBbHeight()*.4),0),2.5f,false);
    }

    static void effect(ServerLevel level,Entity source,Vec3 center,float power,boolean terrain){
        level.explode(source,center.x,center.y,center.z,power,
            terrain?Level.ExplosionInteraction.TNT:Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,center.x,center.y,center.z,32,1,1,1,.2);
        level.sendParticles(ParticleTypes.LAVA,center.x,center.y,center.z,12,.6,.4,.6,.05);
    }
}
