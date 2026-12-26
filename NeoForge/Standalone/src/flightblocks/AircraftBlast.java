package flightblocks;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.player.cruisemissiles.config.MissileDamageConfig;
import ru.player.cruisemissiles.entity.MachineDebrisEntity;
import ru.player.cruisemissiles.entity.vehicle.GeoCubeMesh;
import ru.player.cruisemissiles.entity.vehicle.damage.MachineProfile;
import ru.player.cruisemissiles.explosion.CruiseExplosion;
import ru.player.cruisemissiles.network.payload.ExplosionFxPayload;

/** Standalone equivalent of the AMW aircraft cook-off. */
final class AircraftBlast {
    static void detonate(ServerLevel level,Jet plane,Vec3 impact){
        float power=2.5f;
        Vec3 center=plane.position().add(0,Math.min(1,plane.getBbHeight()*.4),0);
        // Jet.hurt discards the aircraft before this one-shot detonation.
        effect(level,center,power,ExplosionFxPayload.VEHICLE_COOKOFF_ID,impact==null?center:impact);
        var pose=Jet.attitude(plane.getYRot(),plane.getXRot(),plane.roll);
        for(int side:new int[]{-1,1}){
            String id=side<0?"skin_r":"skin_l";
            var panel=new MachineProfile.Part(id,List.of(id),"panel",1,1,1,12,-1,0);
            Vec3[] corners=new Vec3[8];
            AABB box=null;
            for(int i=0;i<8;i++){
                double x=side*1.6+((i&4)==0?-.64:.64);
                double y=1.8+((i&2)==0?-.07:.07);
                double z=(i&1)==0?-1.35:-.42;
                Vec3 pos=plane.position().add(Jet.transform(new Vec3(x,y,z),pose));
                corners[i]=pos;
                box=box==null?new AABB(pos,pos):box.minmax(new AABB(pos,pos));
            }
            float u=6.5f/16,v=8.5f/16;
            float[][] uv=new float[6][];
            for(int i=0;i<6;i++)uv[i]=new float[]{u,u,v,u,v,v,u,v};
            var piece=new GeoCubeMesh.Cuboid(id,corners,box,uv);
            MachineDebrisEntity.spawn(level,plane,panel,List.of(piece),
                "cruisemissiles:textures/particle/explosion_debris.png",center);
        }
    }
    static void effect(ServerLevel level,Vec3 center,float power,int effect){
        effect(level,center,power,effect,null);
    }

    private static void effect(ServerLevel level,Vec3 center,float power,int effect,Vec3 impact){
        boolean terrain=MissileDamageConfig.breaksBlocks();
        float crater=terrain?MissileDamageConfig.craterPower(power):0;
        byte flags=(byte)(ExplosionFxPayload.FLAG_PHYSICAL_DEBRIS |
            (crater>0?0:ExplosionFxPayload.FLAG_NO_TERRAIN_CHANGE));
        PacketDistributor.sendToPlayersNear(level,null,center.x,center.y,center.z,256,
            new ExplosionFxPayload(center.x,center.y,center.z,power,effect,flags));
        // Only replace the crater, never run two terrain passes. AMW retains
        // vehicle and living damage, fire, sound and the existing visual packet.
        if(impact!=null&&crater>0&&ModList.get().isLoaded("explosionoverhaul")){
            crashTerrain(level,impact,crater);
            crater=0;
        }
        CruiseExplosion.explodeBlastOnly(level,center,power,power,center,Vec3.ZERO,power,power,crater);
    }

    private static final ExplosionDamageCalculator TERRAIN_ONLY=new ExplosionDamageCalculator(){
        @Override public boolean shouldDamageEntity(Explosion explosion,Entity entity){return false;}
        @Override public float getKnockbackMultiplier(Entity entity){
            return entity instanceof FallingBlockEntity?1f:0f;
        }
    };

    private static void crashTerrain(ServerLevel level,Vec3 hit,float radius){
        var explosion=new Explosion(level,null,null,TERRAIN_ONLY,hit.x,hit.y,hit.z,radius,false,
            Explosion.BlockInteraction.DESTROY_WITH_DECAY,ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,SoundEvents.GENERIC_EXPLODE);
        if(EventHooks.onExplosionStart(level,explosion))return;
        explosion.explode();
        explosion.finalizeExplosion(false);
    }
}
