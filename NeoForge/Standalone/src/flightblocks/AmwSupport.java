package flightblocks;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/** Optional AMW 1.0.5 calls. No AMW classes are required to load Flight Blocks. */
final class AmwSupport {
    private static final String ROOT="ru.player.cruisemissiles.";
    private static final System.Logger LOG=System.getLogger("flightblocks");
    private static Flight flight;
    private static Blast blast;

    static void init(){
        if(!ModList.get().isLoaded("cruisemissiles"))return;
        try{
            flight=new Flight();
            LOG.log(System.Logger.Level.INFO,"AMW missile motion available");
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){disabled("motion",ex);}
        try{
            blast=new Blast();
            LOG.log(System.Logger.Level.INFO,"AMW explosions available");
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){disabled("explosions",ex);}
    }
    private static void disabled(String feature,Throwable ex){
        LOG.log(System.Logger.Level.WARNING,"AMW "+feature+" unavailable, using Flight Blocks",ex);
    }
    private static Class<?> api(String path)throws ClassNotFoundException{
        return Class.forName(ROOT+path,false,AmwSupport.class.getClassLoader());
    }

    static final class Flight {
        final Method aim,step;
        final Constructor<?> release;
        final java.lang.reflect.Field initial;
        Flight()throws ReflectiveOperationException{
            aim=api("missile.SamProNavGuidance").getMethod("predictInterceptPoint",
                Vec3.class,Vec3.class,Vec3.class,Vec3.class,double.class);
            var mounted=api("missile.MountedReleaseFlight");
            release=mounted.getConstructor(Vec3.class,Vec3.class,int.class);
            initial=mounted.getField("initial");
            step=mounted.getMethod("step",Vec3.class,double.class);
        }
        Vec3[] drop(Vec3 axis,Vec3 velocity,int frames)throws ReflectiveOperationException{
            var mounted=release.newInstance(axis,velocity,Math.min(frames,12));
            var delta=(Vec3)initial.get(mounted);
            Vec3[] offsets=new Vec3[frames+1];
            offsets[0]=Vec3.ZERO;
            for(int i=1;i<=frames;i++){
                delta=(Vec3)step.invoke(mounted,delta,4d);
                if(!(delta.lengthSqr()<32*32))throw new IllegalArgumentException("Invalid release step");
                offsets[i]=offsets[i-1].add(delta);
            }
            return offsets;
        }
    }

    static Vec3[] release(Vec3 axis,Vec3 velocity,int frames){
        if(flight!=null)try{
            return flight.drop(axis,velocity,frames);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            flight=null;
            disabled("motion",ex);
        }
        return null;
    }
    static Vec3 aim(Vec3 position,Vec3 motion,Vec3 target,Vec3 speed,double pace){
        if(flight!=null)try{
            Vec3 result=(Vec3)flight.aim.invoke(null,position,motion,target,speed,pace);
            if(Double.isFinite(result.lengthSqr()))return result;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            flight=null;
            disabled("motion",ex);
        }
        return target;
    }

    static final class Blast {
        final Constructor<?> packet;
        final Method damage,breaksBlocks,craterPower;
        final byte noTerrain,air,physical;
        final int aircraft;
        Blast()throws ReflectiveOperationException{
            var fx=api("network.payload.ExplosionFxPayload").asSubclass(CustomPacketPayload.class);
            packet=fx.getConstructor(double.class,double.class,double.class,float.class,int.class,byte.class);
            noTerrain=fx.getField("FLAG_NO_TERRAIN_CHANGE").getByte(null);
            air=fx.getField("FLAG_AIR_INTERCEPT").getByte(null);
            physical=fx.getField("FLAG_PHYSICAL_DEBRIS").getByte(null);
            aircraft=fx.getField("VEHICLE_COOKOFF_ID").getInt(null);
            var config=api("config.MissileDamageConfig");
            breaksBlocks=config.getMethod("breaksBlocks");
            craterPower=config.getMethod("craterPower",float.class);
            damage=api("explosion.CruiseExplosion").getMethod("explodeBlastOnly",ServerLevel.class,
                Vec3.class,float.class,float.class,Vec3.class,Vec3.class,float.class,float.class,float.class);
        }
    }

    // A direct jet hit has already applied localized damage. Only request the show.
    static boolean burst(ServerLevel world,Vec3 p,float power,int id,boolean terrain,boolean direct){
        var api=blast;
        if(api==null)return false;
        boolean sent=false;
        try{
            float crater=terrain&&!direct&&(boolean)api.breaksBlocks.invoke(null)?
                (float)api.craterPower.invoke(null,power):0;
            byte flags=(byte)((crater>0?0:api.noTerrain)|(direct?api.air:api.physical));
            var packet=(CustomPacketPayload)api.packet.newInstance(p.x,p.y,p.z,power,id<0?api.aircraft:id,flags);
            PacketDistributor.sendToPlayersNear(world,null,p.x,p.y,p.z,256,packet);
            sent=true;
            if(!direct)api.damage.invoke(null,world,p,power,power,p,Vec3.ZERO,power,power,crater);
            return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            blast=null;
            disabled("explosions",ex);
            // Never replay a blast that may already have modified the world.
            return sent;
        }
    }
}
