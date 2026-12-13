package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.Ru3m14MissileEntity;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import java.util.List;

public final class StormEntity extends Ru3m14MissileEntity {
    private static final ResourceLocation AMW=ResourceLocation.fromNamespaceAndPath("cruisemissiles","missile_storm_shadow");
    private static final String PREFIX="flightblocks/";
    public StormEntity(EntityType<? extends Ru3m14MissileEntity> type,Level level){super(type,level);}

    // Synchronize the carrier identity and animation epoch with vanilla entity metadata.
    public static String marker(Entity e) {
        if(!AMW.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())))return null;
        Component name=e.getCustomName();
        String id=name==null?null:name.getStyle().getInsertion();
        return id!=null && id.startsWith(PREFIX)?id:null;
    }
    private boolean transfer(ServerLevel world) {
        if(!ModList.get().isLoaded("cruisemissiles"))return false;
        Entity owner=getOwner();
        Entity carrier=owner==null?null:owner.getRootVehicle();
        if(!(carrier instanceof FlightPlane))return false;
        Vec3 destination=getTargetPos();
        if(destination==null && getTargetUUID()!=null && !getTargetUUID().isBlank()){
            try{
                Entity target=world.getEntity(java.util.UUID.fromString(getTargetUUID()));
                if(target!=null)destination=target.position();
            }catch(IllegalArgumentException ignored){}
        }
        if(destination==null)return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(AMW).orElse(null);
        if(type==null)return false;
        try{
            Entity nativeEntity=type.create(world);
            if(nativeEntity==null)return false;
            nativeEntity.moveTo(getX(),getY(),getZ(),getYRot(),getXRot());
            String marker=PREFIX+carrier.getUUID()+"/"+world.getGameTime();
            nativeEntity.setCustomName(Component.translatable("entity.flightblocks.storm_shadow").withStyle(s->s.withInsertion(marker)));
            Object variant=nativeEntity.getClass().getMethod("getMissileType").invoke(nativeEntity);
            Object profile=variant.getClass().getMethod("flight").invoke(variant);
            int preset=(int)profile.getClass().getMethod("defaultCruiseAltitude").invoke(profile);
            var initialize=nativeEntity.getClass().getMethod("initMountedRoute",List.class,int.class,Vec3.class,Vec3.class,int.class);
            if(!world.addFreshEntity(nativeEntity))return false;
            boolean ready=false;
            try{
                initialize.invoke(nativeEntity,List.of(BlockPos.containing(destination)),preset,getLookAngle(),carrier.getDeltaMovement(),12);
                ready=true;
                return true;
            }finally{
                if(!ready)nativeEntity.discard();
            }
        }catch(ReflectiveOperationException | LinkageError | RuntimeException ex){
            System.getLogger("flightblocks").log(System.Logger.Level.WARNING,"AMW bridge unavailable",ex);
            return false;
        }
    }
    @Override public void tick(){
        if(tickCount==1 && level() instanceof ServerLevel server && transfer(server)){
            discard();
            return;
        }
        super.tick();
    }
}
