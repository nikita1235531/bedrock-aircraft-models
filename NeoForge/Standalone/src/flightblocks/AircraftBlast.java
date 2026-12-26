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
        show(level,center,power,!terrain&&source instanceof Missile);
    }

    static void show(ServerLevel level,Vec3 center,float power,boolean air){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(level,null,
            center.x,center.y,center.z,192,new FlightLink.Burst(center,power,air));
    }
}
