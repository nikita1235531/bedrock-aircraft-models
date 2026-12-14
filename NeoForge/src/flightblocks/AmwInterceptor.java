package flightblocks;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;

/** AMW owns simulation, chunk management, effects and impacts. Only the map identity is ours. */
final class AmwInterceptor extends Buk9M317MissileEntity {
    private static final EntityDataAccessor<Optional<UUID>> CARRIER =
        SynchedEntityData.defineId(AmwInterceptor.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final EntityDataAccessor<Optional<UUID>> PILOT =
        SynchedEntityData.defineId(AmwInterceptor.class, EntityDataSerializers.OPTIONAL_UUID);

    AmwInterceptor(EntityType<? extends AmwInterceptor> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(CARRIER, Optional.empty());
        data.define(PILOT, Optional.empty());
    }

    private double travelled;
    void carrier(FlightPlane plane) {
        entityData.set(CARRIER, Optional.of(plane.getUUID()));
        entityData.set(PILOT, Optional.ofNullable(plane.getFirstPassenger()).map(Entity::getUUID));
    }

    @Override public void drivenFlightTick(net.minecraft.server.level.ServerLevel level){
        var before=position();
        super.drivenFlightTick(level);
        if(isRemoved())return;
        travelled+=before.distanceTo(position());
        if(travelled>=FlightScale.limit(getType()==FlightBlocks.R27.get()))discard();
    }
    boolean belongsTo(FlightPlane plane) { return plane.getUUID().equals(entityData.get(CARRIER).orElse(null)); }

    Entity radarPilot() {
        return entityData.get(PILOT).map(level()::getPlayerByUUID).orElse(null);
    }

    boolean foreignTo(FlightPlane plane) {
        if (!isAlive() || isRemoved() || belongsTo(plane) || entityData.get(CARRIER).isEmpty()) return false;
        Entity viewer = plane.getFirstPassenger();
        UUID pilot = entityData.get(PILOT).orElse(null);
        if (viewer == null || viewer.getUUID().equals(pilot)) return false;
        var owner = pilot == null ? null : level().getPlayerByUUID(pilot);
        if (owner != null) return owner.getRootVehicle() != plane && !viewer.isAlliedTo(owner);
        return level().isClientSide && pilot != null && viewer.getTeam() == null;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("FBTravel",travelled);
        entityData.get(PILOT).ifPresent(id -> tag.putUUID("FBPilot", id));
        entityData.get(CARRIER).ifPresent(id -> tag.putUUID("FlightBlocksCarrier", id));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        travelled=tag.getDouble("FBTravel");
        if (tag.hasUUID("FBPilot")) entityData.set(PILOT, Optional.of(tag.getUUID("FBPilot")));
        if (tag.hasUUID("FlightBlocksCarrier")) entityData.set(CARRIER, Optional.of(tag.getUUID("FlightBlocksCarrier")));
    }
}
