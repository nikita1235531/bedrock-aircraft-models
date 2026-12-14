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

    private UUID pilot;
    private double travelled;
    void carrier(FlightPlane plane) {
        entityData.set(CARRIER, Optional.of(plane.getUUID()));
        if(plane.getFirstPassenger()!=null)pilot=plane.getFirstPassenger().getUUID();
    }

    @Override public void drivenFlightTick(net.minecraft.server.level.ServerLevel level){
        var before=position();
        super.drivenFlightTick(level);
        if(isRemoved())return;
        travelled+=before.distanceTo(position());
        if(travelled>=FlightScale.limit(getType()==FlightBlocks.R27.get()))discard();
    }
    boolean belongsTo(FlightPlane plane) { return plane.getUUID().equals(entityData.get(CARRIER).orElse(null)); }

    boolean foreignTo(FlightPlane plane){
        if(!isAlive() || isRemoved() || belongsTo(plane))return false;
        var id=entityData.get(CARRIER).orElse(null);
        if(id==null)return false;
        if(!level().isClientSide){
            var player=pilot==null?null:level().getPlayerByUUID(pilot);
            var viewer=plane.getFirstPassenger();
            return player!=null && viewer!=null && player!=viewer && player.getRootVehicle()!=plane && !viewer.isAlliedTo(player);
        }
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
        tag.putDouble("FBTravel",travelled);
        if(pilot!=null)tag.putUUID("FBPilot",pilot);
        entityData.get(CARRIER).ifPresent(id -> tag.putUUID("FlightBlocksCarrier", id));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        travelled=tag.getDouble("FBTravel");
        if(tag.hasUUID("FBPilot"))pilot=tag.getUUID("FBPilot");
        if (tag.hasUUID("FlightBlocksCarrier")) entityData.set(CARRIER, Optional.of(tag.getUUID("FlightBlocksCarrier")));
    }
}
