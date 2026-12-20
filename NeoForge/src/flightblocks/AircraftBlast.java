package flightblocks;

import com.atsuishio.superbwarfare.data.vehicle.subdata.DestroyInfo;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import java.util.List;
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

/** Replace SBW's scheduled aircraft blast, leaving passenger, loot and wreck handling to SBW. */
public final class AircraftBlast {
    static float power(float radius){
        return Float.isFinite(radius)?Math.clamp(radius*.5f,0f,8f):0f;
    }

    public static void detonate(ServerLevel level,VehicleEntity plane,DestroyInfo info){
        float power=power(info.getExplosionRadius());
        if(power<=0)return;
        Vec3 center=plane.position().add(0,Math.min(1,plane.getBbHeight()*.4),0);
        // SBW persists the detonation flag before dispatching this event.
        if(plane instanceof FlightPlane && !plane.getPersistentData().getBoolean("flightblocks:crashPlayed")){
            plane.getPersistentData().putBoolean("flightblocks:crashPlayed",true);
            level.playSound(null,center.x,center.y,center.z,FlightBlocks.CRASH,
                net.minecraft.sounds.SoundSource.NEUTRAL,2.4f,1f);
        }
        boolean terrain=info.getExplodeBlocks() && MissileDamageConfig.breaksBlocks();
        float crater=terrain?MissileDamageConfig.craterPower(power):0;
        byte flags=(byte)(ExplosionFxPayload.FLAG_PHYSICAL_DEBRIS |
            (crater>0?0:ExplosionFxPayload.FLAG_NO_TERRAIN_CHANGE));
        PacketDistributor.sendToPlayersNear(level,null,center.x,center.y,center.z,256,
            new ExplosionFxPayload(center.x,center.y,center.z,power,ExplosionFxPayload.VEHICLE_COOKOFF_ID,flags));
        if(plane instanceof FlightPlane p)p.breakWings();
        if(info.getExplosionDamage()>0){
            CruiseExplosion.explodeBlastOnly(level,center,power,power,center,Vec3.ZERO,power,power,crater);
        }
        // Physical fragments also work for SBW aircraft with no Flight Blocks mesh.
        var pose=plane.getVehicleTransform(1);
        for(int side:new int[]{-1,1}){
            String id=side<0?"skin_r":"skin_l";
            var panel=new MachineProfile.Part(id,List.of(id),"panel",1,1,1,12,-1,0);
            Vec3[] corners=new Vec3[8];
            AABB box=null;
            for(int i=0;i<8;i++){
                double x=side*1.6+((i&4)==0?-.64:.64);
                double y=1.8+((i&2)==0?-.07:.07);
                double z=(i&1)==0?-1.35:-.42;
                var point=plane.transformPosition(pose,x,y,z);
                Vec3 pos=new Vec3(point.x,point.y,point.z);
                corners[i]=pos;
                box=box==null?new AABB(pos,pos):box.minmax(new AABB(pos,pos));
            }
            float u=DebrisUV.coordinate(0),v=DebrisUV.coordinate(1);
            float[][] uv=new float[6][];
            for(int i=0;i<6;i++)uv[i]=new float[]{u,u,v,u,v,v,u,v};
            var piece=new GeoCubeMesh.Cuboid(id,corners,box,uv);
            MachineDebrisEntity.spawn(level,plane,panel,List.of(piece),
                "cruisemissiles:textures/particle/explosion_debris.png",center);
        }
    }
}
