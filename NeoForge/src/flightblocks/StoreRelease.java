package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import java.util.UUID;

/** SBW populates its projectile after construction. Hand it off before any SBW movement tick. */
final class StoreRelease extends MissileProjectile {
    static final int PREVIEW_TICKS=4;
    private int frames;
    private Entity chosen;
    private FlightPlane launchCarrier;
    StoreRelease(EntityType<? extends StoreRelease> type, Level level) { super(type, level); setSilent(true); }

    @Override protected Item getDefaultItem() {
        return BuiltInRegistries.ITEM.get(BuiltInRegistries.ENTITY_TYPE.getKey(getType()));
    }
    @Override public SoundEvent getSound() { return net.minecraft.sounds.SoundEvents.EMPTY; }
    @Override public boolean forceLoadChunk() { return false; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override public void setOwner(Entity owner) {
        super.setOwner(owner);
        if (owner != null && owner.getRootVehicle() instanceof FlightPlane plane) launchCarrier = plane;
    }

    FlightPlane carrier() {
        if (launchCarrier != null) return launchCarrier;
        Entity owner = getOwner();
        return owner != null && owner.getRootVehicle() instanceof FlightPlane plane ? plane : null;
    }

    @Override public void tick() {
        if(isRemoved())return;
        Entity owner=getOwner();
        FlightPlane carrier = carrier();
        if(frames==0 && level() instanceof ServerLevel world){
            chosen=carrier==null?null:carrier.mapContact();
            if(chosen==null)chosen=selectedEntity(world);
        }
        // Render the inert SBW placeholder for four game ticks before AMW starts its effects.
        if(frames<PREVIEW_TICKS){
            frames++;
            var offset=carrier==null?net.minecraft.world.phys.Vec3.ZERO:carrier.getDeltaMovement();
            setPos(position().add(offset).add(0,-.055*frames,0));
            return;
        }
        if(!(level() instanceof ServerLevel world))return;
        boolean r27 = getType() == FlightBlocks.RELEASE_27.get();
        String weapon = r27 ? "r27" : "r73";
        ServerPlayer pilot = owner instanceof ServerPlayer player ? player
            : carrier != null && carrier.getFirstPassenger() instanceof ServerPlayer player ? player : null;
        if ((chosen instanceof ru.player.cruisemissiles.entity.MissileEntity || chosen instanceof AmwInterceptor)
                && (carrier == null || !MapContact.enemy(carrier, chosen))) {
            discard();
            return;
        }
        if (AirTargets.eligible(chosen)) {
            int range = FlightScale.limit(r27);
            double distanceSquared = distanceToSqr(chosen);
            if (distanceSquared > (double) range * range) {
                if (pilot != null && carrier != null) {
                    carrier.reportOutOfRange(pilot, weapon, distanceSquared, range);
                }
                discard();
                return;
            }
        }
        AmwInterceptor flight = null;
        boolean added = false;
        try {
            var type = r27 ? FlightBlocks.R27 : FlightBlocks.R73;
            flight = type.get().create(world);
            if (flight == null) return;
            if(carrier!=null)flight.carrier(carrier);
            flight.setPos(position());
            Entity selected = chosen;
            boolean guided = AirTargets.eligible(selected) && selected != owner && selected != carrier
                && (owner == null || !owner.isPassengerOfSameVehicle(selected));
            if (guided) {
                flight.setHomingTarget(selected.getId());
            }
            flight.launchAlong(getLookAngle());
            flight.beginVisibleRailLaunch();
            added = world.addFreshEntity(flight);
            if (added && guided && pilot != null) TargetNotices.watch(selected, pilot);
        } finally {
            if (!added && flight != null) flight.discard();
            discard();
        }
    }

    private Entity selectedEntity(ServerLevel world) {
        String id = getTargetUUID();
        if (id==null || "none".equals(id)) return null;
        try { return MapContact.resolve(world, UUID.fromString(id)); }
        catch (IllegalArgumentException ignored) { return null; }
    }
}
