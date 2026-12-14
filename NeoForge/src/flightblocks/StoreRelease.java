package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import com.atsuishio.superbwarfare.init.ModSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import java.util.UUID;

/** SBW populates its projectile after construction. Hand it off before any SBW movement tick. */
final class StoreRelease extends MissileProjectile {
    StoreRelease(EntityType<? extends StoreRelease> type, Level level) { super(type, level); }

    @Override protected Item getDefaultItem() {
        return BuiltInRegistries.ITEM.get(BuiltInRegistries.ENTITY_TYPE.getKey(getType()));
    }
    @Override public SoundEvent getSound() { return ModSounds.ROCKET_FLY.get(); }
    @Override public boolean forceLoadChunk() { return false; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override public void tick() {
        if (!(level() instanceof ServerLevel world) || isRemoved()) return;
        AmwInterceptor flight = null;
        boolean added = false;
        try {
            var type = getType() == FlightBlocks.RELEASE_27.get() ? FlightBlocks.R27 : FlightBlocks.R73;
            flight = type.get().create(world);
            if (flight == null) return;
            Entity owner = getOwner();
            if (owner != null && owner.getRootVehicle() instanceof FlightPlane plane) flight.carrier(plane);
            flight.setPos(position());
            Entity selected = selectedEntity(world);
            if (selected != null && selected.isAlive() && selected != owner &&
                    (owner == null || !owner.isPassengerOfSameVehicle(selected))) {
                flight.setHomingTarget(selected.getId());
            }
            flight.launchAlong(getLookAngle());
            flight.beginVisibleRailLaunch();
            added = world.addFreshEntity(flight);
        } finally {
            if (!added && flight != null) flight.discard();
            discard();
        }
    }

    private Entity selectedEntity(ServerLevel world) {
        String id = getTargetUUID();
        if ("none".equals(id)) return null;
        try { return world.getEntity(UUID.fromString(id)); }
        catch (IllegalArgumentException ignored) { return null; }
    }
}
