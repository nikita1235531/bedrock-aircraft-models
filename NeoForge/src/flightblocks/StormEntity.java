package flightblocks;


import net.minecraft.world.entity.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import java.util.List;

public final class StormEntity extends com.atsuishio.superbwarfare.entity.projectile.MissileProjectile {
    private static final EntityDataAccessor<Integer> FRAME =
        SynchedEntityData.defineId(StormEntity.class, EntityDataSerializers.INT);
    private double originY = Double.NaN;

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRAME, 0);
    }

    int frame() { return entityData.get(FRAME); }

    private flightblocks.compat.amw.movement.MountedReleaseFlight release;
    private double gameSpeed;
    @Override protected net.minecraft.world.item.Item getDefaultItem(){
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("flightblocks","storm_shadow"));
    }
    @Override public net.minecraft.sounds.SoundEvent getSound(){
        return com.atsuishio.superbwarfare.init.ModSounds.ROCKET_FLY.get();
    }
    @Override public float getMaxHealth(){return 200f;}
    @Override public int getNoHitTicks(){return 9;}
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.addAdditionalSaveData(tag);
        tag.putInt("FlightBlocksFrame", frame());
        if (Double.isFinite(originY)) tag.putDouble("FlightBlocksOrigin", originY);
        if(release!=null)tag.put("FlightBlocksRelease",release.save());
        tag.putDouble("FlightBlocksSpeed",gameSpeed);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.readAdditionalSaveData(tag);
        entityData.set(FRAME, tag.contains("FlightBlocksFrame") ? tag.getInt("FlightBlocksFrame") : StormMotion.END_FRAME);
        if (tag.contains("FlightBlocksOrigin")) originY = tag.getDouble("FlightBlocksOrigin");
        if(tag.contains("FlightBlocksRelease"))release=flightblocks.compat.amw.movement.MountedReleaseFlight.load(tag.getCompound("FlightBlocksRelease"));
        gameSpeed=tag.getDouble("FlightBlocksSpeed");
    }
    private static final ResourceLocation AMW=ResourceLocation.fromNamespaceAndPath("cruisemissiles","missile_storm_shadow");
    private static final String PREFIX="flightblocks/";
    public StormEntity(EntityType<? extends StormEntity> type,Level level){super(type,level);}

    // Synchronize the carrier identity and animation epoch with vanilla entity metadata.
    public static String marker(Entity e) {
        if(!AMW.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())))return null;
        Component name=e.getCustomName();
        String id=name==null?null:name.getStyle().getInsertion();
        if(id!=null && id.startsWith(PREFIX))return id;
        // A spawn packet may precede the custom-name metadata.
        long bits=e.getUUID().getMostSignificantBits();
        if((bits>>>32)!=0x46425353L)return null;
        return PREFIX+"pending/"+(e.level().getGameTime()-(int)(e.level().getGameTime()-bits));
    }
    private boolean transfer(ServerLevel world) {
        if(!ModList.get().isLoaded("cruisemissiles"))return false;
        Entity owner=getOwner();
        Entity carrier=owner==null?null:owner.getRootVehicle();
        if(!(carrier instanceof FlightPlane))return false;
        Vec3 destination=getTargetPos();
        if(destination==null)return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(AMW).orElse(null);
        if(type==null)return false;
        try{
            Entity nativeEntity=type.create(world);
            if(nativeEntity==null)return false;
            nativeEntity.setUUID(new java.util.UUID(0x4642535300000000L|(world.getGameTime()&0xffffffffL),nativeEntity.getUUID().getLeastSignificantBits()));
            nativeEntity.moveTo(getX(),getY(),getZ(),getYRot(),getXRot());
            Entity pilot=carrier.getFirstPassenger();
            String marker=PREFIX+carrier.getUUID()+"/"+(pilot==null?"-":pilot.getUUID())+"/"+world.getGameTime();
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
                FlightLink.track(nativeEntity);
                for(Entity crew:carrier.getPassengers())if(crew instanceof net.minecraft.server.level.ServerPlayer player)
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new FlightLink.Transfer(carrier.getId(),getId(),nativeEntity.getId()));
                return true;
            }finally{
                if(!ready)nativeEntity.discard();
            }
        }catch(ReflectiveOperationException | LinkageError | RuntimeException ex){
            System.getLogger("flightblocks").log(System.Logger.Level.WARNING,"AMW bridge unavailable",ex);
            return false;
        }
    }
    // Standalone fallback for worlds without a native AMW handoff.
    // FRAME reaches END_FRAME only after the actual world position passes the gate.
    private void intro(ServerLevel world) {
        if (!Double.isFinite(originY)) originY = getY();
        int next = frame() + 1;
        double y = originY + StormMotion.offsetY(next);
        Vec3 step = getDeltaMovement();
        setDeltaMovement(step.x, y - getY(), step.z);
        move(MoverType.SELF, getDeltaMovement());
        if (isRemoved()) return;
        if (verticalCollision || horizontalCollision || getY() < world.getMinBuildHeight()) {
            discard();
            return;
        }
        if (next == StormMotion.END_FRAME && !StormMotion.complete(next, originY, getY())) return;
        entityData.set(FRAME, next);
        if (next == StormMotion.END_FRAME) {
            Entity rider = getOwner();
            Vec3 inherited = rider == null ? Vec3.ZERO : rider.getRootVehicle().getDeltaMovement();
            gameSpeed = Math.max(.1, getDeltaMovement().subtract(inherited).length());
            release = new flightblocks.compat.amw.movement.MountedReleaseFlight(getLookAngle(), inherited, 12);
            setDeltaMovement(release.initial);
        }
    }

    @Override public void tick() {
        // Reject legacy entity-only selections and empty requests on the server.
        if (frame()==0 && !level().isClientSide && getTargetPos()==null) {
            discard();
            return;
        }
        if (frame() < StormMotion.END_FRAME) {
            baseTick();
            if (!isRemoved() && level() instanceof ServerLevel server) {
                if (frame() == 0 && transfer(server)) discard();
                else if(frame()==0){FlightLink.track(this);intro(server);}
                else intro(server);
            }
            return;
        }
        if (level() instanceof ServerLevel && release != null && !release.finished()) {
            setDeltaMovement(release.step(getDeltaMovement(), gameSpeed));
        }
        super.tick();
    }
}
