package flightblocks;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;

/** AMW owns simulation, chunk management, effects and impacts. Only the map identity is ours. */
final class AmwInterceptor extends Buk9M317MissileEntity {
    private static final EntityDataAccessor<Optional<UUID>> CARRIER =
        SynchedEntityData.defineId(AmwInterceptor.class, EntityDataSerializers.OPTIONAL_UUID);

    AmwInterceptor(EntityType<? extends AmwInterceptor> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(CARRIER, Optional.empty());
    }

    void carrier(FlightPlane plane) { entityData.set(CARRIER, Optional.of(plane.getUUID())); }
    boolean belongsTo(FlightPlane plane) { return plane.getUUID().equals(entityData.get(CARRIER).orElse(null)); }

    boolean foreignTo(FlightPlane plane){
        if(!isAlive() || isRemoved() || belongsTo(plane))return false;
        var id=entityData.get(CARRIER).orElse(null);
        if(id==null)return false;
        for(var other:level().getEntitiesOfClass(FlightPlane.class,plane.getBoundingBox().inflate(512))){
            if(!other.getUUID().equals(id))continue;
            var pilot=plane.getFirstPassenger();
            var owner=other.getFirstPassenger();
            return pilot!=null && owner!=null && pilot!=owner && !pilot.isAlliedTo(owner);
        }
        return false;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        entityData.get(CARRIER).ifPresent(id -> tag.putUUID("FlightBlocksCarrier", id));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("FlightBlocksCarrier")) entityData.set(CARRIER, Optional.of(tag.getUUID("FlightBlocksCarrier")));
    }
}
