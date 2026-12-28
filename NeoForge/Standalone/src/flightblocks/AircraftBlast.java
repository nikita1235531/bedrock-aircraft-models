package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class AircraftBlast {
    static void detonate(ServerLevel level,Jet plane,Vec3 impact){
        for(int side:new int[]{-1,1}){
            var fragment=Fleet.scrap.get().create(level);
            if(fragment==null)continue;
            fragment.setPos(plane.position().add(0,1.3,0));
            fragment.setDeltaMovement(Vec3.directionFromRotation(0,plane.getYRot()+90).scale(.32*side).add(0,.22,0));
            level.addFreshEntity(fragment);
        }
        effect(level,plane,impact==null?plane.position():impact,2.5f,impact!=null);
    }

    static void effect(ServerLevel level,Entity source,Vec3 center,float power,boolean terrain){
        level.explode(source,center.x,center.y,center.z,power,
            terrain?Level.ExplosionInteraction.TNT:Level.ExplosionInteraction.NONE);
        show(level,center,power,!terrain&&source instanceof Missile);
    }

    static void show(ServerLevel level,Vec3 center,float power,boolean air){
        boolean water=!air&&!level.getFluidState(net.minecraft.core.BlockPos.containing(center)).isEmpty();
        MissileBlast.show(level,center,power,air?MissileBlast.AIR:water?MissileBlast.WATER:MissileBlast.GROUND,Vec3.ZERO);
    }
}
